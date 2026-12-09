package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode { DARK, LIGHT, SYSTEM }
enum class AppLanguage(val code: String, val displayName: String) {
    EN("en", "English"),
    BN("bn", "বাংলা")
}

enum class ProjectType(val label: String) {
    CODING_STUDIO("Coding Studio"),
    ANDROID_APP("Android App"),
    WEBSITE("Website"),
    DESKTOP_APP("Desktop Software"),
    AUTONOMOUS_AGENT("Autonomous Agent")
}

enum class ProjectStatus { ACTIVE, BUILDING, COMPLETED, ARCHIVED }
enum class NotificationCategory { SYSTEM, BUILD, AI_AGENT, SECURITY, RESEARCH }

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val preferredTheme: String = ThemeMode.DARK.name,
    val preferredLanguage: String = AppLanguage.EN.name,
    val defaultModelId: String = "gemini-4-hydrogen",
    val notificationsEnabled: Boolean = true,
    val totalRequests: Long = 0L,
    val totalEstimatedTokens: Long = 0L,
    val totalErrors: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val title: String = "",
    val modelId: String = "gemini-4-hydrogen",
    val providerName: String = "Firebase AI Logic",
    val language: String = AppLanguage.EN.name,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val content: String = "",
    val modelId: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val estimatedTokens: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val projectType: String = ProjectType.CODING_STUDIO.name,
    val framework: String = "Kotlin",
    val status: String = ProjectStatus.ACTIVE.name,
    val fileCount: Long = 0L,
    val readmeContent: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val path: String = "",
    val language: String = "kotlin",
    val content: String = "",
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NotificationCategory.SYSTEM.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageRecord(
    @DocumentId val id: String = "",
    val module: String = "",
    val provider: String = "",
    val modelId: String = "",
    val estimatedInputTokens: Long = 0L,
    val estimatedOutputTokens: Long = 0L,
    val success: Boolean = true,
    val errorMessage: String? = null,
    val latencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GeneratedImageRecord(
    @DocumentId val id: String = "",
    val prompt: String = "",
    val style: String = "Digital Art",
    val aspectRatio: String = "1:1",
    val modelId: String = "gemini-nano-banana-2.1",
    val localFileName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResearchReport(
    @DocumentId val id: String = "",
    val title: String = "",
    val query: String = "",
    val summary: String = "",
    val sourceType: String = "RESEARCH",
    val sources: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ProviderType(val label: String) {
    FIREBASE_AI_LOGIC("Firebase AI Logic (Gemini)"),
    OPENAI_COMPATIBLE("OpenAI-Compatible API"),
    OPENROUTER("OpenRouter API")
}

data class AiModelDescriptor(
    val id: String,
    val displayName: String,
    val providerType: ProviderType,
    val description: String,
    val supportsVision: Boolean = true,
    val supportsImageGen: Boolean = false,
    val requiresBillingOrKey: Boolean = false,
    val verifiedAvailable: Boolean = true
)

data class CustomProviderConfig(
    val providerType: ProviderType = ProviderType.FIREBASE_AI_LOGIC,
    val openAiBaseUrl: String = "https://api.openai.com/v1",
    val openAiApiKey: String = "",
    val openAiModelId: String = "gpt-4o-mini",
    val openAiVerified: Boolean = false,
    val openRouterApiKey: String = "",
    val openRouterModelId: String = "google/gemini-2.5-flash",
    val openRouterVerified: Boolean = false,
    val openRouterManagedBySecret: Boolean = false,
    val externalBuildServerUrl: String = ""
)
