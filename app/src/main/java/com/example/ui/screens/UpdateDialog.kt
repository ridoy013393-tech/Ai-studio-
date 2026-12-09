package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.NexoraAmber
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.update.AppReleaseMetadata
import com.example.update.UpdateState
import com.example.update.UpdateVerifier

@Composable
fun UpdateDialog(
    visible: Boolean,
    updateState: UpdateState,
    onStartUpdate: (AppReleaseMetadata, Boolean) -> Unit,
    onCancelDownload: (AppReleaseMetadata, Boolean) -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onRetryAfterPermission: (String, AppReleaseMetadata, Boolean) -> Unit,
    onRetryCheck: () -> Unit,
    onDismissOptional: () -> Unit
) {
    if (!visible || updateState is UpdateState.Idle) return

    val isMandatoryBlock = when (updateState) {
        is UpdateState.Available -> updateState.isMandatory
        is UpdateState.Failed -> updateState.isMandatory
        is UpdateState.InstallingPendingConfirmation -> updateState.release.mandatory
        is UpdateState.Downloading -> updateState.release.mandatory
        is UpdateState.Verifying -> updateState.release.mandatory
        is UpdateState.PermissionRequired -> updateState.release.mandatory
        else -> false
    }

    Dialog(
        onDismissRequest = {
            if (!isMandatoryBlock) onDismissOptional()
        },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatoryBlock,
            dismissOnClickOutside = !isMandatoryBlock
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = NexoraCyan.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(24.dp)
                )
                .testTag("update_dialog_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (updateState) {
                    UpdateState.Idle -> Unit

                    UpdateState.Checking -> {
                        UpdateHeaderRow(
                            icon = { CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = NexoraCyan) },
                            title = "Checking for Updates",
                            subtitle = "Contacting secure release channel..."
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onDismissOptional) {
                                Text("Hide")
                            }
                        }
                    }

                    is UpdateState.UpToDate -> {
                        UpdateHeaderRow(
                            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NexoraEmerald, modifier = Modifier.size(28.dp)) },
                            title = "NEXORA AI is Up to Date",
                            subtitle = "v${updateState.currentVersionName} (${updateState.currentVersionCode})"
                        )
                        Text(
                            text = "Source: ${updateState.sourceLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(onClick = onDismissOptional, modifier = Modifier.testTag("update_ok_button")) {
                                Text("Done")
                            }
                        }
                    }

                    is UpdateState.Available -> {
                        val release = updateState.release
                        UpdateHeaderRow(
                            icon = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(NexoraCyan.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NexoraCyan)
                                }
                            },
                            title = if (updateState.isMandatory) "Required Update Available" else "Update Available",
                            subtitle = "v${updateState.currentVersionName} (${updateState.currentVersionCode}) -> v${release.versionName} (${release.versionCode})"
                        )

                        if (updateState.isMandatory) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NexoraAmber.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("update_mandatory_banner")
                            ) {
                                Text(
                                    text = "This update is mandatory to keep NEXORA AI secure and compatible. Your chats, projects, and settings will stay preserved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NexoraAmber,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (release.releaseDate.isNotBlank()) {
                                MetaPill("Released ${release.releaseDate}", NexoraViolet)
                            }
                            if (release.fileSizeBytes > 0L) {
                                MetaPill(UpdateVerifier.formatBytes(release.fileSizeBytes), NexoraCyan)
                            }
                        }

                        if (release.description.isNotBlank()) {
                            Text(
                                text = release.description,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (release.releaseNotes.isNotEmpty()) {
                            Text(
                                text = "What's new",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = NexoraCyan
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                release.releaseNotes.forEach { note ->
                                    Text(
                                        text = "• $note",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = NexoraEmerald, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (updateState.isPlayStoreManaged) {
                                        "Updates via Google Play Store. User data stays intact."
                                    } else {
                                        "SHA-256 checksum & package signature verified before Android install."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)
                        ) {
                            if (!updateState.isMandatory) {
                                TextButton(
                                    onClick = onDismissOptional,
                                    modifier = Modifier.testTag("update_later_button")
                                ) {
                                    Text("Later")
                                }
                            }
                            Button(
                                onClick = { onStartUpdate(release, updateState.isMandatory) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NexoraCyan,
                                    contentColor = Color(0xFF04131A)
                                ),
                                modifier = Modifier.testTag("update_now_button")
                            ) {
                                Text(
                                    text = if (updateState.isPlayStoreManaged) "Update on Google Play" else "Update Now",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    is UpdateState.Downloading -> {
                        val pct = (updateState.progress * 100).toInt().coerceIn(0, 100)
                        UpdateHeaderRow(
                            icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(28.dp)) },
                            title = "Downloading v${updateState.release.versionName}",
                            subtitle = "${UpdateVerifier.formatBytes(updateState.bytesDownloaded)} / ${UpdateVerifier.formatBytes(updateState.totalBytes)} ($pct%)"
                        )
                        LinearProgressIndicator(
                            progress = { updateState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = NexoraCyan
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            OutlinedButton(
                                onClick = { onCancelDownload(updateState.release, updateState.release.mandatory) },
                                modifier = Modifier.testTag("update_cancel_button")
                            ) {
                                Text("Cancel")
                            }
                        }
                    }

                    is UpdateState.Verifying -> {
                        UpdateHeaderRow(
                            icon = { CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = NexoraCyan) },
                            title = "Verifying Package Integrity",
                            subtitle = updateState.stage
                        )
                        Text(
                            text = "Checking SHA-256 digest and signing certificate match before installation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateState.PermissionRequired -> {
                        UpdateHeaderRow(
                            icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = NexoraAmber, modifier = Modifier.size(28.dp)) },
                            title = "Allow App Installs",
                            subtitle = "Android requires permission for NEXORA AI to launch updates."
                        )
                        Text(
                            text = "The APK passed SHA-256 verification (${updateState.verifiedSha256.take(12)}...). Enable 'Install unknown apps' for NEXORA AI, then tap Retry Install.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            if (!updateState.release.mandatory) {
                                TextButton(onClick = onDismissOptional) { Text("Later") }
                            }
                            OutlinedButton(
                                onClick = onOpenPermissionSettings,
                                modifier = Modifier.testTag("update_permission_button")
                            ) {
                                Text("Allow Permission")
                            }
                            Button(
                                onClick = {
                                    onRetryAfterPermission(
                                        updateState.apkFilePath,
                                        updateState.release,
                                        updateState.release.mandatory
                                    )
                                },
                                modifier = Modifier.testTag("update_retry_install_button")
                            ) {
                                Text("Retry Install")
                            }
                        }
                    }

                    is UpdateState.InstallingPendingConfirmation -> {
                        UpdateHeaderRow(
                            icon = { CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = NexoraEmerald) },
                            title = "Awaiting Android Confirmation",
                            subtitle = updateState.statusMessage
                        )
                        Text(
                            text = "Confirm 'Update' in Android's system dialog. Your existing login session, chats, projects, and settings remain intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    is UpdateState.InstallSucceeded -> {
                        UpdateHeaderRow(
                            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NexoraEmerald, modifier = Modifier.size(28.dp)) },
                            title = "Update Installed",
                            subtitle = "NEXORA AI v${updateState.release.versionName} (${updateState.release.versionCode}) is ready."
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Button(onClick = onDismissOptional) {
                                Text("Continue")
                            }
                        }
                    }

                    is UpdateState.Failed -> {
                        UpdateHeaderRow(
                            icon = { Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = NexoraErrorRed, modifier = Modifier.size(28.dp)) },
                            title = "Update Failed",
                            subtitle = if (updateState.isMandatory) "Mandatory update could not complete" else "Unable to complete update"
                        )
                        Text(
                            text = updateState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraErrorRed
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            if (!updateState.isMandatory) {
                                TextButton(onClick = onDismissOptional) { Text("Close") }
                            }
                            if (updateState.canRetry) {
                                Button(
                                    onClick = {
                                        val release = updateState.release
                                        if (release != null) {
                                            onStartUpdate(release, updateState.isMandatory)
                                        } else {
                                            onRetryCheck()
                                        }
                                    },
                                    modifier = Modifier.testTag("update_retry_button")
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateHeaderRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        icon()
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetaPill(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
