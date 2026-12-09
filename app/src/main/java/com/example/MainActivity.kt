package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.localization.AppStrings
import com.example.security.configureAppCheck
import com.example.security.isFirebaseConfigured
import com.example.ui.auth.AuthScreen
import com.example.ui.components.ModelSelectorDropdown
import com.example.ui.components.NexoraChatSidebar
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
import com.example.ui.screens.UpdateAdminScreen
import com.example.ui.screens.UpdateDialog
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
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

    val streamResponses by mainVm.streamResponses.collectAsStateWithLifecycle()
    val enterToSend by mainVm.enterToSend.collectAsStateWithLifecycle()
    val showSuggestedPrompts by mainVm.showSuggestedPrompts.collectAsStateWithLifecycle()
    val voiceAutoSpeak by mainVm.voiceAutoSpeak.collectAsStateWithLifecycle()
    val autoCheckUpdates by mainVm.autoCheckUpdates.collectAsStateWithLifecycle()
    val updateMetadataUrl by mainVm.updateMetadataUrl.collectAsStateWithLifecycle()
    val updateState by mainVm.updateState.collectAsStateWithLifecycle()
    val showUpdateDialog by mainVm.showUpdateDialog.collectAsStateWithLifecycle()
    val isAppAdmin by mainVm.isAppAdmin.collectAsStateWithLifecycle()
    val publishedRelease by mainVm.publishedRelease.collectAsStateWithLifecycle()
    val adminStatusMessage by mainVm.adminStatusMessage.collectAsStateWithLifecycle()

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
    var desktopSidebarOpen by remember { mutableStateOf(true) }

    val primaryRoutes = remember {
        setOf(NexoraRoutes.HOME, NexoraRoutes.PROJECTS, NexoraRoutes.CREATE, NexoraRoutes.PROFILE)
    }
    val showTopHeader = currentRoute in primaryRoutes

    val profile = (userProfileState as? UiState.Success)?.data
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val unreadNotifications = (notificationsState as? UiState.Success)?.data.orEmpty().count { !it.read }
    val catalogModels = remember(providerConfig) { mainVm.aiGateway.getAvailableModels(providerConfig) }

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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            val sidebarContent: @Composable (Modifier) -> Unit = { sidebarMod ->
                NexoraChatSidebar(
                    strings = strings,
                    profile = profile,
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    currentRoute = currentRoute,
                    activeModelId = activeModelId,
                    unreadNotifications = unreadNotifications,
                    onNewChat = {
                        mainVm.startFreshChatView()
                        navigateTo(NexoraRoutes.HOME)
                    },
                    onSelectConversation = { convId ->
                        mainVm.selectConversation(convId)
                        navigateTo(NexoraRoutes.HOME)
                    },
                    onDeleteConversation = { convId ->
                        mainVm.deleteConversation(convId)
                    },
                    onSelectRoute = ::navigateTo,
                    modifier = sidebarMod
                )
            }

            val mainScaffold: @Composable () -> Unit = {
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
                                navigationIcon = {
                                    IconButton(
                                        onClick = {
                                            if (isWideScreen) {
                                                desktopSidebarOpen = !desktopSidebarOpen
                                            } else {
                                                scope.launch { drawerState.open() }
                                            }
                                        },
                                        modifier = Modifier.testTag("sidebar_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = strings.navMore
                                        )
                                    }
                                },
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        NexoraLogoMark(size = 24.dp)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = topTitle,
                                            style = MaterialTheme.typography.titleMedium.copy(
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
                                    ModelSelectorDropdown(
                                        models = catalogModels,
                                        activeModelId = activeModelId,
                                        providerConfig = providerConfig,
                                        onSelectModel = mainVm::selectProviderAndModel,
                                        onOpenModelConfig = { navigateTo(NexoraRoutes.MODEL_SELECTION) }
                                    )

                                    IconButton(
                                        onClick = {
                                            mainVm.startFreshChatView()
                                            navigateTo(NexoraRoutes.HOME)
                                        },
                                        modifier = Modifier.testTag("header_new_chat_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddComment,
                                            contentDescription = strings.newChat
                                        )
                                    }

                                    IconButton(
                                        onClick = { navigateTo(NexoraRoutes.SETTINGS) },
                                        modifier = Modifier.testTag("header_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = strings.settings
                                        )
                                    }

                                    IconButton(
                                        onClick = { navigateTo(NexoraRoutes.PROFILE) },
                                        modifier = Modifier.testTag("header_profile_button")
                                    ) {
                                        if (!profile?.photoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = profile.photoUrl,
                                                contentDescription = strings.navProfile,
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = strings.navProfile
                                            )
                                        }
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
                                    activeConversationId = activeConversationId,
                                    conversationsState = conversationsState,
                                    messagesState = activeMessagesState,
                                    streamingReply = streamingReply,
                                    isGenerating = isGeneratingChat,
                                    chatError = chatError,
                                    enterToSend = enterToSend,
                                    showSuggestedPrompts = showSuggestedPrompts,
                                    onNavigate = ::navigateTo,
                                    onSendMessage = mainVm::sendChatMessage,
                                    onStopGeneration = mainVm::stopGeneration,
                                    onRegenerate = mainVm::regenerateLastResponse,
                                    onOpenConversation = { convId ->
                                        mainVm.selectConversation(convId)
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
                                    enterToSend = enterToSend,
                                    onBack = { navController.popBackStack() },
                                    onSelectConversation = mainVm::selectConversation,
                                    onNewConversation = { mainVm.startNewConversation(null) },
                                    onRenameConversation = mainVm::renameConversation,
                                    onDeleteConversation = mainVm::deleteConversation,
                                    onSendMessage = mainVm::sendChatMessage,
                                    onStopGeneration = mainVm::stopGeneration,
                                    onRegenerate = mainVm::regenerateLastResponse,
                                    onToggleLanguage = mainVm::setLanguage,
                                    onFallbackVoiceAssistant = { navigateTo(NexoraRoutes.VOICE_ASSISTANT) }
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
                                ModelSelectionScreen(
                                    models = catalogModels,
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
                                    strings = strings,
                                    themeMode = themeMode,
                                    language = language,
                                    activeModelId = activeModelId,
                                    providerConfig = providerConfig,
                                    notificationsEnabled = notifEnabled,
                                    streamResponses = streamResponses,
                                    enterToSend = enterToSend,
                                    showSuggestedPrompts = showSuggestedPrompts,
                                    voiceAutoSpeak = voiceAutoSpeak,
                                    autoCheckUpdates = autoCheckUpdates,
                                    updateMetadataUrl = updateMetadataUrl,
                                    updateState = updateState,
                                    profile = profile,
                                    onSettingsOpened = { mainVm.checkForUpdatesNow(manual = false) },
                                    onSetTheme = mainVm::setThemeMode,
                                    onSetLanguage = mainVm::setLanguage,
                                    onSetNotifications = mainVm::setNotificationsEnabled,
                                    onSetStreamResponses = mainVm::setStreamResponses,
                                    onSetEnterToSend = mainVm::setEnterToSend,
                                    onSetShowSuggestedPrompts = mainVm::setShowSuggestedPrompts,
                                    onSetVoiceAutoSpeak = mainVm::setVoiceAutoSpeak,
                                    onSetAutoCheckUpdates = mainVm::setAutoCheckUpdates,
                                    onSaveUpdateMetadataUrl = mainVm::saveUpdateMetadataUrl,
                                    onCheckForUpdates = { mainVm.checkForUpdatesNow(manual = true) },
                                    onOpenModels = { navigateTo(NexoraRoutes.MODEL_SELECTION) },
                                    onOpenProfile = { navigateTo(NexoraRoutes.PROFILE) },
                                    onOpenUpdateAdmin = { navigateTo(NexoraRoutes.UPDATE_ADMIN) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(NexoraRoutes.UPDATE_ADMIN) {
                                BackHandler { navController.popBackStack() }
                                UpdateAdminScreen(
                                    currentUserId = currentUserId,
                                    isAppAdmin = isAppAdmin,
                                    publishedRelease = publishedRelease,
                                    adminStatusMessage = adminStatusMessage,
                                    onLoadDraft = mainVm::loadAdminReleaseDraft,
                                    onPublishRelease = mainVm::publishReleaseMetadata,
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

            if (isWideScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = desktopSidebarOpen) {
                        Surface(
                            tonalElevation = 2.dp,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .width(288.dp)
                                .fillMaxHeight()
                        ) {
                            sidebarContent(Modifier.fillMaxSize())
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        mainScaffold()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            sidebarContent(Modifier)
                        }
                    }
                ) {
                    mainScaffold()
                }
            }

            UpdateDialog(
                visible = showUpdateDialog,
                updateState = updateState,
                onStartUpdate = { release, mandatory ->
                    mainVm.updateManager.startDownloadAndInstall(release, mandatory)
                },
                onCancelDownload = { release, mandatory ->
                    mainVm.updateManager.cancelDownload(release, mandatory)
                },
                onOpenPermissionSettings = {
                    mainVm.updateManager.openInstallUnknownAppsSettings(context)
                },
                onRetryAfterPermission = { path, release, mandatory ->
                    mainVm.updateManager.retryInstallAfterPermission(path, release, mandatory)
                },
                onRetryCheck = {
                    mainVm.checkForUpdatesNow(manual = true)
                },
                onDismissOptional = {
                    mainVm.updateManager.dismissOptionalDialog()
                }
            )
        }
    }
}
