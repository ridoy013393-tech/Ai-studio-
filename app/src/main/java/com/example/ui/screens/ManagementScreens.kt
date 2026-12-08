package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.AiModelDescriptor
import com.example.data.model.AppLanguage
import com.example.data.model.AppNotification
import com.example.data.model.CustomProviderConfig
import com.example.data.model.Project
import com.example.data.model.ProviderType
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UsageRecord
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.StatMetricPill
import com.example.ui.components.SyntaxHighlightedCodeBlock
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    notificationsEnabled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onMarkRead: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val list = (notificationsState as? UiState.Success)?.data.orEmpty()
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                NexoraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Enable In-App Notifications", style = MaterialTheme.typography.titleMedium)
                            Text("Build updates, AI agent completions & alerts", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = notificationsEnabled, onCheckedChange = onToggleEnabled)
                    }
                }
            }

            if (list.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.NotificationsNone,
                        title = "No Notifications",
                        subtitle = "Alerts from your AI engineer, builds, and provider checks will appear here."
                    )
                }
            } else {
                items(list, key = { it.id }) { notif ->
                    NexoraGlassCard(accentBorder = !notif.read) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (notif.read) FontWeight.Normal else FontWeight.Bold
                                )
                                Text(notif.body, style = MaterialTheme.typography.bodySmall)
                                Spacer(modifier = Modifier.height(4.dp))
                                val ts = notif.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Just now"
                                Text("${notif.category} • $ts", style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                            }
                            Row {
                                IconButton(onClick = { onMarkRead(notif.id, !notif.read) }) {
                                    Icon(Icons.Rounded.MarkEmailRead, contentDescription = "Toggle read")
                                }
                                IconButton(onClick = { onDelete(notif.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = NexoraErrorRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectionScreen(
    models: List<AiModelDescriptor>,
    activeModelId: String,
    providerConfig: CustomProviderConfig,
    connectionTestMessage: String?,
    onBack: () -> Unit,
    onSelectModel: (ProviderType, String) -> Unit,
    onSaveAndTestOpenAi: (baseUrl: String, apiKey: String, modelId: String) -> Unit,
    onSaveAndTestOpenRouter: (apiKey: String, modelId: String) -> Unit
) {
    var openAiBaseUrl by remember(providerConfig.openAiBaseUrl) { mutableStateOf(providerConfig.openAiBaseUrl) }
    var openAiKey by remember(providerConfig.openAiApiKey) { mutableStateOf(providerConfig.openAiApiKey) }
    var openAiModel by remember(providerConfig.openAiModelId) { mutableStateOf(providerConfig.openAiModelId) }

    var openRouterKey by remember(providerConfig.openRouterApiKey) { mutableStateOf(providerConfig.openRouterApiKey) }
    var openRouterModel by remember(providerConfig.openRouterModelId) { mutableStateOf(providerConfig.openRouterModelId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Model & Provider Manager", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!connectionTestMessage.isNullOrBlank()) {
                item {
                    NexoraGlassCard(accentBorder = true) {
                        Text(connectionTestMessage, color = NexoraCyan, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item {
                Text("Available Models", style = MaterialTheme.typography.titleLarge)
            }

            items(models) { model ->
                val isSelected = model.id == activeModelId && model.providerType == providerConfig.providerType
                NexoraGlassCard(
                    accentBorder = isSelected,
                    modifier = Modifier.clickable(enabled = model.verifiedAvailable) {
                        onSelectModel(model.providerType, model.id)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = model.providerType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = NexoraCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(model.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = NexoraEmerald)
                        } else if (!model.verifiedAvailable) {
                            Text("Unconfigured", style = MaterialTheme.typography.labelSmall, color = NexoraAmber)
                        }
                    }
                }
            }

            item {
                NexoraGlassCard {
                    Text("Configure OpenAI-Compatible Provider", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = openAiBaseUrl,
                        onValueChange = { openAiBaseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = openAiModel,
                        onValueChange = { openAiModel = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        label = { Text("API Key (stored locally in DataStore)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveAndTestOpenAi(openAiBaseUrl, openAiKey, openAiModel) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save & Test OpenAI Endpoint")
                    }
                }
            }

            item {
                NexoraGlassCard {
                    Text("Configure OpenRouter Provider", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = openRouterModel,
                        onValueChange = { openRouterModel = it },
                        label = { Text("OpenRouter Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = openRouterKey,
                        onValueChange = { openRouterKey = it },
                        label = { Text("OpenRouter API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveAndTestOpenRouter(openRouterKey, openRouterModel) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save & Test OpenRouter")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageDashboardScreen(
    userProfileState: UiState<UserProfile?>,
    projectsState: UiState<List<Project>>,
    usageRecordsState: UiState<List<UsageRecord>>,
    onBack: () -> Unit
) {
    val profile = (userProfileState as? UiState.Success)?.data
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val records = (usageRecordsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Usage Dashboard", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricPill("Requests", (profile?.totalRequests ?: 0L).toString(), NexoraCyan, Modifier.weight(1f))
                    StatMetricPill("Est. Tokens", (profile?.totalEstimatedTokens ?: 0L).toString(), NexoraBlue, Modifier.weight(1f))
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricPill("Projects", projects.size.toString(), NexoraViolet, Modifier.weight(1f))
                    StatMetricPill("Errors", (profile?.totalErrors ?: 0L).toString(), NexoraErrorRed, Modifier.weight(1f))
                }
            }
            item {
                Text(
                    "Note: Token counts are character-length estimates recorded locally per request. Cloud storage byte totals are unavailable without Firebase Storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Text("Recent Execution Logs (${records.size})", style = MaterialTheme.typography.titleLarge)
            }
            items(records, key = { it.id }) { rec ->
                NexoraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${rec.module} • ${rec.modelId}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (rec.success) "${rec.latencyMs}ms" else "ERROR",
                            color = if (rec.success) NexoraEmerald else NexoraErrorRed,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(
                        text = "${rec.provider} • Est. tokens: ${rec.estimatedInputTokens + rec.estimatedOutputTokens}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!rec.errorMessage.isNullOrBlank()) {
                        Text(rec.errorMessage, color = NexoraErrorRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    language: AppLanguage,
    notificationsEnabled: Boolean,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onOpenModels: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexoraGlassCard {
                    Text("Theme Mode", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { m ->
                            FilterChip(selected = themeMode == m, onClick = { onSetTheme(m) }, label = { Text(m.name) })
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Language (English / বাংলা)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { l ->
                            FilterChip(selected = language == l, onClick = { onSetLanguage(l) }, label = { Text(l.displayName) })
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notifications", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = notificationsEnabled, onCheckedChange = onSetNotifications)
                    }
                }
            }

            item {
                NexoraGlassCard(modifier = Modifier.clickable { onOpenModels() }) {
                    Text("AI Providers & API Adapter Settings", style = MaterialTheme.typography.titleMedium)
                    Text("Configure Gemini models, OpenAI-compatible endpoints, or OpenRouter keys.", style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                NexoraGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = NexoraCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Security & Privacy", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "• Google Sign-In via Jetpack Credential Manager\n" +
                            "• Per-user Firestore isolation under /users/{uid}\n" +
                            "• Firebase App Check attestation for Gemini calls\n" +
                            "• No hardcoded API keys in client source code",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Help & Documentation", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Text("NEXORA AI Platform Guide", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "NEXORA AI integrates Firebase AI Logic (Gemini 4 Hydrogen / 3.5 Flash-Lite / Nano Banana 2.1), Firebase Authentication (Google Sign-In), Cloud Firestore, and optional OpenAI-compatible/OpenRouter adapters.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            item {
                NexoraGlassCard {
                    Text("Local Android APK & AAB Build Steps", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    SyntaxHighlightedCodeBlock(
                        code = """
                            # Build Debug APK locally:
                            ./gradlew assembleDebug

                            # Build Signed Release AAB:
                            ./gradlew bundleRelease

                            # Run Local JVM & Robolectric Tests:
                            ./gradlew :app:testDebugUnitTest
                        """.trimIndent(),
                        language = "bash",
                        showLineNumbers = false
                    )
                }
            }
            item {
                NexoraGlassCard {
                    Text("Free-Tier Limits & External Services", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "• Gemini general text/multimodal models work on Firebase Spark free tier within daily quota.\n" +
                            "• Image Generation (Nano Banana) and Gemini 4 Argon require a Firebase Blaze billing plan.\n" +
                            "• Native APK/AAB compilation and desktop .exe compilation require an external build server or local SDK toolchain.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
