package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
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
import com.example.data.model.ResearchReport
import com.example.data.model.UiState
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.NexoraGlassCard
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraErrorRed
import com.example.utils.DocumentParseResult
import com.example.utils.DocumentParser
import com.example.utils.ZipExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentAiScreen(
    docAiResult: String?,
    isDocBusy: Boolean,
    reportsState: UiState<List<ResearchReport>>,
    onBack: () -> Unit,
    onAnalyzeDocument: (task: String, fileName: String, extractedText: String?, pdfBytes: ByteArray?) -> Unit
) {
    val context = LocalContext.current
    var loadedFileName by remember { mutableStateOf<String?>(null) }
    var extractedText by remember { mutableStateOf<String?>(null) }
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var unsupportedMessage by remember { mutableStateOf<String?>(null) }
    var selectedTask by remember { mutableStateOf("Summarize") }
    var customQuestion by remember { mutableStateOf("") }

    val tasks = listOf(
        "Summarize",
        "Extract Key Data & Action Items",
        "Translate to Bangla (বাংলা)",
        "Translate to English",
        "Explain Simply",
        "Structured JSON Output",
        "Ask Question"
    )

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            unsupportedMessage = null
            when (val res = DocumentParser.parseUri(context, uri)) {
                is DocumentParseResult.TextExtracted -> {
                    loadedFileName = res.fileName
                    extractedText = res.extractedText
                    pdfBytes = null
                }
                is DocumentParseResult.PdfInlineBytes -> {
                    loadedFileName = res.fileName
                    pdfBytes = res.bytes
                    extractedText = null
                }
                is DocumentParseResult.Unsupported -> {
                    loadedFileName = res.fileName
                    extractedText = null
                    pdfBytes = null
                    unsupportedMessage = res.reason
                }
            }
        }
    }

    val savedDocReports = (reportsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.sourceType == "DOCUMENT_AI" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Document AI", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!docAiResult.isNullOrBlank()) {
                        IconButton(onClick = {
                            ZipExporter.exportTextAndShare(context, "document_analysis.md", docAiResult)
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export result")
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Multi-Format Document Intelligence", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Supports PDF, DOCX, XLSX, PPTX, TXT, CSV, JSON, Markdown & Source Code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { docPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(loadedFileName ?: "Select Document from Device")
                    }

                    if (unsupportedMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(unsupportedMessage.orEmpty(), color = NexoraErrorRed, style = MaterialTheme.typography.bodySmall)
                    } else if (loadedFileName != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val info = if (pdfBytes != null) {
                            "PDF Ready (${pdfBytes!!.size / 1024} KB inline)"
                        } else {
                            "Extracted ${extractedText?.length ?: 0} characters"
                        }
                        Text(info, color = NexoraCyan, style = MaterialTheme.typography.labelMedium)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tasks) { task ->
                            FilterChip(
                                selected = selectedTask == task,
                                onClick = { selectedTask = task },
                                label = { Text(task) }
                            )
                        }
                    }

                    if (selectedTask == "Ask Question") {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customQuestion,
                            onValueChange = { customQuestion = it },
                            label = { Text("Your Question About the Document") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val taskPrompt = if (selectedTask == "Ask Question") {
                                "Answer this question: $customQuestion"
                            } else {
                                selectedTask
                            }
                            onAnalyzeDocument(taskPrompt, loadedFileName ?: "document", extractedText, pdfBytes)
                        },
                        enabled = !isDocBusy && (extractedText != null || pdfBytes != null),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isDocBusy) "Analyzing..." else "Analyze Document")
                    }
                }
            }

            if (isDocBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (!docAiResult.isNullOrBlank()) {
                item {
                    NexoraGlassCard {
                        Text("Analysis Result", style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        MarkdownMessageText(markdown = docAiResult)
                    }
                }
            }

            if (savedDocReports.isNotEmpty()) {
                item {
                    Text("Saved Document Analyses", style = MaterialTheme.typography.titleLarge)
                }
                items(savedDocReports.take(5), key = { it.id }) { rep ->
                    NexoraGlassCard {
                        Text(rep.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(rep.summary.take(200), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiResearchScreen(
    researchOutput: String?,
    verifiedSources: List<String>,
    isResearchBusy: Boolean,
    reportsState: UiState<List<ResearchReport>>,
    onBack: () -> Unit,
    onRunResearch: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val savedReports = (reportsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.sourceType == "RESEARCH" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Research", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (!researchOutput.isNullOrBlank()) {
                        IconButton(onClick = {
                            ZipExporter.exportTextAndShare(context, "nexora_research_report.md", researchOutput)
                        }) {
                            Icon(Icons.Rounded.Download, contentDescription = "Export report")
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Evidence-Based AI Research", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Fetches live public knowledge sources and synthesizes findings without fabricating citations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Research Topic or Question") },
                        placeholder = { Text("e.g., Jetpack Compose performance optimization") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onRunResearch(query) },
                        enabled = !isResearchBusy && query.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isResearchBusy) "Researching..." else "Run Deep Research")
                    }
                }
            }

            if (isResearchBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (verifiedSources.isNotEmpty()) {
                item {
                    NexoraGlassCard {
                        Text("Verified Fetched Source Links (${verifiedSources.size})", style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
                        Spacer(modifier = Modifier.height(6.dp))
                        verifiedSources.forEach { url ->
                            Text("• $url", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (!researchOutput.isNullOrBlank()) {
                item {
                    NexoraGlassCard {
                        Text("Research Report", style = MaterialTheme.typography.titleMedium, color = NexoraCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        MarkdownMessageText(markdown = researchOutput)
                    }
                }
            }

            if (savedReports.isNotEmpty()) {
                item {
                    Text("Saved Research History", style = MaterialTheme.typography.titleLarge)
                }
                items(savedReports.take(5), key = { it.id }) { rep ->
                    NexoraGlassCard {
                        Text(rep.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(rep.summary.take(220), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
