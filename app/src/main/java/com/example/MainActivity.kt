package com.example

import com.example.ui.components.FlowbornIcons
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.HistoryEntity
import com.example.data.local.LibraryEntity
import com.example.data.local.UserSettings
import com.example.data.discord.DiscordPresenceManager
import com.example.data.provider.MediaDataNormalizer
import com.example.domain.model.ApiProvider
import com.example.domain.model.MediaKind
import com.example.domain.model.ProviderSwitchPhase
import com.example.ui.components.CrossProviderMatchDialog
import com.example.ui.components.KitsuConnectDialog
import com.example.ui.components.ProviderLogoMark
import com.example.ui.components.ProviderSwitcherPanel
import com.example.ui.components.ProviderSwitchOverlay
import com.example.ui.components.ProviderToastBanner
import com.example.ui.components.openOAuthPage
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.components.brandAccent
import com.example.ui.navigation.DetailsRoute
import com.example.ui.navigation.DiscoverRoute
import com.example.ui.navigation.ExtensionsRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.LibraryRoute
import com.example.ui.navigation.ReaderRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.DetailsScreen
import com.example.ui.screens.DetailsViewModel
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.DiscoverViewModel
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.ExtensionsViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HomeViewModel
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LibraryViewModel
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.ReaderViewModel
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SettingsViewModel
import com.example.ui.theme.FlowbornTheme
import com.example.ui.theme.LocalFlowbornColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val container = (application as FlowbornApp).container
        handleOAuthIntent(intent, container)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                container.settingsPreferences.settingsFlow
                    .map { it.discordRichPresenceEnabled }
                    .distinctUntilChanged()
                    .collect { enabled ->
                        DiscordPresenceManager.setEnabled(this@MainActivity, enabled)
                    }
            }
        }

        setContent {
            val settings by container.settingsPreferences.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserSettings())

            FlowbornTheme(
                themeMode = settings.themeMode,
                accentPreset = settings.accentPreset,
                useDynamicColor = settings.useDynamicColor,
            ) {
                SystemBarColors()
                FlowbornRootScaffold(container = container)
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            DiscordPresenceManager.stop()
        }
        super.onDestroy()
    }

    @Composable
    private fun SystemBarColors() {
        val colors = LocalFlowbornColors.current
        val activity = LocalActivity.current as? ComponentActivity ?: return
        LaunchedEffect(colors.isLight, colors.ink) {
            val style = SystemBarStyle.auto(
                lightScrim = Color.Transparent.toArgb(),
                darkScrim = colors.ink.toArgb(),
                detectDarkMode = { !colors.isLight },
            )
            activity.enableEdgeToEdge(
                statusBarStyle = style,
                navigationBarStyle = style,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val container = (application as FlowbornApp).container
        handleOAuthIntent(intent, container)
    }

    private fun handleOAuthIntent(intent: Intent?, container: AppContainer) {
        val uri: Uri = intent?.data ?: return
        if (uri.scheme == "flowborn" && uri.host == "oauth") {
            lifecycleScope.launch {
                container.providerSettingsManager.handleOAuthRedirect(uri)
                    .onSuccess { account ->
                        container.apiProviderManager.postToast(
                            "Connected ${account.displayName} account${if (account.isTracker) " — syncing library…" else ""}",
                            isError = false,
                        )
                        if (account.isTracker) {
                            container.trackerSyncManager.syncBidirectional(pushLocal = true)
                                .onSuccess { summary ->
                                    container.apiProviderManager.postToast(summary, isError = false)
                                }
                        }
                    }
                    .onFailure { err ->
                        container.apiProviderManager.postToast(
                            err.message ?: "Provider authentication failed",
                            isError = true,
                        )
                    }
            }
        }
    }
}

private data class TopLevelDestination(
    val route: Any,
    val routeClass: kotlin.reflect.KClass<*>,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

private val TOP_LEVEL_DESTINATIONS = listOf(
    TopLevelDestination(
        route = HomeRoute,
        routeClass = HomeRoute::class,
        label = "HOME",
        selectedIcon = FlowbornIcons.Home,
        unselectedIcon = FlowbornIcons.HomeOutlined,
        tag = "nav_home",
    ),
    TopLevelDestination(
        route = DiscoverRoute(),
        routeClass = DiscoverRoute::class,
        label = "DISCOVER",
        selectedIcon = FlowbornIcons.Discover,
        unselectedIcon = FlowbornIcons.DiscoverOutlined,
        tag = "nav_discover",
    ),
    TopLevelDestination(
        route = LibraryRoute,
        routeClass = LibraryRoute::class,
        label = "LIBRARY",
        selectedIcon = FlowbornIcons.Library,
        unselectedIcon = FlowbornIcons.LibraryOutlined,
        tag = "nav_library",
    ),
    TopLevelDestination(
        route = ExtensionsRoute,
        routeClass = ExtensionsRoute::class,
        label = "SOURCES",
        selectedIcon = FlowbornIcons.Sources,
        unselectedIcon = FlowbornIcons.SourcesOutlined,
        tag = "nav_extensions",
    ),
    TopLevelDestination(
        route = SettingsRoute,
        routeClass = SettingsRoute::class,
        label = "SETTINGS",
        selectedIcon = FlowbornIcons.Settings,
        unselectedIcon = FlowbornIcons.SettingsOutlined,
        tag = "nav_settings",
    ),
)

@Composable
private fun FlowbornRootScaffold(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val colors = LocalFlowbornColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val activeProvider by container.apiProviderManager.activeProvider.collectAsStateWithLifecycle()
    val healthMap by container.apiProviderManager.healthMap.collectAsStateWithLifecycle()
    val switchPhase by container.apiProviderManager.switchPhase.collectAsStateWithLifecycle()
    val toast by container.apiProviderManager.toast.collectAsStateWithLifecycle()
    val pendingConfirmation by container.apiProviderManager.pendingConfirmation.collectAsStateWithLifecycle()
    val userSettings by container.settingsPreferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = UserSettings()
    )

    val providerAccent by animateColorAsState(
        targetValue = activeProvider.brandAccent(),
        animationSpec = tween(420),
        label = "rootProviderAccent",
    )

    var isProviderSwitcherOpen by remember { mutableStateOf(false) }
    var connectProvider by remember { mutableStateOf<ApiProvider?>(null) }
    var isPanelKitsuSigningIn by remember { mutableStateOf(false) }
    val authStateMap by container.apiProviderManager.authStateMap.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotionEnabled()

    // Nova-style full-workspace transition: the outgoing workspace scales down and
    // fades out while connecting, then the incoming workspace scales up and fades in
    // with a subtle horizontal drift. The NavHost instance itself is never recreated.
    val workspaceScale = remember { Animatable(1f) }
    val workspaceAlpha = remember { Animatable(1f) }
    val workspaceOffsetX = remember { Animatable(0f) }
    var lastSettledProvider by remember { mutableStateOf(activeProvider) }
    var wasConnecting by remember { mutableStateOf(false) }

    LaunchedEffect(switchPhase, activeProvider, reducedMotion) {
        if (reducedMotion) {
            workspaceScale.snapTo(1f)
            workspaceAlpha.snapTo(1f)
            workspaceOffsetX.snapTo(0f)
            lastSettledProvider = activeProvider
            wasConnecting = false
            return@LaunchedEffect
        }
        if (switchPhase is ProviderSwitchPhase.Connecting) {
            wasConnecting = true
            workspaceScale.animateTo(0.94f, tween(180, easing = FastOutSlowInEasing))
            workspaceAlpha.animateTo(0.28f, tween(150, easing = FastOutSlowInEasing))
            workspaceOffsetX.animateTo(-26f, tween(180, easing = FastOutSlowInEasing))
        } else {
            val providerChanged = activeProvider != lastSettledProvider
            if (wasConnecting || providerChanged) {
                val hadConnectionPhase = wasConnecting
                wasConnecting = false
                lastSettledProvider = activeProvider
                workspaceScale.snapTo(0.95f)
                workspaceAlpha.snapTo(0f)
                workspaceOffsetX.snapTo(if (hadConnectionPhase) 30f else 16f)
                workspaceScale.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
                workspaceAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                workspaceOffsetX.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            }
        }
    }

    // Quiet background pull from connected trackers (AniList / MAL / Kitsu) on launch when Auto-Sync is enabled.
    // Deferred so the home feed and cover art are not competing for bandwidth during cold start.
    LaunchedEffect(Unit) {
        if (!userSettings.autoTrackerSync) return@LaunchedEffect
        delay(3500L)
        if (container.trackerSyncManager.connectedProviders().isNotEmpty()) {
            container.trackerSyncManager.syncBidirectional(pushLocal = false)
        }
    }

    val showTopLevelNav = currentDest?.let { dest ->
        TOP_LEVEL_DESTINATIONS.any { dest.hasRoute(it.routeClass) }
    } ?: true

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route !is DiscoverRoute || (!route.focusSearch && route.initialKind == null)
        }
    }

    fun openDetailsForProvider(mediaId: Int, provider: ApiProvider, originalId: String) {
        navController.navigate(
            DetailsRoute(
                mediaId = mediaId,
                providerId = provider.id,
                originalId = originalId,
            )
        )
    }

    fun openLibraryEntityDetails(item: LibraryEntity) {
        val preferredOrig = when (activeProvider) {
            ApiProvider.ANILIST -> item.aniListId?.toString()
            ApiProvider.MAL -> item.malId?.toString()
            ApiProvider.KITSU -> item.kitsuId
        }
        if (!preferredOrig.isNullOrBlank()) {
            openDetailsForProvider(item.mediaId, activeProvider, preferredOrig)
            return
        }
        val (inferredProvider, inferredOrig) = when {
            item.aniListId != null -> ApiProvider.ANILIST to item.aniListId.toString()
            item.malId != null -> ApiProvider.MAL to item.malId.toString()
            !item.kitsuId.isNullOrBlank() -> ApiProvider.KITSU to item.kitsuId
            else -> MediaDataNormalizer.inferProviderAndOriginalId(item.mediaId)
        }
        openDetailsForProvider(item.mediaId, inferredProvider, inferredOrig)
    }

    fun openHistoryItem(h: HistoryEntity) {
        val inferredKind = if (container.multiSourceMangaRepository.isNovelSource(h.sourceId)) {
            MediaKind.LIGHT_NOVEL.name
        } else {
            MediaKind.MANGA.name
        }
        navController.navigate(
            ReaderRoute(
                mediaId = h.mediaId,
                title = h.title,
                cover = h.cover,
                chapterUrl = h.itemId,
                sourceId = h.sourceId,
                canonicalKey = h.canonicalKey.ifBlank { null },
                aniListId = h.aniListId,
                malId = h.malId,
                kitsuId = h.kitsuId,
                initialPageIndex = h.pageIndex,
                mediaKind = inferredKind,
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.ink),
        ) {
            val useRail = maxWidth >= 720.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = workspaceScale.value
                        scaleY = workspaceScale.value
                        alpha = workspaceAlpha.value
                        translationX = workspaceOffsetX.value
                    }
                    .testTag("provider_workspace"),
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = colors.inkRaised,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = currentDest?.hasRoute(dest.routeClass) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = providerAccent,
                                    selectedTextColor = providerAccent,
                                    indicatorColor = providerAccent.copy(alpha = 0.16f),
                                    unselectedIconColor = colors.mistMuted,
                                    unselectedTextColor = colors.mistMuted,
                                ),
                                modifier = Modifier.testTag(dest.tag),
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = colors.ink,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .let { mod -> if (showTopLevelNav) mod.statusBarsPadding() else mod },
                            enterTransition = {
                                fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(190, easing = FastOutSlowInEasing)) { it / 22 }
                            },
                            exitTransition = {
                                fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(170, easing = FastOutSlowInEasing)) { -it / 22 }
                            },
                            popEnterTransition = {
                                fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(190, easing = FastOutSlowInEasing)) { -it / 22 }
                            },
                            popExitTransition = {
                                fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(170, easing = FastOutSlowInEasing)) { it / 22 }
                            },
                        ) {
                            composable<HomeRoute> {
                                val vm: HomeViewModel = viewModel(
                                    factory = simpleFactory {
                                        HomeViewModel(
                                            apiProviderManager = container.apiProviderManager,
                                            libraryRepository = container.libraryRepository,
                                            settingsPreferences = container.settingsPreferences,
                                        )
                                    }
                                )
                                HomeScreen(
                                    viewModel = vm,
                                    onOpenDetails = ::openDetailsForProvider,
                                    onOpenDiscover = { kind, focusSearch ->
                                        navigateTopLevel(
                                            DiscoverRoute(
                                                initialKind = kind.name,
                                                focusSearch = focusSearch,
                                            )
                                        )
                                    },
                                    onResumeHistory = ::openHistoryItem,
                                    onOpenProviderSwitcher = { isProviderSwitcherOpen = true },
                                )
                            }

                            composable<DiscoverRoute> { entry ->
                                val args = entry.toRoute<DiscoverRoute>()
                                val initialKind = MediaKind.entries.firstOrNull { it.name == args.initialKind }
                                    ?: MediaKind.ALL
                                val vm: DiscoverViewModel = viewModel(
                                    key = "discover_${initialKind.name}",
                                    factory = simpleFactory {
                                        DiscoverViewModel(
                                            apiProviderManager = container.apiProviderManager,
                                            libraryRepository = container.libraryRepository,
                                            settingsPreferences = container.settingsPreferences,
                                            initialKind = initialKind,
                                        )
                                    }
                                )
                                DiscoverScreen(
                                    viewModel = vm,
                                    focusSearch = args.focusSearch,
                                    onOpenDetails = ::openDetailsForProvider,
                                    onOpenProviderSwitcher = { isProviderSwitcherOpen = true },
                                )
                            }

                            composable<LibraryRoute> {
                                val vm: LibraryViewModel = viewModel(
                                    factory = simpleFactory {
                                        LibraryViewModel(
                                            libraryRepository = container.libraryRepository,
                                            apiProviderManager = container.apiProviderManager,
                                            trackerSyncManager = container.trackerSyncManager,
                                        )
                                    }
                                )
                                LibraryScreen(
                                    viewModel = vm,
                                    onOpenDetails = ::openLibraryEntityDetails,
                                    onOpenDiscover = { navigateTopLevel(DiscoverRoute()) },
                                    onResumeHistory = ::openHistoryItem,
                                    onOpenProviderSwitcher = { isProviderSwitcherOpen = true },
                                )
                            }

                            composable<ExtensionsRoute> {
                                val vm: ExtensionsViewModel = viewModel(
                                    factory = simpleFactory { ExtensionsViewModel(container.extensionRepository) }
                                )
                                ExtensionsScreen(viewModel = vm)
                            }

                            composable<SettingsRoute> {
                                val vm: SettingsViewModel = viewModel(
                                    factory = simpleFactory {
                                        SettingsViewModel(
                                            settingsPreferences = container.settingsPreferences,
                                            libraryRepository = container.libraryRepository,
                                            apiProviderManager = container.apiProviderManager,
                                            trackerSyncManager = container.trackerSyncManager,
                                            localBackupManager = container.localBackupManager,
                                        )
                                    }
                                )
                                SettingsScreen(
                                    viewModel = vm,
                                    onOpenProviderSwitcher = { isProviderSwitcherOpen = true },
                                )
                            }

                            composable<DetailsRoute> { entry ->
                                val args = entry.toRoute<DetailsRoute>()
                                val vm: DetailsViewModel = viewModel(
                                    key = "details_${args.mediaId}_${args.providerId}_${args.originalId}",
                                    factory = simpleFactory {
                                        DetailsViewModel(
                                            mediaId = args.mediaId,
                                            providerId = args.providerId,
                                            originalId = args.originalId,
                                            apiProviderManager = container.apiProviderManager,
                                            trackerSyncManager = container.trackerSyncManager,
                                            multiSourceMangaRepository = container.multiSourceMangaRepository,
                                            everythingMoeRepository = container.everythingMoeRepository,
                                            libraryRepository = container.libraryRepository,
                                            extensionRepository = container.extensionRepository,
                                            settingsPreferences = container.settingsPreferences,
                                        )
                                    }
                                )
                                DetailsScreen(
                                    viewModel = vm,
                                    onBack = { navController.popBackStack() },
                                    onOpenReader = { media, history, selectedChapter ->
                                        val alt = media.titleRomaji.takeIf { it.isNotBlank() && it != media.displayTitle }
                                        val startPage = if (selectedChapter == null || selectedChapter.id == history?.itemId) {
                                            history?.pageIndex ?: 0
                                        } else {
                                            0
                                        }
                                        navController.navigate(
                                            ReaderRoute(
                                                mediaId = media.id,
                                                title = media.displayTitle,
                                                altTitle = alt,
                                                cover = media.bestCover,
                                                chapterUrl = selectedChapter?.id ?: history?.itemId,
                                                sourceId = selectedChapter?.sourceId ?: history?.sourceId,
                                                canonicalKey = media.resolvedCanonicalKey,
                                                aniListId = media.externalIds.aniListId,
                                                malId = media.externalIds.malId,
                                                kitsuId = media.externalIds.kitsuId,
                                                initialPageIndex = startPage,
                                                mediaKind = media.kind.name,
                                            )
                                        )
                                    },
                                    onOpenRecommendation = ::openDetailsForProvider,
                                    onOpenProviderSwitcher = { isProviderSwitcherOpen = true },
                                )
                            }

                            composable<ReaderRoute> { entry ->
                                val args = entry.toRoute<ReaderRoute>()
                                val resolvedKind = MediaKind.entries.firstOrNull { it.name == args.mediaKind }
                                    ?: MediaKind.MANGA
                                val vm: ReaderViewModel = viewModel(
                                    key = "reader_${args.mediaId}_${args.chapterUrl}_${args.sourceId}",
                                    factory = simpleFactory {
                                        ReaderViewModel(
                                            mediaId = args.mediaId,
                                            title = args.title,
                                            altTitle = args.altTitle,
                                            cover = args.cover,
                                            initialChapterUrl = args.chapterUrl,
                                            initialSourceId = args.sourceId,
                                            initialPageIndex = args.initialPageIndex,
                                            mediaKind = resolvedKind,
                                            canonicalKey = args.canonicalKey,
                                            aniListId = args.aniListId,
                                            malId = args.malId,
                                            kitsuId = args.kitsuId,
                                            multiSourceMangaRepository = container.multiSourceMangaRepository,
                                            everythingMoeRepository = container.everythingMoeRepository,
                                            extensionRepository = container.extensionRepository,
                                            libraryRepository = container.libraryRepository,
                                            settingsPreferences = container.settingsPreferences,
                                        )
                                    }
                                )
                                ReaderScreen(
                                    viewModel = vm,
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }

                        // Translucent floating pill navigation bar hovering over scrollable content
                        if (showTopLevelNav && !useRail) {
                            FlowbornPillBottomBar(
                                accentColor = providerAccent,
                                currentSelected = { routeClass ->
                                    currentDest?.hasRoute(routeClass) == true
                                },
                                onSelect = ::navigateTopLevel,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }
            }
        }

        // Animated switching overlay + toast + panel + cross-provider disambiguation dialog
        ProviderSwitchOverlay(phase = switchPhase)

        ProviderToastBanner(
            toast = toast,
            onDismiss = container.apiProviderManager::dismissToast,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        ProviderSwitcherPanel(
            visible = isProviderSwitcherOpen,
            activeProvider = activeProvider,
            healthMap = healthMap,
            authStateMap = authStateMap,
            onSelectProvider = { target ->
                coroutineScope.launch {
                    container.apiProviderManager.switchProvider(target, persistAsPreferred = true)
                }
            },
            onRefreshHealth = {
                coroutineScope.launch {
                    container.apiProviderManager.healthMonitor.refreshAll()
                }
            },
            onConnectProvider = { provider ->
                isProviderSwitcherOpen = false
                if (provider == ApiProvider.KITSU) {
                    connectProvider = provider
                } else {
                    val url = when (provider) {
                        ApiProvider.ANILIST -> container.providerSettingsManager.buildAniListOAuthUrl()
                        ApiProvider.MAL -> container.providerSettingsManager.buildMalPkceAuthUrl()
                        ApiProvider.KITSU -> null
                    }
                    if (url.isNullOrBlank() || !openOAuthPage(context, url)) {
                        container.apiProviderManager.postToast(
                            "Could not open ${provider.displayName} sign-in in a browser",
                            isError = true,
                        )
                    }
                }
            },
            onDisconnectProvider = { provider ->
                container.providerSettingsManager.disconnectProviderAuth(provider)
                container.apiProviderManager.postToast(
                    "Disconnected ${provider.displayName} account",
                    isError = false,
                )
            },
            onDismiss = { isProviderSwitcherOpen = false },
        )

        connectProvider?.let { provider ->
            if (provider == ApiProvider.KITSU) {
                KitsuConnectDialog(
                    accent = provider.brandAccent(),
                    logo = { logoSize -> ProviderLogoMark(provider = provider, size = logoSize) },
                    isSigningIn = isPanelKitsuSigningIn,
                    onSignIn = { username, password, onFinished ->
                        coroutineScope.launch {
                            isPanelKitsuSigningIn = true
                            container.providerSettingsManager.signInKitsu(username, password)
                                .onSuccess { state ->
                                    connectProvider = null
                                    container.apiProviderManager.postToast(
                                        "Connected Kitsu as ${state.username ?: "Kitsu Member"}",
                                        isError = false,
                                    )
                                    container.trackerSyncManager.syncBidirectional(pushLocal = false)
                                        .onSuccess { summary ->
                                            container.apiProviderManager.postToast(summary, isError = false)
                                        }
                                }
                                .onFailure { err ->
                                    container.apiProviderManager.postToast(
                                        err.message ?: "Kitsu sign-in failed",
                                        isError = true,
                                    )
                                }
                            isPanelKitsuSigningIn = false
                            onFinished(container.providerSettingsManager.hasStoredCredentials(ApiProvider.KITSU))
                        }
                    },
                    onDismiss = { connectProvider = null },
                )
            }
        }

        CrossProviderMatchDialog(
            confirmation = pendingConfirmation,
            onSelectCandidate = { candidate ->
                container.apiProviderManager.submitMatchConfirmation(candidate)
            },
            onDismiss = {
                container.apiProviderManager.submitMatchConfirmation(null)
            },
        )
    }
}

@Composable
private fun FlowbornPillBottomBar(
    accentColor: Color,
    currentSelected: (kotlin.reflect.KClass<*>) -> Boolean,
    onSelect: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalFlowbornColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.inkRaised.copy(alpha = 0.94f),
            border = BorderStroke(0.75.dp, colors.mist.copy(alpha = 0.10f)),
            tonalElevation = 12.dp,
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TOP_LEVEL_DESTINATIONS.forEach { dest ->
                    val selected = currentSelected(dest.routeClass)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.13f) else Color.Transparent)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelect(dest.route) },
                            )
                            .testTag(dest.tag),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = if (selected) accentColor else colors.mistMuted,
                                modifier = Modifier.size(20.dp),
                            )
                            if (selected) {
                                Text(
                                    text = dest.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    color = accentColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(crossinline creator: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
