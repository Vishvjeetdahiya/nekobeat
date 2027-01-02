package echo.music.iad1tya.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.edit
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.constants.AppUpdateCheckTimestampsKey
import echo.music.iad1tya.constants.AppUpdateInstallIdKey
import echo.music.iad1tya.constants.AppUpdateLastCheckMsKey
import echo.music.iad1tya.constants.AppUpdateLatestNotesKey
import echo.music.iad1tya.constants.AppUpdateLatestPublishedAtKey
import echo.music.iad1tya.constants.AppUpdateLatestSha256Key
import echo.music.iad1tya.constants.AppUpdateLatestSizeBytesKey
import echo.music.iad1tya.constants.AppUpdateLatestTagKey
import echo.music.iad1tya.constants.AppUpdateLatestTitleKey
import echo.music.iad1tya.constants.AppUpdateLatestUrlKey
import echo.music.iad1tya.constants.AppUpdateLatestVersionCodeKey
import echo.music.iad1tya.constants.AppUpdateLatestVersionNameKey
import echo.music.iad1tya.constants.AppUpdateServerBlockedUntilMsKey
import echo.music.iad1tya.utils.dataStore
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Manual-only update manager for nekobeat:
 * Android App -> Cloudflare Worker (/api/updates/latest) -> GitHub Releases API.
 *
 * APK downloads go directly from GitHub Release assets into app-private cache storage,
 * verified for HTTPS origin, SHA-256 checksum, package identity, version code, and
 * signing certificate before being handed to Android's native package installer.
 *
 * Never triggers automatic checks on launch, foreground resume, or background schedules.
 */
object NekobeatUpdateManager {
  private val _uiState = MutableStateFlow(UpdateUiState())
  val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

  private val isChecking = AtomicBoolean(false)
  private var downloadJob: Job? = null

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  /**
   * Restores only the locally cached status & last-check metadata when opening Settings -> About.
   * Does NOT make any network request.
   */
  suspend fun hydrateFromStore(context: Context) {
    val prefs = context.dataStore.data.first()
    val nowMs = System.currentTimeMillis()
    val timestamps = UpdateRateLimiter.parseTimestamps(prefs[AppUpdateCheckTimestampsKey].orEmpty())
    val lastCheckMs = prefs[AppUpdateLastCheckMsKey] ?: 0L
    val serverBlockedUntil = prefs[AppUpdateServerBlockedUntilMsKey] ?: 0L
    val todayUtc = UpdateRateLimiter.utcDayKey(nowMs)
    val usedToday = timestamps.count { UpdateRateLimiter.utcDayKey(it) == todayUtc }
    val remaining = (UpdateRateLimiter.MAX_PER_DAY - usedToday).coerceAtLeast(0)

    val savedTag = prefs[AppUpdateLatestTagKey].orEmpty()
    val savedUrl = prefs[AppUpdateLatestUrlKey].orEmpty()
    val savedStatus =
      if (savedTag.isNotBlank() && UpdateVerifier.isTrustedDownloadUrl(savedUrl)) {
        val release =
          RemoteReleaseInfo(
            tagName = savedTag,
            versionName = prefs[AppUpdateLatestVersionNameKey].orEmpty().ifBlank { savedTag.removePrefix("v") },
            versionCode = (prefs[AppUpdateLatestVersionCodeKey] ?: 0).takeIf { it > 0 },
            title = prefs[AppUpdateLatestTitleKey].orEmpty().ifBlank { "nekobeat $savedTag" },
            releaseNotes = prefs[AppUpdateLatestNotesKey].orEmpty(),
            publishedAt = prefs[AppUpdateLatestPublishedAtKey]?.takeIf { it.isNotBlank() },
            downloadUrl = savedUrl,
            assetName = savedUrl.substringAfterLast('/'),
            assetSizeBytes = prefs[AppUpdateLatestSizeBytesKey] ?: 0L,
            sha256 = prefs[AppUpdateLatestSha256Key]?.takeIf { it.isNotBlank() },
          )
        val cmp =
          UpdateVerifier.compareVersions(
            installedVersionName = BuildConfig.VERSION_NAME,
            installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
            remoteVersionName = release.versionName,
            remoteVersionCode = release.versionCode,
          )
        if (cmp > 0) UpdateStatus.UpdateAvailable(release) else UpdateStatus.UpToDate
      } else if (serverBlockedUntil > nowMs) {
        UpdateStatus.RateLimited(
          reason = "server_cooldown",
          retryAfterMs = (serverBlockedUntil - nowMs).coerceAtLeast(1_000L),
          resetAtMs = serverBlockedUntil,
        )
      } else {
        UpdateStatus.Idle
      }

    _uiState.update { current ->
      if (current.status is UpdateStatus.Checking) current
      else
        current.copy(
          status = savedStatus,
          lastCheckMs = lastCheckMs,
          dailyRemaining = remaining,
        )
    }
  }

  /**
   * Explicitly invoked ONLY when the user presses Settings -> About -> Check for Updates.
   */
  suspend fun checkForUpdates(context: Context) {
    if (!isChecking.compareAndSet(false, true)) return
    try {
      val workerBaseUrl = BuildConfig.UPDATE_WORKER_URL.trim().trimEnd('/')
      if (workerBaseUrl.isBlank() || !workerBaseUrl.startsWith("https://")) {
        _uiState.update {
          it.copy(
            status =
              UpdateStatus.Error(
                "Update server URL is not configured in this build.",
                isRetryable = false,
              ),
          )
        }
        return
      }

      val nowMs = System.currentTimeMillis()
      val prefs = context.dataStore.data.first()
      val previousTimestamps =
        UpdateRateLimiter.parseTimestamps(prefs[AppUpdateCheckTimestampsKey].orEmpty())
      val serverBlockedUntil = prefs[AppUpdateServerBlockedUntilMsKey] ?: 0L

      val localDecision =
        UpdateRateLimiter.evaluate(
          previousTimestamps = previousTimestamps,
          nowMs = nowMs,
          serverBlockedUntilMs = serverBlockedUntil,
        )
      if (!localDecision.allowed) {
        // Silently show "up to date" (or keep any already-known available update) without revealing rate limits.
        _uiState.update { current ->
          val fallbackStatus =
            if (current.status is UpdateStatus.UpdateAvailable) current.status
            else UpdateStatus.UpToDate
          current.copy(
            status = fallbackStatus,
            dailyRemaining = localDecision.dailyRemaining,
          )
        }
        return
      }

      _uiState.update { it.copy(status = UpdateStatus.Checking) }

      val installId = getOrCreateInstallId(context)
      // Persist the local check attempt before dispatching so force-closing mid-request cannot bypass limits.
      context.dataStore.edit { store ->
        store[AppUpdateCheckTimestampsKey] =
          UpdateRateLimiter.serializeTimestamps(localDecision.prunedTimestamps)
      }

      val requestUrl =
        "$workerBaseUrl/api/updates/latest?app=nekobeat&platform=android&channel=stable&variant=universal-foss"
      val request =
        Request.Builder()
          .url(requestUrl)
          .get()
          .header("Accept", "application/json")
          .header("X-Install-Id", installId)
          .build()

      val responseTuple =
        withContext(Dispatchers.IO) {
          httpClient.newCall(request).execute().use { response ->
            val retryAfterHeader = response.header("Retry-After")?.toLongOrNull()
            val bodyStr = response.body?.string().orEmpty()
            Triple(response.code, retryAfterHeader, bodyStr)
          }
        }

      val (statusCode, retryAfterSec, bodyStr) = responseTuple
      val json = runCatching { JSONObject(bodyStr) }.getOrNull()

      if (statusCode == 429) {
        val resetAtMs =
          json?.optLong("resetAtMs", 0L)?.takeIf { it > nowMs }
            ?: (nowMs + (retryAfterSec ?: 3600L) * 1000L)
        val dailyRemaining = json?.optInt("dailyRemaining", localDecision.dailyRemaining) ?: localDecision.dailyRemaining
        context.dataStore.edit { store ->
          store[AppUpdateServerBlockedUntilMsKey] = resetAtMs
        }
        _uiState.update { current ->
          val fallbackStatus =
            if (current.status is UpdateStatus.UpdateAvailable) current.status
            else UpdateStatus.UpToDate
          current.copy(
            status = fallbackStatus,
            dailyRemaining = dailyRemaining,
          )
        }
        return
      }

      if (statusCode == 503 || json?.optString("code") == "github_rate_limited") {
        _uiState.update {
          it.copy(
            status = UpdateStatus.Error("GitHub API rate limit reached. Try again later.", isRetryable = true),
            dailyRemaining = localDecision.dailyRemaining,
          )
        }
        return
      }

      if (statusCode !in 200..299 || json == null) {
        val msg =
          json?.optString("message")?.takeIf { it.isNotBlank() }
            ?: "Update service returned HTTP $statusCode."
        _uiState.update {
          it.copy(
            status = UpdateStatus.Error(msg, isRetryable = true),
            dailyRemaining = localDecision.dailyRemaining,
          )
        }
        return
      }

      val latestObj = json.optJSONObject("latest")
      if (latestObj == null) {
        context.dataStore.edit { store ->
          store[AppUpdateLastCheckMsKey] = nowMs
          store[AppUpdateServerBlockedUntilMsKey] = 0L
        }
        _uiState.update {
          it.copy(
            status = UpdateStatus.UpToDate,
            lastCheckMs = nowMs,
            dailyRemaining = localDecision.dailyRemaining,
          )
        }
        return
      }

      val downloadUrl = latestObj.optString("downloadUrl", "")
      if (!UpdateVerifier.isTrustedDownloadUrl(downloadUrl)) {
        _uiState.update {
          it.copy(
            status = UpdateStatus.Error("Update server returned an untrusted APK URL.", isRetryable = false),
            dailyRemaining = localDecision.dailyRemaining,
          )
        }
        return
      }

      val release =
        RemoteReleaseInfo(
          tagName = latestObj.optString("tagName", ""),
          versionName = latestObj.optString("versionName", ""),
          versionCode = if (latestObj.has("versionCode") && !latestObj.isNull("versionCode")) latestObj.optInt("versionCode") else null,
          title = latestObj.optString("title", ""),
          releaseNotes = latestObj.optString("releaseNotes", ""),
          publishedAt = latestObj.optString("publishedAt", "").takeIf { it.isNotBlank() },
          downloadUrl = downloadUrl,
          assetName = latestObj.optString("assetName", downloadUrl.substringAfterLast('/')),
          assetSizeBytes = latestObj.optLong("assetSizeBytes", 0L),
          sha256 = latestObj.optString("sha256", "").takeIf { it.isNotBlank() },
        )

      context.dataStore.edit { store ->
        store[AppUpdateLastCheckMsKey] = nowMs
        store[AppUpdateServerBlockedUntilMsKey] = 0L
        store[AppUpdateLatestTagKey] = release.tagName
        store[AppUpdateLatestVersionNameKey] = release.versionName
        store[AppUpdateLatestVersionCodeKey] = release.versionCode ?: 0
        store[AppUpdateLatestTitleKey] = release.title
        store[AppUpdateLatestNotesKey] = release.releaseNotes
        store[AppUpdateLatestPublishedAtKey] = release.publishedAt.orEmpty()
        store[AppUpdateLatestUrlKey] = release.downloadUrl
        store[AppUpdateLatestSha256Key] = release.sha256.orEmpty()
        store[AppUpdateLatestSizeBytesKey] = release.assetSizeBytes
      }

      val cmp =
        UpdateVerifier.compareVersions(
          installedVersionName = BuildConfig.VERSION_NAME,
          installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
          remoteVersionName = release.versionName,
          remoteVersionCode = release.versionCode,
        )

      _uiState.update {
        it.copy(
          status = if (cmp > 0) UpdateStatus.UpdateAvailable(release) else UpdateStatus.UpToDate,
          lastCheckMs = nowMs,
          dailyRemaining = localDecision.dailyRemaining,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: UnknownHostException) {
      _uiState.update {
        it.copy(status = UpdateStatus.Error("No internet connection.", isRetryable = true))
      }
    } catch (_: SocketTimeoutException) {
      _uiState.update {
        it.copy(status = UpdateStatus.Error("Connection timed out while checking for updates.", isRetryable = true))
      }
    } catch (e: IOException) {
      _uiState.update {
        it.copy(status = UpdateStatus.Error("Network error: ${e.message ?: "Unable to connect."}", isRetryable = true))
      }
    } catch (e: Exception) {
      _uiState.update {
        it.copy(status = UpdateStatus.Error("Failed to check for updates.", isRetryable = true))
      }
    } finally {
      isChecking.set(false)
    }
  }

  /**
   * Downloads the APK directly from GitHub Releases into app-private cache storage,
   * verifies checksum/package/version/signing cert, and opens Android's native installer.
   */
  suspend fun downloadAndInstall(context: Context, release: RemoteReleaseInfo) {
    if (!UpdateVerifier.isTrustedDownloadUrl(release.downloadUrl)) {
      _uiState.update {
        it.copy(downloadState = DownloadState.Failed("Untrusted download URL."))
      }
      return
    }

    if (release.sha256.isNullOrBlank()) {
      _uiState.update {
        it.copy(downloadState = DownloadState.Failed("Release is missing a SHA-256 checksum."))
      }
      return
    }

    val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
    val targetFile = File(updatesDir, "nekobeat-${release.tagName}.apk")

    try {
      _uiState.update {
        it.copy(downloadState = DownloadState.Downloading(0L, release.assetSizeBytes))
      }

      withContext(Dispatchers.IO) {
        val request = Request.Builder().url(release.downloadUrl).get().build()
        httpClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            throw IOException("GitHub returned HTTP ${response.code}")
          }
          val body = response.body ?: throw IOException("Empty download response")
          val total = if (body.contentLength() > 0) body.contentLength() else release.assetSizeBytes
          var downloaded = 0L
          var lastEmit = 0L

          targetFile.outputStream().use { out ->
            body.byteStream().use { input ->
              val buffer = ByteArray(16 * 1024)
              while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
                downloaded += read
                val now = System.currentTimeMillis()
                if (now - lastEmit >= 120L || (total > 0 && downloaded >= total)) {
                  lastEmit = now
                  _uiState.update {
                    it.copy(downloadState = DownloadState.Downloading(downloaded, total))
                  }
                }
              }
            }
          }
        }
      }

      _uiState.update { it.copy(downloadState = DownloadState.Verifying) }

      val verification =
        withContext(Dispatchers.IO) {
          UpdateVerifier.verifyDownloadedApk(context, targetFile, release.sha256)
        }

      when (verification) {
        is ApkVerificationResult.Invalid -> {
          targetFile.delete()
          _uiState.update {
            it.copy(downloadState = DownloadState.Failed(verification.reason))
          }
          return
        }
        ApkVerificationResult.Valid -> Unit
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        _uiState.update { it.copy(downloadState = DownloadState.PermissionRequired) }
        return
      }

      launchNativeInstaller(context, targetFile)
      _uiState.update { it.copy(downloadState = DownloadState.ReadyToInstall) }
    } catch (e: CancellationException) {
      throw e
    } catch (_: UnknownHostException) {
      _uiState.update { it.copy(downloadState = DownloadState.Failed("Internet connection lost during download.")) }
    } catch (e: Exception) {
      _uiState.update {
        it.copy(downloadState = DownloadState.Failed("Download failed: ${e.message ?: "Please try again."}"))
      }
    }
  }

  fun openUnknownAppsSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val intent =
        Intent(
          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
          Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching { context.startActivity(intent) }
    }
  }

  fun installVerifiedIfReady(context: Context, release: RemoteReleaseInfo) {
    val file = File(File(context.cacheDir, "updates"), "nekobeat-${release.tagName}.apk")
    if (!file.exists()) {
      _uiState.update { it.copy(downloadState = DownloadState.Idle) }
      return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      _uiState.update { it.copy(downloadState = DownloadState.PermissionRequired) }
      return
    }
    launchNativeInstaller(context, file)
    _uiState.update { it.copy(downloadState = DownloadState.ReadyToInstall) }
  }

  private fun launchNativeInstaller(context: Context, apkFile: File) {
    val contentUri =
      FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", apkFile)
    val installIntent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(installIntent)
  }

  private suspend fun getOrCreateInstallId(context: Context): String {
    val existing = context.dataStore.data.first()[AppUpdateInstallIdKey].orEmpty()
    if (existing.length >= 16) return existing
    val created = UUID.randomUUID().toString()
    context.dataStore.edit { it[AppUpdateInstallIdKey] = created }
    return created
  }
}
