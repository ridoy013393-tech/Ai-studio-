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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Conversation
import com.example.data.model.Project
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.NexoraStrings
import com.example.ui.components.NexoraGlassCard
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraViolet

@Composable
fun HomeScreen(
    strings: NexoraStrings,
    userProfileState: UiState<UserProfile?>,
    conversationsState: UiState<List<Conversation>>,
    projectsState: UiState<List<Project>>,
    onNavigate: (String) -> Unit,
    onQuickPromptSubmit: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenProjectInStudio: (String) -> Unit
) {
    var promptInput by remember { mutableStateOf("") }

    val profile = (userProfileState as? UiState.Success)?.data
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Focused Greeting & AI Prompt Bar
        item {
            NexoraGlassCard(accentBorder = true) {
                Text(
                    text = profile?.displayName?.takeIf { it.isNotBlank() }?.let { "Hi, $it" }
                        ?: strings.welcomeGreeting,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        brush = Brush.linearGradient(listOf(NexoraCyan, NexoraBlue, NexoraViolet))
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))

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

                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AssistChip(
                            onClick = { onNavigate(NexoraRoutes.AI_CHAT) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = NexoraCyan)
                            },
                            label = { Text(strings.aiChat) },
                            modifier = Modifier.testTag("quick_action_${NexoraRoutes.AI_CHAT}")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { onNavigate(NexoraRoutes.CODING_STUDIO) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp), tint = NexoraBlue)
                            },
                            label = { Text(strings.codingStudio) },
                            modifier = Modifier.testTag("quick_action_${NexoraRoutes.CODING_STUDIO}")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { onNavigate(NexoraRoutes.CREATE) },
                            leadingIcon = {
                                Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = NexoraViolet)
                            },
                            label = { Text(strings.navCreate) },
                            modifier = Modifier.testTag("quick_action_${NexoraRoutes.CREATE}")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { onNavigate(NexoraRoutes.MODEL_SELECTION) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp), tint = NexoraCyan)
                            },
                            label = { Text("OpenRouter") },
                            modifier = Modifier.testTag("quick_action_${NexoraRoutes.MODEL_SELECTION}")
                        )
                    }
                }
            }
        }

        // 2. Recent Conversations (compact; only shown when present or 1-line link)
        if (conversations.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = strings.recentConversations, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onNavigate(NexoraRoutes.AI_CHAT) }) {
                        Text("Open Chat")
                    }
                }
            }

            items(conversations.take(4), key = { it.id }) { conv ->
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
                        Text(
                            text = conv.modelId.take(14),
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraCyan
                        )
                    }
                }
            }
        }

        // 3. Recent Projects (hidden when empty to avoid clutter)
        if (projects.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = strings.recentProjects, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { onNavigate(NexoraRoutes.PROJECTS) }) {
                        Text("All Projects")
                    }
                }
            }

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
