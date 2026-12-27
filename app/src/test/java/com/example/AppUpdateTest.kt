package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.update.ApkVerificationResult
import com.example.update.ApkVerifier
import com.example.update.AppUpdateController
import com.example.update.GitHubReleaseInfo
import com.example.update.GitHubReleaseParser
import com.example.update.GitHubUpdateRepository
import com.example.update.ReleaseParseResult
import com.example.update.UpdateCheckResult
import com.example.update.UpdateConfig
import com.example.update.UpdateManifest
import com.example.update.UpdateStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun sampleRelease(
        versionCode: Int = 2,
        versionName: String = "1.1",
        tagName: String = "v1.1",
    ) = GitHubReleaseInfo(
        tagName = tagName,
        versionName = versionName,
        versionCode = versionCode,
        releaseNotes = "Faster exam loading\nFixed diagram zoom",
        apkAssetName = "BRVO-v$versionName-vc$versionCode.apk",
        apkDownloadUrl = "https://github.com/hundesatesfa-debug/BR-VO/releases/download/$tagName/BRVO-v$versionName-vc$versionCode.apk",
        apkSizeBytes = 12_500_000L,
        expectedSha256 = "a".repeat(64),
    )

    private fun releaseJson(
        tagName: String = "v1.1",
        name: String = "BR@VO v1.1",
        body: String = "Bug fixes\n\nversionCode: 2",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assetsJson: String = """
            [
              {
                "name": "BRVO-v1.1-vc2.apk",
                "state": "uploaded",
                "size": 12345678,
                "digest": "sha256:${"b".repeat(64)}",
                "browser_download_url": "https://github.com/hundesatesfa-debug/BR-VO/releases/download/v1.1/BRVO-v1.1-vc2.apk"
              }
            ]
        """.trimIndent(),
    ): String = """
        {
          "tag_name": "$tagName",
          "name": "$name",
          "body": ${org.json.JSONObject.quote(body)},
          "draft": $draft,
          "prerelease": $prerelease,
          "published_at": "2026-12-20T10:00:00Z",
          "assets": $assetsJson
        }
    """.trimIndent()

    // -------------------------------------------------------------------------
    // GitHubReleaseParser tests
    // -------------------------------------------------------------------------

    @Test
    fun `parser extracts versionCode sha256 and cleaned notes from apk filename and digest`() {
        val result = GitHubReleaseParser.parseReleaseJson(releaseJson())
        assertTrue(result is ReleaseParseResult.Success)
        val info = (result as ReleaseParseResult.Success).release
        assertEquals(2, info.versionCode)
        assertEquals("1.1", info.versionName)
        assertEquals("BRVO-v1.1-vc2.apk", info.apkAssetName)
        assertEquals("b".repeat(64), info.expectedSha256)
        assertEquals("Bug fixes", info.releaseNotes)
        assertFalse(info.releaseNotes.contains("versionCode"))
    }

    @Test
    fun `parser prefers update manifest metadata over filename body and tag`() {
        val manifest = GitHubReleaseParser.parseManifestJson(
            """
            {
              "versionCode": 9,
              "versionName": "2.0.1",
              "apkName": "BRVO-v1.1-vc2.apk",
              "sha256": "${"c".repeat(64)}",
              "releaseNotes": "Authoritative manifest notes"
            }
            """.trimIndent(),
        )
        assertNotNull(manifest)
        val parsed = GitHubReleaseParser.parseReleaseJson(releaseJson(), manifestOverride = manifest)
        assertTrue(parsed is ReleaseParseResult.Success)
        val info = (parsed as ReleaseParseResult.Success).release
        assertEquals(9, info.versionCode)
        assertEquals("2.0.1", info.versionName)
        assertEquals("c".repeat(64), info.expectedSha256)
        assertEquals("Authoritative manifest notes", info.releaseNotes)
    }

    @Test
    fun `parser reads versionCode from body and tag suffix`() {
        val fromBody = GitHubReleaseParser.extractVersionCode(
            apkName = "brvo-release.apk",
            body = "New mock exam\nversionCode: 5",
            tagName = "v1.3",
        )
        assertEquals(5, fromBody)

        val fromTagPlus = GitHubReleaseParser.extractVersionCode(
            apkName = "brvo-release.apk",
            body = "No code here",
            tagName = "v1.4+6",
        )
        assertEquals(6, fromTagPlus)
    }

    @Test
    fun `parser rejects draft and prerelease entries`() {
        val draftRes = GitHubReleaseParser.parseReleaseJson(releaseJson(draft = true))
        assertTrue(draftRes is ReleaseParseResult.Invalid)

        val preRes = GitHubReleaseParser.parseReleaseJson(releaseJson(prerelease = true))
        assertTrue(preRes is ReleaseParseResult.Invalid)
    }

    @Test
    fun `parser rejects missing apk untrusted url non https and ambiguous apks`() {
        val noApk = GitHubReleaseParser.parseReleaseJson(releaseJson(assetsJson = "[]"))
        assertTrue(noApk is ReleaseParseResult.Invalid)

        val httpUrl = GitHubReleaseParser.parseReleaseJson(
            releaseJson(
                assetsJson = """
                [{"name":"BRVO-vc2.apk","size":100,"browser_download_url":"http://github.com/hundesatesfa-debug/BR-VO/releases/download/v1.1/BRVO-vc2.apk"}]
                """.trimIndent(),
            ),
        )
        assertTrue(httpUrl is ReleaseParseResult.Invalid)

        val evilHost = GitHubReleaseParser.parseReleaseJson(
            releaseJson(
                assetsJson = """
                [{"name":"BRVO-vc2.apk","size":100,"browser_download_url":"https://evil.example.com/BRVO-vc2.apk"}]
                """.trimIndent(),
            ),
        )
        assertTrue(evilHost is ReleaseParseResult.Invalid)

        val ambiguous = GitHubReleaseParser.parseReleaseJson(
            releaseJson(
                assetsJson = """
                [
                  {"name":"BRVO-arm64-vc2.apk","size":100,"browser_download_url":"https://github.com/hundesatesfa-debug/BR-VO/releases/download/v1.1/BRVO-arm64-vc2.apk"},
                  {"name":"BRVO-x86-vc2.apk","size":100,"browser_download_url":"https://github.com/hundesatesfa-debug/BR-VO/releases/download/v1.1/BRVO-x86-vc2.apk"}
                ]
                """.trimIndent(),
            ),
        )
        assertTrue(ambiguous is ReleaseParseResult.Invalid)

        val missingVc = GitHubReleaseParser.parseReleaseJson(
            releaseJson(
                tagName = "v1.1",
                body = "Notes without build number",
                assetsJson = """
                [{"name":"app-release.apk","size":100,"browser_download_url":"https://github.com/hundesatesfa-debug/BR-VO/releases/download/v1.1/app-release.apk"}]
                """.trimIndent(),
            ),
        )
        assertTrue(missingVc is ReleaseParseResult.Invalid)
    }

    @Test
    fun `isUpdateAvailable compares strictly higher versionCode`() {
        assertTrue(GitHubReleaseParser.isUpdateAvailable(currentVersionCode = 1, latestVersionCode = 2))
        assertFalse(GitHubReleaseParser.isUpdateAvailable(currentVersionCode = 2, latestVersionCode = 2))
        assertFalse(GitHubReleaseParser.isUpdateAvailable(currentVersionCode = 3, latestVersionCode = 2))
        assertFalse(GitHubReleaseParser.isUpdateAvailable(currentVersionCode = 1, latestVersionCode = 0))
    }

    @Test
    fun `direct manifest release builder uses rate-limit-free latest download urls`() {
        val manifestUrl = UpdateConfig.GITHUB_LATEST_MANIFEST_URL
        val expectedApkUrl = "${UpdateConfig.GITHUB_LATEST_DOWNLOAD_BASE_URL}/BRVO-v2.1-vc3.apk"
        assertTrue(GitHubReleaseParser.isTrustedHttpsUrl(manifestUrl))
        assertTrue(GitHubReleaseParser.isTrustedHttpsUrl(expectedApkUrl))

        val manifest = UpdateManifest(
            versionCode = 3,
            versionName = "2.1",
            apkName = "BRVO-v2.1-vc3.apk",
            sha256 = "d".repeat(64),
            releaseNotes = "Added offline practice\nversionCode: 3",
        )
        val result = GitHubReleaseParser.buildReleaseFromDirectManifest(manifest)
        assertTrue(result is ReleaseParseResult.Success)
        val info = (result as ReleaseParseResult.Success).release
        assertEquals(3, info.versionCode)
        assertEquals("2.1", info.versionName)
        assertEquals("v2.1", info.tagName)
        assertEquals("BRVO-v2.1-vc3.apk", info.apkAssetName)
        assertEquals(expectedApkUrl, info.apkDownloadUrl)
        assertEquals(manifestUrl, info.manifestDownloadUrl)
        assertEquals(0L, info.apkSizeBytes)
        assertEquals("d".repeat(64), info.expectedSha256)
        assertEquals("Added offline practice", info.releaseNotes)

        val prefixed = GitHubReleaseParser.buildReleaseFromDirectManifest(
            manifest.copy(versionName = "v2.1"),
        )
        assertTrue(prefixed is ReleaseParseResult.Success)
        assertEquals("v2.1", (prefixed as ReleaseParseResult.Success).release.tagName)
    }

    @Test
    fun `direct manifest release builder rejects unsafe filenames missing sha and untrusted urls`() {
        val validSha = "e".repeat(64)
        val base = UpdateManifest(
            versionCode = 3,
            versionName = "2.1",
            apkName = "BRVO-v2.1-vc3.apk",
            sha256 = validSha,
        )

        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(versionCode = 0)) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(apkName = null)) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(apkName = "../evil.apk")) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(apkName = "dir/BRVO.apk")) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(apkName = "notes.txt")) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(sha256 = null)) is ReleaseParseResult.Invalid)
        assertTrue(GitHubReleaseParser.buildReleaseFromDirectManifest(base.copy(sha256 = "not-a-hash")) is ReleaseParseResult.Invalid)
        assertTrue(
            GitHubReleaseParser.buildReleaseFromDirectManifest(
                manifest = base,
                manifestUrl = "https://evil.example.com/update-manifest.json",
            ) is ReleaseParseResult.Invalid,
        )
        assertTrue(
            GitHubReleaseParser.buildReleaseFromDirectManifest(
                manifest = base,
                downloadBaseUrl = "http://github.com/hundesatesfa-debug/BR-VO/releases/latest/download",
            ) is ReleaseParseResult.Invalid,
        )
    }

    // -------------------------------------------------------------------------
    // ApkVerifier tests
    // -------------------------------------------------------------------------

    @Test
    fun `verifier rejects missing file non zip garbage sha mismatch and corrupt zip`() {
        val tempDir = File(context.cacheDir, "verifier_tests").apply { mkdirs() }
        try {
            val missing = File(tempDir, "does_not_exist.apk")
            assertFalse(ApkVerifier.verifyDownloadedApk(context, missing, 1, 2).isValid)

            val html = File(tempDir, "not_apk.apk").apply { writeText("<html>404</html>") }
            val htmlRes = ApkVerifier.verifyDownloadedApk(context, html, 1, 2)
            assertFalse(htmlRes.isValid)

            val fakeZip = File(tempDir, "fake_zip.apk").apply {
                writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x01, 0x02, 0x03))
            }
            val mismatchRes = ApkVerifier.verifyDownloadedApk(
                context = context,
                apkFile = fakeZip,
                currentVersionCode = 1,
                expectedVersionCode = 2,
                expectedSha256 = "0".repeat(64),
            )
            assertFalse(mismatchRes.isValid)
            assertTrue(mismatchRes.errorMessage.orEmpty().contains("SHA-256"))

            val actualHash = ApkVerifier.computeSha256Hex(fakeZip)
            val corruptZipRes = ApkVerifier.verifyDownloadedApk(
                context = context,
                apkFile = fakeZip,
                currentVersionCode = 1,
                expectedVersionCode = 2,
                expectedSha256 = actualHash,
            )
            assertFalse(corruptZipRes.isValid)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    // -------------------------------------------------------------------------
    // Check interval tests
    // -------------------------------------------------------------------------

    @Test
    fun `shouldAutoCheck respects 12 hour interval`() {
        var lastCheck = 0L
        val repo = object : GitHubUpdateRepository(context) {
            override fun getLastCheckedAtMillis(): Long = lastCheck
        }
        val base = 1_700_000_000_000L
        assertTrue(repo.shouldAutoCheck(nowMillis = base))

        lastCheck = base
        assertFalse(repo.shouldAutoCheck(nowMillis = base + 60_000L))
        assertFalse(repo.shouldAutoCheck(nowMillis = base + UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS - 1L))
        assertTrue(repo.shouldAutoCheck(nowMillis = base + UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS))
    }

    // -------------------------------------------------------------------------
    // AppUpdateController tests
    // -------------------------------------------------------------------------

    private class FakeUpdateRepository(
        context: Context,
        var nextCheckResult: UpdateCheckResult = UpdateCheckResult.UpToDate(),
        var verifyResult: ApkVerificationResult = ApkVerificationResult(true, packageName = "com.aistudio.grade12exam.zqmrxk", versionCode = 2, versionName = "1.1"),
        var canInstall: Boolean = true,
    ) : GitHubUpdateRepository(context) {
        var lastCheckTimestamp = 0L
        var checkCalls = 0
        var downloadCalls = 0
        var downloadGate: CompletableDeferred<Result<File>>? = null
        var dummyApkFile: File = File(updatesDir, "fake_verified.apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01))
        }

        override fun getLastCheckedAtMillis(): Long = lastCheckTimestamp
        override fun setLastCheckedAtMillis(timestampMillis: Long) {
            lastCheckTimestamp = timestampMillis
        }

        override suspend fun checkForUpdates(
            force: Boolean,
            currentVersionCode: Int,
            currentVersionName: String,
        ): UpdateCheckResult {
            checkCalls += 1
            return nextCheckResult
        }

        override suspend fun downloadApk(
            release: GitHubReleaseInfo,
            currentVersionCode: Int,
            onProgress: (Long, Long) -> Unit,
        ): Result<File> {
            downloadCalls += 1
            onProgress(500L, 1000L)
            return downloadGate?.await() ?: Result.success(dummyApkFile)
        }

        override fun verifyApk(release: GitHubReleaseInfo, apkFile: File, currentVersionCode: Int): ApkVerificationResult {
            return verifyResult
        }

        override fun canRequestPackageInstalls(): Boolean = canInstall
    }

    private fun newController(scope: TestScope, repo: FakeUpdateRepository) = AppUpdateController(
        repository = repo,
        scope = scope,
        currentVersionCode = 1,
        currentVersionName = "1.0",
    )

    @Test
    fun `up to date returns exact latest version message`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeUpdateRepository(context, nextCheckResult = UpdateCheckResult.UpToDate())
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        advanceUntilIdle()

        val state = controller.uiState.value
        assertEquals(UpdateConfig.MSG_LATEST_VERSION, state.lastCheckMessage)
        assertEquals("You are using the latest version of BR@VO.", state.lastCheckMessage)
        assertTrue(state.status is UpdateStatus.UpToDate)
        assertFalse(state.shouldShowDialog)
    }

    @Test
    fun `update available shows exact message and postpones during active exam`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2, versionName = "1.1")
        val repo = FakeUpdateRepository(context, nextCheckResult = UpdateCheckResult.UpdateAvailable(release))
        val controller = newController(this, repo)

        controller.setExamActive(true)
        controller.checkForUpdatesOnStart()
        advanceUntilIdle()

        val duringExam = controller.uiState.value
        assertEquals("A new version of BR@VO is available.", duringExam.lastCheckMessage)
        assertFalse(duringExam.dialogVisible)
        assertFalse(duringExam.shouldShowDialog)
        assertEquals(release, duringExam.pendingReleaseAfterExam)

        // Finishing the exam surfaces the postponed update prompt
        controller.setExamActive(false)
        val afterExam = controller.uiState.value
        assertTrue(afterExam.dialogVisible)
        assertTrue(afterExam.shouldShowDialog)
        assertNull(afterExam.pendingReleaseAfterExam)
    }

    @Test
    fun `dismissing update suppresses auto reprompt but manual check reopens it`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2)
        val repo = FakeUpdateRepository(context, nextCheckResult = UpdateCheckResult.UpdateAvailable(release))
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertTrue(controller.uiState.value.shouldShowDialog)

        controller.dismissUpdateDialog()
        assertFalse(controller.uiState.value.shouldShowDialog)
        assertEquals(2, controller.uiState.value.dismissedVersionCode)

        // Non-forced auto check keeps it hidden for this session
        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertFalse(controller.uiState.value.shouldShowDialog)

        // Manual check overrides session dismissal
        controller.checkForUpdates(force = true)
        advanceUntilIdle()
        assertTrue(controller.uiState.value.shouldShowDialog)
    }

    @Test
    fun `offline error surfaces on manual check without popping dialog on start`() = runTest(UnconfinedTestDispatcher()) {
        val repo = FakeUpdateRepository(context, nextCheckResult = UpdateCheckResult.Error(UpdateConfig.MSG_OFFLINE))
        val controller = newController(this, repo)

        controller.checkForUpdatesOnStart()
        advanceUntilIdle()
        assertEquals(UpdateConfig.MSG_OFFLINE, controller.uiState.value.lastCheckMessage)
        assertFalse(controller.uiState.value.shouldShowDialog)
        assertTrue(controller.uiState.value.status is UpdateStatus.Idle)

        controller.checkForUpdates(force = true)
        advanceUntilIdle()
        assertTrue(controller.uiState.value.status is UpdateStatus.Error)
        assertFalse(controller.uiState.value.shouldShowDialog)
    }

    @Test
    fun `duplicate download clicks are ignored while download is active`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2)
        val gate = CompletableDeferred<Result<File>>()
        val repo = FakeUpdateRepository(context, nextCheckResult = UpdateCheckResult.UpdateAvailable(release)).apply {
            downloadGate = gate
        }
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        controller.startUpdateDownload()
        controller.startUpdateDownload()
        assertEquals(1, repo.downloadCalls)
        assertTrue(controller.uiState.value.isDownloading)

        gate.complete(Result.success(repo.dummyApkFile))
        advanceUntilIdle()
        assertTrue(controller.uiState.value.status is UpdateStatus.ReadyToInstall)
    }

    @Test
    fun `invalid apk verification transitions to error state`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2)
        val repo = FakeUpdateRepository(
            context = context,
            nextCheckResult = UpdateCheckResult.UpdateAvailable(release),
            verifyResult = ApkVerificationResult(false, "Update rejected: signing certificate mismatch."),
        )
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        controller.startUpdateDownload()
        advanceUntilIdle()

        val status = controller.uiState.value.status
        assertTrue(status is UpdateStatus.Error)
        assertTrue((status as UpdateStatus.Error).message.contains("signing certificate"))
    }

    @Test
    fun `permission and installer cancel recovery work on host resume`() = runTest(UnconfinedTestDispatcher()) {
        val release = sampleRelease(versionCode = 2)
        val repo = FakeUpdateRepository(
            context = context,
            nextCheckResult = UpdateCheckResult.UpdateAvailable(release),
            canInstall = false,
        )
        val controller = newController(this, repo)

        controller.checkForUpdates(force = true)
        controller.startUpdateDownload()
        advanceUntilIdle()
        assertTrue(controller.uiState.value.status is UpdateStatus.PermissionRequired)

        // Student enables "Allow from this source" and returns
        repo.canInstall = true
        controller.onHostResumed()
        assertTrue(controller.uiState.value.status is UpdateStatus.ReadyToInstall)

        // Student launches installer, then cancels it and returns to app
        val intent = controller.prepareInstallIntent()
        assertNotNull(intent)
        assertTrue(controller.uiState.value.status is UpdateStatus.Installing)

        controller.onHostResumed()
        val afterCancel = controller.uiState.value.status
        assertTrue(afterCancel is UpdateStatus.ReadyToInstall)
        assertTrue((afterCancel as UpdateStatus.ReadyToInstall).statusMessage.contains("cancelled", ignoreCase = true))
    }
}
