package echo.music.iad1tya.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavController
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.update.DownloadState
import echo.music.iad1tya.update.NekobeatUpdateManager
import echo.music.iad1tya.update.RemoteReleaseInfo
import echo.music.iad1tya.update.UpdateRateLimiter
import echo.music.iad1tya.update.UpdateStatus
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val NEKOBEAT_REPO_URL = "https://github.com/Vishvjeetdahiya/nekobeat"
private const val NEKOBEAT_DEVELOPER_NAME = "विश्वजीत दहिया"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSettingsScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val scrollState = rememberScrollState()
  val updateState by NekobeatUpdateManager.uiState.collectAsState()

  // Local DataStore hydration only — NEVER triggers a network check automatically.
  LaunchedEffect(Unit) {
    NekobeatUpdateManager.hydrateFromStore(context)
  }

  val appIconBitmap =
    remember(context) {
      runCatching {
        context.packageManager
          .getApplicationIcon(context.packageName)
          .toBitmap(width = 256, height = 256)
          .asImageBitmap()
      }.getOrNull()
        ?: runCatching {
          context.assets.open("app_icons/png/plum-lavender.png").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
          }
        }.getOrNull()
    }

  val openRepository: () -> Unit = {
    try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(NEKOBEAT_REPO_URL))
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(context, "No browser available to open link", Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
      Toast.makeText(context, "Unable to open repository link", Toast.LENGTH_SHORT).show()
    }
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .windowInsetsPadding(
          LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal),
        )
        .verticalScroll(scrollState)
        .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top),
      ),
    )

    Spacer(modifier = Modifier.height(28.dp))

    if (appIconBitmap != null) {
      Image(
        bitmap = appIconBitmap,
        contentDescription = "nekobeat icon",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(24.dp)),
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text = "nekobeat",
      style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
    )

    Spacer(modifier = Modifier.height(4.dp))

    Text(
      text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text =
        "A clean, customizable Android music player focused on smooth playback, synchronized lyrics, offline listening, and thoughtful design.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )

    Spacer(modifier = Modifier.height(28.dp))

    // App Updates row styled identically to the other About boxes (manual checks only).
    val canCheckNow =
      updateState.status !is UpdateStatus.Checking &&
        updateState.downloadState !is DownloadState.Downloading &&
        (updateState.status !is UpdateStatus.Error || (updateState.status as UpdateStatus.Error).isRetryable)

    val updateDescription: String =
      when (val s = updateState.status) {
        UpdateStatus.Idle -> "Tap to check for updates"
        UpdateStatus.Checking -> "Checking for updates…"
        UpdateStatus.UpToDate,
        is UpdateStatus.RateLimited -> "App is up to date"
        is UpdateStatus.Error -> s.message
        is UpdateStatus.UpdateAvailable -> "Update available: ${s.release.tagName}"
      }

    Material3SettingsGroup(
      scrollState = scrollState,
      items =
        listOf(
          Material3SettingsItem(
            icon = painterResource(R.drawable.deployed_app_update),
            title = { Text("App Updates") },
            description = { Text(updateDescription) },
            trailingContent = {
              if (updateState.status is UpdateStatus.Checking) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              }
            },
            onClick =
              if (canCheckNow) {
                { scope.launch { NekobeatUpdateManager.checkForUpdates(context) } }
              } else null,
          ),
          Material3SettingsItem(
            icon = painterResource(R.drawable.info),
            title = { Text("GitHub Repository") },
            description = { Text("github.com/Vishvjeetdahiya/nekobeat") },
            onClick = openRepository,
          ),
          Material3SettingsItem(
            icon = painterResource(R.drawable.person),
            title = { Text("Developer") },
            description = { Text(NEKOBEAT_DEVELOPER_NAME) },
            onClick = openRepository,
          ),
        ),
    )

    // Show inline release notes / download / install controls only when an update is available.
    val availableRelease = (updateState.status as? UpdateStatus.UpdateAvailable)?.release
    if (availableRelease != null) {
      Spacer(modifier = Modifier.height(12.dp))
      UpdateActionCard(
        release = availableRelease,
        downloadState = updateState.downloadState,
        onDownload = { scope.launch { NekobeatUpdateManager.downloadAndInstall(context, availableRelease) } },
        onInstallReady = { NekobeatUpdateManager.installVerifiedIfReady(context, availableRelease) },
        onOpenInstallPermission = { NekobeatUpdateManager.openUnknownAppsSettings(context) },
      )
    }

    Spacer(modifier = Modifier.height(40.dp))

    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = "made with \uD83D\uDC97",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
      )
    }

    Spacer(modifier = Modifier.height(48.dp))
    Spacer(
      Modifier.windowInsetsPadding(
        LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
      ),
    )
  }

  TopAppBar(
    title = { Text("About") },
    navigationIcon = {
      IconButton(
        onClick = { navController.navigateUp() },
        onLongClick = navController::backToMain,
      ) {
        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
      }
    },
    scrollBehavior = scrollBehavior,
  )
}

@Composable
private fun UpdateActionCard(
  release: RemoteReleaseInfo,
  downloadState: DownloadState,
  onDownload: () -> Unit,
  onInstallReady: () -> Unit,
  onOpenInstallPermission: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (!release.publishedAt.isNullOrBlank()) {
        Text(
          text = "Published ${release.publishedAt.take(10)}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (release.releaseNotes.isNotBlank()) {
        Text(
          text = release.releaseNotes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 8,
        )
      }

      when (downloadState) {
        DownloadState.Idle -> {
          Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) {
            Text("Update to ${release.tagName}")
          }
        }
        is DownloadState.Downloading -> {
          val progress =
            if (downloadState.totalBytes > 0L) {
              (downloadState.downloadedBytes.toFloat() / downloadState.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
              null
            }
          if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
          } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
          }
          Text(
            text = formatDownloadProgress(downloadState.downloadedBytes, downloadState.totalBytes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        DownloadState.Verifying -> {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Verifying APK checksum and signature…",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
        DownloadState.PermissionRequired -> {
          Text(
            text = "Allow nekobeat to install unknown apps so Android's installer can apply this verified update.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenInstallPermission) { Text("Allow installs") }
            TextButton(onClick = onInstallReady) { Text("Install now") }
          }
        }
        DownloadState.ReadyToInstall -> {
          Text(
            text = "Installer opened. Confirm installation to update in place while keeping your data.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
          )
          TextButton(onClick = onInstallReady) { Text("Open installer again") }
        }
        is DownloadState.Failed -> {
          Text(
            text = downloadState.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
          Button(onClick = onDownload) { Text("Retry download") }
        }
      }
    }
  }
}

private fun formatDownloadProgress(downloaded: Long, total: Long): String {
  val dlMb = downloaded / (1024.0 * 1024.0)
  return if (total > 0L) {
    val totalMb = total / (1024.0 * 1024.0)
    String.format("Downloading %.1f MB / %.1f MB", dlMb, totalMb)
  } else {
    String.format("Downloading %.1f MB…", dlMb)
  }
}
