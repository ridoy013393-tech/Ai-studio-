package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedImageRecord
import com.example.data.model.UiState
import com.example.ui.components.NexoraGlassCard
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.utils.ZipExporter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGeneratorScreen(
    imageUiState: UiState<Bitmap>?,
    historyState: UiState<List<GeneratedImageRecord>>,
    onBack: () -> Unit,
    onGenerateImage: (prompt: String, style: String, aspectRatio: String, modelId: String) -> Unit
) {
    val context = LocalContext.current
    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("Digital Art") }
    var selectedAspect by remember { mutableStateOf("1:1") }
    var selectedModel by remember { mutableStateOf("gemini-nano-banana-2.1") }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    val styles = listOf("Digital Art", "Photorealistic", "Cyberpunk", "Minimalist Vector", "3D Render", "UI Concept")
    val aspects = listOf("1:1", "16:9", "9:16", "4:3", "3:4")
    val models = listOf("gemini-nano-banana-2.1", "gemini-3-pro-image", "gemini-3.1-flash-lite-image")
    val history = (historyState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Image Generator", style = MaterialTheme.typography.titleMedium) },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NexoraGlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = NexoraCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gemini Nano Banana Studio", style = MaterialTheme.typography.titleLarge)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Native Gemini image synthesis via Firebase AI Logic (requires Blaze plan quota).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Image Prompt") },
                        placeholder = { Text("e.g., Futuristic neural workspace overlooking neon Tokyo") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Style", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(styles) { s ->
                            FilterChip(selected = selectedStyle == s, onClick = { selectedStyle = s }, label = { Text(s) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(aspects) { a ->
                            FilterChip(selected = selectedAspect == a, onClick = { selectedAspect = a }, label = { Text(a) })
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Model", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(models) { m ->
                            FilterChip(selected = selectedModel == m, onClick = { selectedModel = m }, label = { Text(m) })
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            saveFeedback = null
                            onGenerateImage(prompt, selectedStyle, selectedAspect, selectedModel)
                        },
                        enabled = prompt.isNotBlank() && imageUiState !is UiState.Loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Image")
                    }
                }
            }

            when (val state = imageUiState) {
                is UiState.Loading -> {
                    item {
                        NexoraGlassCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = NexoraCyan)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Synthesizing image (typically 20–60s)...")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        NexoraGlassCard {
                            Image(
                                bitmap = state.data.asImageBitmap(),
                                contentDescription = "Generated artwork",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    ZipExporter.saveBitmapToGallery(context, state.data, prompt)
                                        .onSuccess { saveFeedback = it }
                                        .onFailure { saveFeedback = "Save failed: ${it.localizedMessage}" }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save to Gallery")
                            }
                            if (saveFeedback != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(saveFeedback.orEmpty(), color = NexoraEmerald, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        NexoraGlassCard {
                            Text("Image Generation Error", color = NexoraErrorRed, style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(state.message, color = NexoraErrorRed, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                null -> Unit
            }

            if (history.isNotEmpty()) {
                item {
                    Text("Generation Gallery History", style = MaterialTheme.typography.titleLarge)
                }
                items(history, key = { it.id }) { rec ->
                    val localBmp = remember(rec.localFileName) { ZipExporter.loadLocalBitmap(context, rec.localFileName) }
                    NexoraGlassCard {
                        if (localBmp != null) {
                            Image(
                                bitmap = localBmp.asImageBitmap(),
                                contentDescription = rec.prompt,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(rec.prompt, style = MaterialTheme.typography.titleMedium)
                        Text("${rec.style} • ${rec.aspectRatio} • ${rec.modelId}", style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    voiceReply: String?,
    isVoiceBusy: Boolean,
    language: AppLanguage,
    onBack: () -> Unit,
    onSendTranscript: (String, onFinished: (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var transcript by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("Tap microphone or type below to talk with Nexora Voice AI.") }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = if (language == AppLanguage.BN) Locale.forLanguageTag("bn-BD") else Locale.US
                ttsReady = true
            }
        }
        instance
    }

    val recognizerAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    val speechRecognizer = remember(context) {
        if (recognizerAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    DisposableEffect(Unit) {
        onDispose {
            speechRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    fun startSpeechCapture() {
        if (speechRecognizer == null) {
            voiceStatus = "Speech recognition service is unavailable on this device/emulator. Type your message below."
            return
        }
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                voiceStatus = "Listening..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Speech capture error code: $error. Try again or type below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    transcript = text
                    voiceStatus = "Processing voice request..."
                    onSendTranscript(text) { reply ->
                        if (ttsReady) tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "nexora_voice")
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) transcript = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == AppLanguage.BN) "bn-BD" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechCapture()
        } else {
            voiceStatus = "Microphone permission denied. Grant RECORD_AUDIO in settings or use text input."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Voice Assistant", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            NexoraGlassCard(accentBorder = true) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(if (isListening) NexoraErrorRed.copy(alpha = 0.2f) else NexoraCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = "Voice microphone",
                            tint = if (isListening) NexoraErrorRed else NexoraCyan,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(voiceStatus, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (isListening) {
                                    speechRecognizer?.stopListening()
                                    isListening = false
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) startSpeechCapture() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) NexoraErrorRed else NexoraCyan
                            )
                        ) {
                            Text(if (isListening) "Stop Mic" else "Start Speaking")
                        }

                        OutlinedButton(onClick = { tts.stop() }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop Audio")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = transcript,
                onValueChange = { transcript = it },
                label = { Text("Voice Transcript / Manual Input") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onSendTranscript(transcript) { reply ->
                        if (ttsReady) tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "nexora_voice")
                    }
                },
                enabled = transcript.isNotBlank() && !isVoiceBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isVoiceBusy) "Thinking..." else "Ask & Speak Reply")
            }

            if (!voiceReply.isNullOrBlank()) {
                NexoraGlassCard {
                    Text("Nexora Voice Reply", style = MaterialTheme.typography.titleMedium, color = NexoraViolet)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(voiceReply, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
