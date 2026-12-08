package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.UiState
import com.example.localization.NexoraStrings
import com.example.ui.components.NexoraGlassCard
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraPinkAccent
import com.example.ui.theme.NexoraViolet

private data class MoreMenuItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val route: String,
    val badgeCount: Int = 0
)

@Composable
fun MoreScreen(
    strings: NexoraStrings,
    notificationsState: UiState<List<AppNotification>>,
    onNavigate: (String) -> Unit
) {
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unread = notifications.count { !it.read }

    val itemsList = remember(strings, unread) {
        listOf(
            MoreMenuItem(strings.notifications, "System alerts, build updates & inbox", Icons.Rounded.Notifications, NexoraPinkAccent, NexoraRoutes.NOTIFICATIONS, unread),
            MoreMenuItem(strings.aiChat, "Streaming multi-turn chat, Markdown & Bangla/English", Icons.AutoMirrored.Rounded.Chat, NexoraCyan, NexoraRoutes.AI_CHAT),
            MoreMenuItem(strings.codingStudio, "Multi-tab IDE, explorer, templates & ZIP export", Icons.Rounded.Code, NexoraBlue, NexoraRoutes.CODING_STUDIO),
            MoreMenuItem(strings.androidBuilder, "Generate Kotlin, Java, Flutter & RN projects", Icons.Rounded.Android, NexoraEmerald, NexoraRoutes.ANDROID_BUILDER),
            MoreMenuItem(strings.apkBuilder, "Project validation, build worker & local Gradle guide", Icons.Rounded.Build, NexoraViolet, NexoraRoutes.APK_BUILDER),
            MoreMenuItem(strings.websiteBuilder, "Responsive websites with live WebView preview", Icons.Rounded.Language, NexoraCyan, NexoraRoutes.WEBSITE_BUILDER),
            MoreMenuItem(strings.desktopBuilder, "Electron, Python, .NET & Tauri scaffolding", Icons.Rounded.DesktopWindows, NexoraBlue, NexoraRoutes.DESKTOP_BUILDER),
            MoreMenuItem(strings.aiResearch, "Live evidence search, citations & reports", Icons.Rounded.Public, NexoraEmerald, NexoraRoutes.AI_RESEARCH),
            MoreMenuItem(strings.imageGenerator, "Gemini Nano Banana visual studio & gallery", Icons.Rounded.Image, NexoraPinkAccent, NexoraRoutes.IMAGE_GENERATOR),
            MoreMenuItem(strings.voiceAssistant, "Microphone speech-to-text & spoken replies", Icons.Rounded.Mic, NexoraCyan, NexoraRoutes.VOICE_ASSISTANT),
            MoreMenuItem(strings.documentAi, "PDF, DOCX, XLSX, PPTX, CSV & Code intelligence", Icons.Rounded.Description, NexoraViolet, NexoraRoutes.DOCUMENT_AI),
            MoreMenuItem(strings.modelSelection, "Gemini, OpenAI-compatible & OpenRouter adapters", Icons.Rounded.Tune, NexoraBlue, NexoraRoutes.MODEL_SELECTION),
            MoreMenuItem(strings.usageDashboard, "Real AI requests, estimated tokens & errors", Icons.Rounded.Analytics, NexoraEmerald, NexoraRoutes.USAGE_DASHBOARD),
            MoreMenuItem(strings.settings, "Theme, language, privacy, export & account", Icons.Rounded.Settings, NexoraCyan, NexoraRoutes.SETTINGS),
            MoreMenuItem(strings.helpAndSupport, "Architecture guide, APK build steps & troubleshooting", Icons.AutoMirrored.Rounded.HelpOutline, NexoraViolet, NexoraRoutes.HELP_SUPPORT)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(text = strings.allModules, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "15 integrated Nexora AI operating system modules",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        items(itemsList, key = { it.route }) { item ->
            NexoraGlassCard(
                modifier = Modifier
                    .clickable { onNavigate(item.route) }
                    .testTag("more_item_${item.route}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(item.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(item.icon, contentDescription = item.title, tint = item.accent)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                if (item.badgeCount > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Badge { Text("${item.badgeCount}") }
                                }
                            }
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
