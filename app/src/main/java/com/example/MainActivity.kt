package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.QuantPulseDatabase
import com.example.data.repository.MarketDataRepository
import com.example.data.repository.ThemeDataStore
import com.example.data.repository.TradingRepository
import com.example.domain.analysis.SmcTechnicalEngine
import com.example.domain.model.MarketInstrument
import com.example.domain.model.PositionStatus
import com.example.domain.model.ThemeMode
import com.example.domain.model.TradeSide
import com.example.notifications.AlertNotificationHelper
import com.example.ui.components.AssetSymbolAvatar
import com.example.ui.components.AuroraBackground
import com.example.ui.screens.AddAlertDialog
import com.example.ui.screens.AddPositionDialog
import com.example.ui.screens.AlertsManagementSheet
import com.example.ui.screens.ChartDetailScreen
import com.example.ui.screens.CustomizeWidgetsModal
import com.example.ui.screens.MarketsTerminalScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.theme.MonoNumberStyle
import com.example.ui.theme.QuantPulseTheme
import com.example.ui.theme.QuantTheme
import com.example.ui.viewmodel.TradingViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import java.util.Locale

const val ROUTE_MARKETS = "markets"
const val ROUTE_CHARTS = "charts"
const val ROUTE_SIGNALS = "signals"
const val ROUTE_NEWS = "news"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_PORTFOLIO = "portfolio"
const val ROUTE_CHART_PATTERN = "chart/{symbolKey}"

private fun encodeSymbol(symbol: String): String = symbol.replace("/", "_")
private fun decodeSymbol(key: String): String = key.replace("_", "/")

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab(ROUTE_MARKETS, R.string.nav_markets, Icons.AutoMirrored.Rounded.ShowChart, Icons.AutoMirrored.Outlined.ShowChart),
    NavTab(ROUTE_CHARTS, R.string.nav_charts, Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart),
    NavTab(ROUTE_SIGNALS, R.string.nav_signals, Icons.Rounded.Sensors, Icons.Outlined.Sensors),
    NavTab(ROUTE_NEWS, R.string.nav_news, Icons.Rounded.Newspaper, Icons.Outlined.Newspaper),
    NavTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AlertNotificationHelper.ensureChannel(this)
        val themeDataStore = ThemeDataStore(applicationContext)

        setContent {
            val localTheme by themeDataStore.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            QuantTerminalApp(
                themeDataStore = themeDataStore,
                fallbackTheme = localTheme
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuantTerminalApp(
    themeDataStore: ThemeDataStore,
    fallbackTheme: ThemeMode
) {
    val context = LocalContext.current

    val viewModel: TradingViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dao = QuantPulseDatabase.getInstance(app).tradingDao()
                TradingViewModel(
                    tradingRepo = TradingRepository(dao),
                    marketRepo = MarketDataRepository(),
                    themeDataStore = themeDataStore
                )
            }
        }
    )

    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val activeTheme = preferences.parsedThemeMode
    val instruments by viewModel.instruments.collectAsStateWithLifecycle()
    val news by viewModel.news.collectAsStateWithLifecycle()
    val positionsState by viewModel.positionsState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val selectedSymbol by viewModel.selectedSymbol.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val scannerTimeframe by viewModel.scannerTimeframe.collectAsStateWithLifecycle()
    val overlayConfig by viewModel.overlayConfig.collectAsStateWithLifecycle()
    val activeAnalysis by viewModel.activeAnalysis.collectAsStateWithLifecycle()
    val activeSignal by viewModel.activeSignal.collectAsStateWithLifecycle()
    val mtfMatrix by viewModel.mtfMatrix.collectAsStateWithLifecycle()
    val marketSignals by viewModel.marketSignals.collectAsStateWithLifecycle()
    val analysesBySymbol by viewModel.analysesBySymbol.collectAsStateWithLifecycle()
    val sparklines by viewModel.sparklines.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showSplash by remember { mutableStateOf(true) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var showCustomizeWidgets by remember { mutableStateOf(false) }
    var showQuickSearch by remember { mutableStateOf(false) }
    var addAlertSeed by remember { mutableStateOf<Pair<MarketInstrument?, Double?>?>(null) }
    var addPositionSeed by remember { mutableStateOf<PositionDialogSeed?>(null) }

    LaunchedEffect(Unit) {
        delay(800L)
        showSplash = false
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission handled gracefully */ }

    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.uiMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.triggeredAlerts.collect { alertEvent ->
            AlertNotificationHelper.postAlertNotification(
                context = context,
                id = alertEvent.id,
                title = alertEvent.title,
                body = alertEvent.message
            )
            snackbarHostState.showSnackbar("${alertEvent.title}: ${alertEvent.message}")
        }
    }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openChartFor: (String) -> Unit = { symbol ->
        viewModel.selectInstrument(symbol)
        navController.navigate("chart/${encodeSymbol(symbol)}")
    }

    val allAlerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val activeAlertsCount = allAlerts.count { it.enabled }
    val openPositionsCount = (positionsState as? UiState.Success)?.data?.count { it.parsedStatus == PositionStatus.OPEN } ?: 0

    QuantPulseTheme(themeMode = activeTheme.takeIf { preferences.updatedAtMs > 0L } ?: fallbackTheme) {
        val tradingColors = QuantTheme.tradingColors

        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 680.dp
                val isDetailRoute = currentRoute?.startsWith("chart/") == true || currentRoute == ROUTE_PORTFOLIO

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (currentRoute == ROUTE_PORTFOLIO) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                                navigationIcon = {
                                    IconButton(
                                        onClick = { navController.popBackStack() },
                                        modifier = Modifier.testTag("portfolio_back_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to markets")
                                    }
                                },
                                title = {
                                    Text(
                                        text = "Portfolio Tracker",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            )
                        } else if (!isDetailRoute) {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(R.drawable.ic_quantpulse_logo),
                                            contentDescription = stringResource(R.string.app_name),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(8.dp))
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(R.string.app_name),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = stringResource(R.string.tagline_institutional),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    // Compact Glass Search Pill matching header
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(tradingColors.glassSurface)
                                            .border(1.dp, tradingColors.glassBorder, RoundedCornerShape(50))
                                            .clickable { showQuickSearch = true }
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                            .testTag("header_search_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "Search markets",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Search",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = { navController.navigate(ROUTE_PORTFOLIO) },
                                        modifier = Modifier.testTag("portfolio_header_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PieChart,
                                            contentDescription = "Open portfolio tracker",
                                            tint = tradingColors.bullish
                                        )
                                    }

                                    IconButton(
                                        onClick = { showAlertsSheet = true },
                                        modifier = Modifier.testTag("alerts_bell_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (activeAlertsCount > 0) {
                                                    Badge(containerColor = tradingColors.bearish) {
                                                        Text(activeAlertsCount.toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.NotificationsActive,
                                                contentDescription = "Open price and SMC alerts"
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail && !isDetailRoute) {
                            Column {
                                HorizontalDivider(color = tradingColors.glassBorder)
                                NavigationBar(
                                    containerColor = tradingColors.glassSurface.copy(alpha = 0.94f)
                                ) {
                                    NAV_TABS.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        val tabTint = when (tab.route) {
                                            ROUTE_MARKETS -> tradingColors.bullish
                                            ROUTE_SIGNALS -> tradingColors.magentaAccent
                                            else -> tradingColors.activeBlue
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTab(tab.route) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = tabTint,
                                                selectedTextColor = tabTint,
                                                indicatorColor = tabTint.copy(alpha = 0.16f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.labelRes),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_${tab.route}")
                                        )
                                    }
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
                        if (useRail && !isDetailRoute) {
                            NavigationRail(containerColor = tradingColors.glassSurface.copy(alpha = 0.92f)) {
                                NAV_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.labelRes)) }
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_MARKETS,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_MARKETS) {
                                MarketsTerminalScreen(
                                    instruments = instruments,
                                    selectedSymbol = selectedSymbol,
                                    selectedTimeframe = selectedTimeframe,
                                    activeAnalysis = activeAnalysis,
                                    activeSignal = activeSignal,
                                    marketSignals = marketSignals,
                                    alerts = allAlerts,
                                    news = news,
                                    overlayConfig = overlayConfig,
                                    onSelectInstrument = viewModel::selectInstrument,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onUpdateOverlayConfig = viewModel::updateOverlayConfig,
                                    onOpenChart = openChartFor,
                                    onOpenSignalsTab = { navigateTab(ROUTE_SIGNALS) },
                                    onOpenNewsTab = { navigateTab(ROUTE_NEWS) },
                                    onOpenAddAlert = { inst, px ->
                                        requestNotificationsIfNeeded()
                                        addAlertSeed = inst to px
                                    },
                                    onRefresh = viewModel::refreshAllData
                                )
                            }
                            composable(ROUTE_CHARTS) {
                                val inst = instruments.firstOrNull { it.symbol == selectedSymbol } ?: instruments.first()
                                ChartDetailScreen(
                                    instrument = inst,
                                    selectedTimeframe = selectedTimeframe,
                                    analysis = activeAnalysis?.takeIf { it.symbol == inst.symbol },
                                    signal = activeSignal?.takeIf { it.symbol == inst.symbol },
                                    mtfMatrix = mtfMatrix,
                                    overlayConfig = overlayConfig,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onUpdateOverlayConfig = viewModel::updateOverlayConfig,
                                    onOpenAddAlert = { market, px ->
                                        requestNotificationsIfNeeded()
                                        addAlertSeed = market to px
                                    },
                                    onOpenAddPosition = { market, side, en, sl, tp ->
                                        addPositionSeed = PositionDialogSeed(market, side, en, sl, tp)
                                    },
                                    onBack = { navigateTab(ROUTE_MARKETS) }
                                )
                            }
                            composable(ROUTE_SIGNALS) {
                                SignalsScreen(
                                    signals = marketSignals,
                                    analysesBySymbol = analysesBySymbol,
                                    instruments = instruments,
                                    selectedSymbol = selectedSymbol,
                                    scannerTimeframe = scannerTimeframe,
                                    onSelectScannerTimeframe = viewModel::selectScannerTimeframe,
                                    onOpenChart = openChartFor,
                                    onOpenAddAlert = { inst, px ->
                                        requestNotificationsIfNeeded()
                                        addAlertSeed = inst to px
                                    },
                                    onOpenAddPosition = { inst, side, entry, sl, tp ->
                                        addPositionSeed = PositionDialogSeed(inst, side, entry, sl, tp)
                                    }
                                )
                            }
                            composable(ROUTE_NEWS) {
                                NewsScreen(
                                    news = news,
                                    instruments = instruments,
                                    pinnedSymbols = preferences.pinnedSymbols,
                                    onOpenChart = openChartFor,
                                    onOpenCustomizeWidgets = { showCustomizeWidgets = true },
                                    onRefreshNews = viewModel::refreshAllData
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                MoreScreen(
                                    instruments = instruments,
                                    signals = marketSignals,
                                    sparklines = sparklines,
                                    preferences = preferences,
                                    activeAlertsCount = activeAlertsCount,
                                    openPositionsCount = openPositionsCount,
                                    onTogglePin = viewModel::togglePinnedSymbol,
                                    onOpenChart = openChartFor,
                                    onOpenPortfolio = { navController.navigate(ROUTE_PORTFOLIO) },
                                    onOpenAlertsSheet = { showAlertsSheet = true },
                                    onOpenCustomizeWidgets = { showCustomizeWidgets = true },
                                    onSelectThemeMode = viewModel::setThemeMode
                                )
                            }
                            composable(ROUTE_PORTFOLIO) {
                                BackHandler { navController.popBackStack() }
                                PortfolioScreen(
                                    positionsState = positionsState,
                                    instruments = instruments,
                                    onOpenAddPosition = {
                                        addPositionSeed = PositionDialogSeed(
                                            instruments.firstOrNull { it.symbol == selectedSymbol },
                                            TradeSide.LONG,
                                            null,
                                            null,
                                            null
                                        )
                                    },
                                    onClosePosition = viewModel::closePosition,
                                    onDeletePosition = viewModel::deletePosition,
                                    onOpenChart = openChartFor
                                )
                            }
                            composable(
                                route = ROUTE_CHART_PATTERN,
                                arguments = listOf(navArgument("symbolKey") { type = NavType.StringType })
                            ) { entry ->
                                val sym = decodeSymbol(entry.arguments?.getString("symbolKey") ?: "EUR_USD")
                                LaunchedEffect(sym) {
                                    if (sym != selectedSymbol) viewModel.selectInstrument(sym)
                                }
                                val inst = instruments.firstOrNull { it.symbol == sym } ?: instruments.first()
                                ChartDetailScreen(
                                    instrument = inst,
                                    selectedTimeframe = selectedTimeframe,
                                    analysis = activeAnalysis?.takeIf { it.symbol == inst.symbol },
                                    signal = activeSignal?.takeIf { it.symbol == inst.symbol },
                                    mtfMatrix = mtfMatrix,
                                    overlayConfig = overlayConfig,
                                    onSelectTimeframe = viewModel::selectTimeframe,
                                    onUpdateOverlayConfig = viewModel::updateOverlayConfig,
                                    onOpenAddAlert = { market, px ->
                                        requestNotificationsIfNeeded()
                                        addAlertSeed = market to px
                                    },
                                    onOpenAddPosition = { market, side, en, sl, tp ->
                                        addPositionSeed = PositionDialogSeed(market, side, en, sl, tp)
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }

            // Brief Branded Splash Screen with User Logo (No Login Gate)
            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut()
            ) {
                AuroraBackground(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_quantpulse_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(116.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .border(1.5.dp, tradingColors.glassBorder, RoundedCornerShape(26.dp))
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = tradingColors.brandGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.tagline_institutional),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.splash_markets_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(42.dp))
                        CircularProgressIndicator(
                            color = tradingColors.activeBlue,
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.splash_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (showQuickSearch) {
                QuickInstrumentSearchDialog(
                    instruments = instruments,
                    onSelect = { sym ->
                        viewModel.selectInstrument(sym)
                        showQuickSearch = false
                        navigateTab(ROUTE_MARKETS)
                    },
                    onDismiss = { showQuickSearch = false }
                )
            }

            if (showAlertsSheet) {
                AlertsManagementSheet(
                    alertsState = alertsState,
                    onToggleAlert = viewModel::toggleAlert,
                    onDeleteAlert = viewModel::deleteAlert,
                    onOpenNewAlertDialog = {
                        val inst = instruments.firstOrNull { it.symbol == selectedSymbol }
                        addAlertSeed = inst to inst?.livePrice
                    },
                    onRequestNotificationPermission = ::requestNotificationsIfNeeded,
                    onDismiss = { showAlertsSheet = false }
                )
            }

            if (showCustomizeWidgets) {
                CustomizeWidgetsModal(
                    preferences = preferences,
                    instruments = instruments,
                    onTogglePinSymbol = viewModel::togglePinnedSymbol,
                    onDismiss = { showCustomizeWidgets = false },
                    onSave = { order, hidden ->
                        viewModel.saveWidgetLayout(order, hidden)
                        showCustomizeWidgets = false
                    }
                )
            }

            addAlertSeed?.let { (inst, px) ->
                AddAlertDialog(
                    instruments = instruments,
                    initialInstrument = inst,
                    initialPrice = px,
                    onDismiss = { addAlertSeed = null },
                    onConfirm = { symbol, ac, type, tf, target ->
                        viewModel.addAlert(symbol, ac, type, tf, target)
                        addAlertSeed = null
                    }
                )
            }

            addPositionSeed?.let { seed ->
                AddPositionDialog(
                    instruments = instruments,
                    initialInstrument = seed.instrument,
                    initialSide = seed.side,
                    initialEntry = seed.entry,
                    initialSl = seed.sl,
                    initialTp = seed.tp,
                    onDismiss = { addPositionSeed = null },
                    onConfirm = { sym, ac, side, qty, entry, sl, tp, notes ->
                        viewModel.addPosition(sym, ac, side, qty, entry, sl, tp, notes)
                        addPositionSeed = null
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickInstrumentSearchDialog(
    instruments: List<MarketInstrument>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val tradingColors = QuantTheme.tradingColors
    val results = remember(instruments, query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) instruments else instruments.filter {
            it.symbol.lowercase(Locale.US).contains(q) ||
                it.displayName.lowercase(Locale.US).contains(q) ||
                it.assetClass.label.lowercase(Locale.US).contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search Markets") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("EUR/USD, Gold, WTI, BTC…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(results, key = { it.symbol }) { inst ->
                        val up = inst.changePct24h >= 0.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(inst.symbol) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AssetSymbolAvatar(inst.symbol, inst.assetClass, size = 28.dp)
                                Column {
                                    Text(inst.symbol, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(inst.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = SmcTechnicalEngine.formatPrice(inst.livePrice, inst.decimals),
                                    style = MaterialTheme.typography.labelMedium.merge(MonoNumberStyle),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = String.format(Locale.US, "%+.2f%%", inst.changePct24h),
                                    style = MaterialTheme.typography.labelSmall.merge(MonoNumberStyle),
                                    color = if (up) tradingColors.bullish else tradingColors.bearish
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private data class PositionDialogSeed(
    val instrument: MarketInstrument?,
    val side: TradeSide,
    val entry: Double?,
    val sl: Double?,
    val tp: Double?
)
