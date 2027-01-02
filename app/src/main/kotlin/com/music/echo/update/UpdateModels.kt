package echo.music.iad1tya.update

import androidx.compose.runtime.Immutable

@Immutable
data class RemoteReleaseInfo(
  val tagName: String,
  val versionName: String,
  val versionCode: Int?,
  val title: String,
  val releaseNotes: String,
  val publishedAt: String?,
  val downloadUrl: String,
  val assetName: String,
  val assetSizeBytes: Long,
  val sha256: String?,
)

sealed interface UpdateStatus {
  data object Idle : UpdateStatus

  data object Checking : UpdateStatus

  data object UpToDate : UpdateStatus

  data class UpdateAvailable(val release: RemoteReleaseInfo) : UpdateStatus

  data class RateLimited(
    val reason: String,
    val retryAfterMs: Long,
    val resetAtMs: Long,
  ) : UpdateStatus

  data class Error(val message: String, val isRetryable: Boolean = true) : UpdateStatus
}

sealed interface DownloadState {
  data object Idle : DownloadState

  data class Downloading(
    val downloadedBytes: Long,
    val totalBytes: Long,
  ) : DownloadState

  data object Verifying : DownloadState

  data object ReadyToInstall : DownloadState

  data object PermissionRequired : DownloadState

  data class Failed(val message: String) : DownloadState
}

@Immutable
data class UpdateUiState(
  val status: UpdateStatus = UpdateStatus.Idle,
  val downloadState: DownloadState = DownloadState.Idle,
  val lastCheckMs: Long = 0L,
  val dailyRemaining: Int = UpdateRateLimiter.MAX_PER_DAY,
)
