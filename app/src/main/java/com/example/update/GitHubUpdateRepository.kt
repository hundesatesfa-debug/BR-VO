package com.example.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

open class GitHubUpdateRepository(
    private val context: Context,
) {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    val updatesDir: File
        get() = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }

    open fun getLastCheckedAtMillis(): Long = prefs.getLong(KEY_LAST_CHECK_MS, 0L)

    protected open fun setLastCheckedAtMillis(timestampMillis: Long) {
        prefs.edit().putLong(KEY_LAST_CHECK_MS, timestampMillis).apply()
    }

    open fun shouldAutoCheck(
        nowMillis: Long = System.currentTimeMillis(),
        intervalMillis: Long = UpdateConfig.DEFAULT_CHECK_INTERVAL_MILLIS,
    ): Boolean {
        val last = getLastCheckedAtMillis()
        if (last <= 0L) return true
        return (nowMillis - last) >= intervalMillis
    }

    open fun isDownloadOrInstallActive(): Boolean = transferActive

    open fun setDownloadOrInstallActive(active: Boolean) {
        transferActive = active
    }

    open fun getCachedAvailableRelease(currentVersionCode: Int): GitHubReleaseInfo? {
        val raw = prefs.getString(KEY_CACHED_RELEASE_JSON, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val versionCode = obj.optInt("versionCode", -1)
            val apkUrl = obj.optString("apkDownloadUrl", "")
            if (!GitHubReleaseParser.isUpdateAvailable(currentVersionCode, versionCode) ||
                !GitHubReleaseParser.isTrustedHttpsUrl(apkUrl)
            ) {
                clearCachedAvailableRelease()
                return null
            }
            GitHubReleaseInfo(
                tagName = obj.optString("tagName", ""),
                versionName = obj.optString("versionName", ""),
                versionCode = versionCode,
                releaseNotes = obj.optString("releaseNotes", ""),
                apkAssetName = obj.optString("apkAssetName", ""),
                apkDownloadUrl = apkUrl,
                apkSizeBytes = obj.optLong("apkSizeBytes", 0L).coerceAtLeast(0L),
                expectedSha256 = obj.optString("expectedSha256", "").takeIf { it.isNotBlank() },
                publishedAt = obj.optString("publishedAt", ""),
                manifestDownloadUrl = obj.optString("manifestDownloadUrl", "").takeIf { it.isNotBlank() },
            )
        } catch (_: Exception) {
            clearCachedAvailableRelease()
            null
        }
    }

    protected open fun saveCachedAvailableRelease(release: GitHubReleaseInfo) {
        val json = JSONObject().apply {
            put("tagName", release.tagName)
            put("versionName", release.versionName)
            put("versionCode", release.versionCode)
            put("releaseNotes", release.releaseNotes)
            put("apkAssetName", release.apkAssetName)
            put("apkDownloadUrl", release.apkDownloadUrl)
            put("apkSizeBytes", release.apkSizeBytes)
            put("expectedSha256", release.expectedSha256.orEmpty())
            put("publishedAt", release.publishedAt)
            put("manifestDownloadUrl", release.manifestDownloadUrl.orEmpty())
        }
        prefs.edit().putString(KEY_CACHED_RELEASE_JSON, json.toString()).apply()
    }

    protected open fun clearCachedAvailableRelease() {
        prefs.edit().remove(KEY_CACHED_RELEASE_JSON).apply()
    }

    open fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            true
        }
    }

    open suspend fun checkForUpdates(
        force: Boolean,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runSingleFlightCheck(force) {
            performNetworkCheck(
                force = force,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
            )
        }
    }

    private suspend fun performNetworkCheck(
        force: Boolean,
        currentVersionCode: Int,
        currentVersionName: String,
    ): UpdateCheckResult {
        val now = System.currentTimeMillis()
        if (!force && !shouldAutoCheck(now)) {
            return UpdateCheckResult.Skipped("Checked recently.")
        }
        if (!isNetworkAvailable()) {
            return UpdateCheckResult.Error(UpdateConfig.MSG_OFFLINE)
        }

        val directOutcome = tryFetchDirectManifestRelease(currentVersionName)
        when (directOutcome) {
            is DirectManifestOutcome.Success -> {
                return finalizeParsedRelease(directOutcome.release, currentVersionCode, now)
            }
            DirectManifestOutcome.Offline -> {
                return UpdateCheckResult.Error(UpdateConfig.MSG_OFFLINE)
            }
            DirectManifestOutcome.FallbackToApi -> {
                // Continue to GitHub REST API fallback (e.g., older releases without update-manifest.json)
            }
        }

        return try {
            val releaseJson = httpGetString(
                urlString = UpdateConfig.GITHUB_LATEST_RELEASE_URL,
                userAgent = "BRVO-Android-Updater/$currentVersionName",
                acceptHeader = "application/vnd.github+json",
                maxBytes = 512L * 1024L,
                noCache = true,
            )

            // If a manifest asset is attached, fetch it first for authoritative versionCode & SHA-256
            val manifestUrl = GitHubReleaseParser.extractManifestUrl(releaseJson)
            val manifest = manifestUrl?.let { url ->
                try {
                    val rawManifest = httpGetString(
                        urlString = url,
                        userAgent = "BRVO-Android-Updater/$currentVersionName",
                        acceptHeader = "application/json",
                        maxBytes = UpdateConfig.MAX_MANIFEST_BYTES,
                        noCache = true,
                    )
                    GitHubReleaseParser.parseManifestJson(rawManifest)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

            val parsed = GitHubReleaseParser.parseReleaseJson(releaseJson, manifestOverride = manifest)
            when (parsed) {
                is ReleaseParseResult.Invalid -> {
                    setLastCheckedAtMillis(now)
                    clearCachedAvailableRelease()
                    UpdateCheckResult.Error(parsed.reason)
                }
                is ReleaseParseResult.Success -> {
                    finalizeParsedRelease(parsed.release, currentVersionCode, now)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpStatusException) {
            when (e.code) {
                404 -> {
                    setLastCheckedAtMillis(now)
                    clearCachedAvailableRelease()
                    UpdateCheckResult.UpToDate(UpdateConfig.MSG_LATEST_VERSION)
                }
                403, 429 -> UpdateCheckResult.Error(
                    "Update server is temporarily busy (GitHub rate limit). Please try again in a few minutes.",
                )
                else -> UpdateCheckResult.Error("Update server unavailable (HTTP ${e.code}). Please try again later.")
            }
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Error(UpdateConfig.MSG_OFFLINE)
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Error("Connection timed out while checking for updates.")
        } catch (_: IOException) {
            UpdateCheckResult.Error("Could not reach GitHub right now. Please check your connection and try again.")
        } catch (_: Exception) {
            UpdateCheckResult.Error("Unable to check for updates right now.")
        }
    }

    private fun finalizeParsedRelease(
        release: GitHubReleaseInfo,
        currentVersionCode: Int,
        now: Long,
    ): UpdateCheckResult {
        setLastCheckedAtMillis(now)
        return if (GitHubReleaseParser.isUpdateAvailable(currentVersionCode, release.versionCode)) {
            saveCachedAvailableRelease(release)
            UpdateCheckResult.UpdateAvailable(release)
        } else {
            clearCachedAvailableRelease()
            UpdateCheckResult.UpToDate(UpdateConfig.MSG_LATEST_VERSION)
        }
    }

    private sealed interface DirectManifestOutcome {
        data class Success(val release: GitHubReleaseInfo) : DirectManifestOutcome
        data object Offline : DirectManifestOutcome
        data object FallbackToApi : DirectManifestOutcome
    }

    private suspend fun tryFetchDirectManifestRelease(
        currentVersionName: String,
    ): DirectManifestOutcome {
        return try {
            val rawManifest = httpGetString(
                urlString = UpdateConfig.GITHUB_LATEST_MANIFEST_URL,
                userAgent = "BRVO-Android-Updater/$currentVersionName",
                acceptHeader = "application/json",
                maxBytes = UpdateConfig.MAX_MANIFEST_BYTES,
                noCache = true,
            )
            val manifest = GitHubReleaseParser.parseManifestJson(rawManifest)
                ?: return DirectManifestOutcome.FallbackToApi
            when (val built = GitHubReleaseParser.buildReleaseFromDirectManifest(manifest)) {
                is ReleaseParseResult.Success -> DirectManifestOutcome.Success(built.release)
                is ReleaseParseResult.Invalid -> DirectManifestOutcome.FallbackToApi
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: UnknownHostException) {
            DirectManifestOutcome.Offline
        } catch (_: Exception) {
            DirectManifestOutcome.FallbackToApi
        }
    }

    open suspend fun downloadApk(
        release: GitHubReleaseInfo,
        currentVersionCode: Int,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!GitHubReleaseParser.isTrustedHttpsUrl(release.apkDownloadUrl)) {
            return@withContext Result.failure(SecurityException("Blocked untrusted download URL."))
        }

        val safeName = "brvo_update_vc${release.versionCode}.apk"
        val finalFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        // Reuse an already-downloaded verified APK to avoid duplicate downloads
        if (finalFile.exists() && finalFile.length() > 0L) {
            val cachedVerify = ApkVerifier.verifyDownloadedApk(
                context = context,
                apkFile = finalFile,
                currentVersionCode = currentVersionCode,
                expectedVersionCode = release.versionCode,
                expectedSha256 = release.expectedSha256,
            )
            if (cachedVerify.isValid) {
                onProgress(finalFile.length(), finalFile.length())
                return@withContext Result.success(finalFile)
            } else {
                finalFile.delete()
            }
        }

        // Clean stale APKs from older attempted versions
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != safeName && file.name != "$safeName.part") {
                file.delete()
            }
        }

        if (!isNetworkAvailable()) {
            return@withContext Result.failure(IOException(UpdateConfig.MSG_OFFLINE))
        }

        var connection: HttpURLConnection? = null
        try {
            connection = openValidatedConnection(
                startUrl = release.apkDownloadUrl,
                userAgent = "BRVO-Android-Updater",
                acceptHeader = "application/vnd.android.package-archive, application/octet-stream, */*",
            )
            val contentLength = connection.contentLengthLong.let { len ->
                if (len > 0L) len else release.apkSizeBytes
            }
            if (contentLength > UpdateConfig.MAX_APK_BYTES) {
                return@withContext Result.failure(IOException("Update APK exceeds the maximum allowed size."))
            }

            if (partFile.exists()) partFile.delete()
            var totalRead = 0L
            var lastEmitMs = 0L
            val coroutineCtx = currentCoroutineContext()

            BufferedInputStream(connection.inputStream, 16 * 1024).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineCtx.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalRead += read
                        if (totalRead > UpdateConfig.MAX_APK_BYTES) {
                            throw IOException("Download exceeded the maximum allowed size.")
                        }
                        output.write(buffer, 0, read)
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 140L) {
                            lastEmitMs = now
                            onProgress(totalRead, contentLength.coerceAtLeast(totalRead))
                        }
                    }
                    output.flush()
                }
            }

            if (totalRead <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IOException("Downloaded update file was empty."))
            }
            if (connection.contentLengthLong > 0L && totalRead != connection.contentLengthLong) {
                partFile.delete()
                return@withContext Result.failure(IOException("Download was interrupted before finishing. Please try again."))
            }

            onProgress(totalRead, totalRead)
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            Result.success(finalFile)
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            partFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    open fun verifyApk(release: GitHubReleaseInfo, apkFile: File, currentVersionCode: Int): ApkVerificationResult {
        val res = ApkVerifier.verifyDownloadedApk(
            context = context,
            apkFile = apkFile,
            currentVersionCode = currentVersionCode,
            expectedVersionCode = release.versionCode,
            expectedSha256 = release.expectedSha256,
        )
        if (!res.isValid && apkFile.exists()) {
            apkFile.delete()
        }
        return res
    }

    open fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallIntent(apkFile: File): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    private fun httpGetString(
        urlString: String,
        userAgent: String,
        acceptHeader: String,
        maxBytes: Long,
        noCache: Boolean = false,
    ): String {
        val conn = openValidatedConnection(urlString, userAgent, acceptHeader, noCache = noCache)
        return try {
            val out = java.io.ByteArrayOutputStream()
            BufferedInputStream(conn.inputStream).use { input ->
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        throw IOException("Response too large.")
                    }
                    out.write(buffer, 0, read)
                }
            }
            out.toString(Charsets.UTF_8.name())
        } finally {
            conn.disconnect()
        }
    }

    private fun openValidatedConnection(
        startUrl: String,
        userAgent: String,
        acceptHeader: String,
        noCache: Boolean = false,
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(UpdateConfig.MAX_REDIRECTS + 1) {
            if (!GitHubReleaseParser.isTrustedHttpsUrl(currentUrl)) {
                throw SecurityException("Blocked redirect to untrusted URL.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
                readTimeout = UpdateConfig.READ_TIMEOUT_MS
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", acceptHeader)
                if (noCache) {
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                }
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                if (location.isBlank()) {
                    throw IOException("Redirect response missing target URL.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                return@repeat
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw HttpStatusException(code)
            }
            return conn
        }
        throw IOException("Too many redirects while contacting GitHub.")
    }

    private class HttpStatusException(val code: Int) : IOException("HTTP $code")

    companion object {
        private const val PREFS_NAME = "bravo_app_updates"
        private const val KEY_LAST_CHECK_MS = "last_check_timestamp_ms"
        private const val KEY_CACHED_RELEASE_JSON = "cached_available_release_json"

        @Volatile
        private var transferActive: Boolean = false

        private val flightLock = Any()
        private var inFlightCheck: CompletableDeferred<UpdateCheckResult?>? = null

        internal suspend fun runSingleFlightCheck(
            force: Boolean,
            block: suspend () -> UpdateCheckResult,
        ): UpdateCheckResult {
            while (true) {
                var isOwner = false
                val deferred: CompletableDeferred<UpdateCheckResult?> = synchronized(flightLock) {
                    val existing = inFlightCheck
                    if (existing != null && existing.isActive) {
                        existing
                    } else {
                        isOwner = true
                        CompletableDeferred<UpdateCheckResult?>().also { inFlightCheck = it }
                    }
                }

                if (!isOwner) {
                    val shared = deferred.await()
                    if (shared == null) {
                        // Previous owner was cancelled; re-enter loop so this caller can run.
                        continue
                    }
                    if (shared is UpdateCheckResult.Skipped && force) {
                        // In-flight auto check skipped instead of hitting GitHub; retry as forced.
                        continue
                    }
                    return shared
                }

                var result: UpdateCheckResult? = null
                try {
                    result = block()
                    return result
                } finally {
                    synchronized(flightLock) {
                        if (inFlightCheck === deferred) {
                            inFlightCheck = null
                        }
                    }
                    deferred.complete(result)
                }
            }
        }
    }
}
