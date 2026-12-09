package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.localization.NexoraStrings
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraErrorRed

private data class SidebarMenuItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun NexoraChatSidebar(
    strings: NexoraStrings,
    profile: UserProfile?,
    conversations: List<Conversation>,
    activeConversationId: String?,
    currentRoute: String,
    activeModelId: String,
    unreadNotifications: Int,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAiTools by remember { mutableStateOf(false) }

    val filteredConversations = remember(conversations, searchQuery) {
        if (searchQuery.isBlank()) {
            conversations.take(8)
        } else {
            conversations.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                    it.lastMessagePreview.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    val workspaceItems = remember(strings) {
        listOf(
            SidebarMenuItem(NexoraRoutes.PROJECTS, strings.navProjects, Icons.Rounded.Folder),
            SidebarMenuItem(NexoraRoutes.CODING_STUDIO, strings.codingStudio, Icons.Rounded.Code),
            SidebarMenuItem(NexoraRoutes.ANDROID_BUILDER, strings.androidBuilder, Icons.Rounded.Android)
        )
    }

    val aiToolItems = remember(strings) {
        listOf(
            SidebarMenuItem(NexoraRoutes.AI_CHAT, strings.aiChat, Icons.AutoMirrored.Rounded.Chat),
            SidebarMenuItem(NexoraRoutes.DOCUMENT_AI, strings.documentAi, Icons.Rounded.Description),
            SidebarMenuItem(NexoraRoutes.AI_RESEARCH, strings.aiResearch, Icons.Rounded.Public),
            SidebarMenuItem(NexoraRoutes.IMAGE_GENERATOR, strings.imageGenerator, Icons.Rounded.Image),
            SidebarMenuItem(NexoraRoutes.VOICE_ASSISTANT, strings.voiceAssistant, Icons.Rounded.Mic),
            SidebarMenuItem(NexoraRoutes.APK_BUILDER, strings.apkBuilder, Icons.Rounded.Build),
            SidebarMenuItem(NexoraRoutes.WEBSITE_BUILDER, strings.websiteBuilder, Icons.Rounded.Language),
            SidebarMenuItem(NexoraRoutes.DESKTOP_BUILDER, strings.desktopBuilder, Icons.Rounded.DesktopWindows),
            SidebarMenuItem(NexoraRoutes.USAGE_DASHBOARD, strings.usageDashboard, Icons.Rounded.Analytics),
            SidebarMenuItem(NexoraRoutes.MODEL_SELECTION, strings.modelSelection, Icons.Rounded.Tune)
        )
    }

    val footerItems = remember(strings, unreadNotifications) {
        listOf(
            SidebarMenuItem(NexoraRoutes.NOTIFICATIONS, strings.notifications, Icons.Rounded.Notifications, unreadNotifications),
            SidebarMenuItem(NexoraRoutes.SETTINGS, strings.settings, Icons.Rounded.Settings),
            SidebarMenuItem(NexoraRoutes.UPDATE_ADMIN, strings.releaseAdmin, Icons.Rounded.AdminPanelSettings),
            SidebarMenuItem(NexoraRoutes.HELP_SUPPORT, strings.helpAndSupport, Icons.AutoMirrored.Rounded.HelpOutline)
        )
    }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        // Brand & New Chat CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexoraLogoMark(size = 30.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onNewChat,
            colors = ButtonDefaults.buttonColors(
                containerColor = NexoraCyan,
                contentColor = Color(0xFF04131A)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sidebar_new_chat")
        ) {
            Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.newChat, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchChats, style = MaterialTheme.typography.bodySmall) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sidebar_search_chats")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = strings.recentConversations,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )

            if (filteredConversations.isEmpty()) {
                Text(
                    text = if (searchQuery.isBlank()) strings.emptyChats else "No matching chats.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            } else {
                filteredConversations.forEach { conv ->
                    val isSelected = conv.id == activeConversationId &&
                        (currentRoute == NexoraRoutes.HOME || currentRoute == NexoraRoutes.AI_CHAT)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) NexoraCyan.copy(alpha = 0.14f) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectConversation(conv.id) }
                            .testTag("sidebar_chat_${conv.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = if (isSelected) NexoraCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteConversation(conv.id) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("sidebar_delete_chat_${conv.id}")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete conversation",
                                    tint = NexoraErrorRed.copy(alpha = 0.8f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            workspaceItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    modifier = Modifier.testTag("drawer_item_${item.route}")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAiTools = !showAiTools }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("sidebar_ai_tools_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.aiToolsSection,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (showAiTools) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle AI Tools",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = showAiTools) {
                Column {
                    aiToolItems.forEach { item ->
                        NavigationDrawerItem(
                            label = { Text(item.label) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            selected = currentRoute == item.route,
                            onClick = { onSelectRoute(item.route) },
                            modifier = Modifier.testTag("drawer_item_${item.route}")
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            footerItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    badge = if (item.badgeCount > 0) {
                        { Badge { Text("${item.badgeCount}") } }
                    } else null,
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    modifier = Modifier.testTag("drawer_item_${item.route}")
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

        // Compact Account Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectRoute(NexoraRoutes.PROFILE) }
                .padding(8.dp)
                .testTag("sidebar_profile_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!profile?.photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = profile.photoUrl,
                    contentDescription = "User avatar",
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                )
            } else {
                NexoraLogoMark(size = 32.dp)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile?.displayName?.ifBlank { strings.appName } ?: strings.appName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activeModelId.substringAfter('/'),
                    style = MaterialTheme.typography.labelSmall,
                    color = NexoraCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
