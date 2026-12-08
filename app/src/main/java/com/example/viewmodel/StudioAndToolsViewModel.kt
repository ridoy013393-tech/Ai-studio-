package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiProviderGateway
import com.example.data.local.PreferencesManager
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.NotificationCategory
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.ResearchReport
import com.example.data.model.UiState
import com.example.data.repository.NexoraRepository
import com.example.utils.ZipExporter
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val STUDIO_TAG = "StudioToolsVM"

data class EngineerStepLog(
    val stepName: String,
    val status: String,
    val detail: String
)

class StudioAndToolsViewModel(
    private val repository: NexoraRepository,
    private val aiGateway: AiProviderGateway,
    private val currentUserId: String
) : ViewModel() {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    // --- CODING STUDIO STATE ---
    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val projectFiles: StateFlow<UiState<List<ProjectFile>>> = _selectedProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeProjectFiles(currentUserId, pid)
                    .toUiStateFlow(viewModelScope, STUDIO_TAG)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _studioAiOutput = MutableStateFlow<String?>(null)
    val studioAiOutput: StateFlow<String?> = _studioAiOutput.asStateFlow()

    private val _isStudioBusy = MutableStateFlow(false)
    val isStudioBusy: StateFlow<Boolean> = _isStudioBusy.asStateFlow()

    fun selectProjectForStudio(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    fun createTemplateProject(
        name: String,
        language: String,
        projectType: ProjectType,
        files: List<Triple<String, String, String>>,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isStudioBusy.value = true
            repository.createProjectWithFiles(
                name = name,
                description = "Created in Nexora Studio ($language)",
                projectType = projectType,
                framework = language,
                files = files
            ).onSuccess { id ->
                _selectedProjectId.value = id
                onCreated(id)
            }
            _isStudioBusy.value = false
        }
    }

    fun saveProjectFile(projectId: String, fileId: String?, path: String, language: String, content: String) {
        viewModelScope.launch {
            repository.upsertProjectFile(projectId, fileId, path, language, content)
        }
    }

    fun deleteProjectFile(projectId: String, fileId: String) {
        viewModelScope.launch {
            repository.deleteProjectFile(projectId, fileId)
        }
    }

    fun runStudioAiAction(actionName: String, fileName: String, code: String) {
        viewModelScope.launch {
            _isStudioBusy.value = true
            _studioAiOutput.value = "Running $actionName on $fileName..."
            try {
                val prompt = """
                    Perform "$actionName" on the following file ($fileName).
                    Be accurate, practical, and output clean Markdown with code blocks where helpful.
                    ```
                    ${code.take(18000)}
                    ```
                """.trimIndent()
                aiGateway.streamPrompt("CODING_STUDIO", prompt).collect { chunk ->
                    _studioAiOutput.value = chunk.accumulated
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioAiOutput.value = "Error: ${e.localizedMessage}"
            } finally {
                _isStudioBusy.value = false
            }
        }
    }

    // --- AUTONOMOUS AI SOFTWARE ENGINEER & APP/WEB/DESKTOP BUILDERS ---
    private val _engineerLogs = MutableStateFlow<List<EngineerStepLog>>(emptyList())
    val engineerLogs: StateFlow<List<EngineerStepLog>> = _engineerLogs.asStateFlow()

    private val _isBuildingProject = MutableStateFlow(false)
    val isBuildingProject: StateFlow<Boolean> = _isBuildingProject.asStateFlow()

    private val _builderError = MutableStateFlow<String?>(null)
    val builderError: StateFlow<String?> = _builderError.asStateFlow()

    fun runAutonomousProjectGenerator(
        projectName: String,
        promptGoal: String,
        projectType: ProjectType,
        targetFramework: String,
        onProjectReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBuildingProject.value = true
            _builderError.value = null
            _engineerLogs.value = listOf(
                EngineerStepLog("1. Requirements & Architecture", "RUNNING", "Analyzing specification for $targetFramework...")
            )
            try {
                val fileSchema = Schema.obj(
                    properties = mapOf(
                        "architectureSummary" to Schema.string("Concise architecture & security summary"),
                        "readmeMarkdown" to Schema.string("Complete README with setup, test, and build commands"),
                        "securityNotes" to Schema.string("Security & permission review findings"),
                        "files" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "path" to Schema.string("Relative file path e.g. app/src/main/java/MainActivity.kt"),
                                    "language" to Schema.string("Language identifier e.g. kotlin, xml, typescript, python"),
                                    "content" to Schema.string("Complete production source file content")
                                )
                            ),
                            description = "4 to 6 essential production source and config files"
                        )
                    )
                )

                val genPrompt = """
                    You are the NEXORA Autonomous AI Software Engineer.
                    Build a clean, modular, production-oriented $targetFramework project (${projectType.label}) named "$projectName".
                    User Requirement: $promptGoal
                    Include:
                    - Architecture & modular entry point
                    - Main UI / functional logic / permissions or config manifest
                    - Unit test file
                    - Accurate README with real local build/test instructions (never fabricate binaries).
                """.trimIndent()

                val jsonStr = aiGateway.generateStructuredJson(
                    module = projectType.name,
                    prompt = genPrompt,
                    schema = fileSchema,
                    maxTokens = 8192
                )

                val json = JSONObject(jsonStr)
                val summary = json.optString("architectureSummary", "Architecture planned.")
                val readme = json.optString("readmeMarkdown", "# $projectName")
                val security = json.optString("securityNotes", "Security review completed.")
                val filesArr = json.optJSONArray("files") ?: JSONArray()

                val generatedFiles = mutableListOf<Triple<String, String, String>>()
                for (i in 0 until filesArr.length()) {
                    val f = filesArr.optJSONObject(i) ?: continue
                    val p = f.optString("path", "file_$i.txt")
                    val l = f.optString("language", "plaintext")
                    val c = f.optString("content", "")
                    generatedFiles.add(Triple(p, l, c))
                }
                if (generatedFiles.none { it.first.equals("README.md", ignoreCase = true) }) {
                    generatedFiles.add(Triple("README.md", "markdown", readme))
                }

                _engineerLogs.value = listOf(
                    EngineerStepLog("1. Requirements & Architecture", "DONE", summary),
                    EngineerStepLog("2. Code & Test Generation", "DONE", "Generated ${generatedFiles.size} source & config files."),
                    EngineerStepLog("3. Security & Static Review", "DONE", security),
                    EngineerStepLog("4. Cloud Persistence", "RUNNING", "Saving project files to Firestore...")
                )

                val savedId = repository.createProjectWithFiles(
                    name = projectName,
                    description = summary.take(450),
                    projectType = projectType,
                    framework = targetFramework,
                    readmeContent = readme,
                    files = generatedFiles
                ).getOrThrow()

                _selectedProjectId.value = savedId
                _engineerLogs.value = _engineerLogs.value.dropLast(1) + EngineerStepLog(
                    "4. Cloud Persistence",
                    "DONE",
                    "Saved project '$projectName' (${generatedFiles.size} files) to workspace."
                )

                repository.addNotification(
                    title = "$projectName Generated",
                    body = "${generatedFiles.size} files created via ${projectType.label}.",
                    category = NotificationCategory.AI_AGENT
                )
                onProjectReady(savedId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _builderError.value = e.localizedMessage ?: "Project generation failed."
                _engineerLogs.value = _engineerLogs.value + EngineerStepLog(
                    "Error",
                    "FAILED",
                    e.localizedMessage ?: "Generation failed"
                )
            } finally {
                _isBuildingProject.value = false
            }
        }
    }

    // --- APK/AAB EXTERNAL BUILD WORKER TRIGGER ---
    private val _apkBuildLog = MutableStateFlow<String>("")
    val apkBuildLog: StateFlow<String> = _apkBuildLog.asStateFlow()

    private val _isApkBuilding = MutableStateFlow(false)
    val isApkBuilding: StateFlow<Boolean> = _isApkBuilding.asStateFlow()

    fun triggerExternalGradleBuild(
        buildServerUrl: String,
        projectName: String,
        buildType: String,
        outputFormat: String,
        files: List<ProjectFile>
    ) {
        viewModelScope.launch {
            _isApkBuilding.value = true
            _apkBuildLog.value = "Validating Android project structure...\n"
            val hasManifest = files.any { it.path.endsWith("AndroidManifest.xml") }
            val hasGradle = files.any { it.path.contains("build.gradle") }
            _apkBuildLog.value += "• Files detected: ${files.size}\n"
            _apkBuildLog.value += "• AndroidManifest.xml: ${if (hasManifest) "FOUND" else "MISSING"}\n"
            _apkBuildLog.value += "• Gradle config: ${if (hasGradle) "FOUND" else "MISSING"}\n\n"

            if (buildServerUrl.isBlank()) {
                _apkBuildLog.value += "ERROR: No Android Build Server URL configured.\n" +
                    "On-device Android APK/AAB compilation requires an external Gradle/Android SDK worker or Android Studio.\n" +
                    "Export the project ZIP and run: ./gradlew ${if (outputFormat == "AAB") "bundle$buildType" else "assemble$buildType"}"
                _isApkBuilding.value = false
                return@launch
            }

            try {
                val payload = JSONObject().apply {
                    put("projectName", projectName)
                    put("buildType", buildType)
                    put("outputFormat", outputFormat)
                    put("files", JSONArray(files.map { f ->
                        JSONObject().put("path", f.path).put("content", f.content)
                    }))
                }
                val resultText = withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url(buildServerUrl.trim())
                        .post(payload.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        "HTTP ${resp.code}\n$body"
                    }
                }
                _apkBuildLog.value += resultText
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _apkBuildLog.value += "Build Worker Connection Failed: ${e.localizedMessage}"
            } finally {
                _isApkBuilding.value = false
            }
        }
    }

    // --- DOCUMENT AI & AI RESEARCH ---
    val researchReports: StateFlow<UiState<List<ResearchReport>>> =
        repository.observeResearchReports(currentUserId).toUiStateFlow(viewModelScope, STUDIO_TAG)

    private val _docAiResult = MutableStateFlow<String?>(null)
    val docAiResult: StateFlow<String?> = _docAiResult.asStateFlow()

    private val _isDocBusy = MutableStateFlow(false)
    val isDocBusy: StateFlow<Boolean> = _isDocBusy.asStateFlow()

    fun analyzeDocument(
        task: String,
        fileName: String,
        extractedText: String?,
        pdfBytes: ByteArray?
    ) {
        viewModelScope.launch {
            _isDocBusy.value = true
            _docAiResult.value = ""
            try {
                val prompt = if (pdfBytes != null) {
                    "Perform '$task' on the attached PDF document ($fileName). Be thorough, accurate, and structured."
                } else {
                    "Perform '$task' on the following document ($fileName):\n\n${extractedText.orEmpty()}"
                }
                var full = ""
                aiGateway.streamPrompt(
                    module = "DOCUMENT_AI",
                    prompt = prompt,
                    attachedPdfBytes = pdfBytes
                ).collect { chunk ->
                    full = chunk.accumulated
                    _docAiResult.value = full
                }
                if (full.isNotBlank()) {
                    repository.saveResearchReport(
                        title = "$task: $fileName",
                        query = task,
                        summary = full,
                        sourceType = "DOCUMENT_AI",
                        sources = listOf(fileName)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _docAiResult.value = "Document analysis error: ${e.localizedMessage}"
            } finally {
                _isDocBusy.value = false
            }
        }
    }

    private val _researchOutput = MutableStateFlow<String?>(null)
    val researchOutput: StateFlow<String?> = _researchOutput.asStateFlow()

    private val _verifiedSources = MutableStateFlow<List<String>>(emptyList())
    val verifiedSources: StateFlow<List<String>> = _verifiedSources.asStateFlow()

    private val _isResearchBusy = MutableStateFlow(false)
    val isResearchBusy: StateFlow<Boolean> = _isResearchBusy.asStateFlow()

    fun runWebResearch(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _isResearchBusy.value = true
            _researchOutput.value = "Searching live Wikipedia & public knowledge endpoints..."
            _verifiedSources.value = emptyList()
            try {
                val (snippets, urls) = fetchLiveWikipediaEvidence(query)
                _verifiedSources.value = urls

                val prompt = buildString {
                    appendLine("You are the NEXORA AI Research Analyst.")
                    appendLine("User Research Query: $query")
                    if (snippets.isNotBlank()) {
                        appendLine("\nVerified Live Fetched Evidence (use ONLY these URLs for citations):")
                        appendLine(snippets)
                    } else {
                        appendLine("\nNote: Live web search returned no Wikipedia hits. Provide an analytical research plan and clearly state that external live citations require additional search sources—DO NOT fabricate URLs.")
                    }
                    appendLine("\nStructure output as: 1) Research Plan, 2) Key Findings, 3) Evidence Summary, 4) Verified Sources.")
                }

                var fullReport = ""
                aiGateway.streamPrompt("AI_RESEARCH", prompt).collect { chunk ->
                    fullReport = chunk.accumulated
                    _researchOutput.value = fullReport
                }
                if (fullReport.isNotBlank()) {
                    repository.saveResearchReport(
                        title = query.take(120),
                        query = query,
                        summary = fullReport,
                        sourceType = "RESEARCH",
                        sources = urls
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchOutput.value = "Research error: ${e.localizedMessage}"
            } finally {
                _isResearchBusy.value = false
            }
        }
    }

    private suspend fun fetchLiveWikipediaEvidence(query: String): Pair<String, List<String>> =
        withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=4&format=json"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "NexoraAI-Android/1.0")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext "" to emptyList()
                    val body = resp.body?.string().orEmpty()
                    val arr = JSONObject(body).optJSONObject("query")?.optJSONArray("search")
                        ?: return@withContext "" to emptyList()
                    val sb = StringBuilder()
                    val urls = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val title = item.optString("title")
                        val snippet = item.optString("snippet").replace(Regex("<[^>]+>"), "")
                        val pageUrl = "https://en.wikipedia.org/wiki/${title.replace(' ', '_')}"
                        urls.add(pageUrl)
                        sb.appendLine("- [$title]($pageUrl): $snippet")
                    }
                    sb.toString() to urls
                }
            } catch (_: Exception) {
                "" to emptyList()
            }
        }

    // --- IMAGE GENERATION ---
    val generatedImages: StateFlow<UiState<List<GeneratedImageRecord>>> =
        repository.observeGeneratedImages(currentUserId).toUiStateFlow(viewModelScope, STUDIO_TAG)

    private val _imageUiState = MutableStateFlow<UiState<Bitmap>?>(null)
    val imageUiState: StateFlow<UiState<Bitmap>?> = _imageUiState.asStateFlow()

    fun generateImage(context: Context, prompt: String, style: String, aspectRatio: String, modelId: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageUiState.value = UiState.Loading
            try {
                val styledPrompt = if (style == "Default") prompt else "$prompt, in $style style, high quality"
                val bitmap = aiGateway.generateImage(styledPrompt, aspectRatio, modelId)
                val fileName = "nexora_${System.currentTimeMillis()}.png"
                withContext(Dispatchers.IO) {
                    ZipExporter.saveBitmapLocally(context, bitmap, fileName)
                }
                repository.saveGeneratedImageRecord(
                    prompt = prompt,
                    style = style,
                    aspectRatio = aspectRatio,
                    modelId = modelId,
                    localFileName = fileName
                )
                _imageUiState.value = UiState.Success(bitmap)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _imageUiState.value = UiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    // --- VOICE ASSISTANT ---
    private val _voiceReply = MutableStateFlow<String?>(null)
    val voiceReply: StateFlow<String?> = _voiceReply.asStateFlow()

    private val _isVoiceBusy = MutableStateFlow(false)
    val isVoiceBusy: StateFlow<Boolean> = _isVoiceBusy.asStateFlow()

    fun processVoiceTranscript(transcript: String, onFinished: (String) -> Unit) {
        if (transcript.isBlank()) return
        viewModelScope.launch {
            _isVoiceBusy.value = true
            _voiceReply.value = ""
            try {
                var full = ""
                aiGateway.streamPrompt(
                    module = "VOICE_ASSISTANT",
                    prompt = transcript,
                    systemInstruction = "Respond concisely in a natural spoken conversational tone (no long markdown tables)."
                ).collect { chunk ->
                    full = chunk.accumulated
                    _voiceReply.value = full
                }
                if (full.isNotBlank()) onFinished(full)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _voiceReply.value = "Error: ${e.localizedMessage}"
            } finally {
                _isVoiceBusy.value = false
            }
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val repo = NexoraRepository(appContext)
                val prefs = PreferencesManager(appContext)
                val gateway = AiProviderGateway(prefs, repo)
                StudioAndToolsViewModel(repo, gateway, userId)
            }
        }
    }
}
