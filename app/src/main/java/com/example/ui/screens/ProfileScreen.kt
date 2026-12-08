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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.NexoraStrings
import com.example.ui.auth.performSignOut
import com.example.ui.components.NexoraGlassCard
import com.example.ui.components.StatMetricPill
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.utils.ZipExporter
import org.json.JSONObject

@Composable
fun ProfileScreen(
    strings: NexoraStrings,
    userProfileState: UiState<UserProfile?>,
    themeMode: ThemeMode,
    language: AppLanguage,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onDeleteAccount: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val profile = (userProfileState as? UiState.Success)?.data

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account & Cloud Data?") },
            text = {
                Text("This permanently deletes your Nexora AI profile, conversations, projects, usage logs, and notifications from Firestore and Firebase Auth.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraErrorRed),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount(
                            { actionFeedback = "Account deleted." },
                            { err -> actionFeedback = err }
                        )
                    }
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(text = strings.navProfile, style = MaterialTheme.typography.headlineMedium)
        }

        item {
            NexoraGlassCard(accentBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!profile?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.photoUrl,
                            contentDescription = "Profile photo",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = "Default profile avatar",
                            tint = NexoraCyan,
                            modifier = Modifier.size(56.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = profile?.displayName?.ifBlank { "Nexora User" } ?: "Loading...",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = profile?.email ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "UID: ${profile?.userId?.take(14) ?: "..."}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NexoraCyan
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricPill(
                    label = "Total Requests",
                    value = (profile?.totalRequests ?: 0L).toString(),
                    accent = NexoraCyan,
                    modifier = Modifier.weight(1f)
                )
                StatMetricPill(
                    label = "Est. Tokens",
                    value = (profile?.totalEstimatedTokens ?: 0L).toString(),
                    accent = NexoraViolet,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            NexoraGlassCard {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onSetTheme(mode) },
                            label = { Text(mode.name) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { onSetLanguage(lang) },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
            }
        }

        if (actionFeedback != null) {
            item {
                Text(
                    text = actionFeedback.orEmpty(),
                    color = NexoraCyan,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val exportJson = JSONObject().apply {
                            put("displayName", profile?.displayName ?: "")
                            put("email", profile?.email ?: "")
                            put("preferredTheme", themeMode.name)
                            put("preferredLanguage", language.name)
                            put("totalRequests", profile?.totalRequests ?: 0L)
                            put("totalEstimatedTokens", profile?.totalEstimatedTokens ?: 0L)
                        }.toString(2)
                        ZipExporter.exportTextAndShare(
                            context,
                            "nexora_profile_export.json",
                            exportJson,
                            "application/json"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Profile Data (JSON)")
                }

                Button(
                    onClick = {
                        performSignOut(credentialManager, scope)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.signOut)
                }

                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NexoraErrorRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Delete Account & Data")
                }
            }
        }
    }
}
