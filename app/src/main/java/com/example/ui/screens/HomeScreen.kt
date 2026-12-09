package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.localization.NexoraStrings
import com.example.ui.components.ChatComposerBar
import com.example.ui.components.ChatMessageThread
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.NexoraLogoMark
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet

private data class SuggestedPromptCard(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val promptToPrefill: String? = null,
    val routeToNavigate: String? = null
)

@Composable
fun HomeScreen(
    strings: NexoraStrings,
    activeConversationId: String?,
    conversationsState: UiState<List<Conversation>>,
    messagesState: UiState<List<ChatMessage>>,
    streamingReply: String?,
    isGenerating: Boolean,
    chatError: String?,
    enterToSend: Boolean,
    showSuggestedPrompts: Boolean,
    onNavigate: (String) -> Unit,
    onSendMessage: (String, Bitmap?, ByteArray?, String?, String?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onOpenConversation: (String) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val showEmptyGreeting = activeConversationId == null && messages.isEmpty() && !isGenerating && streamingReply == null

    LaunchedEffect(messages.size, streamingReply, isGenerating) {
        val totalItems = messages.size + if (isGenerating || !streamingReply.isNullOrBlank()) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem((totalItems - 1).coerceAtLeast(0))
        }
    }

    val suggestedActions = remember {
        listOf(
            SuggestedPromptCard(
                title = "Write something",
                subtitle = "Draft emails, stories, or crisp technical specs",
                icon = Icons.Rounded.EditNote,
                accent = NexoraCyan,
                promptToPrefill = "Help me write a clear and concise "
            ),
            SuggestedPromptCard(
                title = "Generate code",
                subtitle = "Clean Kotlin, TypeScript, Python & unit tests",
                icon = Icons.Rounded.Code,
                accent = NexoraBlue,
                promptToPrefill = "Write production-ready code with tests for "
            ),
            SuggestedPromptCard(
                title = "Explain a topic",
                subtitle = "Break down complex systems step by step",
                icon = Icons.Rounded.Lightbulb,
                accent = NexoraViolet,
                promptToPrefill = "Explain clearly with practical examples: "
            ),
            SuggestedPromptCard(
                title = "Analyze a document",
                subtitle = "Summarize PDF, DOCX, CSV, and code files",
                icon = Icons.Rounded.Description,
                accent = NexoraEmerald,
                routeToNavigate = NexoraRoutes.DOCUMENT_AI
            ),
            SuggestedPromptCard(
                title = "Build an application",
                subtitle = "Scaffold full Android, Web, or Desktop apps",
                icon = Icons.Rounded.RocketLaunch,
                accent = NexoraViolet,
                routeToNavigate = NexoraRoutes.CREATE
            ),
            SuggestedPromptCard(
                title = "Research a topic",
                subtitle = "Live evidence search & verified citations",
                icon = Icons.Rounded.Public,
                accent = NexoraCyan,
                routeToNavigate = NexoraRoutes.AI_RESEARCH
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (showEmptyGreeting) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)
                ) {
                    val columns = if (maxWidth >= 660.dp) 3 else 2

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_empty_lazy_column"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(10.dp))
                            NexoraLogoMark(size = 56.dp)
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = strings.homeGreetingTitle,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    brush = Brush.linearGradient(listOf(NexoraCyan, NexoraBlue, NexoraViolet))
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.homeGreetingSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (showSuggestedPrompts) {
                            val rows = suggestedActions.chunked(columns)
                            items(rows.size) { rowIdx ->
                                val rowItems = rows[rowIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { card ->
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                            tonalElevation = 2.dp,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    if (card.routeToNavigate != null) {
                                                        onNavigate(card.routeToNavigate)
                                                    } else if (card.promptToPrefill != null) {
                                                        inputText = card.promptToPrefill
                                                    }
                                                }
                                                .testTag("suggested_card_${card.title.lowercase().replace(' ', '_')}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = card.icon,
                                                    contentDescription = null,
                                                    tint = card.accent,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = card.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = card.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        if (conversations.isNotEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.recentConversations,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    conversations.take(3).forEach { conv ->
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
                                                    text = conv.modelId.substringAfter('/').take(14),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NexoraCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                ChatMessageThread(
                    messages = messages,
                    streamingReply = streamingReply,
                    isGenerating = isGenerating,
                    listState = listState,
                    onRegenerate = onRegenerate,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (chatError != null) {
            Text(
                text = chatError,
                color = NexoraErrorRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 780.dp)
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            ChatComposerBar(
                inputText = inputText,
                onInputChange = { inputText = it },
                placeholder = strings.askAnythingHint,
                isGenerating = isGenerating,
                enterToSend = enterToSend,
                onSendMessage = onSendMessage,
                onStopGeneration = onStopGeneration,
                onFallbackVoiceAssistant = { onNavigate(NexoraRoutes.VOICE_ASSISTANT) },
                inputTestTag = "home_ai_input",
                sendButtonTestTag = "home_send_prompt_button"
            )
        }
    }
}
