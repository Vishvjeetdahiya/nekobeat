package echo.music.iad1tya.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.security.MessageDigest

sealed interface ApkVerificationResult {
  data object Valid : ApkVerificationResult

  data class Invalid(val reason: String) : ApkVerificationResult
}

/**
 * Validates downloaded update APKs before handing them to Android's native installer:
 * 1. HTTPS-only GitHub Releases download URL for this repository.
 * 2. SHA-256 checksum match against release metadata.
 * 3. Package name matches the currently installed applicationId.
 * 4. Version code is strictly newer than the currently installed versionCode.
 * 5. Signing certificate SHA-256 matches the currently installed app so updates are in-place safe.
 */
object UpdateVerifier {
  private const val ALLOWED_DOWNLOAD_PREFIX =
    "https://github.com/Vishvjeetdahiya/nekobeat/releases/download/"

  fun isTrustedDownloadUrl(url: String): Boolean {
    if (!url.startsWith(ALLOWED_DOWNLOAD_PREFIX)) return false
    val lower = url.lowercase()
    return lower.endsWith(".apk") && !lower.contains("debug") && !lower.contains("unsigned")
  }

  fun compareVersions(
    installedVersionName: String,
    installedVersionCode: Long,
    remoteVersionName: String,
    remoteVersionCode: Int?,
  ): Int {
    if (remoteVersionCode != null && remoteVersionCode > 0) {
      return remoteVersionCode.toLong().compareTo(installedVersionCode)
    }
    val localParts = parseSemVer(installedVersionName)
    val remoteParts = parseSemVer(remoteVersionName)
    val maxLen = maxOf(localParts.size, remoteParts.size)
    for (i in 0 until maxLen) {
      val a = remoteParts.getOrElse(i) { 0 }
      val b = localParts.getOrElse(i) { 0 }
      if (a != b) return a.compareTo(b)
    }
    return 0
  }

  private fun parseSemVer(version: String): List<Int> =
    version
      .trim()
      .removePrefix("v")
      .removePrefix("V")
      .substringBefore("-")
      .split(".")
      .map { it.toIntOrNull() ?: 0 }

  fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buf = ByteArray(16 * 1024)
      while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        digest.update(buf, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  fun verifyDownloadedApk(
    context: Context,
    apkFile: File,
    expectedSha256: String?,
  ): ApkVerificationResult {
    if (!apkFile.exists() || apkFile.length() == 0L) {
      return ApkVerificationResult.Invalid("Downloaded APK is missing or empty.")
    }

    if (expectedSha256.isNullOrBlank() || !expectedSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) {
      return ApkVerificationResult.Invalid("Release is missing a valid SHA-256 checksum.")
    }

    val actualSha256 = computeSha256(apkFile)
    if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
      return ApkVerificationResult.Invalid("SHA-256 checksum mismatch. The download may be corrupted.")
    }

    val pm = context.packageManager
    val flags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
      } else {
        @Suppress("DEPRECATION")
        PackageManager.GET_SIGNATURES
      }

    val archiveInfo =
      @Suppress("DEPRECATION")
      pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        ?: return ApkVerificationResult.Invalid("Downloaded file is not a valid Android APK.")

    if (archiveInfo.packageName != context.packageName) {
      return ApkVerificationResult.Invalid("APK package identity does not match nekobeat.")
    }

    val installedInfo =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(
          context.packageName,
          PackageManager.PackageInfoFlags.of(flags.toLong()),
        )
      } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, flags)
      }

    val installedCode = getVersionCode(installedInfo)
    val archiveCode = getVersionCode(archiveInfo)
    if (archiveCode <= installedCode) {
      return ApkVerificationResult.Invalid("APK version code ($archiveCode) is not newer than installed ($installedCode).")
    }

    val installedSigs = signingCertFingerprints(installedInfo)
    val archiveSigs = signingCertFingerprints(archiveInfo)
    if (installedSigs.isEmpty() || archiveSigs.isEmpty() || installedSigs.intersect(archiveSigs).isEmpty()) {
      return ApkVerificationResult.Invalid("APK signing certificate does not match the installed app.")
    }

    return ApkVerificationResult.Valid
  }

  private fun getVersionCode(info: PackageInfo): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
    else @Suppress("DEPRECATION") info.versionCode.toLong()

  private fun signingCertFingerprints(info: PackageInfo): Set<String> {
    val rawBytes: List<ByteArray> =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val signingInfo = info.signingInfo ?: return emptySet()
        val certs =
          if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners
          else signingInfo.signingCertificateHistory
        certs?.map { it.toByteArray() }.orEmpty()
      } else {
        @Suppress("DEPRECATION")
        info.signatures?.map { it.toByteArray() }.orEmpty()
      }

    return rawBytes
      .map { bytes ->
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
      }
      .toSet()
  }
}
