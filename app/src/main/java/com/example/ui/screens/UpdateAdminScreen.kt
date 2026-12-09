package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.SyntaxHighlightedCodeBlock
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.update.AppReleaseMetadata
import com.example.update.UpdateVerifier
import com.example.utils.ZipExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAdminScreen(
    currentUserId: String,
    isAppAdmin: Boolean,
    publishedRelease: AppReleaseMetadata?,
    adminStatusMessage: String?,
    onLoadDraft: () -> Unit,
    onPublishRelease: (AppReleaseMetadata) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val installedCertSha = remember(context) {
        UpdateVerifier.getInstalledSigningCertSha256(context).orEmpty()
    }
    val todayDate = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    LaunchedEffect(Unit) {
        onLoadDraft()
    }

    var versionName by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.versionName ?: "${BuildConfig.VERSION_NAME}.1")
    }
    var versionCodeText by remember(publishedRelease) {
        val nextCode = (publishedRelease?.versionCode ?: BuildConfig.VERSION_CODE.toLong()).coerceAtLeast(BuildConfig.VERSION_CODE.toLong() + 1L)
        mutableStateOf(nextCode.toString())
    }
    var minSupportedText by remember(publishedRelease) {
        mutableStateOf((publishedRelease?.minimumSupportedVersionCode ?: 1L).toString())
    }
    var mandatory by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.mandatory ?: false)
    }
    var enabled by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.enabled ?: true)
    }
    var releaseDate by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.releaseDate?.ifBlank { todayDate } ?: todayDate)
    }
    var description by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.description ?: "Performance improvements, bug fixes, and ChatGPT-style UI polish.")
    }
    var releaseNotesText by remember(publishedRelease) {
        mutableStateOf(
            publishedRelease?.releaseNotes?.joinToString("\n")
                ?: "Improved AI streaming latency\nEnhanced dark mode contrast\nBug fixes and stability improvements"
        )
    }
    var downloadUrl by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.downloadUrl ?: "")
    }
    var sha256 by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.sha256 ?: "")
    }
    var fileSizeText by remember(publishedRelease) {
        mutableStateOf((publishedRelease?.fileSizeBytes ?: 0L).takeIf { it > 0L }?.toString() ?: "")
    }
    var playStoreUrl by remember(publishedRelease) {
        mutableStateOf(publishedRelease?.playStoreUrl ?: "")
    }
    var exportedNotice by remember { mutableStateOf<String?>(null) }

    val parsedVersionCode = versionCodeText.toLongOrNull() ?: 0L
    val parsedMinSupported = (minSupportedText.toLongOrNull() ?: 1L).coerceAtLeast(1L)
    val parsedFileSize = fileSizeText.toLongOrNull() ?: 0L
    val draftMetadata = AppReleaseMetadata(
        versionName = versionName.trim(),
        versionCode = parsedVersionCode,
        minimumSupportedVersionCode = parsedMinSupported,
        mandatory = mandatory,
        releaseDate = releaseDate.trim(),
        releaseNotes = releaseNotesText.lines().map { it.trim() }.filter { it.isNotEmpty() },
        description = description.trim(),
        downloadUrl = downloadUrl.trim(),
        sha256 = sha256.trim().lowercase(),
        fileSizeBytes = parsedFileSize,
        expectedPackageName = BuildConfig.APPLICATION_ID,
        expectedSigningSha256 = installedCertSha,
        enabled = enabled,
        playStoreUrl = playStoreUrl.trim()
    )

    val previewJson = remember(draftMetadata) {
        UpdateVerifier.toReleaseMetadataJson(draftMetadata)
    }

    val isVersionHigher = parsedVersionCode > BuildConfig.VERSION_CODE.toLong()
    val isUrlValid = UpdateVerifier.isValidHttpsUrl(downloadUrl)
    val isShaValid = UpdateVerifier.isValidSha256Hex(sha256)
    val canPublishToCloud = isAppAdmin && versionName.isNotBlank() && isVersionHigher && (!enabled || (isUrlValid && isShaValid))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Release Admin", style = MaterialTheme.typography.titleMedium) },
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = NexoraCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Installed Package & Signing Info", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Application ID: ${BuildConfig.APPLICATION_ID}\n" +
                            "Current Version: v${BuildConfig.VERSION_NAME} (versionCode ${BuildConfig.VERSION_CODE})\n" +
                            "Signing SHA-256: ${installedCertSha.ifBlank { "Unavailable in test environment" }}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAppAdmin) NexoraEmerald.copy(alpha = 0.15f) else NexoraAmber.copy(alpha = 0.15f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = if (isAppAdmin) NexoraEmerald else NexoraAmber
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isAppAdmin) {
                                    "Admin verified ($currentUserId). Authorized to publish Firestore /appReleases/android_latest."
                                } else {
                                    "Read-only JSON export mode. Add /appAdmins/$currentUserId in Firestore to enable cloud publishing."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isAppAdmin) NexoraEmerald else NexoraAmber
                            )
                        }
                    }
                }
            }

            if (!adminStatusMessage.isNullOrBlank()) {
                item {
                    NexoraGlassCard(accentBorder = true) {
                        Text(adminStatusMessage, style = MaterialTheme.typography.bodySmall, color = NexoraCyan)
                    }
                }
            }

            item {
                NexoraGlassCard {
                    Text("Release Metadata", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = versionName,
                        onValueChange = { versionName = it },
                        label = { Text("Latest versionName (e.g. 1.1.0)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_version_name_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = versionCodeText,
                            onValueChange = { versionCodeText = it.filter(Char::isDigit) },
                            label = { Text("versionCode (> ${BuildConfig.VERSION_CODE})") },
                            isError = !isVersionHigher,
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("admin_version_code_input")
                        )
                        OutlinedTextField(
                            value = minSupportedText,
                            onValueChange = { minSupportedText = it.filter(Char::isDigit) },
                            label = { Text("Min Supported Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!isVersionHigher) {
                        Text(
                            text = "versionCode must strictly exceed current installed ${BuildConfig.VERSION_CODE}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraErrorRed
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = releaseDate,
                        onValueChange = { releaseDate = it },
                        label = { Text("Release Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Update Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = releaseNotesText,
                        onValueChange = { releaseNotesText = it },
                        label = { Text("What's New (one bullet per line)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = downloadUrl,
                        onValueChange = { downloadUrl = it },
                        label = { Text("HTTPS Signed APK URL") },
                        placeholder = { Text("https://releases.yourdomain.com/nexora-v1.1.apk") },
                        isError = downloadUrl.isNotBlank() && !isUrlValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_download_url_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = sha256,
                        onValueChange = { sha256 = it },
                        label = { Text("APK SHA-256 Checksum (64 hex chars)") },
                        isError = sha256.isNotBlank() && !isShaValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_sha256_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fileSizeText,
                            onValueChange = { fileSizeText = it.filter(Char::isDigit) },
                            label = { Text("APK Size (bytes)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = playStoreUrl,
                            onValueChange = { playStoreUrl = it },
                            label = { Text("Play Store URL (optional)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Enable Update Rollout", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Turn off to pause this release", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Mandatory Update", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Blocks dismissal until updated", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = mandatory, onCheckedChange = { mandatory = it })
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { onPublishRelease(draftMetadata) },
                        enabled = canPublishToCloud,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NexoraCyan,
                            contentColor = Color(0xFF04131A)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("admin_publish_button")
                    ) {
                        Icon(Icons.Rounded.Publish, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isAppAdmin) "Publish Release to Firestore" else "Admin Role Required to Publish",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                NexoraGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Canonical update.json", style = MaterialTheme.typography.titleMedium)
                        Row {
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(previewJson))
                                exportedNotice = "Copied update.json to clipboard."
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy JSON")
                            }
                            OutlinedButton(onClick = {
                                ZipExporter.exportTextAndShare(
                                    context = context,
                                    fileName = "update.json",
                                    content = previewJson,
                                    mimeType = "application/json"
                                )
                                exportedNotice = "Exported update.json for HTTPS hosting."
                            }) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export")
                            }
                        }
                    }
                    if (exportedNotice != null) {
                        Text(exportedNotice.orEmpty(), color = NexoraEmerald, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SyntaxHighlightedCodeBlock(
                        code = previewJson,
                        language = "json",
                        showLineNumbers = false
                    )
                }
            }
        }
    }
}
