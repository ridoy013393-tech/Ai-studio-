package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiProviderGateway
import com.example.data.local.PreferencesManager
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.CustomProviderConfig
import com.example.data.model.NotificationCategory
import com.example.data.model.Project
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UsageRecord
import com.example.data.model.UserProfile
import com.example.data.repository.NexoraRepository
import com.example.update.AppReleaseMetadata
import com.example.update.AppUpdateManager
import com.example.update.UpdateState
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NexoraMainVM"

fun <T> Flow<T>.toUiStateFlow(
    scope: kotlinx.coroutines.CoroutineScope,
    tag: String
): StateFlow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, "Stream error", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load data"))
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

class NexoraMainViewModel(
    appContext: Context,
    val repository: NexoraRepository,
    val preferencesManager: PreferencesManager,
    val aiGateway: AiProviderGateway,
    val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    val updateManager = AppUpdateManager(
        context = appContext,
        preferencesManager = preferencesManager,
        repository = repository,
        scope = viewModelScope
    )

    val updateState: StateFlow<UpdateState> = updateManager.updateState
    val showUpdateDialog: StateFlow<Boolean> = updateManager.showUpdateDialog

    private val _isAppAdmin = MutableStateFlow(false)
    val isAppAdmin: StateFlow<Boolean> = _isAppAdmin.asStateFlow()

    private val _adminStatusMessage = MutableStateFlow<String?>(null)
    val adminStatusMessage: StateFlow<String?> = _adminStatusMessage.asStateFlow()

    private val _publishedRelease = MutableStateFlow<AppReleaseMetadata?>(null)
    val publishedRelease: StateFlow<AppReleaseMetadata?> = _publishedRelease.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesManager.migratePreferencesIfNeeded()
            if (firebaseUser != null) {
                repository.ensureUserProfile(firebaseUser)
                _isAppAdmin.value = repository.isCurrentUserAppAdmin()
            }
            if (preferencesManager.autoCheckUpdatesFlow.first()) {
                updateManager.checkForUpdates(manual = false)
            }
        }
    }

    override fun onCleared() {
        updateManager.cleanup()
        super.onCleared()
    }

    val themeMode: StateFlow<ThemeMode> = preferencesManager.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemeMode.DARK)

    val language: StateFlow<AppLanguage> = preferencesManager.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.EN)

    val activeModelId: StateFlow<String> = preferencesManager.activeModelIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "gemini-4-hydrogen")

    val providerConfig: StateFlow<CustomProviderConfig> = preferencesManager.providerConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CustomProviderConfig())

    val streamResponses: StateFlow<Boolean> = preferencesManager.streamResponsesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val enterToSend: StateFlow<Boolean> = preferencesManager.enterToSendFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val showSuggestedPrompts: StateFlow<Boolean> = preferencesManager.showSuggestedPromptsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val voiceAutoSpeak: StateFlow<Boolean> = preferencesManager.voiceAutoSpeakFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val autoCheckUpdates: StateFlow<Boolean> = preferencesManager.autoCheckUpdatesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val updateMetadataUrl: StateFlow<String> = preferencesManager.updateMetadataUrlFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val lastUpdateCheckMs: StateFlow<Long> = preferencesManager.lastUpdateCheckMsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow(viewModelScope, TAG)

    val conversations: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow(viewModelScope, TAG)

    val projects: StateFlow<UiState<List<Project>>> =
        repository.observeProjects(currentUserId).toUiStateFlow(viewModelScope, TAG)

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow(viewModelScope, TAG)

    val usageRecords: StateFlow<UiState<List<UsageRecord>>> =
        repository.observeUsageRecords(currentUserId).toUiStateFlow(viewModelScope, TAG)

    // --- CHAT MODULE STATE ---
    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).localizedMessage ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isGeneratingChat = MutableStateFlow(false)
    val isGeneratingChat: StateFlow<Boolean> = _isGeneratingChat.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private var chatJob: Job? = null

    fun selectConversation(id: String?) {
        _activeConversationId.value = id
        _chatError.value = null
    }

    fun startFreshChatView() {
        chatJob?.cancel()
        _activeConversationId.value = null
        _streamingReply.value = null
        _isGeneratingChat.value = false
        _chatError.value = null
    }

    fun startNewConversation(initialPrompt: String? = null) {
        viewModelScope.launch {
            val title = initialPrompt?.take(48)?.ifBlank { "New Chat" } ?: "New Chat"
            val model = activeModelId.value
            val provider = providerConfig.value.providerType.label
            val res = repository.createConversation(title, model, provider, language.value)
            res.onSuccess { newId ->
                _activeConversationId.value = newId
                if (!initialPrompt.isNullOrBlank()) {
                    sendChatMessage(initialPrompt, null, null, null, null)
                }
            }.onFailure {
                _chatError.value = it.localizedMessage ?: "Failed to create conversation"
            }
        }
    }

    fun renameConversation(id: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(id, newTitle)
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == id) _activeConversationId.value = null
            repository.deleteConversation(id)
        }
    }

    fun sendChatMessage(
        prompt: String,
        attachedBitmap: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        attachmentName: String? = null,
        attachmentMime: String? = null
    ) {
        if (prompt.isBlank() && attachedBitmap == null && attachedPdfBytes == null) return
        chatJob?.cancel()
        chatJob = viewModelScope.launch {
            _chatError.value = null
            _isGeneratingChat.value = true
            _streamingReply.value = ""
            try {
                val convId = _activeConversationId.value ?: run {
                    val created = repository.createConversation(
                        title = prompt.take(48).ifBlank { attachmentName ?: "New Chat" },
                        modelId = activeModelId.value,
                        providerName = providerConfig.value.providerType.label,
                        language = language.value
                    ).getOrThrow()
                    _activeConversationId.value = created
                    created
                }

                val existingMsgs = (activeMessages.value as? UiState.Success)?.data.orEmpty()
                val historyPairs = existingMsgs.takeLast(16).map { it.role to it.content }

                repository.appendMessage(
                    conversationId = convId,
                    role = "user",
                    content = prompt.ifBlank { "Analyze attached file: ${attachmentName ?: "attachment"}" },
                    modelId = activeModelId.value,
                    attachmentName = attachmentName,
                    attachmentMime = attachmentMime
                )

                val langHint = if (language.value == AppLanguage.BN) {
                    "Respond naturally in clear Bangla (বাংলা) unless code or technical terms require English."
                } else {
                    "You are NEXORA AI, a senior full-stack software architect and assistant. Use crisp Markdown and code blocks."
                }

                val shouldStream = streamResponses.value
                var finalReply = ""
                var usedModel = activeModelId.value
                aiGateway.streamPrompt(
                    module = "AI_CHAT",
                    prompt = prompt.ifBlank { "Analyze the attached content carefully." },
                    systemInstruction = langHint,
                    history = historyPairs,
                    attachedBitmap = attachedBitmap,
                    attachedPdfBytes = attachedPdfBytes
                ).collect { chunk ->
                    finalReply = chunk.accumulated
                    usedModel = chunk.modelUsed
                    if (shouldStream) {
                        _streamingReply.value = finalReply
                    }
                }

                if (finalReply.isNotBlank()) {
                    repository.appendMessage(
                        conversationId = convId,
                        role = "model",
                        content = finalReply,
                        modelId = usedModel
                    )
                } else {
                    _chatError.value = "Model returned an empty response."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _chatError.value = e.localizedMessage ?: "AI generation failed."
            } finally {
                _streamingReply.value = null
                _isGeneratingChat.value = false
            }
        }
    }

    fun stopGeneration() {
        chatJob?.cancel()
        _isGeneratingChat.value = false
        _streamingReply.value = null
    }

    fun regenerateLastResponse() {
        val msgs = (activeMessages.value as? UiState.Success)?.data.orEmpty()
        val lastUserMsg = msgs.lastOrNull { it.role == "user" } ?: return
        sendChatMessage(lastUserMsg.content)
    }

    // --- SETTINGS & PROVIDERS ---

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
            repository.updateUserPreferences(currentUserId, theme = mode)
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferencesManager.setLanguage(lang)
            repository.updateUserPreferences(currentUserId, language = lang)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, notificationsEnabled = enabled)
        }
    }

    fun setStreamResponses(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setStreamResponses(enabled) }
    }

    fun setEnterToSend(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setEnterToSend(enabled) }
    }

    fun setShowSuggestedPrompts(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setShowSuggestedPrompts(enabled) }
    }

    fun setVoiceAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setVoiceAutoSpeak(enabled) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoCheckUpdates(enabled) }
    }

    fun saveUpdateMetadataUrl(url: String) {
        viewModelScope.launch { preferencesManager.saveUpdateMetadataUrl(url) }
    }

    fun checkForUpdatesNow(manual: Boolean = true) {
        updateManager.checkForUpdates(manual = manual)
    }

    fun loadAdminReleaseDraft() {
        viewModelScope.launch {
            _isAppAdmin.value = repository.isCurrentUserAppAdmin()
            repository.fetchLatestAppRelease().onSuccess { _publishedRelease.value = it }
        }
    }

    fun publishReleaseMetadata(release: AppReleaseMetadata) {
        viewModelScope.launch {
            _adminStatusMessage.value = "Publishing release ${release.versionName} (${release.versionCode})..."
            repository.publishAppRelease(release)
                .onSuccess {
                    _publishedRelease.value = release
                    _adminStatusMessage.value = "Published release v${release.versionName} (${release.versionCode}) to Firestore."
                }
                .onFailure { err ->
                    _adminStatusMessage.value = "Publish failed: ${err.localizedMessage}"
                }
        }
    }

    fun selectProviderAndModel(providerType: ProviderType, modelId: String) {
        viewModelScope.launch {
            preferencesManager.setActiveProviderAndModel(providerType, modelId)
            if (providerType == ProviderType.OPENROUTER) {
                val currentKey = providerConfig.value.openRouterApiKey
                if (currentKey.isNotBlank()) {
                    preferencesManager.saveOpenRouterConfig(currentKey, modelId, verified = true)
                }
            }
            repository.updateUserPreferences(currentUserId, defaultModelId = modelId)
        }
    }

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    fun saveAndTestOpenAiProvider(baseUrl: String, apiKey: String, modelId: String) {
        viewModelScope.launch {
            _connectionTestMessage.value = "Testing OpenAI-compatible connection..."
            val res = aiGateway.testOpenAiCompatibleConnection(baseUrl, apiKey)
            res.onSuccess { msg ->
                preferencesManager.saveOpenAiConfig(baseUrl, apiKey, modelId, verified = true)
                preferencesManager.setActiveProviderAndModel(ProviderType.OPENAI_COMPATIBLE, modelId.trim())
                _connectionTestMessage.value = "Connected & activated: $msg"
                repository.addNotification(
                    "OpenAI Provider Verified",
                    "Custom endpoint $baseUrl connected successfully.",
                    NotificationCategory.SYSTEM
                )
            }.onFailure { err ->
                preferencesManager.saveOpenAiConfig(baseUrl, apiKey, modelId, verified = false)
                _connectionTestMessage.value = "Failed: ${err.localizedMessage}"
            }
        }
    }

    fun saveAndTestOpenRouterProvider(apiKey: String, modelId: String) {
        val cleanModel = modelId.trim().ifBlank { "google/gemini-2.5-flash" }
        val cleanKey = apiKey.trim()
        viewModelScope.launch {
            _connectionTestMessage.value = "Connecting to OpenRouter..."
            val res = aiGateway.testOpenAiCompatibleConnection("https://openrouter.ai/api/v1", cleanKey)
            res.onSuccess { msg ->
                preferencesManager.saveOpenRouterConfig(cleanKey, cleanModel, verified = true)
                preferencesManager.setActiveProviderAndModel(ProviderType.OPENROUTER, cleanModel)
                repository.updateUserPreferences(currentUserId, defaultModelId = cleanModel)
                _connectionTestMessage.value = "OpenRouter active ($cleanModel): $msg"
            }.onFailure { err ->
                preferencesManager.saveOpenRouterConfig(cleanKey, cleanModel, verified = false)
                _connectionTestMessage.value = "Failed: ${err.localizedMessage}"
            }
        }
    }

    fun saveBuildServerUrl(url: String) {
        viewModelScope.launch {
            preferencesManager.saveBuildServerUrl(url)
        }
    }

    fun markNotificationRead(id: String, read: Boolean) {
        viewModelScope.launch { repository.markNotificationRead(id, read) }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch { repository.deleteNotification(id) }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch { repository.deleteProject(projectId) }
    }

    fun deleteAccount(onComplete: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            preferencesManager.clearSensitiveKeys()
            repository.deleteUserAccountAndData()
                .onSuccess { onComplete() }
                .onFailure { onError(it.localizedMessage ?: "Account deletion may require recent sign-in.") }
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            userId: String,
            firebaseUser: FirebaseUser?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val repo = NexoraRepository(appContext)
                val prefs = PreferencesManager(appContext)
                val gateway = AiProviderGateway(prefs, repo)
                NexoraMainViewModel(appContext, repo, prefs, gateway, userId, firebaseUser)
            }
        }
    }
}
