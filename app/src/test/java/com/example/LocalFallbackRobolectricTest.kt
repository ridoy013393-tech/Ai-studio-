package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.AppLanguage
import com.example.data.model.ProjectType
import com.example.data.repository.NexoraRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.NexoraTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocalFallbackRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authScreen_withoutFirebaseConfig_showsLocalOpenRouterFallback() {
        var enteredLocalMode = false
        composeRule.setContent {
            NexoraTheme {
                AuthScreen(
                    isFirebaseReady = false,
                    onAuthSuccess = {},
                    onContinueLocalOpenRouter = { enteredLocalMode = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("local_openrouter_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("local_openrouter_button").performClick()
        assertTrue(enteredLocalMode)
    }

    @Test
    fun repository_withoutFirebase_worksInLocalOpenRouterMode() = runBlocking {
        val repo = NexoraRepository(db = null, auth = null)

        val convId = repo.createConversation(
            title = "Test Chat",
            modelId = "google/gemini-2.5-flash",
            providerName = "OpenRouter API",
            language = AppLanguage.EN
        ).getOrThrow()

        repo.appendMessage(convId, "user", "Hello OpenRouter", "google/gemini-2.5-flash").getOrThrow()
        val msgs = repo.observeMessages("local_openrouter_user", convId).first()
        assertEquals(1, msgs.size)
        assertEquals("Hello OpenRouter", msgs.first().content)

        val projId = repo.createProjectWithFiles(
            name = "Demo App",
            description = "Local workspace test",
            projectType = ProjectType.ANDROID_APP,
            framework = "Kotlin",
            files = listOf(Triple("MainActivity.kt", "kotlin", "fun main() {}"))
        ).getOrThrow()

        val files = repo.getProjectFilesOnce(projId).getOrThrow()
        assertEquals(1, files.size)
        assertEquals("MainActivity.kt", files.first().path)
    }
}
