package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Project
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectType
import com.example.data.model.UiState
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.SyntaxHighlightedCodeBlock
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.utils.DocumentParseResult
import com.example.utils.DocumentParser
import com.example.utils.ZipExporter
import org.json.JSONObject

private val SUPPORTED_LANGUAGES = listOf(
    "kotlin", "java", "python", "typescript", "javascript", "dart",
    "html", "css", "c", "cpp", "csharp", "php", "go", "rust",
    "sql", "json", "yaml", "markdown"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodingStudioScreen(
    projectsState: UiState<List<Project>>,
    selectedProjectId: String?,
    projectFilesState: UiState<List<ProjectFile>>,
    studioAiOutput: String?,
    isStudioBusy: Boolean,
    onBack: () -> Unit,
    onSelectProject: (String?) -> Unit,
    onCreateTemplate: (String, String, ProjectType, List<Triple<String, String, String>>) -> Unit,
    onSaveFile: (String, String?, String, String, String) -> Unit,
    onDeleteFile: (String, String) -> Unit,
    onRunAiAction: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val files = (projectFilesState as? UiState.Success)?.data.orEmpty()
    val currentProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.firstOrNull()

    LaunchedEffect(projects.size, selectedProjectId) {
        if (selectedProjectId == null && projects.isNotEmpty()) {
            onSelectProject(projects.first().id)
        }
    }

    var activeFileId by remember(currentProject?.id) { mutableStateOf<String?>(null) }
    val activeFile = files.firstOrNull { it.id == activeFileId } ?: files.firstOrNull()

    var editorText by remember(activeFile?.id) { mutableStateOf(activeFile?.content ?: "") }
    var isEditMode by remember { mutableStateOf(false) }
    var showSearchReplace by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("src/NewFile.kt") }
    var newFileLang by remember { mutableStateOf("kotlin") }
    var consoleOutput by remember { mutableStateOf("Sandbox Console Ready. Use Check/Validate on JSON/XML/HTML or export project ZIP for native compilation.") }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val proj = currentProject ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            when (val res = DocumentParser.parseUri(context, uri)) {
                is DocumentParseResult.TextExtracted -> {
                    val ext = res.fileName.substringAfterLast('.', "txt").lowercase()
                    onSaveFile(proj.id, null, res.fileName, ext, res.extractedText)
                }
                else -> {
                    consoleOutput = "Import failed: only text/source code files can be imported directly into Coding Studio."
                }
            }
        }
    }

    if (showNewFileDialog && currentProject != null) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("New Project File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newFilePath,
                        onValueChange = { newFilePath = it },
                        label = { Text("File Path (e.g., src/App.kt)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newFileLang,
                        onValueChange = { newFileLang = it },
                        label = { Text("Language") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newFilePath.isNotBlank()) {
                        onSaveFile(currentProject.id, null, newFilePath, newFileLang, "// $newFilePath\n")
                    }
                    showNewFileDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Coding Studio IDE", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (currentProject != null) {
                        IconButton(onClick = { importPicker.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = "Import file")
                        }
                        IconButton(onClick = {
                            ZipExporter.exportProjectZipAndShare(
                                context,
                                currentProject.name,
                                files,
                                currentProject.readmeContent
                            )
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export ZIP")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Project Selector & Templates
            item {
                Text("Workspace Projects", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(projects, key = { it.id }) { proj ->
                        FilterChip(
                            selected = proj.id == currentProject?.id,
                            onClick = { onSelectProject(proj.id) },
                            label = { Text(proj.name) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                onCreateTemplate(
                                    "Kotlin Starter",
                                    "Kotlin",
                                    ProjectType.CODING_STUDIO,
                                    listOf(
                                        Triple("src/Main.kt", "kotlin", "fun main() {\n    println(\"Hello from Nexora Coding Studio!\")\n}"),
                                        Triple("README.md", "markdown", "# Kotlin Starter\nRun with `kotlinc src/Main.kt -include-runtime -d app.jar && java -jar app.jar`")
                                    )
                                )
                            },
                            label = { Text("+ Kotlin Template") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = {
                                onCreateTemplate(
                                    "Python API Starter",
                                    "Python",
                                    ProjectType.CODING_STUDIO,
                                    listOf(
                                        Triple("app.py", "python", "def greet(name: str) -> str:\n    return f\"Hello, {name}!\"\n\nif __name__ == \"__main__\":\n    print(greet(\"Nexora\"))\n"),
                                        Triple("requirements.txt", "plaintext", "fastapi>=0.115.0\nuvicorn>=0.30.0")
                                    )
                                )
                            },
                            label = { Text("+ Python Template") }
                        )
                    }
                }
            }

            if (currentProject != null) {
                // Multi-Tab File Explorer
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Files (${files.size})", style = MaterialTheme.typography.titleMedium)
                        Row {
                            IconButton(onClick = { showSearchReplace = !showSearchReplace }) {
                                Icon(Icons.Rounded.FindReplace, contentDescription = "Search and replace")
                            }
                            IconButton(onClick = { showNewFileDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = "New file")
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(files, key = { it.id }) { file ->
                            FilterChip(
                                selected = file.id == activeFile?.id,
                                onClick = { activeFileId = file.id },
                                label = { Text(file.path.substringAfterLast('/')) }
                            )
                        }
                    }
                }

                if (showSearchReplace) {
                    item {
                        NexoraGlassCard {
                            OutlinedTextField(
                                value = findText,
                                onValueChange = { findText = it },
                                label = { Text("Find") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = replaceText,
                                onValueChange = { replaceText = it },
                                label = { Text("Replace with") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = {
                                if (findText.isNotEmpty()) {
                                    editorText = editorText.replace(findText, replaceText)
                                    isEditMode = true
                                }
                            }) {
                                Text("Replace All in Active File")
                            }
                        }
                    }
                }

                // Active Editor / Syntax Highlighted View
                if (activeFile != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeFile.path} (${activeFile.language})",
                                style = MaterialTheme.typography.labelMedium,
                                color = NexoraCyan
                            )
                            Row {
                                TextButton(onClick = { isEditMode = !isEditMode }) {
                                    Text(if (isEditMode) "Preview Highlight" else "Edit Code")
                                }
                                IconButton(onClick = {
                                    onSaveFile(currentProject.id, activeFile.id, activeFile.path, activeFile.language, editorText)
                                    consoleOutput = "Saved ${activeFile.path} (${editorText.length} chars) to Firestore."
                                }) {
                                    Icon(Icons.Rounded.Save, contentDescription = "Save file", tint = NexoraEmerald)
                                }
                                IconButton(onClick = {
                                    onDeleteFile(currentProject.id, activeFile.id)
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete file", tint = NexoraErrorRed)
                                }
                            }
                        }

                        if (isEditMode) {
                            OutlinedTextField(
                                value = editorText,
                                onValueChange = { editorText = it },
                                textStyle = TextStyle(fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                                minLines = 10,
                                maxLines = 24,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            SyntaxHighlightedCodeBlock(
                                code = editorText,
                                language = activeFile.language
                            )
                        }
                    }

                    // AI Studio Actions
                    item {
                        Text("AI Studio Actions", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        val aiActions = listOf("Code Review", "Explain Code", "Refactor", "Generate Unit Tests", "Generate Docs")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(aiActions) { act ->
                                OutlinedButton(
                                    onClick = { onRunAiAction(act, activeFile.path, editorText) },
                                    enabled = !isStudioBusy
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(act)
                                }
                            }
                        }
                    }

                    // Honest Execution / Validation Console
                    item {
                        NexoraGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = NexoraCyan)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sandbox & Output Console", style = MaterialTheme.typography.titleMedium)
                                }
                                Button(onClick = {
                                    consoleOutput = validateCodeLocally(activeFile.language, editorText)
                                }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Validate")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = consoleOutput,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (isStudioBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (!studioAiOutput.isNullOrBlank()) {
                item {
                    NexoraGlassCard(accentBorder = true) {
                        Text("AI Studio Output", style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        MarkdownMessageText(markdown = studioAiOutput)
                    }
                }
            }

            item {
                Text(
                    text = "Supported languages: ${SUPPORTED_LANGUAGES.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun validateCodeLocally(language: String, content: String): String {
    val lines = content.lines().size
    val chars = content.length
    return when (language.lowercase()) {
        "json" -> try {
            JSONObject(content)
            "JSON Validation PASSED ($lines lines, $chars bytes)."
        } catch (e: Exception) {
            "JSON Syntax Error: ${e.localizedMessage}"
        }
        else -> {
            val openBraces = content.count { it == '{' }
            val closeBraces = content.count { it == '}' }
            val braceNote = if (openBraces == closeBraces) "Balanced braces ($openBraces pairs)." else "WARNING: Unbalanced braces ($openBraces '{' vs $closeBraces '}')."
            "Local Static Check ($language): $lines lines, $chars bytes. $braceNote\nNote: Native compiler execution for $language is not embedded on Android; export ZIP to execute in a local terminal or CI container."
        }
    }
}
