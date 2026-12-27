package com.example.update

import java.io.File

object UpdateConfig {
    const val GITHUB_REPO_OWNER = "hundesatesfa-debug"
    const val GITHUB_REPO_NAME = "BR-VO"
    const val MANIFEST_ASSET_NAME = "update-manifest.json"
    const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest"
    const val GITHUB_LATEST_DOWNLOAD_BASE_URL =
        "https://github.com/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/releases/latest/download"
    const val GITHUB_LATEST_MANIFEST_URL =
        "$GITHUB_LATEST_DOWNLOAD_BASE_URL/$MANIFEST_ASSET_NAME"
    const val DEFAULT_CHECK_INTERVAL_MILLIS = 12L * 60L * 60L * 1000L // 12 hours
    const val MAX_MANIFEST_BYTES = 64L * 1024L // 64 KB
    const val MAX_APK_BYTES = 250L * 1024L * 1024L // 250 MB safety cap
    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 20_000
    const val MAX_REDIRECTS = 5
    const val MSG_LATEST_VERSION = "You are using the latest version of BR@VO."
    const val MSG_UPDATE_AVAILABLE = "A new version of BR@VO is available."
    const val MSG_OFFLINE = "No internet connection. Connect to check for updates."
}

data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkName: String? = null,
    val sha256: String? = null,
    val releaseNotes: String? = null,
)

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String? = null,
    val publishedAt: String = "",
    val manifestDownloadUrl: String? = null,
)

data class ApkVerificationResult(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val packageName: String? = null,
    val versionCode: Long? = null,
    val versionName: String? = null,
)

sealed interface UpdateCheckResult {
    data class UpToDate(val message: String = UpdateConfig.MSG_LATEST_VERSION) : UpdateCheckResult
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class Skipped(val reason: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(
        val message: String = UpdateConfig.MSG_LATEST_VERSION,
    ) : UpdateStatus
    data class UpdateAvailable(
        val release: GitHubReleaseInfo,
        val message: String = UpdateConfig.MSG_UPDATE_AVAILABLE,
    ) : UpdateStatus
    data class Downloading(
        val release: GitHubReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressPercent: Int,
    ) : UpdateStatus
    data class Verifying(
        val release: GitHubReleaseInfo,
    ) : UpdateStatus
    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val statusMessage: String = "Update verified and ready to install.",
    ) : UpdateStatus
    data class PermissionRequired(
        val release: GitHubReleaseInfo,
        val apkFile: File,
    ) : UpdateStatus
    data class Installing(
        val release: GitHubReleaseInfo,
        val apkFile: File,
    ) : UpdateStatus
    data class Error(
        val message: String,
        val release: GitHubReleaseInfo? = null,
        val canRetry: Boolean = true,
    ) : UpdateStatus
}

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val currentVersionName: String = "",
    val currentVersionCode: Int = 1,
    val isExamActive: Boolean = false,
    val dialogVisible: Boolean = false,
    val pendingReleaseAfterExam: GitHubReleaseInfo? = null,
    val dismissedVersionCode: Int? = null,
    val lastCheckMessage: String? = null,
    val lastCheckedAtMillis: Long = 0L,
) {
    val isChecking: Boolean get() = status is UpdateStatus.Checking
    val isDownloading: Boolean get() = status is UpdateStatus.Downloading
    val isTransferOrInstallActive: Boolean
        get() = when (status) {
            is UpdateStatus.Downloading,
            is UpdateStatus.Verifying,
            is UpdateStatus.ReadyToInstall,
            is UpdateStatus.PermissionRequired,
            is UpdateStatus.Installing,
            -> true
            else -> false
        }
    val activeRelease: GitHubReleaseInfo?
        get() = when (val s = status) {
            is UpdateStatus.UpdateAvailable -> s.release
            is UpdateStatus.Downloading -> s.release
            is UpdateStatus.Verifying -> s.release
            is UpdateStatus.ReadyToInstall -> s.release
            is UpdateStatus.PermissionRequired -> s.release
            is UpdateStatus.Installing -> s.release
            is UpdateStatus.Error -> s.release
            else -> null
        }
    val hasPendingOrAvailableUpdate: Boolean
        get() = activeRelease != null || pendingReleaseAfterExam != null
    val shouldShowDialog: Boolean
        get() = dialogVisible && !isExamActive && when (status) {
            is UpdateStatus.UpdateAvailable,
            is UpdateStatus.Downloading,
            is UpdateStatus.Verifying,
            is UpdateStatus.ReadyToInstall,
            is UpdateStatus.PermissionRequired,
            is UpdateStatus.Installing,
            -> true
            is UpdateStatus.Error -> status.release != null
            else -> false
        }
}
