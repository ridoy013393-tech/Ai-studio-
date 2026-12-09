package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesManager
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.ui.screens.UpdateDialog
import com.example.ui.theme.NexoraTheme
import com.example.update.ApkCompatibilityResult
import com.example.update.AppReleaseMetadata
import com.example.update.UpdateDecision
import com.example.update.UpdateState
import com.example.update.UpdateVerifier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateSystemUnitAndRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val validSha = "a".repeat(64)

    @Test
    fun evaluateUpdate_handlesNoUpdateOptionalMandatoryAndDisabled() {
        val sameVersion = AppReleaseMetadata(
            versionName = "1.0",
            versionCode = 1L,
            minimumSupportedVersionCode = 1L,
            mandatory = false,
            enabled = true
        )
        assertEquals(UpdateDecision.NO_UPDATE, UpdateVerifier.evaluateUpdate(1L, sameVersion))

        val optionalNewer = sameVersion.copy(versionName = "1.1", versionCode = 2L)
        assertEquals(UpdateDecision.OPTIONAL_UPDATE, UpdateVerifier.evaluateUpdate(1L, optionalNewer))

        val explicitMandatory = optionalNewer.copy(mandatory = true)
        assertEquals(UpdateDecision.MANDATORY_UPDATE, UpdateVerifier.evaluateUpdate(1L, explicitMandatory))

        val mandatoryByMinSupported = optionalNewer.copy(versionCode = 4L, minimumSupportedVersionCode = 3L)
        assertEquals(UpdateDecision.MANDATORY_UPDATE, UpdateVerifier.evaluateUpdate(2L, mandatoryByMinSupported))

        val disabledRelease = optionalNewer.copy(enabled = false)
        assertEquals(UpdateDecision.NO_UPDATE, UpdateVerifier.evaluateUpdate(1L, disabledRelease))
    }

    @Test
    fun releaseMetadataJson_roundTripAndValidation() {
        val sample = AppReleaseMetadata(
            versionName = "2.1.0",
            versionCode = 12L,
            minimumSupportedVersionCode = 8L,
            mandatory = true,
            releaseDate = "2026-12-09",
            releaseNotes = listOf("New ChatGPT-style UI", "Faster streaming"),
            description = "Major interface upgrade",
            downloadUrl = "https://releases.nexora.example/nexora-v2.1.apk",
            sha256 = validSha,
            fileSizeBytes = 14_500_000L,
            expectedPackageName = "com.aistudio.nexoraai.vxrkqm",
            enabled = true
        )

        val json = UpdateVerifier.toReleaseMetadataJson(sample)
        val parsed = UpdateVerifier.parseReleaseMetadataJson(json).getOrThrow()

        assertEquals("2.1.0", parsed.versionName)
        assertEquals(12L, parsed.versionCode)
        assertEquals(8L, parsed.minimumSupportedVersionCode)
        assertTrue(parsed.mandatory)
        assertEquals(2, parsed.releaseNotes.size)
        assertEquals(validSha, parsed.sha256)

        assertFalse(UpdateVerifier.isValidHttpsUrl("http://insecure.example/app.apk"))
        assertFalse(UpdateVerifier.isValidHttpsUrl("CONFIGURE_REAL_HTTPS_UPDATE_METADATA_URL"))
        assertTrue(UpdateVerifier.isValidHttpsUrl("https://releases.nexora.example/update.json"))
        assertFalse(UpdateVerifier.isValidSha256Hex("short_hex"))
        assertTrue(UpdateVerifier.isValidSha256Hex(validSha))
    }

    @Test
    fun checksumAndApkCompatibility_rejectTamperedOrInvalidFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("nexora_test_", ".apk", context.cacheDir)
        try {
            val payload = "tampered-not-a-real-apk-binary".toByteArray()
            tempFile.writeBytes(payload)

            val expectedDigest = MessageDigest.getInstance("SHA-256")
                .digest(payload)
                .joinToString("") { "%02x".format(it) }

            val actualDigest = UpdateVerifier.computeFileSha256(tempFile)
            assertEquals(expectedDigest, actualDigest)
            assertTrue(UpdateVerifier.verifyChecksum(actualDigest, expectedDigest))
            assertFalse(UpdateVerifier.verifyChecksum(actualDigest, "b".repeat(64)))

            val compat = UpdateVerifier.verifyApkPackageCompatibility(
                context = context,
                apkFile = tempFile,
                currentPackageName = context.packageName,
                currentVersionCode = 1L
            )
            assertTrue(compat is ApkCompatibilityResult.Incompatible)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun preferencesMigration_preservesExistingUserDataAndSettings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
        prefs.setThemeMode(ThemeMode.LIGHT)
        prefs.setLanguage(AppLanguage.BN)
        prefs.saveOpenRouterConfig("sk-or-v1-test-key", "openai/gpt-4o-mini", verified = true)

        prefs.migratePreferencesIfNeeded()

        assertEquals(ThemeMode.LIGHT, prefs.themeModeFlow.first())
        assertEquals(AppLanguage.BN, prefs.languageFlow.first())
        val config = prefs.providerConfigFlow.first()
        assertEquals("sk-or-v1-test-key", config.openRouterApiKey)
        assertEquals("openai/gpt-4o-mini", config.openRouterModelId)
        assertTrue(config.openRouterVerified)
    }

    @Test
    fun updateDialog_optionalUpdate_showsLaterAndUpdateNowButtons() {
        var started = false
        var dismissed = false
        val release = AppReleaseMetadata(
            versionName = "1.2.0",
            versionCode = 2L,
            releaseDate = "2026-12-09",
            description = "Chat UI upgrade and bug fixes.",
            releaseNotes = listOf("Added ChatGPT-style workspace", "Faster Markdown rendering"),
            downloadUrl = "https://releases.nexora.example/nexora.apk",
            sha256 = validSha,
            fileSizeBytes = 12_000_000L
        )

        composeRule.setContent {
            NexoraTheme {
                UpdateDialog(
                    visible = true,
                    updateState = UpdateState.Available("1.0", 1L, release, isMandatory = false),
                    onStartUpdate = { _, _ -> started = true },
                    onCancelDownload = { _, _ -> },
                    onOpenPermissionSettings = {},
                    onRetryAfterPermission = { _, _, _ -> },
                    onRetryCheck = {},
                    onDismissOptional = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("Update Available").assertIsDisplayed()
        composeRule.onNodeWithTag("update_later_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_now_button").assertIsDisplayed()

        composeRule.onNodeWithTag("update_later_button").performClick()
        assertTrue(dismissed)

        composeRule.onNodeWithTag("update_now_button").performClick()
        assertTrue(started)
    }

    @Test
    fun updateDialog_mandatoryUpdate_hidesLaterButtonAndShowsBanner() {
        val release = AppReleaseMetadata(
            versionName = "2.0.0",
            versionCode = 5L,
            mandatory = true,
            description = "Required security release.",
            downloadUrl = "https://releases.nexora.example/nexora-2.apk",
            sha256 = validSha
        )

        composeRule.setContent {
            NexoraTheme {
                UpdateDialog(
                    visible = true,
                    updateState = UpdateState.Available("1.0", 1L, release, isMandatory = true),
                    onStartUpdate = { _, _ -> },
                    onCancelDownload = { _, _ -> },
                    onOpenPermissionSettings = {},
                    onRetryAfterPermission = { _, _, _ -> },
                    onRetryCheck = {},
                    onDismissOptional = {}
                )
            }
        }

        composeRule.onNodeWithTag("update_mandatory_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("update_now_button").assertIsDisplayed()
        composeRule.onNodeWithTag("update_later_button").assertDoesNotExist()
    }

    @Test
    fun updateDialog_downloadingState_showsProgressAndSupportsCancel() {
        var cancelled = false
        val release = AppReleaseMetadata(
            versionName = "1.3.0",
            versionCode = 3L,
            downloadUrl = "https://releases.nexora.example/nexora-1.3.apk",
            sha256 = validSha,
            fileSizeBytes = 10_000_000L
        )

        composeRule.setContent {
            NexoraTheme {
                UpdateDialog(
                    visible = true,
                    updateState = UpdateState.Downloading(release, 4_500_000L, 10_000_000L, 0.45f),
                    onStartUpdate = { _, _ -> },
                    onCancelDownload = { _, _ -> cancelled = true },
                    onOpenPermissionSettings = {},
                    onRetryAfterPermission = { _, _, _ -> },
                    onRetryCheck = {},
                    onDismissOptional = {}
                )
            }
        }

        composeRule.onNodeWithText("Downloading v1.3.0").assertIsDisplayed()
        composeRule.onNodeWithTag("update_cancel_button").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun updateDialog_failedState_showsMessageAndSupportsRetry() {
        var retried = false
        val release = AppReleaseMetadata(
            versionName = "1.3.0",
            versionCode = 3L,
            downloadUrl = "https://releases.nexora.example/nexora-1.3.apk",
            sha256 = validSha,
            fileSizeBytes = 10_000_000L
        )

        composeRule.setContent {
            NexoraTheme {
                UpdateDialog(
                    visible = true,
                    updateState = UpdateState.Failed(
                        message = "Network timeout",
                        canRetry = true,
                        release = release,
                        isMandatory = false
                    ),
                    onStartUpdate = { _, _ -> retried = true },
                    onCancelDownload = { _, _ -> },
                    onOpenPermissionSettings = {},
                    onRetryAfterPermission = { _, _, _ -> },
                    onRetryCheck = {},
                    onDismissOptional = {}
                )
            }
        }

        composeRule.onNodeWithText("Network timeout").assertIsDisplayed()
        composeRule.onNodeWithTag("update_retry_button").performClick()
        assertTrue(retried)
    }
}
