package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_prefs")

private const val OPENROUTER_KEY_PLACEHOLDER = "MY_OPENROUTER_API_KEY"

class PreferencesManager(context: Context) {
    private val dataStore = context.applicationContext.nexoraDataStore

    private fun secretOpenRouterKey(): String {
        val raw = BuildConfig.OPENROUTER_API_KEY.trim()
        return if (raw.isNotBlank() && raw != OPENROUTER_KEY_PLACEHOLDER) raw else ""
    }

    private object Keys {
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
            externalBuildServerUrl = prefs[Keys.BUILD_SERVER_URL] ?: ""
        )
    }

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
