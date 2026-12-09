package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.example.data.model.ProjectType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.localization.AppStrings
import com.example.localization.NexoraStrings
import com.example.security.configureAppCheck
import com.example.security.isFirebaseConfigured
import com.example.ui.auth.AuthScreen
import com.example.ui.components.NexoraLogoMark
import com.example.ui.navigation.NexoraRoutes
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiResearchScreen
import com.example.ui.screens.ApkBuilderScreen
import com.example.ui.screens.CodingStudioScreen
import com.example.ui.screens.CreateHubScreen
import com.example.ui.screens.DocumentAiScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageGeneratorScreen
import com.example.ui.screens.ModelSelectionScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectBuilderScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraTheme
import com.example.ui.theme.NexoraViolet
import com.example.viewmodel.NexoraMainViewModel
import com.example.viewmodel.StudioAndToolsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NexoraRootApp()
        }
    }
}

private data class DrawerMenuItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun NexoraRootApp() {
    val context = LocalContext.current
    val isFirebaseReady = remember { isFirebaseConfigured(context) }
    var currentUser by remember {
        mutableStateOf(
            if (isFirebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }
    var localOpenRouterSession by remember { mutableStateOf(false) }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose {}
        } else {
            val firebaseAuth = runCatching { Firebase.auth }.getOrNull()
            if (firebaseAuth == null) {
                onDispose {}
            } else {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                firebaseAuth.addAuthStateListener(listener)
                onDispose { firebaseAuth.removeAuthStateListener(listener) }
            }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            val uid = user.uid
            key(uid) {
                NexoraAuthenticatedShell(
                    currentUserId = uid,
                    firebaseUser = user,
                    onSignOutCompleted = { currentUser = null }
                )
            }
        }
        localOpenRouterSession && !isFirebaseReady -> {
            key("local_openrouter_user") {
                NexoraAuthenticatedShell(
                    currentUserId = "local_openrouter_user",
                    firebaseUser = null,
                    onSignOutCompleted = { localOpenRouterSession = false }
                )
            }
        }
        else -> {
            NexoraTheme {
                AuthScreen(
                    isFirebaseReady = isFirebaseReady,
                    onAuthSuccess = {
                        currentUser = if (isFirebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
                    },
                    onContinueLocalOpenRouter = {
                        localOpenRouterSession = true
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexoraAuthenticatedShell(
    currentUserId: String,
    firebaseUser: FirebaseUser?,
    onSignOutCompleted: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainVm: NexoraMainViewModel = viewModel(
        key = "main_$currentUserId",
        factory = NexoraMainViewModel.provideFactory(context, currentUserId, firebaseUser)
    )
    val studioVm: StudioAndToolsViewModel = viewModel(
        key = "studio_$currentUserId",
        factory = StudioAndToolsViewModel.provideFactory(context, currentUserId)
    )

    val themeMode by mainVm.themeMode.collectAsStateWithLifecycle()
    val language by mainVm.language.collectAsStateWithLifecycle()
    val strings = remember(language) { AppStrings.get(language) }

    val userProfileState by mainVm.userProfile.collectAsStateWithLifecycle()
    val conversationsState by mainVm.conversations.collectAsStateWithLifecycle()
    val projectsState by mainVm.projects.collectAsStateWithLifecycle()
    val notificationsState by mainVm.notifications.collectAsStateWithLifecycle()
    val usageRecordsState by mainVm.usageRecords.collectAsStateWithLifecycle()
    val activeModelId by mainVm.activeModelId.collectAsStateWithLifecycle()
    val providerConfig by mainVm.providerConfig.collectAsStateWithLifecycle()
    val connectionTestMessage by mainVm.connectionTestMessage.collectAsStateWithLifecycle()

    val activeConversationId by mainVm.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by mainVm.activeMessages.collectAsStateWithLifecycle()
    val streamingReply by mainVm.streamingReply.collectAsStateWithLifecycle()
    val isGeneratingChat by mainVm.isGeneratingChat.collectAsStateWithLifecycle()
    val chatError by mainVm.chatError.collectAsStateWithLifecycle()

    val selectedProjectId by studioVm.selectedProjectId.collectAsStateWithLifecycle()
    val projectFilesState by studioVm.projectFiles.collectAsStateWithLifecycle()
    val studioAiOutput by studioVm.studioAiOutput.collectAsStateWithLifecycle()
    val isStudioBusy by studioVm.isStudioBusy.collectAsStateWithLifecycle()
    val engineerLogs by studioVm.engineerLogs.collectAsStateWithLifecycle()
    val isBuildingProject by studioVm.isBuildingProject.collectAsStateWithLifecycle()
    val builderError by studioVm.builderError.collectAsStateWithLifecycle()
    val apkBuildLog by studioVm.apkBuildLog.collectAsStateWithLifecycle()
    val isApkBuilding by studioVm.isApkBuilding.collectAsStateWithLifecycle()
    val researchReportsState by studioVm.researchReports.collectAsStateWithLifecycle()
    val docAiResult by studioVm.docAiResult.collectAsStateWithLifecycle()
    val isDocBusy by studioVm.isDocBusy.collectAsStateWithLifecycle()
    val researchOutput by studioVm.researchOutput.collectAsStateWithLifecycle()
    val verifiedSources by studioVm.verifiedSources.collectAsStateWithLifecycle()
    val isResearchBusy by studioVm.isResearchBusy.collectAsStateWithLifecycle()
    val generatedImagesState by studioVm.generatedImages.collectAsStateWithLifecycle()
    val imageUiState by studioVm.imageUiState.collectAsStateWithLifecycle()
    val voiceReply by studioVm.voiceReply.collectAsStateWithLifecycle()
    val isVoiceBusy by studioVm.isVoiceBusy.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: NexoraRoutes.HOME

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val primaryRoutes = remember {
        setOf(NexoraRoutes.HOME, NexoraRoutes.PROJECTS, NexoraRoutes.CREATE, NexoraRoutes.PROFILE)
    }
    val showTopHeader = currentRoute in primaryRoutes

    val profile = (userProfileState as? UiState.Success)?.data
    val unreadNotifications = (notificationsState as? UiState.Success)?.data.orEmpty().count { !it.read }

    fun navigateTo(route: String) {
        scope.launch { drawerState.close() }
        navController.navigate(route) {
            launchSingleTop = true
            if (route == NexoraRoutes.HOME) {
                popUpTo(NexoraRoutes.HOME) { inclusive = false }
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    NexoraTheme(themeMode = themeMode) {
        // Right-edge LayoutDirection wrapper makes the side drawer slide cleanly out from beneath the top-right three-dot menu.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        NexoraSideDrawerSheet(
                            strings = strings,
                            profile = profile,
                            currentRoute = currentRoute,
                            activeModelId = activeModelId,
                            unreadNotifications = unreadNotifications,
                            onSelectRoute = ::navigateTo
                        )
                    }
                }
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            if (showTopHeader) {
                                val topTitle = when (currentRoute) {
                                    NexoraRoutes.PROJECTS -> strings.navProjects
                                    NexoraRoutes.CREATE -> strings.navCreate
                                    NexoraRoutes.PROFILE -> strings.navProfile
                                    else -> strings.appName
                                }
                                TopAppBar(
                                    title = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            NexoraLogoMark(size = 28.dp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = topTitle,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    brush = Brush.linearGradient(
                                                        listOf(NexoraCyan, NexoraBlue, NexoraViolet)
                                                    )
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    actions = {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = NexoraCyan.copy(alpha = 0.14f),
                                            modifier = Modifier
                                                .clickable { navigateTo(NexoraRoutes.MODEL_SELECTION) }
                                                .padding(end = 4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(NexoraEmerald)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = activeModelId.take(14),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NexoraCyan
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.testTag("top_three_dot_menu_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = strings.navMore
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = NexoraRoutes.HOME
                            ) {
                                composable(NexoraRoutes.HOME) {
                                    HomeScreen(
                                        strings = strings,
                                        userProfileState = userProfileState,
                                        conversationsState = conversationsState,
                                        projectsState = projectsState,
                                        onNavigate = ::navigateTo,
                                        onQuickPromptSubmit = { prompt ->
                                            mainVm.startNewConversation(prompt)
                                            navigateTo(NexoraRoutes.AI_CHAT)
                                        },
                                        onOpenConversation = { convId ->
                                            mainVm.selectConversation(convId)
                                            navigateTo(NexoraRoutes.AI_CHAT)
                                        },
                                        onOpenProjectInStudio = { projId ->
                                            studioVm.selectProjectForStudio(projId)
                                            navigateTo(NexoraRoutes.CODING_STUDIO)
                                        }
                                    )
                                }

                                composable(NexoraRoutes.PROJECTS) {
                                    BackHandler { navigateTo(NexoraRoutes.HOME) }
                                    ProjectsScreen(
                                        strings = strings,
                                        projectsState = projectsState,
                                        repository = mainVm.repository,
                                        onCreateClick = { navigateTo(NexoraRoutes.CREATE) },
                                        onOpenInStudio = { pid ->
                                            studioVm.selectProjectForStudio(pid)
                                            navigateTo(NexoraRoutes.CODING_STUDIO)
                                        },
                                        onOpenInApkBuilder = { pid ->
                                            studioVm.selectProjectForStudio(pid)
                                            navigateTo(NexoraRoutes.APK_BUILDER)
                                        },
                                        onDeleteProject = { pid -> mainVm.deleteProject(pid) }
                                    )
                                }

                                composable(NexoraRoutes.CREATE) {
                                    BackHandler { navigateTo(NexoraRoutes.HOME) }
                                    CreateHubScreen(
                                        strings = strings,
                                        engineerLogs = engineerLogs,
                                        isBuildingProject = isBuildingProject,
                                        builderError = builderError,
                                        onLaunchAutonomousBuild = { name, goal, type, fw ->
                                            studioVm.runAutonomousProjectGenerator(name, goal, type, fw) {}
                                        },
                                        onNavigate = ::navigateTo
                                    )
                                }

                                composable(NexoraRoutes.PROFILE) {
                                    BackHandler { navigateTo(NexoraRoutes.HOME) }
                                    ProfileScreen(
                                        strings = strings,
                                        userProfileState = userProfileState,
                                        themeMode = themeMode,
                                        language = language,
                                        onSetTheme = mainVm::setThemeMode,
                                        onSetLanguage = mainVm::setLanguage,
                                        onDeleteAccount = { ok, err -> mainVm.deleteAccount(ok, err) },
                                        onSignOutCompleted = onSignOutCompleted
                                    )
                                }

                                composable(NexoraRoutes.NOTIFICATIONS) {
                                    BackHandler { navController.popBackStack() }
                                    val notifEnabled = profile?.notificationsEnabled ?: true
                                    NotificationsScreen(
                                        notificationsState = notificationsState,
                                        notificationsEnabled = notifEnabled,
                                        onToggleEnabled = mainVm::setNotificationsEnabled,
                                        onMarkRead = mainVm::markNotificationRead,
                                        onDelete = mainVm::deleteNotification,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(NexoraRoutes.AI_CHAT) {
                                    BackHandler { navController.popBackStack() }
                                    AiChatScreen(
                                        conversationsState = conversationsState,
                                        activeConversationId = activeConversationId,
                                        messagesState = activeMessagesState,
                                        streamingReply = streamingReply,
                                        isGenerating = isGeneratingChat,
                                        chatError = chatError,
                                        activeModelId = activeModelId,
                                        language = language,
                                        onBack = { navController.popBackStack() },
                                        onSelectConversation = mainVm::selectConversation,
                                        onNewConversation = { mainVm.startNewConversation(null) },
                                        onRenameConversation = mainVm::renameConversation,
                                        onDeleteConversation = mainVm::deleteConversation,
                                        onSendMessage = mainVm::sendChatMessage,
                                        onStopGeneration = mainVm::stopGeneration,
                                        onRegenerate = mainVm::regenerateLastResponse,
                                        onToggleLanguage = mainVm::setLanguage
                                    )
                                }

                                composable(NexoraRoutes.CODING_STUDIO) {
                                    BackHandler { navController.popBackStack() }
                                    CodingStudioScreen(
                                        projectsState = projectsState,
                                        selectedProjectId = selectedProjectId,
                                        projectFilesState = projectFilesState,
                                        studioAiOutput = studioAiOutput,
                                        isStudioBusy = isStudioBusy,
                                        onBack = { navController.popBackStack() },
                                        onSelectProject = studioVm::selectProjectForStudio,
                                        onCreateTemplate = { n, l, t, f -> studioVm.createTemplateProject(n, l, t, f) },
                                        onSaveFile = studioVm::saveProjectFile,
                                        onDeleteFile = studioVm::deleteProjectFile,
                                        onRunAiAction = studioVm::runStudioAiAction
                                    )
                                }

                                composable(NexoraRoutes.ANDROID_BUILDER) {
                                    BackHandler { navController.popBackStack() }
                                    ProjectBuilderScreen(
                                        title = strings.androidBuilder,
                                        projectType = ProjectType.ANDROID_APP,
                                        frameworks = listOf("Kotlin + Jetpack Compose", "Java Android", "Flutter", "React Native"),
                                        helperNote = "Generates Android architecture, UI screens, Gradle files, AndroidManifest permissions, and documentation saved to your workspace.",
                                        engineerLogs = engineerLogs,
                                        isBuilding = isBuildingProject,
                                        builderError = builderError,
                                        onBack = { navController.popBackStack() },
                                        onGenerate = { n, p, t, fw ->
                                            studioVm.runAutonomousProjectGenerator(n, p, t, fw) {}
                                        },
                                        onOpenStudio = { navigateTo(NexoraRoutes.CODING_STUDIO) }
                                    )
                                }

                                composable(NexoraRoutes.APK_BUILDER) {
                                    BackHandler { navController.popBackStack() }
                                    ApkBuilderScreen(
                                        projectsState = projectsState,
                                        selectedProjectId = selectedProjectId,
                                        projectFilesState = projectFilesState,
                                        externalBuildServerUrl = providerConfig.externalBuildServerUrl,
                                        apkBuildLog = apkBuildLog,
                                        isApkBuilding = isApkBuilding,
                                        onBack = { navController.popBackStack() },
                                        onSelectProject = studioVm::selectProjectForStudio,
                                        onSaveBuildServerUrl = mainVm::saveBuildServerUrl,
                                        onTriggerBuild = studioVm::triggerExternalGradleBuild
                                    )
                                }

                                composable(NexoraRoutes.WEBSITE_BUILDER) {
                                    BackHandler { navController.popBackStack() }
                                    val previewFiles = (projectFilesState as? UiState.Success)?.data.orEmpty()
                                    ProjectBuilderScreen(
                                        title = strings.websiteBuilder,
                                        projectType = ProjectType.WEBSITE,
                                        frameworks = listOf("HTML5 + CSS3 + JavaScript", "React + TypeScript + Tailwind", "Next.js App Router"),
                                        helperNote = "Generates responsive pages, components, SEO metadata, and live HTML preview inside the app.",
                                        engineerLogs = engineerLogs,
                                        isBuilding = isBuildingProject,
                                        builderError = builderError,
                                        onBack = { navController.popBackStack() },
                                        onGenerate = { n, p, t, fw ->
                                            studioVm.runAutonomousProjectGenerator(n, p, t, fw) {}
                                        },
                                        onOpenStudio = { navigateTo(NexoraRoutes.CODING_STUDIO) },
                                        filesForPreview = previewFiles
                                    )
                                }

                                composable(NexoraRoutes.DESKTOP_BUILDER) {
                                    BackHandler { navController.popBackStack() }
                                    ProjectBuilderScreen(
                                        title = strings.desktopBuilder,
                                        projectType = ProjectType.DESKTOP_APP,
                                        frameworks = listOf("Electron + TypeScript", "Python PyQt6 / Tkinter", ".NET WPF (C#)", "Rust Tauri"),
                                        helperNote = "Generates full desktop source code and build scripts. Actual EXE/DMG packaging requires a desktop toolchain.",
                                        engineerLogs = engineerLogs,
                                        isBuilding = isBuildingProject,
                                        builderError = builderError,
                                        onBack = { navController.popBackStack() },
                                        onGenerate = { n, p, t, fw ->
                                            studioVm.runAutonomousProjectGenerator(n, p, t, fw) {}
                                        },
                                        onOpenStudio = { navigateTo(NexoraRoutes.CODING_STUDIO) }
                                    )
                                }

                                composable(NexoraRoutes.AI_RESEARCH) {
                                    BackHandler { navController.popBackStack() }
                                    AiResearchScreen(
                                        researchOutput = researchOutput,
                                        verifiedSources = verifiedSources,
                                        isResearchBusy = isResearchBusy,
                                        reportsState = researchReportsState,
                                        onBack = { navController.popBackStack() },
                                        onRunResearch = studioVm::runWebResearch
                                    )
                                }

                                composable(NexoraRoutes.DOCUMENT_AI) {
                                    BackHandler { navController.popBackStack() }
                                    DocumentAiScreen(
                                        docAiResult = docAiResult,
                                        isDocBusy = isDocBusy,
                                        reportsState = researchReportsState,
                                        onBack = { navController.popBackStack() },
                                        onAnalyzeDocument = studioVm::analyzeDocument
                                    )
                                }

                                composable(NexoraRoutes.IMAGE_GENERATOR) {
                                    BackHandler { navController.popBackStack() }
                                    ImageGeneratorScreen(
                                        imageUiState = imageUiState,
                                        historyState = generatedImagesState,
                                        onBack = { navController.popBackStack() },
                                        onGenerateImage = { p, s, a, m ->
                                            studioVm.generateImage(context, p, s, a, m)
                                        }
                                    )
                                }

                                composable(NexoraRoutes.VOICE_ASSISTANT) {
                                    BackHandler { navController.popBackStack() }
                                    VoiceAssistantScreen(
                                        voiceReply = voiceReply,
                                        isVoiceBusy = isVoiceBusy,
                                        language = language,
                                        onBack = { navController.popBackStack() },
                                        onSendTranscript = studioVm::processVoiceTranscript
                                    )
                                }

                                composable(NexoraRoutes.MODEL_SELECTION) {
                                    BackHandler { navController.popBackStack() }
                                    val models = remember(providerConfig) { mainVm.aiGateway.getAvailableModels(providerConfig) }
                                    ModelSelectionScreen(
                                        models = models,
                                        activeModelId = activeModelId,
                                        providerConfig = providerConfig,
                                        connectionTestMessage = connectionTestMessage,
                                        onBack = { navController.popBackStack() },
                                        onSelectModel = mainVm::selectProviderAndModel,
                                        onSaveAndTestOpenAi = mainVm::saveAndTestOpenAiProvider,
                                        onSaveAndTestOpenRouter = mainVm::saveAndTestOpenRouterProvider
                                    )
                                }

                                composable(NexoraRoutes.USAGE_DASHBOARD) {
                                    BackHandler { navController.popBackStack() }
                                    UsageDashboardScreen(
                                        userProfileState = userProfileState,
                                        projectsState = projectsState,
                                        usageRecordsState = usageRecordsState,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(NexoraRoutes.SETTINGS) {
                                    BackHandler { navController.popBackStack() }
                                    val notifEnabled = profile?.notificationsEnabled ?: true
                                    SettingsScreen(
                                        themeMode = themeMode,
                                        language = language,
                                        notificationsEnabled = notifEnabled,
                                        onSetTheme = mainVm::setThemeMode,
                                        onSetLanguage = mainVm::setLanguage,
                                        onSetNotifications = mainVm::setNotificationsEnabled,
                                        onOpenModels = { navigateTo(NexoraRoutes.MODEL_SELECTION) },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(NexoraRoutes.HELP_SUPPORT) {
                                    BackHandler { navController.popBackStack() }
                                    HelpSupportScreen(onBack = { navController.popBackStack() })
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
private fun NexoraSideDrawerSheet(
    strings: NexoraStrings,
    profile: UserProfile?,
    currentRoute: String,
    activeModelId: String,
    unreadNotifications: Int,
    onSelectRoute: (String) -> Unit
) {
    var showExtraBuilders by remember { mutableStateOf(false) }

    val primaryItems = remember(strings) {
        listOf(
            DrawerMenuItem(NexoraRoutes.HOME, strings.navHome, Icons.Rounded.Home),
            DrawerMenuItem(NexoraRoutes.AI_CHAT, strings.aiChat, Icons.AutoMirrored.Rounded.Chat),
            DrawerMenuItem(NexoraRoutes.PROJECTS, strings.navProjects, Icons.Rounded.Folder),
            DrawerMenuItem(NexoraRoutes.CREATE, strings.navCreate, Icons.Rounded.AddCircle),
            DrawerMenuItem(NexoraRoutes.CODING_STUDIO, strings.codingStudio, Icons.Rounded.Code)
        )
    }

    val toolItems = remember(strings) {
        listOf(
            DrawerMenuItem(NexoraRoutes.DOCUMENT_AI, strings.documentAi, Icons.Rounded.Description),
            DrawerMenuItem(NexoraRoutes.AI_RESEARCH, strings.aiResearch, Icons.Rounded.Public),
            DrawerMenuItem(NexoraRoutes.IMAGE_GENERATOR, strings.imageGenerator, Icons.Rounded.Image),
            DrawerMenuItem(NexoraRoutes.VOICE_ASSISTANT, strings.voiceAssistant, Icons.Rounded.Mic)
        )
    }

    val builderItems = remember(strings) {
        listOf(
            DrawerMenuItem(NexoraRoutes.ANDROID_BUILDER, strings.androidBuilder, Icons.Rounded.Android),
            DrawerMenuItem(NexoraRoutes.APK_BUILDER, strings.apkBuilder, Icons.Rounded.Build),
            DrawerMenuItem(NexoraRoutes.WEBSITE_BUILDER, strings.websiteBuilder, Icons.Rounded.Language),
            DrawerMenuItem(NexoraRoutes.DESKTOP_BUILDER, strings.desktopBuilder, Icons.Rounded.DesktopWindows),
            DrawerMenuItem(NexoraRoutes.USAGE_DASHBOARD, strings.usageDashboard, Icons.Rounded.Analytics),
            DrawerMenuItem(NexoraRoutes.HELP_SUPPORT, strings.helpAndSupport, Icons.AutoMirrored.Rounded.HelpOutline)
        )
    }

    val systemItems = remember(strings, unreadNotifications) {
        listOf(
            DrawerMenuItem(NexoraRoutes.MODEL_SELECTION, strings.modelSelection, Icons.Rounded.Tune),
            DrawerMenuItem(NexoraRoutes.NOTIFICATIONS, strings.notifications, Icons.Rounded.Notifications, unreadNotifications),
            DrawerMenuItem(NexoraRoutes.SETTINGS, strings.settings, Icons.Rounded.Settings),
            DrawerMenuItem(NexoraRoutes.PROFILE, strings.navProfile, Icons.Rounded.Person)
        )
    }

    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            // Compact User Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectRoute(NexoraRoutes.PROFILE) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!profile?.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile.photoUrl,
                        contentDescription = "Profile avatar",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                    )
                } else {
                    NexoraLogoMark(size = 40.dp)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { strings.appName } ?: strings.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeModelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            primaryItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    modifier = Modifier.testTag("drawer_item_${item.route}")
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            toolItems.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    selected = currentRoute == item.route,
                    onClick = { onSelectRoute(item.route) },
                    modifier = Modifier.testTag("drawer_item_${item.route}")
                )
            }

            // Collapsible Builders & Extra Tools (hidden by default to reduce clutter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showExtraBuilders = !showExtraBuilders }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "More Tools",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (showExtraBuilders) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle more tools",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = showExtraBuilders) {
                Column {
                    builderItems.forEach { item ->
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

            systemItems.forEach { item ->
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
    }
}
