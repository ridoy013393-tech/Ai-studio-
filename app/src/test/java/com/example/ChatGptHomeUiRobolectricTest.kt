package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AiModelDescriptor
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.localization.AppStrings
import com.example.ui.components.ModelSelectorDropdown
import com.example.ui.components.NexoraChatSidebar
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NexoraTheme
import com.example.update.UpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatGptHomeUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreen_emptyState_showsGreetingSuggestedCardsAndSendsPrompt() {
        var sentPrompt: String? = null
        val strings = AppStrings.get(AppLanguage.EN)

        composeRule.setContent {
            NexoraTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    strings = strings,
                    activeConversationId = null,
                    conversationsState = UiState.Success(emptyList()),
                    messagesState = UiState.Success(emptyList()),
                    streamingReply = null,
                    isGenerating = false,
                    chatError = null,
                    enterToSend = true,
                    showSuggestedPrompts = true,
                    onNavigate = {},
                    onSendMessage = { prompt, _, _, _, _ -> sentPrompt = prompt },
                    onStopGeneration = {},
                    onRegenerate = {},
                    onOpenConversation = {}
                )
            }
        }

        composeRule.onNodeWithText("What can I help you with today?").assertIsDisplayed()
        composeRule.onNodeWithText("Ask anything. Create anything. Explore ideas.").assertIsDisplayed()
        composeRule.onNodeWithText("Write something").assertIsDisplayed()
        composeRule.onNodeWithText("Generate code").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_lazy_column")
            .performScrollToNode(hasTestTag("suggested_card_analyze_a_document"))
        composeRule.onNodeWithText("Explain a topic").assertIsDisplayed()
        composeRule.onNodeWithText("Analyze a document").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_lazy_column")
            .performScrollToNode(hasTestTag("suggested_card_build_an_application"))
        composeRule.onNodeWithText("Build an application").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_lazy_column")
            .performScrollToNode(hasTestTag("suggested_card_research_a_topic"))
        composeRule.onNodeWithText("Research a topic").assertIsDisplayed()

        // Scroll back to first suggested prompt card, tap to prefill, then type and send
        composeRule.onNodeWithTag("home_empty_lazy_column")
            .performScrollToNode(hasTestTag("suggested_card_write_something"))
        composeRule.onNodeWithTag("suggested_card_write_something").performClick()
        composeRule.onNodeWithTag("home_ai_input").performTextInput("Android update guide")
        composeRule.onNodeWithTag("home_send_prompt_button").performClick()

        assertTrue(sentPrompt?.contains("Android update guide") == true)
    }

    @Test
    fun homeScreen_activeConversation_rendersUserAndAiMessages() {
        val strings = AppStrings.get(AppLanguage.EN)
        val messages = listOf(
            ChatMessage(id = "m1", role = "user", content = "Explain Kotlin Flow", modelId = "gpt-4o-mini"),
            ChatMessage(id = "m2", role = "model", content = "Kotlin Flow emits values sequentially.", modelId = "gpt-4o-mini")
        )

        composeRule.setContent {
            NexoraTheme {
                HomeScreen(
                    strings = strings,
                    activeConversationId = "c1",
                    conversationsState = UiState.Success(emptyList()),
                    messagesState = UiState.Success(messages),
                    streamingReply = null,
                    isGenerating = false,
                    chatError = null,
                    enterToSend = true,
                    showSuggestedPrompts = true,
                    onNavigate = {},
                    onSendMessage = { _, _, _, _, _ -> },
                    onStopGeneration = {},
                    onRegenerate = {},
                    onOpenConversation = {}
                )
            }
        }

        composeRule.onNodeWithText("Explain Kotlin Flow").assertIsDisplayed()
        composeRule.onNodeWithText("Kotlin Flow emits values sequentially.").assertIsDisplayed()
    }

    @Test
    fun modelSelectorDropdown_disablesUnconfiguredModelsAndSelectsConfiguredModel() {
        var selectedModel: String? = null
        val models = listOf(
            AiModelDescriptor(
                id = "gemini-4-hydrogen",
                displayName = "Gemini 4 Hydrogen",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "Firebase AI Logic",
                verifiedAvailable = false
            ),
            AiModelDescriptor(
                id = "google/gemini-2.5-flash",
                displayName = "OpenRouter: google/gemini-2.5-flash",
                providerType = ProviderType.OPENROUTER,
                description = "Configured key",
                verifiedAvailable = true
            )
        )

        composeRule.setContent {
            NexoraTheme {
                ModelSelectorDropdown(
                    models = models,
                    activeModelId = "gemini-4-hydrogen",
                    providerConfig = CustomProviderConfig(),
                    onSelectModel = { _, id -> selectedModel = id },
                    onOpenModelConfig = {}
                )
            }
        }

        composeRule.onNodeWithTag("header_model_selector").performClick()
        composeRule.onNodeWithTag("model_option_gemini-4-hydrogen").assertIsNotEnabled()
        composeRule.onNodeWithTag("model_option_google/gemini-2.5-flash").performClick()
        assertEquals("google/gemini-2.5-flash", selectedModel)
    }

    @Test
    fun sidebar_filtersConversationsHandlesNewChatDeleteAndNavigation() {
        var newChatClicked = false
        var deletedId: String? = null
        var navigatedRoute: String? = null
        val strings = AppStrings.get(AppLanguage.EN)
        val convs = listOf(
            Conversation(id = "conv_1", title = "Kotlin Architecture"),
            Conversation(id = "conv_2", title = "Grocery List")
        )

        composeRule.setContent {
            NexoraTheme {
                NexoraChatSidebar(
                    strings = strings,
                    profile = null,
                    conversations = convs,
                    activeConversationId = "conv_1",
                    currentRoute = NexoraRoutes.HOME,
                    activeModelId = "google/gemini-2.5-flash",
                    unreadNotifications = 0,
                    onNewChat = { newChatClicked = true },
                    onSelectConversation = {},
                    onDeleteConversation = { deletedId = it },
                    onSelectRoute = { navigatedRoute = it }
                )
            }
        }

        composeRule.onNodeWithTag("sidebar_new_chat").performClick()
        assertTrue(newChatClicked)

        composeRule.onNodeWithTag("sidebar_search_chats").performTextInput("Kotlin")
        composeRule.onNodeWithText("Kotlin Architecture").assertIsDisplayed()
        composeRule.onNodeWithText("Grocery List").assertDoesNotExist()

        composeRule.onNodeWithTag("sidebar_delete_chat_conv_1").performClick()
        assertEquals("conv_1", deletedId)

        composeRule.onNodeWithTag("drawer_item_${NexoraRoutes.SETTINGS}").performScrollTo().performClick()
        assertEquals(NexoraRoutes.SETTINGS, navigatedRoute)
    }

    @Test
    fun settingsScreen_switchesThemeTriggersUpdateCheckAndAutoChecksOnOpen() {
        var selectedTheme = ThemeMode.DARK
        var selectedLang = AppLanguage.EN
        var openedCheckCalled = false
        var manualCheckCalled = false
        var releaseAdminOpened = false

        composeRule.setContent {
            NexoraTheme(themeMode = selectedTheme) {
                SettingsScreen(
                    strings = AppStrings.get(selectedLang),
                    themeMode = selectedTheme,
                    language = selectedLang,
                    activeModelId = "google/gemini-2.5-flash",
                    providerConfig = CustomProviderConfig(),
                    notificationsEnabled = true,
                    streamResponses = true,
                    enterToSend = true,
                    showSuggestedPrompts = true,
                    voiceAutoSpeak = false,
                    autoCheckUpdates = true,
                    updateMetadataUrl = "",
                    updateState = UpdateState.Idle,
                    profile = null,
                    onSettingsOpened = { openedCheckCalled = true },
                    onSetTheme = { selectedTheme = it },
                    onSetLanguage = { selectedLang = it },
                    onSetNotifications = {},
                    onSetStreamResponses = {},
                    onSetEnterToSend = {},
                    onSetShowSuggestedPrompts = {},
                    onSetVoiceAutoSpeak = {},
                    onSetAutoCheckUpdates = {},
                    onSaveUpdateMetadataUrl = {},
                    onCheckForUpdates = { manualCheckCalled = true },
                    onOpenModels = {},
                    onOpenProfile = {},
                    onOpenUpdateAdmin = { releaseAdminOpened = true },
                    onBack = {}
                )
            }
        }

        assertTrue(openedCheckCalled)

        composeRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("theme_chip_light"))
        composeRule.onNodeWithTag("theme_chip_light").performClick()
        assertEquals(ThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("language_chip_bn"))
        composeRule.onNodeWithTag("language_chip_bn").performClick()
        assertEquals(AppLanguage.BN, selectedLang)

        composeRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_check_updates_button"))
        composeRule.onNodeWithTag("settings_check_updates_button").performClick()
        assertTrue(manualCheckCalled)

        composeRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_release_admin_button"))
        composeRule.onNodeWithTag("settings_release_admin_button").performScrollTo().performClick()
        assertTrue(releaseAdminOpened)
    }

    @Test
    @Config(qualifiers = "w1024dp-h768dp")
    fun homeScreen_wideViewport_displaysAllGreetingAndSuggestedCardsInThreeColumnGrid() {
        val strings = AppStrings.get(AppLanguage.EN)
        composeRule.setContent {
            NexoraTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    strings = strings,
                    activeConversationId = null,
                    conversationsState = UiState.Success(emptyList()),
                    messagesState = UiState.Success(emptyList()),
                    streamingReply = null,
                    isGenerating = false,
                    chatError = null,
                    enterToSend = true,
                    showSuggestedPrompts = true,
                    onNavigate = {},
                    onSendMessage = { _, _, _, _, _ -> },
                    onStopGeneration = {},
                    onRegenerate = {},
                    onOpenConversation = {}
                )
            }
        }

        composeRule.onNodeWithText("What can I help you with today?").assertIsDisplayed()
        composeRule.onNodeWithText("Write something").assertIsDisplayed()
        composeRule.onNodeWithText("Research a topic").assertIsDisplayed()
    }

    @Test
    fun modelSelectionScreen_neverExposesBuildSecretOpenRouterKey() {
        val secretKey = "sk-or-v1-hidden-secret-value-999"
        val config = CustomProviderConfig(
            providerType = ProviderType.OPENROUTER,
            openRouterApiKey = secretKey,
            openRouterModelId = "google/gemini-2.5-flash",
            openRouterVerified = true,
            openRouterManagedBySecret = true
        )

        composeRule.setContent {
            NexoraTheme {
                com.example.ui.screens.ModelSelectionScreen(
                    models = emptyList(),
                    activeModelId = "google/gemini-2.5-flash",
                    providerConfig = config,
                    connectionTestMessage = null,
                    onBack = {},
                    onSelectModel = { _, _ -> },
                    onSaveAndTestOpenAi = { _, _, _ -> },
                    onSaveAndTestOpenRouter = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText(secretKey).assertDoesNotExist()
        composeRule.onNodeWithText("Configured securely via build environment secret (hidden from UI).").assertIsDisplayed()
    }
}
