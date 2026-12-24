package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.update.ApkVerificationResult
import com.example.update.AppUpdateController
import com.example.update.GitHubReleaseInfo
import com.example.update.GitHubUpdateRepository
import com.example.update.UpdateCheckResult
import com.example.update.UpdateCheckWorker
import com.example.update.UpdateConfig
import com.example.update.UpdateStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateCoordinationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val wmConfig = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .setTaskExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, wmConfig)
        UpdateCheckWorker.resetTestOverrides()
        context.getSharedPreferences("bravo_app_updates", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        UpdateCheckWorker.resetTestOverrides()
        GitHubUpdateRepository(context).setDownloadOrInstallActive(false)
    }

    private fun sampleRelease(
        versionCode: Int = 2,
        versionName: String = "1.1",
        tagName: String = "v1.1",
    ) = GitHubReleaseInfo(
        tagName = tagName,
        versionName = versionName,
        versionCode = versionCode,
        releaseNotes = "New chemistry exam\nUpdater improvements",
        apkAssetName = "BRVO-v$versionName-vc$versionCode.apk",
        apkDownloadUrl = "https://github.com/hundesatesfa-debug/BR-VO/releases/download/$tagName/BRVO-v$versionName-vc$versionCode.apk",
        apkSizeBytes = 10_000_000L,
        expectedSha256 = "d".repeat(64),
    )

    private class CoordinatedFakeRepo(
        context: Context,
        var onCheck: suspend (force: Boolean) -> UpdateCheckResult = { UpdateCheckResult.UpToDate() },
    ) : GitHubUpdateRepository(context) {
        var lastCheckTs = 0L
        var checkCalls = 0
        val recordedForces = mutableListOf<Boolean>()
        var cachedRelease: GitHubReleaseInfo? = null
        var transferFlag = false
        var downloadGate: CompletableDeferred<Result<File>>? = null
        var downloadCalls = 0
        var verifyResult = ApkVerificationResult(true, packageName = "com.aistudio.grade12exam.zqmrxk", versionCode = 2, versionName = "1.1")
        var canInstall = true
        val fakeApk: File = File(updatesDir, "coord_fake.apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x02))
        }

        override fun getLastCheckedAtMillis(): Long = lastCheckTs
        override fun setLastCheckedAtMillis(timestampMillis: Long) {
            lastCheckTs = timestampMillis
        }

        override fun isDownloadOrInstallActive(): Boolean = transferFlag
        override fun setDownloadOrInstallActive(active: Boolean) {
            transferFlag = active
        }

        override fun getCachedAvailableRelease(currentVersionCode: Int): GitHubReleaseInfo? = cachedRelease
        override fun saveCachedAvailableRelease(release: GitHubReleaseInfo) {
            cachedRelease = release
        }
        override fun clearCachedAvailableRelease() {
            cachedRelease = null
        }

        override suspend fun checkForUpdates(
            force: Boolean,
            currentVersionCode: Int,
            currentVersionName: String,
        ): UpdateCheckResult {
            checkCalls += 1
            recordedForces.add(force)
            return onCheck(force)
        }

        override suspend fun downloadApk(
            release: GitHubReleaseInfo,
            currentVersionCode: Int,
            onProgress: (Long, Long) -> Unit,
        ): Result<File> {
            downloadCalls += 1
            onProgress(100L, 1000L)
            return downloadGate?.await() ?: Result.success(fakeApk)
        }

        override fun verifyApk(release: GitHubReleaseInfo, apkFile: File, currentVersionCode: Int): ApkVerificationResult {
            return verifyResult
        }

        override fun canRequestPackageInstalls(): Boolean = canInstall
    }

    private fun newController(scope: TestScope, repo: CoordinatedFakeRepo) = AppUpdateController(
        repository = repo,
        scope = scope,
        currentVersionCode = 1,
        currentVersionName = "1.0",
    )

    // -------------------------------------------------------------------------
    // Automatic checking (startup & resume)
    // -------------------------------------------------------------------------

    @Test
    fun `automatic startup check skips within 12h interval and runs once elapsed`() = runTest(UnconfinedTestDispatcher()) {
        val repo = CoordinatedFakeRepo(context).apply {
            lastCheckTs = System.currentTimeMillis() - 60_000L // 1 minute ago
        }
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertEquals(0, repo.checkCalls)

        // Advance past 12 hours
        repo.lastCheckTs = System.currentTimeMillis() - UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS - 1_000L
        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertEquals(1, repo.checkCalls)
        assertEquals(listOf(false), repo.recordedForces)
    }

    @Test
    fun `automatic resume check respects 12h interval`() = runTest(UnconfinedTestDispatcher()) {
        val repo = CoordinatedFakeRepo(context).apply {
            lastCheckTs = System.currentTimeMillis() - 10_000L
        }
        val controller = newController(this, repo)

        controller.onHostResumed()
        advanceUntilIdle()
        assertEquals(0, repo.checkCalls)

        repo.lastCheckTs = System.currentTimeMillis() - UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS - 5_000L
        controller.onHostResumed()
        advanceUntilIdle()
        assertEquals(1, repo.checkCalls)
        assertEquals(listOf(false), repo.recordedForces)
    }

    // -------------------------------------------------------------------------
    // Manual checking
    // -------------------------------------------------------------------------

    @Test
    fun `manual check forces fresh check immediately even after recent auto check`() = runTest(UnconfinedTestDispatcher()) {
        val repo = CoordinatedFakeRepo(
            context = context,
            onCheck = { UpdateCheckResult.UpToDate() },
        ).apply {
            lastCheckTs = System.currentTimeMillis() - 5_000L // checked 5 seconds ago
        }
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertEquals(0, repo.checkCalls)

        // Manual check bypasses 12-hour interval immediately
        controller.checkForUpdates(force = true)
        advanceUntilIdle()
        assertEquals(1, repo.checkCalls)
        assertEquals(listOf(true), repo.recordedForces)
        assertTrue(controller.uiState.value.status is UpdateStatus.UpToDate)
        assertEquals(UpdateConfig.MSG_LATEST_VERSION, controller.uiState.value.lastCheckMessage)
    }

    @Test
    fun `manual check shows checking state then retryable error on failure`() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<UpdateCheckResult>()
        val repo = CoordinatedFakeRepo(context, onCheck = { gate.await() })
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        assertTrue(controller.uiState.value.isChecking)

        gate.complete(UpdateCheckResult.Error("Connection timed out."))
        advanceUntilIdle()

        val status = controller.uiState.value.status
        assertTrue(status is UpdateStatus.Error)
        assertTrue((status as UpdateStatus.Error).canRetry)
        assertNull(status.release)
        assertEquals("Connection timed out.", status.message)
    }

    // -------------------------------------------------------------------------
    // Coordination between automatic and manual checks
    // -------------------------------------------------------------------------

    @Test
    fun `manual check during in-flight auto check reuses single request and surfaces up to date`() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<UpdateCheckResult>()
        val repo = CoordinatedFakeRepo(context, onCheck = { gate.await() })
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        assertEquals(1, repo.checkCalls)
        assertFalse(controller.uiState.value.isChecking)

        // Student taps Check for Updates while auto check is still running
        controller.checkForUpdates(force = true)
        assertEquals(1, repo.checkCalls) // NO duplicate network request
        assertTrue(controller.uiState.value.isChecking)

        gate.complete(UpdateCheckResult.UpToDate())
        advanceUntilIdle()

        assertEquals(1, repo.checkCalls)
        assertTrue(controller.uiState.value.status is UpdateStatus.UpToDate)
        assertEquals(UpdateConfig.MSG_LATEST_VERSION, controller.uiState.value.lastCheckMessage)
    }

    @Test
    fun `manual check during in-flight auto check surfaces error and opens dialog on update`() = runTest(UnconfinedTestDispatcher()) {
        val errorGate = CompletableDeferred<UpdateCheckResult>()
        val errorRepo = CoordinatedFakeRepo(context, onCheck = { errorGate.await() })
        val errorController = newController(this, errorRepo)

        errorController.checkForUpdatesOnStart()
        errorController.checkForUpdates(force = true)
        assertTrue(errorController.uiState.value.isChecking)
        errorGate.complete(UpdateCheckResult.Error("GitHub unavailable"))
        advanceUntilIdle()

        assertEquals(1, errorRepo.checkCalls)
        assertTrue(errorController.uiState.value.status is UpdateStatus.Error)

        // Now verify dismissed update re-opens when manual check upgrades an in-flight auto check
        val release = sampleRelease(versionCode = 2)
        val updateGate = CompletableDeferred<UpdateCheckResult>()
        val updateRepo = CoordinatedFakeRepo(context, onCheck = { UpdateCheckResult.UpdateAvailable(release) })
        val updateController = newController(this, updateRepo)

        updateController.checkForUpdatesOnStart()
        advanceUntilIdle()
        updateController.dismissUpdateDialog()
        assertFalse(updateController.uiState.value.shouldShowDialog)

        updateRepo.onCheck = { updateGate.await() }
        updateRepo.lastCheckTs = 0L
        updateController.checkForUpdatesOnStart()
        updateController.checkForUpdates(force = true)
        updateGate.complete(UpdateCheckResult.UpdateAvailable(release))
        advanceUntilIdle()

        assertEquals(2, updateRepo.checkCalls) // 1 initial + 1 upgraded auto+manual (not 3!)
        assertTrue(updateController.uiState.value.shouldShowDialog)
    }

    @Test
    fun `manual check upgrades in-flight auto check that returned skipped`() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<UpdateCheckResult>()
        var first = true
        val repo = CoordinatedFakeRepo(
            context = context,
            onCheck = { force ->
                if (first) {
                    first = false
                    gate.await()
                } else {
                    assertTrue(force)
                    UpdateCheckResult.UpToDate()
                }
            },
        )
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        controller.checkForUpdates(force = true)
        assertTrue(controller.uiState.value.isChecking)

        // Auto check returns Skipped instead of hitting GitHub
        gate.complete(UpdateCheckResult.Skipped("Checked recently."))
        advanceUntilIdle()

        // Controller must immediately follow up with a forced check so the manual request isn't dropped
        assertEquals(2, repo.checkCalls)
        assertEquals(listOf(false, true), repo.recordedForces)
        assertTrue(controller.uiState.value.status is UpdateStatus.UpToDate)
    }

    @Test
    fun `auto check during in-flight manual check does not duplicate request`() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<UpdateCheckResult>()
        val repo = CoordinatedFakeRepo(context, onCheck = { gate.await() })
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        controller.checkForUpdatesOnStart()
        controller.onHostResumed()
        assertEquals(1, repo.checkCalls)

        gate.complete(UpdateCheckResult.Error("Offline"))
        advanceUntilIdle()
        // Effective force must remain true (not downgraded by auto check)
        assertTrue(controller.uiState.value.status is UpdateStatus.Error)
    }

    @Test
    fun `active download and install block background checks and keep dialog reopenable`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2)
        val dlGate = CompletableDeferred<Result<File>>()
        val repo = CoordinatedFakeRepo(
            context = context,
            onCheck = { UpdateCheckResult.UpdateAvailable(release) },
        ).apply {
            downloadGate = dlGate
        }
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        advanceUntilIdle()
        val initialChecks = repo.checkCalls

        controller.startUpdateDownload()
        assertTrue(controller.uiState.value.isDownloading)
        assertTrue(repo.transferFlag)

        // Auto check and resume check must NOT fire or interfere
        controller.checkForUpdatesOnStart()
        controller.onHostResumed()
        assertEquals(initialChecks, repo.checkCalls)

        // Dismissing dialog while downloading keeps download alive; manual check reopens dialog without refetching
        controller.dismissUpdateDialog()
        assertFalse(controller.uiState.value.shouldShowDialog)
        assertTrue(controller.uiState.value.isDownloading)

        controller.checkForUpdates(force = true)
        assertEquals(initialChecks, repo.checkCalls)
        assertTrue(controller.uiState.value.shouldShowDialog)
        assertTrue(controller.uiState.value.isDownloading)

        dlGate.complete(Result.success(repo.fakeApk))
        advanceUntilIdle()
        assertTrue(controller.uiState.value.status is UpdateStatus.ReadyToInstall)
        assertTrue(repo.transferFlag)

        // While ReadyToInstall, auto check must not overwrite verified APK state
        controller.checkForUpdatesOnStart()
        assertEquals(initialChecks, repo.checkCalls)
        assertTrue(controller.uiState.value.status is UpdateStatus.ReadyToInstall)
    }

    @Test
    fun `repository single-flight deduplicates concurrent foreground and worker calls`() = runTest(UnconfinedTestDispatcher()) {
        val liveRequests = AtomicInteger(0)
        val gate = CompletableDeferred<UpdateCheckResult>()

        val autoDeferred = async {
            GitHubUpdateRepository.runSingleFlightCheck(force = false) {
                liveRequests.incrementAndGet()
                gate.await()
            }
        }
        val manualDeferred = async {
            GitHubUpdateRepository.runSingleFlightCheck(force = true) {
                liveRequests.incrementAndGet()
                UpdateCheckResult.UpToDate()
            }
        }

        gate.complete(UpdateCheckResult.UpdateAvailable(sampleRelease(versionCode = 3)))
        val r1 = autoDeferred.await()
        val r2 = manualDeferred.await()

        assertEquals(1, liveRequests.get())
        assertTrue(r1 is UpdateCheckResult.UpdateAvailable)
        assertEquals(r1, r2)
    }

    // -------------------------------------------------------------------------
    // WorkManager periodic worker & background cache sync
    // -------------------------------------------------------------------------

    @Test
    fun `work manager schedules unique 12h periodic check with connected constraint`() {
        UpdateCheckWorker.schedulePeriodicCheck(context)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(UpdateCheckWorker.WORK_NAME)
            .get(5, TimeUnit.SECONDS)

        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.first().state)

        val request = UpdateCheckWorker.buildPeriodicWorkRequest()
        assertEquals(NetworkType.CONNECTED, request.workSpec.constraints.requiredNetworkType)
        assertEquals(UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS, request.workSpec.intervalDuration)
    }

    @Test
    fun `worker skips when download or install is active and retries on error`() = runTest {
        val repo = CoordinatedFakeRepo(
            context = context,
            onCheck = { UpdateCheckResult.Error("Temporary network error") },
        ).apply {
            transferFlag = true
        }
        UpdateCheckWorker.repositoryProvider = { repo }
        UpdateCheckWorker.currentVersionCodeProvider = { 1 }
        UpdateCheckWorker.currentVersionNameProvider = { "1.0" }

        val workerWhileBusy = TestListenableWorkerBuilder<UpdateCheckWorker>(context).build()
        val busyResult = workerWhileBusy.doWork()
        assertEquals(ListenableWorker.Result.success(), busyResult)
        assertEquals(0, repo.checkCalls)

        // When no download/install is active, worker runs non-forced check and retries on error
        repo.transferFlag = false
        val workerRetry = TestListenableWorkerBuilder<UpdateCheckWorker>(context).build()
        val retryResult = workerRetry.doWork()
        assertEquals(ListenableWorker.Result.retry(), retryResult)
        assertEquals(1, repo.checkCalls)
        assertEquals(listOf(false), repo.recordedForces)

        // When update is found, worker succeeds
        repo.onCheck = { UpdateCheckResult.UpdateAvailable(sampleRelease(versionCode = 2)) }
        val workerSuccess = TestListenableWorkerBuilder<UpdateCheckWorker>(context).build()
        val okResult = workerSuccess.doWork()
        assertEquals(ListenableWorker.Result.success(), okResult)
    }

    @Test
    fun `foreground surfaces background cached update without duplicate network request`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 4, versionName = "1.3")
        val repo = CoordinatedFakeRepo(context).apply {
            cachedRelease = release
            lastCheckTs = System.currentTimeMillis() - 60_000L // checked recently by worker
        }
        val controller = newController(this, repo)

        controller.setExamActive(true)
        controller.checkForUpdatesOnStart()
        advanceUntilIdle()

        // No network call because worker already checked recently, yet update is queued after exam
        assertEquals(0, repo.checkCalls)
        assertEquals(release, controller.uiState.value.pendingReleaseAfterExam)
        assertFalse(controller.uiState.value.shouldShowDialog)

        controller.setExamActive(false)
        assertTrue(controller.uiState.value.shouldShowDialog)
        assertEquals(release, controller.uiState.value.activeRelease)
    }

    @Test
    fun `real repository persists and clears cached release metadata`() = runTest {
        val realRepo = object : GitHubUpdateRepository(context) {
            fun putRelease(release: GitHubReleaseInfo) = saveCachedAvailableRelease(release)
            fun dropRelease() = clearCachedAvailableRelease()
        }
        val release = sampleRelease(versionCode = 5, versionName = "2.0")
        assertNull(realRepo.getCachedAvailableRelease(currentVersionCode = 1))

        realRepo.putRelease(release)
        val loaded = realRepo.getCachedAvailableRelease(currentVersionCode = 1)
        assertNotNull(loaded)
        assertEquals(release.versionCode, loaded?.versionCode)
        assertEquals(release.apkDownloadUrl, loaded?.apkDownloadUrl)

        // If app has already upgraded past cached release, repository discards it
        assertNull(realRepo.getCachedAvailableRelease(currentVersionCode = 5))
        realRepo.putRelease(release)
        realRepo.dropRelease()
        assertNull(realRepo.getCachedAvailableRelease(currentVersionCode = 1))
    }
}
