package com.example.ui.components

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiModelDescriptor
import com.example.data.model.ChatMessage
import com.example.data.model.CustomProviderConfig
import com.example.data.model.ProviderType
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.utils.DocumentParseResult
import com.example.utils.DocumentParser

@Composable
fun ModelSelectorDropdown(
    models: List<AiModelDescriptor>,
    activeModelId: String,
    providerConfig: CustomProviderConfig,
    onSelectModel: (ProviderType, String) -> Unit,
    onOpenModelConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val activeModel = models.firstOrNull {
        it.id == activeModelId && it.providerType == providerConfig.providerType
    } ?: models.firstOrNull { it.id == activeModelId }

    val isCurrentUsable = activeModel?.verifiedAvailable == true

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(
                    1.dp,
                    if (isCurrentUsable) NexoraCyan.copy(alpha = 0.38f) else NexoraAmber.copy(alpha = 0.45f),
                    RoundedCornerShape(50)
                )
                .clickable { expanded = true }
                .testTag("header_model_selector")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isCurrentUsable) NexoraEmerald else NexoraAmber)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = activeModel?.displayName?.substringBefore(" (")?.take(16)
                        ?: activeModelId.substringAfter('/').take(16),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Select AI Model",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 270.dp, max = 340.dp)
        ) {
            Text(
                text = "Select AI Model",
                style = MaterialTheme.typography.labelLarge,
                color = NexoraCyan,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
            HorizontalDivider()
            models.forEach { model ->
                val isSelected = model.id == activeModelId && model.providerType == providerConfig.providerType
                val statusLabel = when {
                    isSelected && model.verifiedAvailable -> "Active"
                    model.verifiedAvailable -> "Available"
                    model.providerType == ProviderType.FIREBASE_AI_LOGIC -> "Unconfigured"
                    else -> "Needs Key"
                }
                val statusColor = when {
                    isSelected && model.verifiedAvailable -> NexoraEmerald
                    model.verifiedAvailable -> NexoraCyan
                    else -> NexoraAmber
                }

                DropdownMenuItem(
                    enabled = model.verifiedAvailable,
                    text = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = model.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                            Text(
                                text = model.providerType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = NexoraEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelectModel(model.providerType, model.id)
                    },
                    modifier = Modifier.testTag("model_option_${model.id}")
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Configure Providers & Keys", color = NexoraCyan, fontWeight = FontWeight.SemiBold) },
                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = NexoraCyan) },
                onClick = {
                    expanded = false
                    onOpenModelConfig()
                }
            )
        }
    }
}

@Composable
fun ChatMessageThread(
    messages: List<ChatMessage>,
    streamingReply: String?,
    isGenerating: Boolean,
    listState: LazyListState,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            val isUser = msg.role == "user"
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 780.dp),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        shape = if (isUser) {
                            RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                        } else {
                            RoundedCornerShape(18.dp)
                        },
                        color = if (isUser) {
                            NexoraCyan.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        modifier = Modifier
                            .widthIn(max = if (isUser) 560.dp else 780.dp)
                            .let {
                                if (!isUser) it.fillMaxWidth() else it
                            }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUser) "You" else (msg.modelId?.substringAfter('/') ?: "NEXORA AI"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) NexoraCyan else NexoraViolet,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(msg.content)) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy response",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    if (!isUser && msg == messages.lastOrNull()) {
                                        IconButton(
                                            onClick = onRegenerate,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Refresh,
                                                contentDescription = "Regenerate response",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (!msg.attachmentName.isNullOrBlank()) {
                                AssistChip(
                                    onClick = {},
                                    label = { Text("Attached: ${msg.attachmentName}") }
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            MarkdownMessageText(markdown = msg.content)
                        }
                    }
                }
            }
        }

        if (isGenerating || !streamingReply.isNullOrBlank()) {
            item(key = "streaming_bubble") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 780.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = NexoraCyan
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (streamingReply.isNullOrBlank()) "Thinking..." else "Streaming...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NexoraCyan
                                )
                            }
                            if (!streamingReply.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                MarkdownMessageText(markdown = streamingReply)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    placeholder: String,
    isGenerating: Boolean,
    enterToSend: Boolean,
    onSendMessage: (
        prompt: String,
        attachedBitmap: Bitmap?,
        attachedPdfBytes: ByteArray?,
        attachmentName: String?,
        attachmentMime: String?
    ) -> Unit,
    onStopGeneration: () -> Unit,
    onFallbackVoiceAssistant: () -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String = "chat_message_input",
    sendButtonTestTag: String = "chat_send_button"
) {
    val context = LocalContext.current
    var showAttachMenu by remember { mutableStateOf(false) }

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
                attachmentError = "Image error: ${e.localizedMessage}"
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

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                val merged = if (inputText.isBlank()) spoken else "${inputText.trimEnd()} $spoken"
                onInputChange(merged)
            }
        }
    }

    fun dispatchSend() {
        val combinedPrompt = (attachedTextPrefix ?: "") + inputText
        if (combinedPrompt.isNotBlank() || attachedBitmap != null || attachedPdfBytes != null) {
            onSendMessage(
                combinedPrompt,
                attachedBitmap,
                attachedPdfBytes,
                attachedName,
                attachedMime
            )
            onInputChange("")
            attachedBitmap = null
            attachedPdfBytes = null
            attachedTextPrefix = null
            attachedName = null
            attachedMime = null
            attachmentError = null
        }
    }

    val canSend = inputText.isNotBlank() || attachedBitmap != null || attachedPdfBytes != null || attachedTextPrefix != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 780.dp)
    ) {
        if (attachmentError != null) {
            Text(
                text = attachmentError.orEmpty(),
                color = NexoraErrorRed,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        if (attachedName != null) {
            Surface(
                color = NexoraViolet.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Attached: $attachedName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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
                                attachedMime = null
                            }
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                    RoundedCornerShape(26.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(NexoraCyan),
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (enterToSend &&
                                    keyEvent.key == Key.Enter &&
                                    keyEvent.type == KeyEventType.KeyDown &&
                                    !keyEvent.isShiftPressed
                                ) {
                                    if (!isGenerating && canSend) {
                                        dispatchSend()
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            .testTag(inputTestTag)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(
                                onClick = { showAttachMenu = true },
                                modifier = Modifier.testTag("chat_attach_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Attach image or file",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showAttachMenu,
                                onDismissRequest = { showAttachMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Upload Image") },
                                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        imagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Upload File (PDF / Code / Docs)") },
                                    leadingIcon = { Icon(Icons.Rounded.AttachFile, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        docPicker.launch(arrayOf("*/*"))
                                    }
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to NEXORA AI")
                                }
                                runCatching { speechLauncher.launch(intent) }
                                    .onFailure { onFallbackVoiceAssistant() }
                            },
                            modifier = Modifier.testTag("chat_mic_button")
                        ) {
                            Icon(
                                Icons.Rounded.Mic,
                                contentDescription = "Voice input",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isGenerating) {
                        IconButton(
                            onClick = onStopGeneration,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(NexoraErrorRed.copy(alpha = 0.2f))
                                .testTag("chat_stop_button")
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = "Stop generation",
                                tint = NexoraErrorRed,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = ::dispatchSend,
                            enabled = canSend,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) NexoraCyan else MaterialTheme.colorScheme.surface
                                )
                                .testTag(sendButtonTestTag)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = if (canSend) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
