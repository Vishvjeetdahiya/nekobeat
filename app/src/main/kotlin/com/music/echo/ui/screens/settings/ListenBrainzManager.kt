package echo.music.iad1tya.ui.screens.settings

import android.content.Context
import echo.music.iad1tya.BuildConfig
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

sealed interface ListenBrainzTokenResult {
  data class Valid(val username: String) : ListenBrainzTokenResult

  data class Invalid(val message: String) : ListenBrainzTokenResult

  data class Error(val message: String) : ListenBrainzTokenResult
}

data class ListenBrainzSubmitStatus(
  val title: String,
  val artist: String,
  val listenType: String,
  val success: Boolean,
  val timestampMs: Long,
  val errorMessage: String? = null,
)

object ListenBrainzManager {
  const val DEFAULT_API_URL = "https://api.listenbrainz.org"

  private const val TAG = "ListenBrainzManager"
  private const val CLIENT_NAME = "nekobeat"
  private const val MIN_LISTEN_TS = 1033430400L

  private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  private val httpClient =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()

  private val _lastSubmitTime = MutableStateFlow<Long?>(null)
  val lastSubmitTimeFlow = _lastSubmitTime.asStateFlow()

  private val _lastStatus = MutableStateFlow<ListenBrainzSubmitStatus?>(null)
  val lastStatusFlow = _lastStatus.asStateFlow()

  private val clientVersion: String
    get() = BuildConfig.VERSION_NAME

  private val userAgent: String
    get() = "$CLIENT_NAME/$clientVersion"

  fun normalizeApiUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim().trimEnd('/')
    return if (trimmed.isBlank()) DEFAULT_API_URL else trimmed
  }

  suspend fun validateToken(
    token: String,
    apiUrl: String = DEFAULT_API_URL,
  ): ListenBrainzTokenResult {
    val cleanToken = token.trim()
    if (cleanToken.isBlank()) {
      return ListenBrainzTokenResult.Invalid("Token cannot be empty")
    }
    val base = normalizeApiUrl(apiUrl)
    return withContext(Dispatchers.IO) {
      try {
        val request =
          Request.Builder()
            .url("$base/1/validate-token")
            .get()
            .addHeader("Authorization", "Token $cleanToken")
            .addHeader("User-Agent", userAgent)
            .build()

        httpClient.newCall(request).execute().use { resp ->
          val rawBody = resp.body.string()
          if (!resp.isSuccessful) {
            return@withContext if (resp.code == 401) {
              ListenBrainzTokenResult.Invalid("Invalid token (HTTP 401)")
            } else {
              ListenBrainzTokenResult.Error("Server error (HTTP ${resp.code})")
            }
          }
          val json = JSONObject(rawBody)
          val valid = json.optBoolean("valid", false)
          if (valid) {
            val username = json.optString("user_name").ifBlank { "ListenBrainz user" }
            ListenBrainzTokenResult.Valid(username)
          } else {
            val msg = json.optString("message").ifBlank { "Token is not valid" }
            ListenBrainzTokenResult.Invalid(msg)
          }
        }
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Token validation failed")
        ListenBrainzTokenResult.Error(e.message ?: "Network error while verifying token")
      }
    }
  }

  suspend fun submitPlayingNow(
    context: Context,
    token: String,
    title: String,
    artistNames: String,
    releaseName: String,
    durationMs: Long,
    positionMs: Long,
    apiUrl: String = DEFAULT_API_URL,
  ): Boolean {
    val cleanToken = token.trim()
    if (cleanToken.isBlank() || title.isBlank()) return false
    return withContext(Dispatchers.IO) {
      try {
        val additionalInfo =
          JSONObject().apply {
            if (durationMs > 0) put("duration_ms", durationMs)
            if (positionMs >= 0) put("position_ms", positionMs)
            put("submission_client", CLIENT_NAME)
            put("submission_client_version", clientVersion)
          }
        val trackMetadata =
          JSONObject().apply {
            put("artist_name", artistNames)
            put("track_name", title)
            if (releaseName.isNotBlank()) put("release_name", releaseName)
            put("additional_info", additionalInfo)
          }
        val payload = JSONArray().put(JSONObject().put("track_metadata", trackMetadata))
        val bodyJson =
          JSONObject().apply {
            put("listen_type", "playing_now")
            put("payload", payload)
          }

        executeSubmit(
          cleanToken = cleanToken,
          jsonPayload = bodyJson.toString(),
          listenType = "playing_now",
          title = title,
          artist = artistNames,
          apiUrl = apiUrl,
        )
      } catch (ex: Exception) {
        Timber.tag(TAG).e(ex, "submitPlayingNow failed")
        _lastStatus.value =
          ListenBrainzSubmitStatus(
            title = title,
            artist = artistNames,
            listenType = "playing_now",
            success = false,
            timestampMs = System.currentTimeMillis(),
            errorMessage = ex.message ?: "Network error",
          )
        false
      }
    }
  }

  suspend fun submitFinished(
    context: Context,
    token: String,
    title: String,
    artistNames: String,
    releaseName: String,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    apiUrl: String = DEFAULT_API_URL,
  ): Boolean {
    val cleanToken = token.trim()
    if (cleanToken.isBlank() || title.isBlank()) return false
    return withContext(Dispatchers.IO) {
      try {
        var listenedAtStart = startMs / 1000L
        if (listenedAtStart < MIN_LISTEN_TS) {
          listenedAtStart = System.currentTimeMillis() / 1000L
        }
        val additionalInfo =
          JSONObject().apply {
            if (durationMs > 0) put("duration_ms", durationMs)
            put("submission_client", CLIENT_NAME)
            put("submission_client_version", clientVersion)
          }
        val trackMetadata =
          JSONObject().apply {
            put("artist_name", artistNames)
            put("track_name", title)
            if (releaseName.isNotBlank()) put("release_name", releaseName)
            put("additional_info", additionalInfo)
          }
        val entry =
          JSONObject().apply {
            put("listened_at", listenedAtStart)
            put("track_metadata", trackMetadata)
          }
        val payload = JSONArray().put(entry)
        val bodyJson =
          JSONObject().apply {
            put("listen_type", "single")
            put("payload", payload)
          }

        executeSubmit(
          cleanToken = cleanToken,
          jsonPayload = bodyJson.toString(),
          listenType = "single",
          title = title,
          artist = artistNames,
          apiUrl = apiUrl,
        )
      } catch (ex: Exception) {
        Timber.tag(TAG).e(ex, "submitFinished failed")
        _lastStatus.value =
          ListenBrainzSubmitStatus(
            title = title,
            artist = artistNames,
            listenType = "single",
            success = false,
            timestampMs = System.currentTimeMillis(),
            errorMessage = ex.message ?: "Network error",
          )
        false
      }
    }
  }

  private fun executeSubmit(
    cleanToken: String,
    jsonPayload: String,
    listenType: String,
    title: String,
    artist: String,
    apiUrl: String,
  ): Boolean {
    val base = normalizeApiUrl(apiUrl)
    val request =
      Request.Builder()
        .url("$base/1/submit-listens")
        .post(jsonPayload.toRequestBody(JSON_MEDIA_TYPE))
        .addHeader("Content-Type", "application/json")
        .addHeader("Authorization", "Token $cleanToken")
        .addHeader("User-Agent", userAgent)
        .build()

    return httpClient.newCall(request).execute().use { resp ->
      val now = System.currentTimeMillis()
      val respBody = runCatching { resp.body.string().take(240) }.getOrDefault("")
      if (resp.isSuccessful) {
        Timber.tag(TAG).d("%s HTTP %d for %s", listenType, resp.code, title)
        _lastSubmitTime.value = now
        _lastStatus.value =
          ListenBrainzSubmitStatus(
            title = title,
            artist = artist,
            listenType = listenType,
            success = true,
            timestampMs = now,
          )
        true
      } else {
        _lastStatus.value =
          ListenBrainzSubmitStatus(
            title = title,
            artist = artist,
            listenType = listenType,
            success = false,
            timestampMs = now,
            errorMessage = if (respBody.isNotBlank()) "HTTP ${resp.code}: $respBody" else "HTTP ${resp.code}",
          )
        Timber.tag(TAG).w("%s submit failed: HTTP %d %s", listenType, resp.code, respBody)
        false
      }
    }
  }
}
