package com.example.ui.screens

import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Project
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.UiState
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.SyntaxHighlightedCodeBlock
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.utils.ZipExporter
import com.example.viewmodel.EngineerStepLog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectBuilderScreen(
    title: String,
    projectType: ProjectType,
    frameworks: List<String>,
    helperNote: String,
    engineerLogs: List<EngineerStepLog>,
    isBuilding: Boolean,
    builderError: String?,
    onBack: () -> Unit,
    onGenerate: (name: String, prompt: String, type: ProjectType, framework: String) -> Unit,
    onOpenStudio: () -> Unit,
    filesForPreview: List<ProjectFile> = emptyList()
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedFramework by remember(frameworks) { mutableStateOf(frameworks.first()) }
    var showHtmlPreview by remember { mutableStateOf(false) }

    val htmlFile = remember(filesForPreview) {
        filesForPreview.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenStudio) {
                        Icon(Icons.Rounded.Code, contentDescription = "Open in Coding Studio")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val icon = when (projectType) {
                            ProjectType.ANDROID_APP -> Icons.Rounded.Android
                            ProjectType.WEBSITE -> Icons.Rounded.Language
                            else -> Icons.Rounded.DesktopWindows
                        }
                        Icon(icon, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(title, style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = helperNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("App / Project Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Target Framework", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(frameworks) { fw ->
                            FilterChip(
                                selected = selectedFramework == fw,
                                onClick = { selectedFramework = fw },
                                label = { Text(fw) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Describe screens, features & integrations") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            onGenerate(
                                name.ifBlank { "${projectType.label} App" },
                                description,
                                projectType,
                                selectedFramework
                            )
                        },
                        enabled = !isBuilding && description.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isBuilding) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generating Source Project...")
                        } else {
                            Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Generate ${projectType.label}")
                        }
                    }
                }
            }

            if (builderError != null) {
                item {
                    Text(builderError, color = NexoraErrorRed, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (engineerLogs.isNotEmpty()) {
                item {
                    NexoraGlassCard {
                        Text("Generation Status", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        engineerLogs.forEach { log ->
                            Text("• ${log.stepName} [${log.status}]: ${log.detail}", style = MaterialTheme.typography.bodySmall)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenStudio) {
                                Text("Inspect & Edit in Studio")
                            }
                            if (projectType == ProjectType.WEBSITE && htmlFile != null) {
                                OutlinedButton(onClick = { showHtmlPreview = !showHtmlPreview }) {
                                    Text(if (showHtmlPreview) "Hide Preview" else "Live Preview")
                                }
                            }
                        }
                    }
                }
            }

            if (showHtmlPreview && htmlFile != null) {
                item {
                    NexoraGlassCard {
                        Text("Live Website Preview (${htmlFile.path})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    loadDataWithBaseURL(null, htmlFile.content, "text/html", "UTF-8", null)
                                }
                            },
                            update = { view ->
                                view.loadDataWithBaseURL(null, htmlFile.content, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkBuilderScreen(
    projectsState: UiState<List<Project>>,
    selectedProjectId: String?,
    projectFilesState: UiState<List<ProjectFile>>,
    externalBuildServerUrl: String,
    apkBuildLog: String,
    isApkBuilding: Boolean,
    onBack: () -> Unit,
    onSelectProject: (String) -> Unit,
    onSaveBuildServerUrl: (String) -> Unit,
    onTriggerBuild: (String, String, String, String, List<ProjectFile>) -> Unit
) {
    val context = LocalContext.current
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val androidProjects = projects.filter { it.projectType == ProjectType.ANDROID_APP.name }
        .ifEmpty { projects }
    val currentProj = androidProjects.firstOrNull { it.id == selectedProjectId } ?: androidProjects.firstOrNull()
    val files = (projectFilesState as? UiState.Success)?.data.orEmpty()

    var buildServerUrl by remember(externalBuildServerUrl) { mutableStateOf(externalBuildServerUrl) }
    var buildVariant by remember { mutableStateOf("Debug") }
    var outputFormat by remember { mutableStateOf("APK") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("APK & AAB Build Manager", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = NexoraAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Android Compiler Notice", style = MaterialTheme.typography.titleMedium, color = NexoraAmber)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Android devices and Google AI Studio do not run a local Gradle/AAPT2 APK compiler on-device. Connect an external Gradle Build Worker endpoint below to run real cloud builds, or export your project ZIP to compile locally in Android Studio.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                Text("Select Android Project", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(androidProjects, key = { it.id }) { proj ->
                        FilterChip(
                            selected = proj.id == currentProj?.id,
                            onClick = { onSelectProject(proj.id) },
                            label = { Text(proj.name) }
                        )
                    }
                }
            }

            if (currentProj != null) {
                item {
                    val hasManifest = files.any { it.path.endsWith("AndroidManifest.xml") }
                    val hasGradle = files.any { it.path.contains("build.gradle") }
                    NexoraGlassCard {
                        Text("Project Diagnostics: ${currentProj.name}", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("• Total Files: ${files.size}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "• AndroidManifest.xml: ${if (hasManifest) "Detected" else "Missing"}",
                            color = if (hasManifest) NexoraEmerald else NexoraAmber,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "• Gradle Build Script: ${if (hasGradle) "Detected" else "Missing"}",
                            color = if (hasGradle) NexoraEmerald else NexoraAmber,
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Debug", "Release").forEach { v ->
                                FilterChip(
                                    selected = buildVariant == v,
                                    onClick = { buildVariant = v },
                                    label = { Text(v) }
                                )
                            }
                            listOf("APK", "AAB").forEach { fmt ->
                                FilterChip(
                                    selected = outputFormat == fmt,
                                    onClick = { outputFormat = fmt },
                                    label = { Text(fmt) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = buildServerUrl,
                            onValueChange = { buildServerUrl = it },
                            label = { Text("External Gradle Build Worker URL (Optional)") },
                            placeholder = { Text("https://your-gradle-worker.example.com/build") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSaveBuildServerUrl(buildServerUrl)
                                    onTriggerBuild(buildServerUrl, currentProj.name, buildVariant, outputFormat, files)
                                },
                                enabled = !isApkBuilding,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Build, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Run Build Check")
                            }
                            OutlinedButton(
                                onClick = {
                                    ZipExporter.exportProjectZipAndShare(
                                        context,
                                        currentProj.name,
                                        files,
                                        currentProj.readmeContent
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export ZIP")
                            }
                        }
                    }
                }
            }

            if (apkBuildLog.isNotBlank()) {
                item {
                    SyntaxHighlightedCodeBlock(code = apkBuildLog, language = "log", showLineNumbers = false)
                }
            }

            item {
                NexoraGlassCard {
                    Text("Local Android Studio APK & AAB Guide", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    SyntaxHighlightedCodeBlock(
                        code = """
                            # 1. Export Project ZIP & unzip locally
                            # 2. Open folder in Android Studio (Meerkat+)
                            # 3. Build Debug APK:
                            ./gradlew assembleDebug
                            # Output: app/build/outputs/apk/debug/app-debug.apk

                            # 4. Build Signed Release AAB for Google Play:
                            ./gradlew bundleRelease
                            # Output: app/build/outputs/bundle/release/app-release.aab
                        """.trimIndent(),
                        language = "bash",
                        showLineNumbers = false
                    )
                }
            }
        }
    }
}
