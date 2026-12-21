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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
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
        val now = System.currentTimeMillis()
        if (!force && !shouldAutoCheck(now)) {
            return@withContext UpdateCheckResult.Skipped("Checked recently.")
        }
        if (!isNetworkAvailable()) {
            return@withContext UpdateCheckResult.Error(UpdateConfig.MSG_OFFLINE)
        }

        try {
            val releaseJson = httpGetString(
                urlString = UpdateConfig.GITHUB_LATEST_RELEASE_URL,
                userAgent = "BRVO-Android-Updater/$currentVersionName",
                acceptHeader = "application/vnd.github+json",
                maxBytes = 512L * 1024L,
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
                    )
                    GitHubReleaseParser.parseManifestJson(rawManifest)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }

            val parsed = GitHubReleaseParser.parseReleaseJson(releaseJson, manifestOverride = manifest)
            setLastCheckedAtMillis(now)

            when (parsed) {
                is ReleaseParseResult.Invalid -> UpdateCheckResult.Error(parsed.reason)
                is ReleaseParseResult.Success -> {
                    val release = parsed.release
                    if (GitHubReleaseParser.isUpdateAvailable(currentVersionCode, release.versionCode)) {
                        UpdateCheckResult.UpdateAvailable(release)
                    } else {
                        UpdateCheckResult.UpToDate(UpdateConfig.MSG_LATEST_VERSION)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpStatusException) {
            setLastCheckedAtMillis(now)
            when (e.code) {
                404 -> UpdateCheckResult.UpToDate(UpdateConfig.MSG_LATEST_VERSION)
                403, 429 -> UpdateCheckResult.Error("GitHub rate limit reached. Please try again later.")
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
    ): String {
        val conn = openValidatedConnection(urlString, userAgent, acceptHeader)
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
    }
}
