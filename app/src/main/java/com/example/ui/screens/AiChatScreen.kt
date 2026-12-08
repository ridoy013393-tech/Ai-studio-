package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MarkdownMessageText
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.utils.DocumentParseResult
import com.example.utils.DocumentParser
import com.example.utils.ZipExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    conversationsState: UiState<List<Conversation>>,
    activeConversationId: String?,
    messagesState: UiState<List<ChatMessage>>,
    streamingReply: String?,
    isGenerating: Boolean,
    chatError: String?,
    activeModelId: String,
    language: AppLanguage,
    onBack: () -> Unit,
    onSelectConversation: (String?) -> Unit,
    onNewConversation: () -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onSendMessage: (String, Bitmap?, ByteArray?, String?, String?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onToggleLanguage: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var attachedTextPrefix by remember { mutableStateOf<String?>(null) }
    var attachedName by remember { mutableStateOf<String?>(null) }
    var attachedMime by remember { mutableStateOf<String?>(null) }
    var attachmentError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachmentError = null
            try {
                @Suppress("DEPRECATION")
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                attachedBitmap = bmp
                attachedPdfBytes = null
                attachedTextPrefix = null
                attachedName = DocumentParser.queryFileName(context, uri)
                attachedMime = "image/*"
            } catch (e: Exception) {
                attachmentError = "Failed to load image: ${e.localizedMessage}"
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            attachmentError = null
            when (val parsed = DocumentParser.parseUri(context, uri)) {
                is DocumentParseResult.PdfInlineBytes -> {
                    attachedPdfBytes = parsed.bytes
                    attachedBitmap = null
                    attachedTextPrefix = null
                    attachedName = parsed.fileName
                    attachedMime = "application/pdf"
                }
                is DocumentParseResult.TextExtracted -> {
                    attachedTextPrefix = "[Attached file: ${parsed.fileName}]\n```\n${parsed.extractedText.take(12000)}\n```\n\n"
                    attachedBitmap = null
                    attachedPdfBytes = null
                    attachedName = parsed.fileName
                    attachedMime = parsed.mimeType
                }
                is DocumentParseResult.Unsupported -> {
                    attachmentError = parsed.reason
                }
            }
        }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val activeConv = conversations.firstOrNull { it.id == activeConversationId }

    LaunchedEffect(messages.size, streamingReply) {
        if (messages.isNotEmpty() || streamingReply != null) {
            val target = (messages.size + if (streamingReply != null) 1 else 0 - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = renameTarget
                    if (target != null && renameDraft.isNotBlank()) {
                        onRenameConversation(target.id, renameDraft)
                    }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        onNewConversation()
                        showHistorySheet = false
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Chat")
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search conversations...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val filtered = conversations.filter {
                    searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
                }
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { conv ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (conv.id == activeConversationId) NexoraCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectConversation(conv.id)
                                    showHistorySheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(conv.lastMessagePreview, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    renameTarget = conv
                                    renameDraft = conv.title
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Rename")
                                }
                                IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = NexoraErrorRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeConv?.title ?: "Nexora AI Chat",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$activeModelId • ${language.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraCyan
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        onToggleLanguage(if (language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                    }) {
                        Text(if (language == AppLanguage.EN) "EN" else "বাংলা")
                    }
                    IconButton(onClick = { showHistorySheet = true }) {
                        Icon(Icons.Rounded.History, contentDescription = "Chat history")
                    }
                    IconButton(onClick = {
                        val md = buildString {
                            appendLine("# ${activeConv?.title ?: "Nexora Chat"}")
                            messages.forEach { m ->
                                appendLine("\n## ${m.role.uppercase()}")
                                appendLine(m.content)
                            }
                        }
                        ZipExporter.exportTextAndShare(context, "nexora_chat_export.md", md)
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export conversation")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isGenerating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty() && streamingReply == null) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            title = "Start a Nexora AI Session",
                            subtitle = "Ask coding, architecture, research, or general questions in English or বাংলা. Attach images, PDFs, DOCX, CSV, or code files."
                        )
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUser) NexoraCyan.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.92f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isUser) "You" else (msg.modelId ?: "Nexora AI"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) NexoraCyan else NexoraViolet
                                    )
                                    Row {
                                        IconButton(
                                            onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(15.dp))
                                        }
                                        if (!isUser && msg == messages.lastOrNull()) {
                                            IconButton(
                                                onClick = onRegenerate,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                                if (!msg.attachmentName.isNullOrBlank()) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("Attachment: ${msg.attachmentName}") }
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                MarkdownMessageText(markdown = msg.content)
                            }
                        }
                    }
                }

                if (!streamingReply.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.92f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Streaming...", style = MaterialTheme.typography.labelSmall, color = NexoraCyan)
                                Spacer(modifier = Modifier.height(4.dp))
                                MarkdownMessageText(markdown = streamingReply)
                            }
                        }
                    }
                }
            }

            if (chatError != null || attachmentError != null) {
                Text(
                    text = chatError ?: attachmentError.orEmpty(),
                    color = NexoraErrorRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (attachedName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NexoraViolet.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Attached: $attachedName", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Remove attachment",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        attachedBitmap = null
                                        attachedPdfBytes = null
                                        attachedTextPrefix = null
                                        attachedName = null
                                    }
                            )
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Rounded.Image, contentDescription = "Attach image")
                }
                IconButton(onClick = {
                    docPicker.launch(arrayOf("*/*"))
                }) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Attach file or document")
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Message Nexora AI...") },
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (isGenerating) {
                    IconButton(onClick = onStopGeneration) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop generation", tint = NexoraErrorRed)
                    }
                } else {
                    IconButton(
                        onClick = {
                            val combinedPrompt = (attachedTextPrefix ?: "") + inputText
                            if (combinedPrompt.isNotBlank() || attachedBitmap != null || attachedPdfBytes != null) {
                                onSendMessage(
                                    combinedPrompt,
                                    attachedBitmap,
                                    attachedPdfBytes,
                                    attachedName,
                                    attachedMime
                                )
                                inputText = ""
                                attachedBitmap = null
                                attachedPdfBytes = null
                                attachedTextPrefix = null
                                attachedName = null
                                attachedMime = null
                            }
                        },
                        modifier = Modifier.testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = NexoraCyan)
                    }
                }
            }
        }
    }
}
