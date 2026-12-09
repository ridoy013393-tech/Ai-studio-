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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppLanguage
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.localization.NexoraStrings
import com.example.ui.components.NexoraGlassCard
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraViolet
import com.example.update.UpdateState
import com.example.update.UpdateVerifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    strings: NexoraStrings,
    themeMode: ThemeMode,
    language: AppLanguage,
    activeModelId: String,
    providerConfig: CustomProviderConfig,
    notificationsEnabled: Boolean,
    streamResponses: Boolean,
    enterToSend: Boolean,
    showSuggestedPrompts: Boolean,
    voiceAutoSpeak: Boolean,
    autoCheckUpdates: Boolean,
    updateMetadataUrl: String,
    updateState: UpdateState,
    profile: UserProfile?,
    onSettingsOpened: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetStreamResponses: (Boolean) -> Unit,
    onSetEnterToSend: (Boolean) -> Unit,
    onSetShowSuggestedPrompts: (Boolean) -> Unit,
    onSetVoiceAutoSpeak: (Boolean) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSaveUpdateMetadataUrl: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenUpdateAdmin: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var metadataUrlDraft by remember(updateMetadataUrl) { mutableStateOf(updateMetadataUrl) }
    var urlSavedNotice by remember { mutableStateOf<String?>(null) }
    val certSha = remember(context) {
        UpdateVerifier.getInstalledSigningCertSha256(context)?.take(16)?.plus("...") ?: "Unavailable"
    }

    LaunchedEffect(Unit) {
        onSettingsOpened()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settings, style = MaterialTheme.typography.titleMedium) },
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
                .padding(innerPadding)
                .testTag("settings_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. General
            item {
                NexoraGlassCard {
                    SettingsSectionHeader(Icons.Rounded.Tune, "General", NexoraCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Workspace preserves local preferences, chat history, and projects seamlessly across compatible updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Appearance & 3. Language
            item {
                NexoraGlassCard {
                    SettingsSectionHeader(Icons.Rounded.Palette, "Appearance & Language", NexoraViolet)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(mode.name.lowercase().replaceFirstChar(Char::uppercase)) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(strings.languageLabel + " (English / বাংলা)", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.displayName) },
                                modifier = Modifier.testTag("language_chip_${lang.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 4. AI Models & 5. AI Providers
            item {
                NexoraGlassCard(
                    accentBorder = true,
                    modifier = Modifier
                        .clickable { onOpenModels() }
                        .testTag("settings_ai_providers_card")
                ) {
                    SettingsSectionHeader(Icons.Rounded.Bolt, "AI Models & Providers", NexoraCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Active Model: $activeModelId (${providerConfig.providerType.label})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Tap to configure Gemini AI Logic, OpenRouter API token, or OpenAI-compatible endpoints.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 6. Chat Preferences & 7. Voice Settings
            item {
                NexoraGlassCard {
                    SettingsSectionHeader(Icons.AutoMirrored.Rounded.Chat, "Chat Preferences", NexoraCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    SettingsToggleRow(
                        title = "Stream AI responses",
                        subtitle = "Show live token output while generating",
                        checked = streamResponses,
                        onCheckedChange = onSetStreamResponses
                    )
                    SettingsToggleRow(
                        title = "Enter to send",
                        subtitle = "Shift + Enter inserts a new line on hardware keyboards",
                        checked = enterToSend,
                        onCheckedChange = onSetEnterToSend
                    )
                    SettingsToggleRow(
                        title = "Show suggested prompt cards",
                        subtitle = "Display starter cards on the empty Home screen",
                        checked = showSuggestedPrompts,
                        onCheckedChange = onSetShowSuggestedPrompts
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsSectionHeader(Icons.Rounded.RecordVoiceOver, "Voice Settings", NexoraViolet)
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsToggleRow(
                        title = "Auto-speak voice assistant replies",
                        subtitle = "Speak replies aloud in Voice Assistant mode",
                        checked = voiceAutoSpeak,
                        onCheckedChange = onSetVoiceAutoSpeak
                    )
                }
            }

            // 8. Notifications & 9. Privacy
            item {
                NexoraGlassCard {
                    SettingsSectionHeader(Icons.Rounded.Notifications, "Notifications", NexoraCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsToggleRow(
                        title = "In-app notifications",
                        subtitle = "Build completions, release notices & system alerts",
                        checked = notificationsEnabled,
                        onCheckedChange = onSetNotifications
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsSectionHeader(Icons.Rounded.Security, "Privacy", NexoraEmerald)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Google Sign-In via Jetpack Credential Manager\n" +
                            "• Per-user Firestore isolation under /users/{uid}\n" +
                            "• Custom provider keys stored locally in DataStore\n" +
                            "• APK updates require matching package ID & signing key",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 10. Account
            item {
                NexoraGlassCard(
                    modifier = Modifier
                        .clickable { onOpenProfile() }
                        .testTag("settings_account_card")
                ) {
                    SettingsSectionHeader(Icons.Rounded.Person, "Account", NexoraCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = profile?.displayName?.ifBlank { "Local OpenRouter User" } ?: "Local OpenRouter User",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = profile?.email?.ifBlank { "Manage sign-in, preferences & account removal" }
                            ?: "Manage sign-in, preferences & account removal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 11. Application Version & 12. Check for Updates
            item {
                NexoraGlassCard(accentBorder = true) {
                    SettingsSectionHeader(Icons.Rounded.SystemUpdate, "Application Version & Updates", NexoraCyan)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "NEXORA AI v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "versionCode ${BuildConfig.VERSION_CODE} • ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Cert SHA-256: $certSha",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = NexoraCyan)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsToggleRow(
                        title = "Automatic update checks",
                        subtitle = "Check on launch and when opening Settings",
                        checked = autoCheckUpdates,
                        onCheckedChange = onSetAutoCheckUpdates
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = metadataUrlDraft,
                        onValueChange = { metadataUrlDraft = it },
                        label = { Text("HTTPS Update Metadata Endpoint (update.json)") },
                        placeholder = { Text("https://releases.yourdomain.com/update.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_update_url_input")
                    )
                    if (urlSavedNotice != null) {
                        Text(
                            text = urlSavedNotice.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraEmerald
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val updateStatusText = when (updateState) {
                        UpdateState.Checking -> "Checking release channel..."
                        is UpdateState.Available -> "Update available: v${updateState.release.versionName} (${updateState.release.versionCode})"
                        is UpdateState.UpToDate -> "Up to date via ${updateState.sourceLabel}"
                        is UpdateState.Failed -> "Last check: ${updateState.message}"
                        else -> "Using ${if (UpdateVerifier.isValidHttpsUrl(updateMetadataUrl)) "HTTPS endpoint" else "Firestore release channel"}"
                    }
                    Text(
                        text = updateStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (updateState is UpdateState.Available) NexoraAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveUpdateMetadataUrl(metadataUrlDraft)
                                urlSavedNotice = if (metadataUrlDraft.isBlank()) {
                                    "Cleared custom URL; using Firestore release channel."
                                } else {
                                    "Saved metadata endpoint URL."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save URL")
                        }
                        Button(
                            onClick = onCheckForUpdates,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NexoraCyan,
                                contentColor = Color(0xFF04131A)
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("settings_check_updates_button")
                        ) {
                            Text(strings.checkForUpdates, fontWeight = FontWeight.Bold)
                        }
                    }

                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenUpdateAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_release_admin_button")
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Release Admin Console")
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    accent: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = accent)
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
