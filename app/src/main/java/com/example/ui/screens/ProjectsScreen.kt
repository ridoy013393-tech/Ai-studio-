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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Project
import com.example.data.model.ProjectType
import com.example.data.model.UiState
import com.example.data.repository.NexoraRepository
import com.example.localization.NexoraStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NexoraGlassCard
import com.example.ui.theme.NexoraCyan
import com.example.utils.ZipExporter
import kotlinx.coroutines.launch

@Composable
fun ProjectsScreen(
    strings: NexoraStrings,
    projectsState: UiState<List<Project>>,
    repository: NexoraRepository,
    onCreateClick: () -> Unit,
    onOpenInStudio: (String) -> Unit,
    onOpenInApkBuilder: (String) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<ProjectType?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(projects, searchQuery, selectedType) {
        projects.filter { p ->
            val matchesType = selectedType == null || p.projectType == selectedType?.name
            val matchesSearch = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.framework.contains(searchQuery, ignoreCase = true)
            matchesType && matchesSearch
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateClick,
                containerColor = NexoraCyan,
                modifier = Modifier.testTag("projects_create_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create project")
            }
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
                Text(text = strings.navProjects, style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search projects or frameworks...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedType == null,
                            onClick = { selectedType = null },
                            label = { Text("All") }
                        )
                    }
                    items(ProjectType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
            }

            if (statusMessage != null) {
                item {
                    Text(
                        text = statusMessage.orEmpty(),
                        color = NexoraCyan,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = "No Projects Found",
                        subtitle = strings.emptyProjects
                    )
                }
            } else {
                items(filtered, key = { it.id }) { proj ->
                    NexoraGlassCard(accentBorder = proj.projectType == ProjectType.ANDROID_APP.name) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${proj.projectType} • ${proj.framework} • ${proj.fileCount} files",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NexoraCyan
                                )
                                if (proj.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = proj.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteProject(proj.id) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete project",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenInStudio(proj.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Studio", maxLines = 1)
                            }
                            if (proj.projectType == ProjectType.ANDROID_APP.name) {
                                OutlinedButton(
                                    onClick = { onOpenInApkBuilder(proj.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Android, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("APK", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        repository.getProjectFilesOnce(proj.id).onSuccess { files ->
                                            ZipExporter.exportProjectZipAndShare(
                                                context,
                                                proj.name,
                                                files,
                                                proj.readmeContent
                                            ).onFailure { err ->
                                                statusMessage = "Export failed: ${err.localizedMessage}"
                                            }
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = "Export ZIP")
                            }
                        }
                    }
                }
            }
        }
    }
}
