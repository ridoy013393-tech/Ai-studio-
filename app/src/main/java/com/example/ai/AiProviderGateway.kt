package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.PreferencesManager
import com.example.data.model.AiModelDescriptor
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ProviderType
import com.example.data.repository.NexoraRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

private const val TAG = "AiProviderGateway"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiStreamChunk(
    val delta: String,
    val accumulated: String,
    val modelUsed: String
)

class AiProviderGateway(
    private val preferencesManager: PreferencesManager,
    private val repository: NexoraRepository
) {
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val defaultPrimaryModel by lazy {
        createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val defaultFallbackModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    fun getAvailableModels(config: CustomProviderConfig): List<AiModelDescriptor> {
        val openRouterReady = config.openRouterApiKey.isNotBlank() && config.openRouterVerified
        val configuredOrDefaultOr = config.openRouterModelId.ifBlank { "google/gemini-2.5-flash" }
        val openRouterPresets = linkedMapOf(
            configuredOrDefaultOr to "Active OpenRouter model using your OpenRouter token.",
            "google/gemini-2.5-flash" to "Fast multimodal-grade Gemini via OpenRouter.",
            "deepseek/deepseek-chat-v3-0324:free" to "Free DeepSeek V3 coding & reasoning via OpenRouter.",
            "meta-llama/llama-3.3-70b-instruct:free" to "Free Llama 3.3 70B general assistant via OpenRouter.",
            "openai/gpt-4o-mini" to "Low-cost OpenAI GPT-4o Mini via OpenRouter.",
            "anthropic/claude-3.5-sonnet" to "Anthropic Claude 3.5 Sonnet for coding & architecture."
        )

        val openRouterModels = openRouterPresets.map { (id, desc) ->
            AiModelDescriptor(
                id = id,
                displayName = id.substringAfter('/').replace('-', ' ')
                    .replaceFirstChar { it.uppercase() } + " (OpenRouter)",
                providerType = ProviderType.OPENROUTER,
                description = desc,
                supportsVision = false,
                requiresBillingOrKey = !id.endsWith(":free"),
                verifiedAvailable = openRouterReady
            )
        }

        val isFirebaseReady = isFirebaseInitialized()
        val geminiModels = listOf(
            AiModelDescriptor(
                id = "gemini-4-hydrogen",
                displayName = "Gemini 4 Hydrogen",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "Default Firebase AI Logic model for chat, coding, vision & structured JSON.",
                supportsVision = true,
                requiresBillingOrKey = !isFirebaseReady,
                verifiedAvailable = isFirebaseReady
            ),
            AiModelDescriptor(
                id = "gemini-3.5-flash-lite",
                displayName = "Gemini 3.5 Flash-Lite",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "Ultra-low latency model and automatic transient failover.",
                supportsVision = true,
                requiresBillingOrKey = !isFirebaseReady,
                verifiedAvailable = isFirebaseReady
            ),
            AiModelDescriptor(
                id = "gemini-3.8-flash",
                displayName = "Gemini 3.8 Flash",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "High-speed general multimodal model.",
                supportsVision = true,
                requiresBillingOrKey = !isFirebaseReady,
                verifiedAvailable = isFirebaseReady
            ),
            AiModelDescriptor(
                id = "gemini-4-argon",
                displayName = "Gemini 4 Argon",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "Deep STEM & architecture reasoning model (requires Firebase Blaze plan).",
                supportsVision = true,
                requiresBillingOrKey = true,
                verifiedAvailable = isFirebaseReady
            ),
            AiModelDescriptor(
                id = "gemini-nano-banana-2.1",
                displayName = "Nano Banana 2.1 (Image)",
                providerType = ProviderType.FIREBASE_AI_LOGIC,
                description = "Native Gemini image generation & editing (requires Firebase Blaze plan).",
                supportsVision = true,
                supportsImageGen = true,
                requiresBillingOrKey = true,
                verifiedAvailable = isFirebaseReady
            ),
            AiModelDescriptor(
                id = config.openAiModelId.ifBlank { "gpt-4o-mini" },
                displayName = "OpenAI-Compatible (${config.openAiModelId.ifBlank { "unconfigured" }})",
                providerType = ProviderType.OPENAI_COMPATIBLE,
                description = "Custom endpoint: ${config.openAiBaseUrl}",
                supportsVision = false,
                requiresBillingOrKey = true,
                verifiedAvailable = config.openAiVerified && config.openAiApiKey.isNotBlank()
            )
        )

        return openRouterModels + geminiModels
    }

    private fun isFirebaseInitialized(): Boolean =
        runCatching { com.google.firebase.FirebaseApp.getInstance() }.isSuccess

    private fun requireFirebaseAi() = if (isFirebaseInitialized()) {
        Firebase.ai
    } else {
        throw IllegalStateException(
            "Firebase AI Logic requires google-services.json. Please select OpenRouter in Models & OpenRouter."
        )
    }

    private fun createGeminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null
    ): GenerativeModel {
        return requireFirebaseAi().generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstructionText?.let { text ->
                content { text(text) }
            }
        )
    }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel = when (modelName) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> ThinkingLevel.LOW // Required for gemini-4-hydrogen, gemini-3.8-flash, gemini-4-argon
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryName: String,
        fallback: GenerativeModel,
        fallbackName: String,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primary, primaryName)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model $primaryName hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallback, fallbackName)
        }
    }

    fun streamPrompt(
        module: String,
        prompt: String,
        systemInstruction: String? = null,
        history: List<Pair<String, String>> = emptyList(),
        attachedBitmap: Bitmap? = null,
        attachedPdfBytes: ByteArray? = null,
        preferredModelOverride: String? = null
    ): Flow<AiStreamChunk> = flow {
        val startMs = System.currentTimeMillis()
        val config = preferencesManager.providerConfigFlow.first()
        val activeModelId = preferredModelOverride
            ?: preferencesManager.activeModelIdFlow.first()

        val inputTokenEstimate = ((prompt.length + (systemInstruction?.length ?: 0)) / 4L).coerceAtLeast(1L)

        try {
            val resultText = when (config.providerType) {
                ProviderType.OPENAI_COMPATIBLE -> {
                    if (config.openAiApiKey.isBlank()) {
                        throw IllegalStateException("OpenAI-compatible provider selected, but API key is not configured. Configure it in Model Selection.")
                    }
                    streamOpenAiCompatible(
                        baseUrl = config.openAiBaseUrl,
                        apiKey = config.openAiApiKey,
                        modelId = config.openAiModelId,
                        systemInstruction = systemInstruction,
                        history = history,
                        prompt = prompt
                    ) { delta, acc ->
                        emit(AiStreamChunk(delta, acc, config.openAiModelId))
                    }
                }
                ProviderType.OPENROUTER -> {
                    if (config.openRouterApiKey.isBlank()) {
                        throw IllegalStateException("OpenRouter selected, but API key is not configured. Configure it in Model Selection.")
                    }
                    val orModel = if ('/' in activeModelId) activeModelId else config.openRouterModelId.ifBlank { "google/gemini-2.5-flash" }
                    streamOpenAiCompatible(
                        baseUrl = "https://openrouter.ai/api/v1",
                        apiKey = config.openRouterApiKey,
                        modelId = orModel,
                        systemInstruction = systemInstruction,
                        history = history,
                        prompt = prompt
                    ) { delta, acc ->
                        emit(AiStreamChunk(delta, acc, orModel))
                    }
                }
                ProviderType.FIREBASE_AI_LOGIC -> {
                    val primaryName = if (activeModelId.startsWith("gemini-")) activeModelId else "gemini-4-hydrogen"
                    val primary = if (systemInstruction == null && primaryName == "gemini-4-hydrogen") {
                        defaultPrimaryModel
                    } else {
                        createGeminiModel(primaryName, thinkingLevelFor(primaryName), systemInstruction)
                    }
                    val fallback = if (systemInstruction == null) {
                        defaultFallbackModel
                    } else {
                        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
                    }

                    val inputContent = content("user") {
                        if (attachedBitmap != null) image(attachedBitmap)
                        if (attachedPdfBytes != null) inlineData(attachedPdfBytes, "application/pdf")
                        text(prompt)
                    }

                    runWithFallback(primary, primaryName, fallback, "gemini-3.5-flash-lite") { model, usedName ->
                        val acc = StringBuilder()
                        if (history.isNotEmpty() && attachedBitmap == null && attachedPdfBytes == null) {
                            val chatHistory = history.map { (role, text) ->
                                content(role) { text(text) }
                            }
                            val chat = model.startChat(history = chatHistory)
                            chat.sendMessageStream(prompt).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    acc.append(delta)
                                    emit(AiStreamChunk(delta, acc.toString(), usedName))
                                }
                            }
                        } else {
                            model.generateContentStream(inputContent).collect { chunk ->
                                val delta = chunk.text
                                if (!delta.isNullOrEmpty()) {
                                    acc.append(delta)
                                    emit(AiStreamChunk(delta, acc.toString(), usedName))
                                }
                            }
                        }
                        acc.toString()
                    }
                }
            }

            val outputTokens = (resultText.length / 4L).coerceAtLeast(1L)
            repository.recordUsage(
                module = module,
                provider = config.providerType.label,
                modelId = activeModelId,
                estimatedInputTokens = inputTokenEstimate,
                estimatedOutputTokens = outputTokens,
                success = true,
                latencyMs = System.currentTimeMillis() - startMs
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI inference failed in module=$module", e)
            repository.recordUsage(
                module = module,
                provider = config.providerType.label,
                modelId = activeModelId,
                estimatedInputTokens = inputTokenEstimate,
                estimatedOutputTokens = 0L,
                success = false,
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                latencyMs = System.currentTimeMillis() - startMs
            )
            throw e
        }
    }.flowOn(Dispatchers.IO)

    suspend fun generateStructuredJson(
        module: String,
        prompt: String,
        schema: Schema,
        systemInstruction: String? = null,
        maxTokens: Int = 8192
    ): String = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val estIn = (prompt.length / 4L).coerceAtLeast(1L)
        val config = preferencesManager.providerConfigFlow.first()
        val activeModelId = preferencesManager.activeModelIdFlow.first()

        if (config.providerType == ProviderType.OPENROUTER && config.openRouterApiKey.isNotBlank()) {
            val orModel = if ('/' in activeModelId) activeModelId else config.openRouterModelId.ifBlank { "google/gemini-2.5-flash" }
            try {
                val json = requestOpenAiCompatibleJson(
                    baseUrl = "https://openrouter.ai/api/v1",
                    apiKey = config.openRouterApiKey,
                    modelId = orModel,
                    systemInstruction = (systemInstruction.orEmpty() + "\nReturn ONLY valid JSON matching the requested schema. No markdown fences.").trim(),
                    prompt = prompt,
                    maxTokens = maxTokens
                )
                repository.recordUsage(
                    module = module,
                    provider = ProviderType.OPENROUTER.label,
                    modelId = orModel,
                    estimatedInputTokens = estIn,
                    estimatedOutputTokens = (json.length / 4L).coerceAtLeast(1L),
                    success = true,
                    latencyMs = System.currentTimeMillis() - startMs
                )
                return@withContext json
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isFirebaseInitialized()) {
                    repository.recordUsage(
                        module = module,
                        provider = ProviderType.OPENROUTER.label,
                        modelId = orModel,
                        estimatedInputTokens = estIn,
                        estimatedOutputTokens = 0L,
                        success = false,
                        errorMessage = e.localizedMessage,
                        latencyMs = System.currentTimeMillis() - startMs
                    )
                    throw e
                }
                Log.w(TAG, "OpenRouter structured JSON failed ($orModel), falling back to Gemini AI Logic", e)
            }
        }

        val firebaseAi = requireFirebaseAi()
        fun buildJsonModel(name: String, level: ThinkingLevel) = firebaseAi.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstruction?.let { content { text(it) } }
        )

        val primary = buildJsonModel("gemini-4-hydrogen", ThinkingLevel.LOW)
        val fallback = buildJsonModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)

        try {
            val json = runWithFallback(primary, "gemini-4-hydrogen", fallback, "gemini-3.5-flash-lite") { model, _ ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            repository.recordUsage(
                module = module,
                provider = ProviderType.FIREBASE_AI_LOGIC.label,
                modelId = "gemini-4-hydrogen",
                estimatedInputTokens = estIn,
                estimatedOutputTokens = (json.length / 4L).coerceAtLeast(1L),
                success = true,
                latencyMs = System.currentTimeMillis() - startMs
            )
            json
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            repository.recordUsage(
                module = module,
                provider = ProviderType.FIREBASE_AI_LOGIC.label,
                modelId = "gemini-4-hydrogen",
                estimatedInputTokens = estIn,
                estimatedOutputTokens = 0L,
                success = false,
                errorMessage = e.localizedMessage,
                latencyMs = System.currentTimeMillis() - startMs
            )
            throw e
        }
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatioLabel: String,
        modelName: String = "gemini-nano-banana-2.1"
    ): Bitmap = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val aspect = when (aspectRatioLabel) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "3:4" -> AspectRatio.PORTRAIT_3x4
            else -> AspectRatio.SQUARE_1x1
        }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspect)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        val model = requireFirebaseAi().generativeModel(
            modelName = modelName,
            generationConfig = config
        )
        try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = model.generateContent(prompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                    ?: throw IllegalStateException("No image was returned by the model.")
            }
            repository.recordUsage(
                module = "IMAGE_GEN",
                provider = ProviderType.FIREBASE_AI_LOGIC.label,
                modelId = modelName,
                estimatedInputTokens = (prompt.length / 4L).coerceAtLeast(1L),
                estimatedOutputTokens = 256L,
                success = true,
                latencyMs = System.currentTimeMillis() - startMs
            )
            bitmap
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            repository.recordUsage(
                module = "IMAGE_GEN",
                provider = ProviderType.FIREBASE_AI_LOGIC.label,
                modelId = modelName,
                estimatedInputTokens = (prompt.length / 4L).coerceAtLeast(1L),
                estimatedOutputTokens = 0L,
                success = false,
                errorMessage = e.localizedMessage,
                latencyMs = System.currentTimeMillis() - startMs
            )
            throw e
        }
    }

    suspend fun testOpenAiCompatibleConnection(baseUrl: String, apiKey: String): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                require(apiKey.isNotBlank()) { "API key is required" }
                val cleanBase = baseUrl.trim().trimEnd('/')
                val request = Request.Builder()
                    .url("$cleanBase/models")
                    .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val err = response.body?.string()?.take(200).orEmpty()
                        return@withContext Result.failure(
                            IllegalStateException("HTTP ${response.code}: $err")
                        )
                    }
                    Result.success("Connection verified (HTTP ${response.code})")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend inline fun streamOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemInstruction: String?,
        history: List<Pair<String, String>>,
        prompt: String,
        crossinline onChunk: suspend (String, String) -> Unit
    ): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val messagesJson = JSONArray()
        if (!systemInstruction.isNullOrBlank()) {
            messagesJson.put(JSONObject().put("role", "system").put("content", systemInstruction))
        }
        history.forEach { (role, content) ->
            val mappedRole = if (role == "model") "assistant" else role
            messagesJson.put(JSONObject().put("role", mappedRole).put("content", content))
        }
        messagesJson.put(JSONObject().put("role", "user").put("content", prompt))

        val bodyJson = JSONObject()
            .put("model", modelId)
            .put("messages", messagesJson)
            .put("stream", true)

        val request = Request.Builder()
            .url("$cleanBase/chat/completions")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://nexora-ai.app")
            .addHeader("X-Title", "Nexora AI")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errBody = response.body?.string()?.take(300).orEmpty()
                throw IllegalStateException("Provider returned HTTP ${response.code}: $errBody")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isBlank()) continue
                    val delta = runCatching {
                        val obj = JSONObject(data)
                        obj.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content", "")
                            .orEmpty()
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onChunk(delta, accumulated.toString())
                    }
                }
            }
        }
        return accumulated.toString()
    }

    private fun requestOpenAiCompatibleJson(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        prompt: String,
        maxTokens: Int
    ): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val messagesJson = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemInstruction))
            .put(JSONObject().put("role", "user").put("content", prompt))

        val bodyJson = JSONObject()
            .put("model", modelId)
            .put("messages", messagesJson)
            .put("max_tokens", maxTokens)
            .put("response_format", JSONObject().put("type", "json_object"))

        val request = Request.Builder()
            .url("$cleanBase/chat/completions")
            .addHeader("Authorization", "Bearer ${apiKey.trim()}")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://nexora-ai.app")
            .addHeader("X-Title", "Nexora AI")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Provider returned HTTP ${response.code}: ${raw.take(300)}")
            }
            val content = JSONObject(raw)
                .optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (content.isBlank()) throw IllegalStateException("Empty JSON response from provider")
            return content
        }
    }
}
