package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.BottomNavTab
import com.example.ui.components.EventoFloatingBottomNav
import com.example.ui.screens.AiSummaryDialog
import com.example.ui.screens.AssistantPreferencesScreen
import com.example.ui.screens.CallLogsScreen
import com.example.ui.screens.LiveCallMonitorScreen
import com.example.ui.screens.LiveDashboardScreen
import com.example.ui.screens.SelectAssistantVoiceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EventoTheme
import com.example.util.OutreachIntents
import com.example.viewmodel.EventoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object EventoRoutes {
    const val DASHBOARD = "dashboard"
    const val CALL_LOGS = "call_logs"
    const val LIVE_MONITOR = "live_monitor"
    const val SETTINGS = "settings"
    const val ASSISTANT_PREFERENCES = "assistant_preferences"
    const val SELECT_VOICE = "select_voice"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Required before setContent, ViewModels, or any Firebase AI Logic call
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            EventoTheme {
                AuthGatedRoot()
            }
        }
    }
}

@Composable
private fun AuthGatedRoot() {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            EventoApp(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
fun EventoApp(
    currentUserId: String,
    userEmail: String?,
    viewModel: EventoViewModel = viewModel(key = currentUserId)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: EventoRoutes.DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(currentUserId, userEmail) {
        viewModel.attachAuthenticatedUser(currentUserId, userEmail)
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            if (content.isNullOrBlank()) {
                viewModel.showStatusBanner("Unable to read the selected CSV file.")
            } else {
                viewModel.importGuestsFromCsv(content)
            }
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        val message = uiState.statusBannerMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusBanner()
        }
    }

    val showBottomNav = currentRoute == EventoRoutes.DASHBOARD || currentRoute == EventoRoutes.CALL_LOGS
    val activeBottomTab = when (currentRoute) {
        EventoRoutes.CALL_LOGS -> BottomNavTab.CALLS
        EventoRoutes.SETTINGS -> BottomNavTab.SETTINGS
        else -> BottomNavTab.HOME
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        NavHost(
            navController = navController,
            startDestination = EventoRoutes.DASHBOARD,
            enterTransition = {
                fadeIn(tween(220)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    tween(240)
                )
            },
            exitTransition = {
                fadeOut(tween(160))
            },
            popEnterTransition = {
                fadeIn(tween(220)) + slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    tween(240)
                )
            },
            popExitTransition = {
                fadeOut(tween(160))
            }
        ) {
            composable(EventoRoutes.DASHBOARD) {
                LiveDashboardScreen(
                    uiState = uiState,
                    onTogglePause = viewModel::toggleCampaignPaused,
                    onOpenLiveMonitor = {
                        navController.navigate(EventoRoutes.LIVE_MONITOR)
                    },
                    onOpenCallLogs = { selectedId ->
                        if (selectedId != null) {
                            viewModel.selectCallLog(selectedId)
                        }
                        navController.navigate(EventoRoutes.CALL_LOGS) {
                            popUpTo(EventoRoutes.DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(EventoRoutes.SETTINGS)
                    }
                )
            }

            composable(EventoRoutes.CALL_LOGS) {
                CallLogsScreen(
                    uiState = uiState,
                    onSelectFilter = viewModel::selectCallLogFilter,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSelectCallLog = viewModel::selectCallLog,
                    onSaveGuest = viewModel::saveGuest,
                    onDeleteGuest = viewModel::deleteGuest,
                    onImportCsvClick = {
                        csvImportLauncher.launch(
                            arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
                        )
                    },
                    onStartAiCall = { guest ->
                        viewModel.startLiveCallForGuest(guest)
                        navController.navigate(EventoRoutes.LIVE_MONITOR)
                    },
                    onDialGuest = { guest ->
                        if (!OutreachIntents.dialGuest(context, guest.phoneNumber)) {
                            viewModel.showStatusBanner("No phone dialer available for ${guest.phoneNumber}.")
                        }
                    },
                    onWhatsAppGuest = { guest ->
                        val msg = "Namaste ${guest.guestName.substringBefore(' ')}, this is a quick RSVP follow-up for ${uiState.profile.eventTitle}. Could you please confirm your attendance and any dietary preferences?"
                        if (!OutreachIntents.openWhatsApp(context, guest.phoneNumber, msg)) {
                            viewModel.showStatusBanner("Unable to open WhatsApp for ${guest.phoneNumber}.")
                        }
                    },
                    onPlayTranscript = { playbackId, text, language ->
                        viewModel.toggleVoicePreview(
                            playbackId = playbackId,
                            voice = uiState.selectedVoice,
                            language = language,
                            customText = text
                        )
                    },
                    onSummarizeCall = viewModel::generateCallLogSummary,
                    onOpenLiveMonitor = {
                        navController.navigate(EventoRoutes.LIVE_MONITOR)
                    },
                    onOpenSettings = {
                        navController.navigate(EventoRoutes.SETTINGS)
                    }
                )
            }

            composable(EventoRoutes.LIVE_MONITOR) {
                LiveCallMonitorScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onToggleMuteAi = viewModel::toggleMuteAi,
                    onTakeOver = viewModel::toggleTakeOver,
                    onEndCall = viewModel::endActiveCall,
                    onRestartCall = viewModel::restartDemoCallIfEnded,
                    onStartMicRecognition = viewModel::startSpeechRecognition,
                    onStopMicRecognition = viewModel::stopSpeechRecognition,
                    onMicPermissionDenied = viewModel::notifyMicPermissionDenied,
                    onSendGuestMessage = { text -> viewModel.processGuestUtterance(text) },
                    onRetryLastTurn = viewModel::retryLastGuestUtterance,
                    onDismissAiError = viewModel::dismissAiError,
                    onGenerateCallSummary = viewModel::generateActiveCallSummary,
                    onToggleAutoListen = viewModel::toggleAutoListen
                )
            }

            composable(EventoRoutes.SETTINGS) {
                SettingsScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenAssistantPreferences = {
                        navController.navigate(EventoRoutes.ASSISTANT_PREFERENCES)
                    },
                    onSaveProfile = viewModel::updatePlannerProfile,
                    onSaveCallSettings = viewModel::updateCallSettings,
                    onRunHealthCheck = viewModel::runAssistantHealthCheck,
                    onExportSummary = {
                        val summary = viewModel.exportSummaryReport()
                        if (!OutreachIntents.shareSummary(context, "Evento.ai RSVP Summary", summary)) {
                            viewModel.showStatusBanner("No app available to share the RSVP summary.")
                        }
                    },
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { viewModel.detachCloudListeners() }
                        )
                    }
                )
            }

            composable(EventoRoutes.ASSISTANT_PREFERENCES) {
                AssistantPreferencesScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onOpenSelectVoice = {
                        navController.navigate(EventoRoutes.SELECT_VOICE)
                    },
                    onPreviewVoice = { playbackId, voice, language ->
                        viewModel.toggleVoicePreview(
                            playbackId = playbackId,
                            voice = voice,
                            language = language
                        )
                    },
                    onSaveCallSettings = viewModel::updateCallSettings
                )
            }

            composable(EventoRoutes.SELECT_VOICE) {
                SelectAssistantVoiceScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSelectVoice = viewModel::selectVoice,
                    onPreviewVoice = { playbackId, voice, language ->
                        viewModel.toggleVoicePreview(
                            playbackId = playbackId,
                            voice = voice,
                            language = language
                        )
                    },
                    onToggleLanguage = viewModel::toggleLanguage,
                    onSelectPreviewLanguage = viewModel::selectPreviewLanguage
                )
            }
        }

        if (showBottomNav) {
            EventoFloatingBottomNav(
                currentTab = activeBottomTab,
                onSelectTab = { tab ->
                    when (tab) {
                        BottomNavTab.HOME -> navController.navigate(EventoRoutes.DASHBOARD) {
                            popUpTo(EventoRoutes.DASHBOARD) { inclusive = true }
                            launchSingleTop = true
                        }
                        BottomNavTab.CALLS -> navController.navigate(EventoRoutes.CALL_LOGS) {
                            popUpTo(EventoRoutes.DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        BottomNavTab.SETTINGS -> navController.navigate(EventoRoutes.SETTINGS) {
                            launchSingleTop = true
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (showBottomNav) 84.dp else 16.dp, start = 16.dp, end = 16.dp)
        )

        AiSummaryDialog(
            state = uiState.aiSummaryState,
            onDismiss = viewModel::dismissSummaryDialog
        )
    }
}
