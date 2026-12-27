package com.example.update

import org.json.JSONObject
import java.net.URI

sealed interface ReleaseParseResult {
    data class Success(val release: GitHubReleaseInfo) : ReleaseParseResult
    data class Invalid(val reason: String) : ReleaseParseResult
}

object GitHubReleaseParser {

    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    private val APK_VC_REGEX = Regex("(?:^|[._\\-+])(?:vc|code|build)(\\d{1,9})(?=[._\\-+]|\\.apk$)", RegexOption.IGNORE_CASE)
    private val BODY_VC_REGEX = Regex("(?im)^\\s*(?:<!--\\s*)?version[ _-]?code\\s*[:=]\\s*(\\d{1,9})(?:\\s*-->)?\\s*$")
    private val TAG_PLUS_VC_REGEX = Regex("\\+(\\d{1,9})$")
    private val TAG_VC_REGEX = Regex("(?:^|[._\\-])(?:vc|build)(\\d{1,9})$", RegexOption.IGNORE_CASE)
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
    private val SAFE_APK_FILENAME_REGEX = Regex("^[A-Za-z0-9._+\\-]+\\.apk$", RegexOption.IGNORE_CASE)
    private val METADATA_LINE_REGEX = Regex("(?im)^\\s*(?:<!--.*?-->|version[ _-]?code\\s*[:=]\\s*\\d+)\\s*$")

    fun isTrustedHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            if (scheme != "https") return false
            host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
        } catch (_: Exception) {
            false
        }
    }

    fun parseManifestJson(rawJson: String): UpdateManifest? {
        return try {
            val obj = JSONObject(rawJson)
            val vc = obj.optInt("versionCode", -1)
            if (vc <= 0) return null
            val vName = obj.optString("versionName", "").trim().take(40)
            val apkName = obj.optString("apkName", "").trim().takeIf { it.isNotEmpty() }
            val rawSha = obj.optString("sha256", "").trim().removePrefix("sha256:").lowercase()
            val validSha = rawSha.takeIf { SHA256_REGEX.matches(it) }
            val notes = obj.optString("releaseNotes", "").trim().takeIf { it.isNotEmpty() }?.take(6000)
            UpdateManifest(
                versionCode = vc,
                versionName = vName,
                apkName = apkName,
                sha256 = validSha,
                releaseNotes = notes,
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Builds a [GitHubReleaseInfo] directly from `update-manifest.json` using GitHub's
     * rate-limit-free `/releases/latest/download/<apkName>` endpoint, bypassing `api.github.com`.
     */
    fun buildReleaseFromDirectManifest(
        manifest: UpdateManifest,
        manifestUrl: String = UpdateConfig.GITHUB_LATEST_MANIFEST_URL,
        downloadBaseUrl: String = UpdateConfig.GITHUB_LATEST_DOWNLOAD_BASE_URL,
    ): ReleaseParseResult {
        if (manifest.versionCode <= 0) {
            return ReleaseParseResult.Invalid("Update manifest is missing a valid versionCode.")
        }

        val apkName = manifest.apkName?.trim().orEmpty()
        if (apkName.isEmpty() || apkName.contains("..") || !SAFE_APK_FILENAME_REGEX.matches(apkName)) {
            return ReleaseParseResult.Invalid("Update manifest contains an invalid APK filename.")
        }

        val expectedSha256 = manifest.sha256
            ?.trim()
            ?.removePrefix("sha256:")
            ?.lowercase()
            ?.takeIf { SHA256_REGEX.matches(it) }
            ?: return ReleaseParseResult.Invalid("Update manifest is missing a valid SHA-256 checksum.")

        val normalizedBase = downloadBaseUrl.trim().trimEnd('/')
        val apkUrl = "$normalizedBase/$apkName"
        if (!isTrustedHttpsUrl(manifestUrl) || !isTrustedHttpsUrl(apkUrl)) {
            return ReleaseParseResult.Invalid("Update manifest points to an untrusted URL.")
        }

        val resolvedVersionName = manifest.versionName.trim().ifBlank { "v${manifest.versionCode}" }.take(40)
        val tagName = if (resolvedVersionName.startsWith("v", ignoreCase = true)) {
            resolvedVersionName
        } else {
            "v$resolvedVersionName"
        }
        val cleanedNotes = cleanReleaseNotes(manifest.releaseNotes.orEmpty())
            .ifBlank { "Bug fixes and performance improvements." }

        return ReleaseParseResult.Success(
            GitHubReleaseInfo(
                tagName = tagName,
                versionName = resolvedVersionName,
                versionCode = manifest.versionCode,
                releaseNotes = cleanedNotes,
                apkAssetName = apkName,
                apkDownloadUrl = apkUrl,
                apkSizeBytes = 0L,
                expectedSha256 = expectedSha256,
                publishedAt = "",
                manifestDownloadUrl = manifestUrl,
            ),
        )
    }

    /**
     * Parses the JSON payload returned by GitHub's `/releases/latest` endpoint.
     * Rejects drafts, prereleases, untrusted URLs, missing/ambiguous APKs, and missing versionCodes.
     */
    fun parseReleaseJson(
        rawJson: String,
        manifestOverride: UpdateManifest? = null,
    ): ReleaseParseResult {
        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return ReleaseParseResult.Invalid("Invalid release metadata received from GitHub.")
        }

        if (root.optBoolean("draft", false)) {
            return ReleaseParseResult.Invalid("Latest release is a draft and cannot be installed.")
        }
        if (root.optBoolean("prerelease", false)) {
            return ReleaseParseResult.Invalid("Latest release is a prerelease and will be skipped.")
        }

        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) {
            return ReleaseParseResult.Invalid("Release tag is missing.")
        }

        val releaseName = root.optString("name", "").trim()
        val rawBody = root.optString("body", "").trim()
        val publishedAt = root.optString("published_at", "").trim()
        val assets = root.optJSONArray("assets")
            ?: return ReleaseParseResult.Invalid("Release does not contain any downloadable assets.")

        data class AssetCandidate(
            val name: String,
            val url: String,
            val size: Long,
            val sha256: String?,
        )

        val apkCandidates = mutableListOf<AssetCandidate>()
        var manifestUrl: String? = null

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val state = asset.optString("state", "uploaded").lowercase()
            if (state.isNotEmpty() && state != "uploaded") continue

            val name = asset.optString("name", "").trim()
            val url = asset.optString("browser_download_url", "").trim()
            val size = asset.optLong("size", -1L)
            if (name.isEmpty() || !isTrustedHttpsUrl(url)) continue

            if (name.equals(UpdateConfig.MANIFEST_ASSET_NAME, ignoreCase = true) && size in 1..UpdateConfig.MAX_MANIFEST_BYTES) {
                manifestUrl = url
                continue
            }

            if (name.lowercase().endsWith(".apk")) {
                val digest = asset.optString("digest", "").trim()
                val sha = digest.removePrefix("sha256:").lowercase().takeIf { SHA256_REGEX.matches(it) }
                apkCandidates.add(
                    AssetCandidate(
                        name = name,
                        url = url,
                        size = size.coerceAtLeast(0L),
                        sha256 = sha,
                    ),
                )
            }
        }

        if (apkCandidates.isEmpty()) {
            return ReleaseParseResult.Invalid("No valid APK asset found in the latest GitHub release.")
        }

        val selectedApk = selectBestApkAsset(
            candidates = apkCandidates.map { it.name },
            preferredName = manifestOverride?.apkName,
        )?.let { chosenName -> apkCandidates.first { it.name == chosenName } }
            ?: return ReleaseParseResult.Invalid("Multiple APK assets found in release; expected a BR@VO APK or update-manifest.json.")

        if (selectedApk.size > UpdateConfig.MAX_APK_BYTES) {
            return ReleaseParseResult.Invalid("Release APK exceeds the allowed download size.")
        }

        val resolvedVersionCode = manifestOverride?.versionCode
            ?: extractVersionCode(selectedApk.name, rawBody, tagName)
            ?: return ReleaseParseResult.Invalid(
                "Release is missing a valid versionCode. Include update-manifest.json, 'vc<N>' in the APK name, or 'versionCode: <N>' in release notes.",
            )

        val resolvedVersionName = manifestOverride?.versionName?.takeIf { it.isNotBlank() }
            ?: cleanVersionName(tagName, releaseName)

        val cleanedNotes = cleanReleaseNotes(manifestOverride?.releaseNotes ?: rawBody)
            .ifBlank { "Bug fixes and performance improvements." }

        val resolvedSha256 = manifestOverride?.sha256 ?: selectedApk.sha256

        return ReleaseParseResult.Success(
            GitHubReleaseInfo(
                tagName = tagName,
                versionName = resolvedVersionName,
                versionCode = resolvedVersionCode,
                releaseNotes = cleanedNotes,
                apkAssetName = selectedApk.name,
                apkDownloadUrl = selectedApk.url,
                apkSizeBytes = selectedApk.size,
                expectedSha256 = resolvedSha256,
                publishedAt = publishedAt,
                manifestDownloadUrl = manifestUrl,
            ),
        )
    }

    /**
     * Finds the manifest asset URL before doing a full parse so the repository can fetch
     * authoritative manifest metadata in one follow-up call.
     */
    fun extractManifestUrl(rawJson: String): String? {
        return try {
            val assets = JSONObject(rawJson).optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim()
                val url = asset.optString("browser_download_url", "").trim()
                val size = asset.optLong("size", 0L)
                if (name.equals(UpdateConfig.MANIFEST_ASSET_NAME, ignoreCase = true) &&
                    size in 1..UpdateConfig.MAX_MANIFEST_BYTES &&
                    isTrustedHttpsUrl(url)
                ) {
                    return url
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun extractVersionCode(apkName: String, body: String, tagName: String): Int? {
        APK_VC_REGEX.find(apkName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        BODY_VC_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        TAG_PLUS_VC_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        TAG_VC_REGEX.find(tagName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let {
            return it
        }
        return null
    }

    fun isUpdateAvailable(currentVersionCode: Int, latestVersionCode: Int): Boolean {
        return latestVersionCode > currentVersionCode && latestVersionCode > 0
    }

    private fun selectBestApkAsset(candidates: List<String>, preferredName: String?): String? {
        if (preferredName != null) {
            candidates.firstOrNull { it.equals(preferredName, ignoreCase = true) }?.let { return it }
        }
        if (candidates.size == 1) return candidates.first()
        val bravoMatches = candidates.filter {
            val low = it.lowercase()
            low.contains("bravo") || low.contains("brvo") || low.contains("br-vo")
        }
        return if (bravoMatches.size == 1) bravoMatches.first() else null
    }

    private fun cleanVersionName(tagName: String, releaseName: String): String {
        val candidate = tagName
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .replace(Regex("[._\\-]vc\\d+$", RegexOption.IGNORE_CASE), "")
            .trim()
        return candidate.ifBlank { releaseName.ifBlank { tagName } }.take(40)
    }

    private fun cleanReleaseNotes(rawBody: String): String {
        return rawBody
            .replace("\r\n", "\n")
            .lineSequence()
            .filterNot { METADATA_LINE_REGEX.matches(it) }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
            .take(6000)
    }
}
