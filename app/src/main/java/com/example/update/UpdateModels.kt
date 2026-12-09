package com.example.update

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class AppReleaseMetadata(
    val versionName: String = "",
    val versionCode: Long = 0L,
    val minimumSupportedVersionCode: Long = 1L,
    val mandatory: Boolean = false,
    val releaseDate: String = "",
    val releaseNotes: List<String> = emptyList(),
    val description: String = "",
    val downloadUrl: String = "",
    val sha256: String = "",
    val fileSizeBytes: Long = 0L,
    val expectedPackageName: String = "",
    val expectedSigningSha256: String = "",
    val enabled: Boolean = true,
    val playStoreUrl: String = ""
)

enum class UpdateDecision {
    NO_UPDATE,
    OPTIONAL_UPDATE,
    MANDATORY_UPDATE
}

sealed interface ApkCompatibilityResult {
    data class Compatible(
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val signingSha256: String?
    ) : ApkCompatibilityResult

    data class Incompatible(val reason: String) : ApkCompatibilityResult
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Long,
        val checkedAtMs: Long,
        val sourceLabel: String
    ) : UpdateState

    data class Available(
        val currentVersionName: String,
        val currentVersionCode: Long,
        val release: AppReleaseMetadata,
        val isMandatory: Boolean,
        val isPlayStoreManaged: Boolean = false
    ) : UpdateState

    data class Downloading(
        val release: AppReleaseMetadata,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progress: Float
    ) : UpdateState

    data class Verifying(
        val release: AppReleaseMetadata,
        val stage: String
    ) : UpdateState

    data class PermissionRequired(
        val release: AppReleaseMetadata,
        val apkFilePath: String,
        val verifiedSha256: String
    ) : UpdateState

    data class InstallingPendingConfirmation(
        val release: AppReleaseMetadata,
        val statusMessage: String
    ) : UpdateState

    data class InstallSucceeded(
        val release: AppReleaseMetadata
    ) : UpdateState

    data class Failed(
        val message: String,
        val canRetry: Boolean,
        val release: AppReleaseMetadata? = null,
        val isMandatory: Boolean = false
    ) : UpdateState
}
