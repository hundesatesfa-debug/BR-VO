package com.example.update

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

class AppUpdateController(
    private val repository: GitHubUpdateRepository,
    private val scope: CoroutineScope,
    private val currentVersionCode: Int,
    private val currentVersionName: String,
) {
    private val _uiState = MutableStateFlow(
        UpdateUiState(
            currentVersionName = currentVersionName,
            currentVersionCode = currentVersionCode,
            lastCheckedAtMillis = repository.getLastCheckedAtMillis(),
        ),
    )
    val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var awaitingPermissionReturn = false
    private var awaitingInstallerReturn = false

    fun checkForUpdatesOnStart() {
        checkForUpdates(force = false)
    }

    fun checkForUpdates(force: Boolean) {
        if (checkJob?.isActive == true) return
        if (downloadJob?.isActive == true) {
            if (force && !_uiState.value.isExamActive) {
                _uiState.update { it.copy(dialogVisible = true) }
            }
            return
        }

        if (force) {
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Checking,
                    lastCheckMessage = null,
                )
            }
        }

        checkJob = scope.launch {
            val result = repository.checkForUpdates(
                force = force,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
            )
            val checkedAt = repository.getLastCheckedAtMillis()
            when (result) {
                is UpdateCheckResult.Skipped -> {
                    _uiState.update { it.copy(lastCheckedAtMillis = checkedAt) }
                }

                is UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.UpToDate(result.message),
                            lastCheckMessage = result.message,
                            lastCheckedAtMillis = checkedAt,
                            pendingReleaseAfterExam = null,
                        )
                    }
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    val release = result.release
                    _uiState.update { current ->
                        val alreadyDismissed = !force && current.dismissedVersionCode == release.versionCode
                        val postponeForExam = current.isExamActive
                        current.copy(
                            status = UpdateStatus.UpdateAvailable(release, UpdateConfig.MSG_UPDATE_AVAILABLE),
                            lastCheckMessage = UpdateConfig.MSG_UPDATE_AVAILABLE,
                            lastCheckedAtMillis = checkedAt,
                            pendingReleaseAfterExam = if (postponeForExam && !alreadyDismissed) release else null,
                            dialogVisible = !postponeForExam && !alreadyDismissed,
                            dismissedVersionCode = if (force) null else current.dismissedVersionCode,
                        )
                    }
                }

                is UpdateCheckResult.Error -> {
                    _uiState.update { current ->
                        current.copy(
                            status = if (force) {
                                UpdateStatus.Error(message = result.message, release = null, canRetry = true)
                            } else {
                                current.status
                            },
                            lastCheckMessage = result.message,
                            lastCheckedAtMillis = checkedAt,
                        )
                    }
                }
            }
        }
    }

    fun setExamActive(active: Boolean) {
        _uiState.update { current ->
            if (current.isExamActive == active) return@update current
            if (active) {
                current.copy(
                    isExamActive = true,
                    dialogVisible = false,
                    pendingReleaseAfterExam = current.activeRelease ?: current.pendingReleaseAfterExam,
                )
            } else {
                val pending = current.pendingReleaseAfterExam
                val shouldSurface = pending != null && current.dismissedVersionCode != pending.versionCode
                current.copy(
                    isExamActive = false,
                    pendingReleaseAfterExam = null,
                    status = if (pending != null && current.status !is UpdateStatus.Downloading && current.status !is UpdateStatus.ReadyToInstall) {
                        UpdateStatus.UpdateAvailable(pending, UpdateConfig.MSG_UPDATE_AVAILABLE)
                    } else {
                        current.status
                    },
                    dialogVisible = shouldSurface || current.dialogVisible,
                )
            }
        }
    }

    fun showUpdateDialog() {
        _uiState.update { current ->
            if (current.isExamActive || current.activeRelease == null) current
            else current.copy(dialogVisible = true)
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { current ->
            val rel = current.activeRelease
            val keepDownloading = current.status is UpdateStatus.Downloading || current.status is UpdateStatus.Verifying
            current.copy(
                dialogVisible = false,
                dismissedVersionCode = if (!keepDownloading && rel != null) rel.versionCode else current.dismissedVersionCode,
                pendingReleaseAfterExam = null,
            )
        }
    }

    fun startUpdateDownload(onReadyToLaunchIntent: ((Intent) -> Unit)? = null) {
        if (downloadJob?.isActive == true) return
        val release = _uiState.value.activeRelease ?: return

        // If already downloaded & ready to install, proceed directly to installer
        val existingFile = when (val existingReady = _uiState.value.status) {
            is UpdateStatus.ReadyToInstall -> existingReady.apkFile
            is UpdateStatus.PermissionRequired -> existingReady.apkFile
            else -> null
        }
        if (existingFile != null && existingFile.exists()) {
            proceedToInstall(release, existingFile, onReadyToLaunchIntent)
            return
        }

        _uiState.update {
            it.copy(
                dialogVisible = !it.isExamActive,
                status = UpdateStatus.Downloading(
                    release = release,
                    bytesDownloaded = 0L,
                    totalBytes = release.apkSizeBytes.coerceAtLeast(1L),
                    progressPercent = 0,
                ),
            )
        }

        downloadJob = scope.launch {
            try {
                val downloadRes = repository.downloadApk(
                    release = release,
                    currentVersionCode = currentVersionCode,
                    onProgress = { downloaded, total ->
                        val safeTotal = total.coerceAtLeast(1L)
                        val pct = ((downloaded.toDouble() / safeTotal.toDouble()) * 100.0)
                            .roundToInt()
                            .coerceIn(0, 100)
                        _uiState.update { cur ->
                            cur.copy(
                                status = UpdateStatus.Downloading(
                                    release = release,
                                    bytesDownloaded = downloaded,
                                    totalBytes = total.coerceAtLeast(downloaded),
                                    progressPercent = pct,
                                ),
                            )
                        }
                    },
                )

                val apkFile = downloadRes.getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.Error(
                                message = err.localizedMessage ?: "Download failed. Please check your connection and try again.",
                                release = release,
                                canRetry = true,
                            ),
                        )
                    }
                    return@launch
                }

                _uiState.update { it.copy(status = UpdateStatus.Verifying(release)) }
                val verify = repository.verifyApk(release, apkFile, currentVersionCode)
                if (!verify.isValid) {
                    _uiState.update {
                        it.copy(
                            status = UpdateStatus.Error(
                                message = verify.errorMessage ?: "Downloaded APK failed security verification.",
                                release = release,
                                canRetry = true,
                            ),
                        )
                    }
                    return@launch
                }

                proceedToInstall(release, apkFile, onReadyToLaunchIntent)
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.UpdateAvailable(release, UpdateConfig.MSG_UPDATE_AVAILABLE),
                    )
                }
                throw e
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val release = _uiState.value.activeRelease
        if (release != null) {
            _uiState.update {
                it.copy(status = UpdateStatus.UpdateAvailable(release, UpdateConfig.MSG_UPDATE_AVAILABLE))
            }
        }
    }

    fun requestInstallPermission(): Intent? {
        val status = _uiState.value.status
        if (status !is UpdateStatus.PermissionRequired) return null
        awaitingPermissionReturn = true
        return repository.createUnknownSourcesSettingsIntent()
    }

    fun prepareInstallIntent(): Intent? {
        val status = _uiState.value.status
        val (release, apkFile) = when (status) {
            is UpdateStatus.ReadyToInstall -> status.release to status.apkFile
            is UpdateStatus.PermissionRequired -> status.release to status.apkFile
            is UpdateStatus.Installing -> status.release to status.apkFile
            else -> return null
        }
        if (!apkFile.exists()) {
            _uiState.update {
                it.copy(
                    status = UpdateStatus.Error(
                        message = "Downloaded APK file is no longer available. Tap Retry to download it again.",
                        release = release,
                        canRetry = true,
                    ),
                )
            }
            return null
        }
        if (!repository.canRequestPackageInstalls()) {
            awaitingPermissionReturn = true
            _uiState.update { it.copy(status = UpdateStatus.PermissionRequired(release, apkFile)) }
            return null
        }
        awaitingInstallerReturn = true
        _uiState.update { it.copy(status = UpdateStatus.Installing(release, apkFile)) }
        return repository.createInstallIntent(apkFile)
    }

    fun reportInstallerLaunchFailed(reason: String) {
        awaitingInstallerReturn = false
        val status = _uiState.value.status
        val release = _uiState.value.activeRelease
        val apkFile = when (status) {
            is UpdateStatus.Installing -> status.apkFile
            is UpdateStatus.ReadyToInstall -> status.apkFile
            else -> null
        }
        _uiState.update {
            if (release != null && apkFile != null && apkFile.exists()) {
                it.copy(
                    status = UpdateStatus.ReadyToInstall(
                        release = release,
                        apkFile = apkFile,
                        statusMessage = reason,
                    ),
                )
            } else {
                it.copy(
                    status = UpdateStatus.Error(
                        message = reason,
                        release = release,
                        canRetry = release != null,
                    ),
                )
            }
        }
    }

    fun onHostResumed() {
        val status = _uiState.value.status
        if (awaitingPermissionReturn && status is UpdateStatus.PermissionRequired) {
            awaitingPermissionReturn = false
            if (repository.canRequestPackageInstalls()) {
                _uiState.update {
                    it.copy(
                        status = UpdateStatus.ReadyToInstall(
                            release = status.release,
                            apkFile = status.apkFile,
                            statusMessage = "Permission enabled! Tap Install Update to finish updating.",
                        ),
                    )
                }
            }
        } else if (awaitingInstallerReturn && status is UpdateStatus.Installing) {
            awaitingInstallerReturn = false
            _uiState.update {
                it.copy(
                    status = UpdateStatus.ReadyToInstall(
                        release = status.release,
                        apkFile = status.apkFile,
                        statusMessage = "Installation was cancelled or not completed. Tap Install Update to try again.",
                    ),
                )
            }
        }
    }

    private fun proceedToInstall(
        release: GitHubReleaseInfo,
        apkFile: File,
        onReadyToLaunchIntent: ((Intent) -> Unit)?,
    ) {
        if (!repository.canRequestPackageInstalls()) {
            awaitingPermissionReturn = true
            _uiState.update {
                it.copy(
                    dialogVisible = !it.isExamActive,
                    status = UpdateStatus.PermissionRequired(release, apkFile),
                )
            }
            return
        }
        if (onReadyToLaunchIntent != null) {
            awaitingInstallerReturn = true
            _uiState.update {
                it.copy(
                    dialogVisible = !it.isExamActive,
                    status = UpdateStatus.Installing(release, apkFile),
                )
            }
            onReadyToLaunchIntent(repository.createInstallIntent(apkFile))
        } else {
            _uiState.update {
                it.copy(
                    dialogVisible = !it.isExamActive,
                    status = UpdateStatus.ReadyToInstall(release, apkFile),
                )
            }
        }
    }

    fun cancelAll() {
        checkJob?.cancel()
        downloadJob?.cancel()
    }
}

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val controller = AppUpdateController(
        repository = GitHubUpdateRepository(application.applicationContext),
        scope = viewModelScope,
        currentVersionCode = BuildConfig.VERSION_CODE,
        currentVersionName = BuildConfig.VERSION_NAME,
    )

    val uiState: StateFlow<UpdateUiState> = controller.uiState

    fun checkForUpdatesOnStart() = controller.checkForUpdatesOnStart()
    fun checkForUpdatesManually() = controller.checkForUpdates(force = true)
    fun setExamActive(active: Boolean) = controller.setExamActive(active)
    fun showUpdateDialog() = controller.showUpdateDialog()
    fun dismissUpdateDialog() = controller.dismissUpdateDialog()
    fun startUpdateDownload(onReadyToLaunchIntent: ((Intent) -> Unit)? = null) =
        controller.startUpdateDownload(onReadyToLaunchIntent)
    fun cancelDownload() = controller.cancelDownload()
    fun requestInstallPermission(): Intent? = controller.requestInstallPermission()
    fun prepareInstallIntent(): Intent? = controller.prepareInstallIntent()
    fun reportInstallerLaunchFailed(reason: String) = controller.reportInstallerLaunchFailed(reason)
    fun onHostResumed() = controller.onHostResumed()

    override fun onCleared() {
        controller.cancelAll()
        super.onCleared()
    }
}
