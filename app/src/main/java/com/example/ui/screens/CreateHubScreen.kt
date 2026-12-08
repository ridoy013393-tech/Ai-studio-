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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ProjectType
import com.example.localization.NexoraStrings
import com.example.ui.components.NexoraGlassCard
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraErrorRed
import com.example.ui.theme.NexoraViolet
import com.example.viewmodel.EngineerStepLog

@Composable
fun CreateHubScreen(
    strings: NexoraStrings,
    engineerLogs: List<EngineerStepLog>,
    isBuildingProject: Boolean,
    builderError: String?,
    onLaunchAutonomousBuild: (name: String, goal: String, type: ProjectType, framework: String) -> Unit,
    onNavigate: (String) -> Unit
) {
    var projectName by remember { mutableStateOf("") }
    var requirementGoal by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ProjectType.AUTONOMOUS_AGENT) }
    var selectedFramework by remember { mutableStateOf("Kotlin + Jetpack Compose") }
    var showApprovalDialog by remember { mutableStateOf(false) }

    val frameworks = remember(selectedType) {
        when (selectedType) {
            ProjectType.ANDROID_APP -> listOf("Kotlin + Jetpack Compose", "Java Android", "Flutter", "React Native")
            ProjectType.WEBSITE -> listOf("React + TypeScript + Tailwind", "HTML5 + CSS3 + JavaScript", "Next.js App Router")
            ProjectType.DESKTOP_APP -> listOf("Electron + TypeScript", "Python PyQt6 / Tkinter", ".NET WPF (C#)", "Rust Tauri")
            else -> listOf("Kotlin + Jetpack Compose", "TypeScript + Node.js", "Python FastAPI", "Go Fiber")
        }
    }

    if (showApprovalDialog) {
        AlertDialog(
            onDismissRequest = { showApprovalDialog = false },
            icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = NexoraCyan) },
            title = { Text("Autonomous Engineer Approval") },
            text = {
                Text(
                    "The Autonomous AI Engineer will plan architecture, generate source files, perform security review, and persist '${projectName.ifBlank { "NexoraProject" }}' into your Firestore workspace.\n\nConfirm AI inference execution?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    showApprovalDialog = false
                    onLaunchAutonomousBuild(
                        projectName.ifBlank { "NexoraProject" },
                        requirementGoal,
                        selectedType,
                        selectedFramework
                    )
                }) {
                    Text("Approve & Build")
                }
            },
            dismissButton = {
                TextButton(onClick = { showApprovalDialog = false }) {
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
            Text(text = strings.navCreate, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Launch the Autonomous AI Software Engineer or specialized Nexora builders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Autonomous AI Software Engineer Card
        item {
            NexoraGlassCard(accentBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = NexoraCyan, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(strings.autonomousEngineer, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Plans, scaffolds, writes code & tests, reviews security, and saves files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("e.g., PulseTask Pro") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Project Type", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ProjectType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                selectedFramework = when (type) {
                                    ProjectType.ANDROID_APP -> "Kotlin + Jetpack Compose"
                                    ProjectType.WEBSITE -> "React + TypeScript + Tailwind"
                                    ProjectType.DESKTOP_APP -> "Electron + TypeScript"
                                    else -> "Kotlin + Jetpack Compose"
                                }
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Tech Stack", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(frameworks) { fw ->
                        FilterChip(
                            selected = selectedFramework == fw,
                            onClick = { selectedFramework = fw },
                            label = { Text(fw) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = requirementGoal,
                    onValueChange = { requirementGoal = it },
                    label = { Text("Software Requirements & Features") },
                    placeholder = { Text("Describe screens, APIs, auth, database, and constraints...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("autonomous_requirements_input")
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { showApprovalDialog = true },
                    enabled = !isBuildingProject && requirementGoal.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("autonomous_build_button")
                ) {
                    if (isBuildingProject) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Engineering Project...")
                    } else {
                        Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Run Autonomous Engineer")
                    }
                }

                if (builderError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = builderError,
                        color = NexoraErrorRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (engineerLogs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Execution Log", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        engineerLogs.forEach { log ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    val icon = when (log.status) {
                                        "DONE" -> Icons.Rounded.CheckCircle
                                        "FAILED" -> Icons.Rounded.ErrorOutline
                                        else -> Icons.Rounded.SmartToy
                                    }
                                    val tint = when (log.status) {
                                        "DONE" -> NexoraEmerald
                                        "FAILED" -> NexoraErrorRed
                                        else -> NexoraCyan
                                    }
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(log.stepName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                                        Text(log.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Specialized Builders Shortcut Grid
        item {
            Text("Specialized Builders & Studios", style = MaterialTheme.typography.titleLarge)
        }

        val builders = listOf(
            Triple(strings.androidBuilder, "Generate Android apps & open in Studio", NexoraRoutes.ANDROID_BUILDER to Icons.Rounded.Android),
            Triple(strings.websiteBuilder, "Responsive Web + Live HTML Preview", NexoraRoutes.WEBSITE_BUILDER to Icons.Rounded.Language),
            Triple(strings.desktopBuilder, "Electron, Python, .NET & Tauri projects", NexoraRoutes.DESKTOP_BUILDER to Icons.Rounded.DesktopWindows),
            Triple(strings.codingStudio, "Multi-tab IDE, Templates & AI Review", NexoraRoutes.CODING_STUDIO to Icons.Rounded.Code),
            Triple(strings.aiChat, "Start a fresh AI conversation", NexoraRoutes.AI_CHAT to Icons.AutoMirrored.Rounded.Chat),
            Triple(strings.imageGenerator, "Generate visuals with Nano Banana", NexoraRoutes.IMAGE_GENERATOR to Icons.Rounded.Image)
        )

        items(builders) { (title, subtitle, routeIcon) ->
            NexoraGlassCard(
                modifier = Modifier.clickable { onNavigate(routeIcon.first) }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(routeIcon.second, contentDescription = null, tint = NexoraBlue, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
