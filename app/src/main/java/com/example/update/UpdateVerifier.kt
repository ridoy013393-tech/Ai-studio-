package com.example.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

object UpdateVerifier {
    private val SHA256_REGEX = Regex("^[a-fA-F0-9]{64}$")
    private val PLACEHOLDER_MARKERS = listOf(
        "CONFIGURE_REAL",
        "example.invalid",
        "example.com/placeholder",
        "YOUR_APK",
        "PLACEHOLDER"
    )

    fun isValidHttpsUrl(url: String): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://", ignoreCase = true)) return false
        if (clean.length <= "https://".length + 3) return false
        if (PLACEHOLDER_MARKERS.any { clean.contains(it, ignoreCase = true) }) return false
        return runCatching {
            val uri = java.net.URI(clean)
            !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isValidSha256Hex(sha256: String): Boolean {
        val clean = sha256.trim()
        if (PLACEHOLDER_MARKERS.any { clean.contains(it, ignoreCase = true) }) return false
        return SHA256_REGEX.matches(clean)
    }

    fun parseReleaseMetadataJson(jsonStr: String): Result<AppReleaseMetadata> {
        return runCatching {
            val obj = JSONObject(jsonStr)
            val versionName = obj.optString("versionName", "").trim()
            val versionCode = obj.optLong("versionCode", 0L)
            val minSupported = obj.optLong("minimumSupportedVersionCode", 1L).coerceAtLeast(1L)
            val mandatory = obj.optBoolean("mandatory", false)
            val releaseDate = obj.optString("releaseDate", "").trim()
            val description = obj.optString("description", "").trim()
            val downloadUrl = obj.optString("downloadUrl", "").trim()
            val sha256 = obj.optString("sha256", "").trim().lowercase()
            val fileSizeBytes = obj.optLong("fileSizeBytes", 0L).coerceAtLeast(0L)
            val expectedPkg = obj.optString("expectedPackageName", "").trim()
            val expectedSign = obj.optString("expectedSigningSha256", "").trim().lowercase()
            val enabled = obj.optBoolean("enabled", true)
            val playStoreUrl = obj.optString("playStoreUrl", "").trim()

            require(versionName.isNotBlank()) { "Metadata missing versionName." }
            require(versionCode > 0L) { "Metadata missing positive versionCode." }

            val notesArr = obj.optJSONArray("releaseNotes") ?: JSONArray()
            val notes = buildList {
                for (i in 0 until notesArr.length()) {
                    val item = notesArr.optString(i, "").trim()
                    if (item.isNotEmpty()) add(item)
                }
            }

            AppReleaseMetadata(
                versionName = versionName,
                versionCode = versionCode,
                minimumSupportedVersionCode = minSupported,
                mandatory = mandatory,
                releaseDate = releaseDate,
                releaseNotes = notes,
                description = description,
                downloadUrl = downloadUrl,
                sha256 = sha256,
                fileSizeBytes = fileSizeBytes,
                expectedPackageName = expectedPkg,
                expectedSigningSha256 = expectedSign,
                enabled = enabled,
                playStoreUrl = playStoreUrl
            )
        }
    }

    fun toReleaseMetadataJson(meta: AppReleaseMetadata): String {
        val obj = JSONObject().apply {
            put("versionName", meta.versionName.trim())
            put("versionCode", meta.versionCode)
            put("minimumSupportedVersionCode", meta.minimumSupportedVersionCode.coerceAtLeast(1L))
            put("mandatory", meta.mandatory)
            if (meta.releaseDate.isNotBlank()) put("releaseDate", meta.releaseDate.trim())
            if (meta.description.isNotBlank()) put("description", meta.description.trim())
            put("releaseNotes", JSONArray(meta.releaseNotes))
            put("downloadUrl", meta.downloadUrl.trim())
            put("sha256", meta.sha256.trim().lowercase())
            if (meta.fileSizeBytes > 0L) put("fileSizeBytes", meta.fileSizeBytes)
            if (meta.expectedPackageName.isNotBlank()) put("expectedPackageName", meta.expectedPackageName.trim())
            if (meta.expectedSigningSha256.isNotBlank()) put("expectedSigningSha256", meta.expectedSigningSha256.trim().lowercase())
            put("enabled", meta.enabled)
            if (meta.playStoreUrl.isNotBlank()) put("playStoreUrl", meta.playStoreUrl.trim())
        }
        return obj.toString(2)
    }

    fun evaluateUpdate(currentVersionCode: Long, release: AppReleaseMetadata): UpdateDecision {
        if (!release.enabled || release.versionCode <= currentVersionCode) {
            return UpdateDecision.NO_UPDATE
        }
        val mandatoryByMinVersion = currentVersionCode < release.minimumSupportedVersionCode
        return if (release.mandatory || mandatoryByMinVersion) {
            UpdateDecision.MANDATORY_UPDATE
        } else {
            UpdateDecision.OPTIONAL_UPDATE
        }
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        FileInputStream(file).use { fis ->
            while (true) {
                val read = fis.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyChecksum(actualSha256: String, expectedSha256: String): Boolean {
        if (!isValidSha256Hex(expectedSha256)) return false
        if (!isValidSha256Hex(actualSha256)) return false
        return actualSha256.trim().equals(expectedSha256.trim(), ignoreCase = true)
    }

    @Suppress("DEPRECATION")
    fun getInstalledSigningCertSha256(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val pkgName = context.packageName
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            }
            extractFirstSignatureSha256(info)
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    fun extractFirstSignatureSha256(packageInfo: PackageInfo): String? {
        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                ?: packageInfo.signatures?.firstOrNull()?.toByteArray()
        } else {
            packageInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        val digest = MessageDigest.getInstance("SHA-256").digest(sigBytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    fun verifyApkPackageCompatibility(
        context: Context,
        apkFile: File,
        currentPackageName: String = context.packageName,
        currentVersionCode: Long
    ): ApkCompatibilityResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkCompatibilityResult.Incompatible("Downloaded APK file is missing or empty.")
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull() ?: return ApkCompatibilityResult.Incompatible("File is not a valid Android APK archive.")

        val pkg = archiveInfo.packageName.orEmpty()
        if (pkg != currentPackageName) {
            return ApkCompatibilityResult.Incompatible(
                "Incompatible package name ($pkg). Update must match $currentPackageName."
            )
        }

        val apkVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        if (apkVersionCode <= currentVersionCode) {
            return ApkCompatibilityResult.Incompatible(
                "APK versionCode ($apkVersionCode) is not newer than installed ($currentVersionCode)."
            )
        }

        val installedSig = getInstalledSigningCertSha256(context)
        val archiveSig = extractFirstSignatureSha256(archiveInfo)
        if (installedSig != null && archiveSig != null && !installedSig.equals(archiveSig, ignoreCase = true)) {
            return ApkCompatibilityResult.Incompatible(
                "Signing certificate mismatch. Update APK must use the same signing key so user data stays intact."
            )
        }

        return ApkCompatibilityResult.Compatible(
            packageName = pkg,
            versionName = archiveInfo.versionName ?: "",
            versionCode = apkVersionCode,
            signingSha256 = archiveSig
        )
    }

    fun isInstalledFromPlayStore(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
            installer == "com.android.vending"
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "Size unknown"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) "%.1f MB".format(mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
}
