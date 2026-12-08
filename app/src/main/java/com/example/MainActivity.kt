package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.ProjectType
import com.example.data.model.UiState
import com.example.localization.AppStrings
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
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
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ProjectBuilderScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsageDashboardScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.NexoraTheme
import com.example.viewmodel.NexoraMainViewModel
import com.example.viewmodel.StudioAndToolsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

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

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@Composable
fun NexoraRootApp() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        NexoraTheme {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            NexoraAuthenticatedShell(currentUserId = uid, firebaseUser = user)
        }
    }
}

@Composable
private fun NexoraAuthenticatedShell(
    currentUserId: String,
    firebaseUser: FirebaseUser
) {
    val context = LocalContext.current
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

    // Exact 5-item bottom navigation required by spec
    val bottomItems = remember(strings) {
        listOf(
            BottomNavItem(NexoraRoutes.HOME, strings.navHome, Icons.Rounded.Home),
            BottomNavItem(NexoraRoutes.PROJECTS, strings.navProjects, Icons.Rounded.Folder),
            BottomNavItem(NexoraRoutes.CREATE, strings.navCreate, Icons.Rounded.AddCircle),
            BottomNavItem(NexoraRoutes.PROFILE, strings.navProfile, Icons.Rounded.Person),
            BottomNavItem(NexoraRoutes.MORE, strings.navMore, Icons.Rounded.MoreVert)
        )
    }
    val primaryRoutes = remember { bottomItems.map { it.route }.toSet() }
    val showPrimaryNav = currentRoute in primaryRoutes

    val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 840

    fun navigateTop(route: String) {
        navController.navigate(route) {
            launchSingleTop = true
            if (route in primaryRoutes) {
                popUpTo(NexoraRoutes.HOME) { saveState = true }
                restoreState = true
            }
        }
    }

    NexoraTheme(themeMode = themeMode) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showPrimaryNav && !isExpandedWidth) {
                    NavigationBar {
                        bottomItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTop(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("bottom_nav_${item.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showPrimaryNav && isExpandedWidth) {
                    NavigationRail {
                        bottomItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTop(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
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
                                notificationsState = notificationsState,
                                activeModelId = activeModelId,
                                activeProviderLabel = providerConfig.providerType.label,
                                onNavigate = { navigateTop(it) },
                                onQuickPromptSubmit = { prompt ->
                                    mainVm.startNewConversation(prompt)
                                    navigateTop(NexoraRoutes.AI_CHAT)
                                },
                                onOpenConversation = { convId ->
                                    mainVm.selectConversation(convId)
                                    navigateTop(NexoraRoutes.AI_CHAT)
                                },
                                onOpenProjectInStudio = { projId ->
                                    studioVm.selectProjectForStudio(projId)
                                    navigateTop(NexoraRoutes.CODING_STUDIO)
                                }
                            )
                        }

                        composable(NexoraRoutes.PROJECTS) {
                            ProjectsScreen(
                                strings = strings,
                                projectsState = projectsState,
                                repository = mainVm.repository,
                                onCreateClick = { navigateTop(NexoraRoutes.CREATE) },
                                onOpenInStudio = { pid ->
                                    studioVm.selectProjectForStudio(pid)
                                    navigateTop(NexoraRoutes.CODING_STUDIO)
                                },
                                onOpenInApkBuilder = { pid ->
                                    studioVm.selectProjectForStudio(pid)
                                    navigateTop(NexoraRoutes.APK_BUILDER)
                                },
                                onDeleteProject = { pid -> mainVm.deleteProject(pid) }
                            )
                        }

                        composable(NexoraRoutes.CREATE) {
                            CreateHubScreen(
                                strings = strings,
                                engineerLogs = engineerLogs,
                                isBuildingProject = isBuildingProject,
                                builderError = builderError,
                                onLaunchAutonomousBuild = { name, goal, type, fw ->
                                    studioVm.runAutonomousProjectGenerator(name, goal, type, fw) {}
                                },
                                onNavigate = { navigateTop(it) }
                            )
                        }

                        composable(NexoraRoutes.PROFILE) {
                            ProfileScreen(
                                strings = strings,
                                userProfileState = userProfileState,
                                themeMode = themeMode,
                                language = language,
                                onSetTheme = mainVm::setThemeMode,
                                onSetLanguage = mainVm::setLanguage,
                                onDeleteAccount = { ok, err -> mainVm.deleteAccount(ok, err) }
                            )
                        }

                        composable(NexoraRoutes.MORE) {
                            MoreScreen(
                                strings = strings,
                                notificationsState = notificationsState,
                                onNavigate = { navigateTop(it) }
                            )
                        }

                        composable(NexoraRoutes.NOTIFICATIONS) {
                            BackHandler { navController.popBackStack() }
                            val notifEnabled = (userProfileState as? UiState.Success)?.data?.notificationsEnabled ?: true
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
                                onOpenStudio = { navigateTop(NexoraRoutes.CODING_STUDIO) }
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
                                onOpenStudio = { navigateTop(NexoraRoutes.CODING_STUDIO) },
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
                                onOpenStudio = { navigateTop(NexoraRoutes.CODING_STUDIO) }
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
                            val notifEnabled = (userProfileState as? UiState.Success)?.data?.notificationsEnabled ?: true
                            SettingsScreen(
                                themeMode = themeMode,
                                language = language,
                                notificationsEnabled = notifEnabled,
                                onSetTheme = mainVm::setThemeMode,
                                onSetLanguage = mainVm::setLanguage,
                                onSetNotifications = mainVm::setNotificationsEnabled,
                                onOpenModels = { navigateTop(NexoraRoutes.MODEL_SELECTION) },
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
