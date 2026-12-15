package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.AndraxFirestoreRepository
import com.example.data.firebase.GeminiAiRepository
import com.example.data.network.MarketRepository
import com.example.domain.model.EnvironmentMode
import com.example.notifications.AndraxNotificationHelper
import com.example.security.SecureVault
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.AndraxTopCommandBar
import com.example.ui.components.EnvironmentAndExnessDialog
import com.example.ui.screens.AiEngineScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.RiskMacroScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.AndraxTheme
import com.example.ui.theme.BrushedSilver
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.EmeraldMutedSurface
import com.example.ui.theme.LuminousEmerald
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.AiEngineViewModel
import com.example.viewmodel.AndraxMainViewModel
import com.example.viewmodel.MarketLoadState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AndraxTheme {
                Surface(color = ObsidianBlack, modifier = Modifier.fillMaxSize()) {
                    AppNavigation()
                }
            }
        }
    }
}

private enum class AndraxTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TERMINAL("Terminal", Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_terminal"),
    AI_ENGINE("AI Engine", Icons.Rounded.Psychology, Icons.Outlined.Psychology, "nav_ai"),
    SIMULATOR("Simulator", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_sim"),
    JOURNAL("Journal", Icons.Rounded.Book, Icons.Outlined.Book, "nav_journal"),
    RISK_MACRO("Risk & Macro", Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_risk")
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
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
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AndraxWorkspace(
                currentUserId = user.uid,
                userEmail = user.email ?: "Authenticated Trader"
            )
        }
    }
}

@Composable
fun AndraxWorkspace(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: AndraxMainViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AndraxMainViewModel(
                    firestoreRepo = AndraxFirestoreRepository(db),
                    marketRepo = MarketRepository(),
                    secureVault = SecureVault(app),
                    currentUserId = currentUserId,
                    onNotify = { id, title, body ->
                        AndraxNotificationHelper.postAlertNotification(app, id, title, body)
                    }
                )
            }
        }
    )

    val aiViewModel: AiEngineViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AiEngineViewModel(
                    aiRepo = GeminiAiRepository(),
                    firestoreRepo = AndraxFirestoreRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val state by mainViewModel.uiState.collectAsStateWithLifecycle()
    val aiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val metrics = remember(state) { mainViewModel.computeAccountMetrics(state) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner, state.firestoreError) {
        val msg = state.firestoreError ?: state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.dismissBanner()
        }
    }

    val currentEnv = EnvironmentMode.fromRaw(state.preferences.environmentMode)

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBlack,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                AndraxTopCommandBar(
                    environmentMode = currentEnv,
                    demoBalanceUsd = metrics.balanceUsd,
                    onToggleEnvironment = {
                        val next = if (currentEnv == EnvironmentMode.DEMO) {
                            EnvironmentMode.REAL_READ_ONLY
                        } else EnvironmentMode.DEMO
                        mainViewModel.setEnvironmentMode(next)
                    },
                    onRefreshMarket = {
                        mainViewModel.refreshMarketData()
                        mainViewModel.refreshWatchlistQuotes()
                    },
                    onOpenSettings = { showSettingsDialog = true }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = DeepCarbon,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AndraxTab.entries.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LuminousEmerald,
                                    selectedTextColor = LuminousEmerald,
                                    indicatorColor = EmeraldMutedSurface,
                                    unselectedIconColor = BrushedSilver,
                                    unselectedTextColor = BrushedSilver
                                ),
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = DeepCarbon,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AndraxTab.entries.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = LuminousEmerald,
                                    selectedTextColor = LuminousEmerald,
                                    indicatorColor = EmeraldMutedSurface,
                                    unselectedIconColor = BrushedSilver,
                                    unselectedTextColor = BrushedSilver
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (AndraxTab.entries[selectedTab]) {
                        AndraxTab.TERMINAL -> TerminalScreen(
                            state = state,
                            onSelectInstrument = mainViewModel::selectInstrument,
                            onSelectTimeframe = mainViewModel::selectTimeframe,
                            onUpdateOverlays = mainViewModel::updateChartOverlays,
                            onRetryFeed = { mainViewModel.refreshMarketData() },
                            onNavigateToAi = { selectedTab = AndraxTab.AI_ENGINE.ordinal },
                            onNavigateToSimulator = { selectedTab = AndraxTab.SIMULATOR.ordinal },
                            onSwitchToDemo = { mainViewModel.setEnvironmentMode(EnvironmentMode.DEMO) }
                        )

                        AndraxTab.AI_ENGINE -> AiEngineScreen(
                            mainState = state,
                            aiState = aiState,
                            onRunAnalysis = {
                                val ready = state.marketState as? MarketLoadState.Ready
                                if (ready != null) {
                                    aiViewModel.analyzeMarket(
                                        bundle = ready.bundle,
                                        snapshot = ready.technical,
                                        environmentMode = currentEnv,
                                        onSignalSaved = { msg ->
                                            mainViewModel.pushNotification("AI Signal Ready", msg, ready.bundle.instrument.symbol, "AI")
                                        }
                                    )
                                }
                            },
                            onSendChat = { q ->
                                val ready = state.marketState as? MarketLoadState.Ready
                                if (ready != null) {
                                    aiViewModel.sendChatMessage(q, ready.bundle, ready.technical)
                                }
                            },
                            onClearChat = aiViewModel::clearChat,
                            onUpdateSignalOutcome = mainViewModel::updateSignalOutcome
                        )

                        AndraxTab.SIMULATOR -> SimulatorScreen(
                            state = state,
                            metrics = metrics,
                            onSwitchToDemo = { mainViewModel.setEnvironmentMode(EnvironmentMode.DEMO) },
                            onOpenOrder = mainViewModel::openDemoOrder,
                            onModifySlTp = mainViewModel::modifyDemoPositionSlTp,
                            onClosePosition = mainViewModel::closeDemoPositionManually,
                            onRunBacktest = mainViewModel::runBacktest
                        )

                        AndraxTab.JOURNAL -> JournalScreen(
                            state = state,
                            onAddEntry = mainViewModel::addJournalEntry,
                            onDeleteEntry = mainViewModel::deleteJournalEntry
                        )

                        AndraxTab.RISK_MACRO -> RiskMacroScreen(
                            state = state,
                            metrics = metrics,
                            onRefreshCalendar = mainViewModel::refreshEconomicCalendar,
                            onCreateAlert = mainViewModel::createAlert,
                            onToggleAlert = mainViewModel::toggleAlertActive,
                            onDeleteAlert = mainViewModel::deleteAlert
                        )
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        EnvironmentAndExnessDialog(
            preferences = state.preferences,
            userEmail = userEmail,
            exnessDemoServer = state.exnessDemoServer,
            exnessDemoTokenConfigured = state.exnessDemoTokenConfigured,
            onDismiss = { showSettingsDialog = false },
            onSelectEnvironment = mainViewModel::setEnvironmentMode,
            onSaveDemoSettings = mainViewModel::updateDemoSettings,
            onResetDemoBalance = { mainViewModel.resetDemoBalance(10_000.0) },
            onSaveVaultBridge = mainViewModel::saveExnessDemoBridgeConfig,
            onClearVaultBridge = mainViewModel::clearExnessDemoBridgeConfig,
            onSignOut = {
                showSettingsDialog = false
                signOut(credentialManager, scope)
            }
        )
    }
}
