package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.Conversation
import com.example.data.model.Project
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.NexoraStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.NexoraLogoMark
import com.example.ui.components.StatMetricPill
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraViolet

private data class QuickActionItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val route: String
)

@Composable
fun HomeScreen(
    strings: NexoraStrings,
    userProfileState: UiState<UserProfile?>,
    conversationsState: UiState<List<Conversation>>,
    projectsState: UiState<List<Project>>,
    notificationsState: UiState<List<AppNotification>>,
    activeModelId: String,
    activeProviderLabel: String,
    onNavigate: (String) -> Unit,
    onQuickPromptSubmit: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenProjectInStudio: (String) -> Unit
) {
    var promptInput by remember { mutableStateOf("") }

    val profile = (userProfileState as? UiState.Success)?.data
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = notifications.count { !it.read }

    val quickActions = remember(strings) {
        listOf(
            QuickActionItem(strings.aiChat, "Streaming Chat", Icons.AutoMirrored.Rounded.Chat, NexoraCyan, NexoraRoutes.AI_CHAT),
            QuickActionItem(strings.codingStudio, "Multi-tab IDE", Icons.Rounded.Code, NexoraBlue, NexoraRoutes.CODING_STUDIO),
            QuickActionItem(strings.androidBuilder, "Kotlin & Compose", Icons.Rounded.Android, NexoraEmerald, NexoraRoutes.ANDROID_BUILDER),
            QuickActionItem(strings.autonomousEngineer, "Auto Agent", Icons.Rounded.SmartToy, NexoraViolet, NexoraRoutes.CREATE),
            QuickActionItem(strings.aiResearch, "Live Evidence", Icons.Rounded.Public, NexoraCyan, NexoraRoutes.AI_RESEARCH),
            QuickActionItem(strings.documentAi, "PDF/DOCX/CSV", Icons.Rounded.Description, NexoraBlue, NexoraRoutes.DOCUMENT_AI),
            QuickActionItem(strings.websiteBuilder, "Web + Preview", Icons.Rounded.Language, NexoraViolet, NexoraRoutes.WEBSITE_BUILDER),
            QuickActionItem(strings.imageGenerator, "Nano Banana", Icons.Rounded.Image, NexoraEmerald, NexoraRoutes.IMAGE_GENERATOR),
            QuickActionItem(strings.voiceAssistant, "Speech & TTS", Icons.Rounded.Mic, NexoraCyan, NexoraRoutes.VOICE_ASSISTANT)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Welcome Hero & User Account Bar
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexora_hero_1796753288842),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.32f)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                NexoraLogoMark(size = 42.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            brush = Brush.linearGradient(listOf(NexoraCyan, NexoraBlue, NexoraViolet))
                                        )
                                    )
                                    Text(
                                        text = profile?.displayName?.ifBlank { "Nexora Architect" } ?: "Welcome back",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = NexoraCyan.copy(alpha = 0.14f),
                                    modifier = Modifier.clickable { onNavigate(NexoraRoutes.MODEL_SELECTION) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(NexoraEmerald)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = activeModelId.take(18),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NexoraCyan
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (!profile?.photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = profile?.photoUrl,
                                        contentDescription = "User profile avatar",
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { onNavigate(NexoraRoutes.PROFILE) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = strings.welcomeGreeting,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Active Provider: $activeProviderLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = {
                                Text(
                                    text = strings.askAnythingHint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NexoraCyan)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (promptInput.isNotBlank()) {
                                            val q = promptInput
                                            promptInput = ""
                                            onQuickPromptSubmit(q)
                                        }
                                    },
                                    modifier = Modifier.testTag("home_send_prompt_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Start AI Chat", tint = NexoraCyan)
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (promptInput.isNotBlank()) {
                                    val q = promptInput
                                    promptInput = ""
                                    onQuickPromptSubmit(q)
                                }
                            }),
                            shape = MaterialTheme.shapes.medium,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NexoraCyan,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.58f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_ai_input")
                        )
                    }
                }
            }
        }

        // 2. Real Usage Statistics + Model Status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricPill(
                    label = "AI Requests",
                    value = (profile?.totalRequests ?: 0L).toString(),
                    accent = NexoraCyan,
                    modifier = Modifier.weight(1f)
                )
                StatMetricPill(
                    label = "Est. Tokens",
                    value = (profile?.totalEstimatedTokens ?: 0L).toString(),
                    accent = NexoraBlue,
                    modifier = Modifier.weight(1f)
                )
                StatMetricPill(
                    label = "Projects",
                    value = projects.size.toString(),
                    accent = NexoraViolet,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Notifications Preview Card (opens More -> Notifications)
        item {
            NexoraGlassCard(
                modifier = Modifier.clickable { onNavigate(NexoraRoutes.NOTIFICATIONS) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NexoraViolet.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = NexoraViolet)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "${strings.notificationsPreview} (${unreadCount} unread)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = notifications.firstOrNull()?.title ?: "No alerts in inbox",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open notifications")
                }
            }
        }

        // 4. Quick Launch Horizontal Rail
        item {
            Column {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(quickActions) { action ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .width(142.dp)
                                .clickable { onNavigate(action.route) }
                                .testTag("quick_action_${action.route}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(action.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(action.icon, contentDescription = action.title, tint = action.accent)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = action.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Recent Conversations
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = strings.recentConversations, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onNavigate(NexoraRoutes.AI_CHAT) }) {
                    Text("Open Chat")
                }
            }
        }

        if (conversations.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    title = "No Recent Conversations",
                    subtitle = strings.emptyChats
                )
            }
        } else {
            items(conversations.take(3), key = { it.id }) { conv ->
                NexoraGlassCard(
                    modifier = Modifier.clickable { onOpenConversation(conv.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = conv.lastMessagePreview.ifBlank { "${conv.messageCount} messages" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AssistChip(
                            onClick = { onOpenConversation(conv.id) },
                            label = { Text(conv.modelId.take(14), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // 6. Recent Projects & Files Shortcut
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = strings.recentProjects, style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onNavigate(NexoraRoutes.PROJECTS) }) {
                    Text("All Projects")
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Folder,
                    title = "No Projects Created",
                    subtitle = strings.emptyProjects
                )
            }
        } else {
            items(projects.take(3), key = { it.id }) { proj ->
                NexoraGlassCard(
                    modifier = Modifier.clickable { onOpenProjectInStudio(proj.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${proj.framework} • ${proj.fileCount} files",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Rounded.Code, contentDescription = "Open in Coding Studio", tint = NexoraCyan)
                    }
                }
            }
        }
    }
}
