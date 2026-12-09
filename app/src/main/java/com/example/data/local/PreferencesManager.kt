package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.update.UpdateVerifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_prefs")

private const val OPENROUTER_KEY_PLACEHOLDER = "MY_OPENROUTER_API_KEY"
private const val CURRENT_PREFS_SCHEMA_VERSION = 2

class PreferencesManager(context: Context) {
    private val dataStore = context.applicationContext.nexoraDataStore

    private fun secretOpenRouterKey(): String {
        val raw = BuildConfig.OPENROUTER_API_KEY.trim()
        return if (raw.isNotBlank() && raw != OPENROUTER_KEY_PLACEHOLDER) raw else ""
    }

    private fun defaultUpdateMetadataUrl(): String {
        val raw = runCatching { BuildConfig.UPDATE_METADATA_URL }.getOrDefault("").trim()
        return if (UpdateVerifier.isValidHttpsUrl(raw)) raw else ""
    }

    private object Keys {
        val PREFS_SCHEMA_VERSION = intPreferencesKey("prefs_schema_version")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        val OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val OPENAI_MODEL_ID = stringPreferencesKey("openai_model_id")
        val OPENAI_VERIFIED = booleanPreferencesKey("openai_verified")
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OPENROUTER_MODEL_ID = stringPreferencesKey("openrouter_model_id")
        val OPENROUTER_VERIFIED = booleanPreferencesKey("openrouter_verified")
        val BUILD_SERVER_URL = stringPreferencesKey("external_build_server_url")

        // Chat & Voice preferences
        val STREAM_RESPONSES = booleanPreferencesKey("stream_responses")
        val ENTER_TO_SEND = booleanPreferencesKey("enter_to_send")
        val SHOW_SUGGESTED_PROMPTS = booleanPreferencesKey("show_suggested_prompts")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")

        // Update management preferences
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val UPDATE_METADATA_URL = stringPreferencesKey("update_metadata_url")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
    }

    suspend fun migratePreferencesIfNeeded() {
        dataStore.edit { prefs ->
            val current = prefs[Keys.PREFS_SCHEMA_VERSION] ?: 1
            if (current < CURRENT_PREFS_SCHEMA_VERSION) {
                prefs[Keys.PREFS_SCHEMA_VERSION] = CURRENT_PREFS_SCHEMA_VERSION
            }
        }
    }

    val themeModeFlow: Flow<ThemeMode> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        enumValues<ThemeMode>().firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    val languageFlow: Flow<AppLanguage> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.name
        enumValues<AppLanguage>().firstOrNull { it.name == raw } ?: AppLanguage.EN
    }

    val activeModelIdFlow: Flow<String> = dataStore.data.map { prefs ->
        val savedModel = prefs[Keys.ACTIVE_MODEL_ID]
        if (!savedModel.isNullOrBlank()) {
            savedModel
        } else {
            val hasOpenRouter = !prefs[Keys.OPENROUTER_API_KEY].isNullOrBlank() || secretOpenRouterKey().isNotBlank()
            if (hasOpenRouter) {
                prefs[Keys.OPENROUTER_MODEL_ID] ?: "google/gemini-2.5-flash"
            } else {
                "gemini-4-hydrogen"
            }
        }
    }

    val providerConfigFlow: Flow<CustomProviderConfig> = dataStore.data.map { prefs ->
        val storedOpenRouterKey = prefs[Keys.OPENROUTER_API_KEY].orEmpty().trim()
        val secretFallbackKey = secretOpenRouterKey()
        val effectiveOpenRouterKey = storedOpenRouterKey.ifBlank { secretFallbackKey }
        val effectiveOpenRouterVerified = when {
            storedOpenRouterKey.isNotBlank() -> prefs[Keys.OPENROUTER_VERIFIED] ?: false
            secretFallbackKey.isNotBlank() -> prefs[Keys.OPENROUTER_VERIFIED] ?: true
            else -> false
        }
        val rawProvider = prefs[Keys.ACTIVE_PROVIDER]
        val provider = enumValues<ProviderType>().firstOrNull { it.name == rawProvider }
            ?: if (effectiveOpenRouterKey.isNotBlank()) ProviderType.OPENROUTER else ProviderType.FIREBASE_AI_LOGIC

        CustomProviderConfig(
            providerType = provider,
            openAiBaseUrl = prefs[Keys.OPENAI_BASE_URL] ?: "https://api.openai.com/v1",
            openAiApiKey = prefs[Keys.OPENAI_API_KEY] ?: "",
            openAiModelId = prefs[Keys.OPENAI_MODEL_ID] ?: "gpt-4o-mini",
            openAiVerified = prefs[Keys.OPENAI_VERIFIED] ?: false,
            openRouterApiKey = effectiveOpenRouterKey,
            openRouterModelId = prefs[Keys.OPENROUTER_MODEL_ID] ?: "google/gemini-2.5-flash",
            openRouterVerified = effectiveOpenRouterVerified,
            openRouterManagedBySecret = storedOpenRouterKey.isBlank() && secretFallbackKey.isNotBlank(),
            externalBuildServerUrl = prefs[Keys.BUILD_SERVER_URL] ?: ""
        )
    }

    val streamResponsesFlow: Flow<Boolean> = dataStore.data.map { it[Keys.STREAM_RESPONSES] ?: true }
    val enterToSendFlow: Flow<Boolean> = dataStore.data.map { it[Keys.ENTER_TO_SEND] ?: true }
    val showSuggestedPromptsFlow: Flow<Boolean> = dataStore.data.map { it[Keys.SHOW_SUGGESTED_PROMPTS] ?: true }
    val voiceAutoSpeakFlow: Flow<Boolean> = dataStore.data.map { it[Keys.VOICE_AUTO_SPEAK] ?: false }
    val autoCheckUpdatesFlow: Flow<Boolean> = dataStore.data.map { it[Keys.AUTO_CHECK_UPDATES] ?: true }

    val updateMetadataUrlFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.UPDATE_METADATA_URL]?.trim()?.takeIf { it.isNotBlank() } ?: defaultUpdateMetadataUrl()
    }

    val lastUpdateCheckMsFlow: Flow<Long> = dataStore.data.map { it[Keys.LAST_UPDATE_CHECK_MS] ?: 0L }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setActiveProviderAndModel(providerType: ProviderType, modelId: String) {
        dataStore.edit {
            it[Keys.ACTIVE_PROVIDER] = providerType.name
            it[Keys.ACTIVE_MODEL_ID] = modelId
        }
    }

    suspend fun saveOpenAiConfig(baseUrl: String, apiKey: String, modelId: String, verified: Boolean) {
        dataStore.edit {
            it[Keys.OPENAI_BASE_URL] = baseUrl.trim()
            it[Keys.OPENAI_API_KEY] = apiKey.trim()
            it[Keys.OPENAI_MODEL_ID] = modelId.trim()
            it[Keys.OPENAI_VERIFIED] = verified
        }
    }

    suspend fun saveOpenRouterConfig(apiKey: String, modelId: String, verified: Boolean) {
        dataStore.edit {
            it[Keys.OPENROUTER_API_KEY] = apiKey.trim()
            it[Keys.OPENROUTER_MODEL_ID] = modelId.trim()
            it[Keys.OPENROUTER_VERIFIED] = verified
        }
    }

    suspend fun saveBuildServerUrl(url: String) {
        dataStore.edit { it[Keys.BUILD_SERVER_URL] = url.trim() }
    }

    suspend fun setStreamResponses(enabled: Boolean) {
        dataStore.edit { it[Keys.STREAM_RESPONSES] = enabled }
    }

    suspend fun setEnterToSend(enabled: Boolean) {
        dataStore.edit { it[Keys.ENTER_TO_SEND] = enabled }
    }

    suspend fun setShowSuggestedPrompts(enabled: Boolean) {
        dataStore.edit { it[Keys.SHOW_SUGGESTED_PROMPTS] = enabled }
    }

    suspend fun setVoiceAutoSpeak(enabled: Boolean) {
        dataStore.edit { it[Keys.VOICE_AUTO_SPEAK] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun saveUpdateMetadataUrl(url: String) {
        dataStore.edit { it[Keys.UPDATE_METADATA_URL] = url.trim() }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs }
    }

    suspend fun clearSensitiveKeys() {
        dataStore.edit {
            it.remove(Keys.OPENAI_API_KEY)
            it.remove(Keys.OPENROUTER_API_KEY)
            it[Keys.OPENAI_VERIFIED] = false
            it[Keys.OPENROUTER_VERIFIED] = false
            it[Keys.ACTIVE_PROVIDER] = ProviderType.FIREBASE_AI_LOGIC.name
            it[Keys.ACTIVE_MODEL_ID] = "gemini-4-hydrogen"
        }
    }
}
