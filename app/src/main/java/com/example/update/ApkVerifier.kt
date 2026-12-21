package com.example.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object ApkVerifier {

    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun hasZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4) return false
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 && header.contentEquals(ZIP_MAGIC)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        currentVersionCode: Int,
        expectedVersionCode: Int,
        expectedSha256: String? = null,
    ): ApkVerificationResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkVerificationResult(false, "Downloaded update file is missing or empty.")
        }
        if (!hasZipHeader(apkFile)) {
            return ApkVerificationResult(false, "Downloaded file is not a valid APK package.")
        }
        if (!expectedSha256.isNullOrBlank()) {
            val actualHash = try {
                computeSha256Hex(apkFile)
            } catch (_: Exception) {
                return ApkVerificationResult(false, "Could not verify file integrity checksum.")
            }
            if (!actualHash.equals(expectedSha256.trim(), ignoreCase = true)) {
                return ApkVerificationResult(false, "Downloaded APK failed integrity check (SHA-256 mismatch).")
            }
        }

        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: return ApkVerificationResult(false, "The downloaded file could not be parsed as an Android APK.")

        val expectedPackage = context.packageName
        if (archiveInfo.packageName != expectedPackage) {
            return ApkVerificationResult(
                false,
                "Update rejected: package name does not match BR@VO.",
                packageName = archiveInfo.packageName,
            )
        }

        val archiveVersionCode = extractLongVersionCode(archiveInfo)
        if (archiveVersionCode <= currentVersionCode.toLong()) {
            return ApkVerificationResult(
                false,
                "Update rejected: downloaded version is not newer than your installed version.",
                packageName = archiveInfo.packageName,
                versionCode = archiveVersionCode,
                versionName = archiveInfo.versionName,
            )
        }
        if (expectedVersionCode > 0 && archiveVersionCode < expectedVersionCode.toLong()) {
            return ApkVerificationResult(
                false,
                "Update rejected: APK version does not match release metadata.",
                packageName = archiveInfo.packageName,
                versionCode = archiveVersionCode,
                versionName = archiveInfo.versionName,
            )
        }

        val installedCerts = getInstalledSigningFingerprints(pm, expectedPackage)
        val archiveCerts = getArchiveSigningFingerprints(archiveInfo)
        if (installedCerts.isEmpty() || archiveCerts.isEmpty()) {
            return ApkVerificationResult(
                false,
                "Update rejected: unable to verify signing certificate.",
                packageName = archiveInfo.packageName,
                versionCode = archiveVersionCode,
                versionName = archiveInfo.versionName,
            )
        }
        if (installedCerts.intersect(archiveCerts).isEmpty()) {
            return ApkVerificationResult(
                false,
                "Update rejected: signing certificate does not match your installed BR@VO app.",
                packageName = archiveInfo.packageName,
                versionCode = archiveVersionCode,
                versionName = archiveInfo.versionName,
            )
        }

        return ApkVerificationResult(
            isValid = true,
            packageName = archiveInfo.packageName,
            versionCode = archiveVersionCode,
            versionName = archiveInfo.versionName,
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(pm: PackageManager, apkPath: String): PackageInfo? {
        return try {
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            pm.getPackageArchiveInfo(apkPath, flags)
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledSigningFingerprints(pm: PackageManager, packageName: String): Set<String> {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
            getArchiveSigningFingerprints(info)
        } catch (_: Exception) {
            emptySet()
        }
    }

    @Suppress("DEPRECATION")
    private fun getArchiveSigningFingerprints(info: PackageInfo): Set<String> {
        val rawSignatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            info.signatures
        } ?: return emptySet()

        return rawSignatures.mapNotNull { sig ->
            try {
                val md = MessageDigest.getInstance("SHA-256")
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                null
            }
        }.toSet()
    }

    @Suppress("DEPRECATION")
    private fun extractLongVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }
}
