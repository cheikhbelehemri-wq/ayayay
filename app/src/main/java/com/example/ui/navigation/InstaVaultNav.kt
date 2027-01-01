package com.example.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.VaultViewModel
import com.example.ui.components.CornerMenuOverlay
import com.example.ui.components.buildCornerDestinations
import com.example.ui.i18n.LocalVaultStrings
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.FollowersScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThreadsListScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.LocalIsDarkTheme

object VaultRoutes {
    const val WELCOME = "welcome"
    const val HOME = "home"
    const val PROFILE = "profile"
    const val FOLLOWERS = "followers"
    const val MESSAGES = "messages"
    const val CHAT = "chat/{threadId}"
    const val GALLERY = "gallery"
    const val ACTIVITY = "activity"
    const val SEARCH = "search"
    const val DIAGNOSTICS = "diagnostics"
    const val SETTINGS = "settings"

    fun chatRoute(threadId: String): String = "chat/${Uri.encode(threadId)}"
}

@Composable
fun InstaVaultNavHost(
    viewModel: VaultViewModel
) {
    val strings = LocalVaultStrings.current
    val isDark = LocalIsDarkTheme.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selfAccount by viewModel.selfAccount.collectAsStateWithLifecycle()
    val followers by viewModel.followers.collectAsStateWithLifecycle()
    val followerCounts by viewModel.followerCounts.collectAsStateWithLifecycle()
    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val threadCount by viewModel.threadCount.collectAsStateWithLifecycle()
    val messageCount by viewModel.messageCount.collectAsStateWithLifecycle()
    val mediaCount by viewModel.mediaCount.collectAsStateWithLifecycle()
    val mediaCounts by viewModel.mediaCountsByType.collectAsStateWithLifecycle()
    val mediaSourceCounts by viewModel.mediaCountsBySource.collectAsStateWithLifecycle()
    val extlessAudio by viewModel.extensionlessAudioCount.collectAsStateWithLifecycle()
    val extlessPhotos by viewModel.extensionlessPhotoCount.collectAsStateWithLifecycle()
    val activityCount by viewModel.activityCount.collectAsStateWithLifecycle()
    val activityCounts by viewModel.activityCountsByCategory.collectAsStateWithLifecycle()
    val activityLinkCounts by viewModel.activityLinkCountsByCategory.collectAsStateWithLifecycle()
    val parseLogs by viewModel.parseLogs.collectAsStateWithLifecycle()
    val htmlProcessed by viewModel.htmlProcessedCount.collectAsStateWithLifecycle()
    val htmlErrors by viewModel.htmlErrorCount.collectAsStateWithLifecycle()
    val totalErrors by viewModel.totalErrorCount.collectAsStateWithLifecycle()
    val totalLogged by viewModel.totalLoggedCount.collectAsStateWithLifecycle()
    val activeProgress by viewModel.activeProgress.collectAsStateWithLifecycle()
    val lastWorkState by viewModel.lastWorkState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val knownSenders by viewModel.knownSenders.collectAsStateWithLifecycle()
    val pendingFollowerFilter by viewModel.pendingFollowerFilter.collectAsStateWithLifecycle()
    val pendingActivityCategory by viewModel.pendingActivityCategory.collectAsStateWithLifecycle()
    val queueProgress by viewModel.queueProgress.collectAsStateWithLifecycle()

    var menuExpanded by rememberSaveable { mutableStateOf(false) }

    val startDest = if (settings.lastIndexedAt > 0L || totalLogged > 0) VaultRoutes.HOME else VaultRoutes.WELCOME

    val followersOnlyCount = followerCounts.firstOrNull { it.kind == "follower" }?.count ?: 0
    val followingOnlyCount = followerCounts.firstOrNull { it.kind == "following" }?.count ?: 0
    val savedCount = activityCounts.filter { it.category == "saved_post" || it.category == "saved_music" }.sumOf { it.count }
    val hasActiveFollowerQueue = remember(queueProgress) {
        queueProgress.entries.any { !it.key.startsWith("act:") && it.value > 0 }
    }
    val hasActiveActivityQueue = remember(queueProgress) {
        queueProgress.entries.any { it.key.startsWith("act:") && it.value > 0 }
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = route != VaultRoutes.ACTIVITY
        }
    }

    fun navigateSection(section: String) {
        menuExpanded = false
        when (section) {
            "home" -> navigateTopTab(VaultRoutes.HOME)
            "profile" -> navController.navigate(VaultRoutes.PROFILE) { launchSingleTop = true }
            "followers" -> {
                viewModel.setFollowerFilter("all")
                navController.navigate(VaultRoutes.FOLLOWERS) { launchSingleTop = true }
            }
            "messages" -> navigateTopTab(VaultRoutes.MESSAGES)
            "gallery" -> navigateTopTab(VaultRoutes.GALLERY)
            "activity" -> {
                viewModel.setActivityCategory("all")
                navigateTopTab(VaultRoutes.ACTIVITY)
            }
            "saved" -> {
                viewModel.setActivityCategory("saved_hub")
                navigateTopTab(VaultRoutes.ACTIVITY)
            }
            "search" -> navController.navigate(VaultRoutes.SEARCH) { launchSingleTop = true }
            "diagnostics" -> navController.navigate(VaultRoutes.DIAGNOSTICS) { launchSingleTop = true }
            "settings" -> navigateTopTab(VaultRoutes.SETTINGS)
        }
    }

    val menuLabels = remember(strings) {
        mapOf(
            "home" to strings.navHome,
            "profile" to strings.sectionProfile,
            "followers" to strings.sectionFollowers,
            "messages" to strings.navMessages,
            "gallery" to strings.navGallery,
            "activity" to strings.navActivity,
            "search" to strings.sectionSearch,
            "diagnostics" to strings.sectionDiagnostics,
            "settings" to strings.navSettings
        )
    }

    val menuDestinations = remember(currentRoute, hasActiveFollowerQueue, hasActiveActivityQueue, menuLabels) {
        buildCornerDestinations(
            currentRoute = currentRoute,
            hasActiveQueue = hasActiveFollowerQueue,
            labels = menuLabels,
            hasActiveActivityQueue = hasActiveActivityQueue
        )
    }

    val showCornerMenu = currentRoute != null && currentRoute != VaultRoutes.WELCOME

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDest,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 24 } },
                exitTransition = { fadeOut(tween(140)) },
                popEnterTransition = { fadeIn(tween(160)) },
                popExitTransition = { fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it / 24 } }
            ) {
                composable(VaultRoutes.WELCOME) {
                    WelcomeScreen(
                        settings = settings,
                        loggedFilesCount = totalLogged,
                        activeProgress = activeProgress,
                        onZipFilesPicked = { uris ->
                            viewModel.onZipFilesPicked(uris)
                            navController.navigate(VaultRoutes.HOME) {
                                popUpTo(VaultRoutes.WELCOME) { inclusive = true }
                            }
                        },
                        onFolderPicked = { uri ->
                            viewModel.onExportFolderPicked(uri)
                            navController.navigate(VaultRoutes.HOME) {
                                popUpTo(VaultRoutes.WELCOME) { inclusive = true }
                            }
                        },
                        onContinueHome = {
                            navController.navigate(VaultRoutes.HOME) {
                                popUpTo(VaultRoutes.WELCOME) { inclusive = true }
                            }
                        },
                        onReindex = { full -> viewModel.reindex(full) },
                        onCancelIndexing = { viewModel.cancelIndexing() },
                        onToggleLanguage = {
                            viewModel.setLanguage(if (settings.language == "en") "ar" else "en")
                        }
                    )
                }

                composable(VaultRoutes.HOME) {
                    HomeScreen(
                        settings = settings,
                        selfAccount = selfAccount,
                        followersCount = followersOnlyCount,
                        threadsCount = threadCount,
                        messagesCount = messageCount,
                        mediaCount = mediaCount,
                        mediaCountsByType = mediaCounts,
                        activityCount = activityCount,
                        savedCount = savedCount,
                        htmlProcessed = htmlProcessed,
                        htmlErrors = htmlErrors,
                        totalErrors = totalErrors,
                        totalLogged = totalLogged,
                        activeProgress = activeProgress,
                        lastWorkState = lastWorkState,
                        onCancelIndexing = { viewModel.cancelIndexing() },
                        onReindex = { viewModel.reindex(fullReindex = true) },
                        onNavigateSection = { section -> navigateSection(section) }
                    )
                }

                composable(VaultRoutes.PROFILE) {
                    ProfileScreen(
                        account = selfAccount,
                        followersCount = followersOnlyCount,
                        followingCount = followingOnlyCount,
                        onBack = { navController.popBackStack() },
                        onOpenFollowers = { filter ->
                            viewModel.setFollowerFilter(filter)
                            navController.navigate(VaultRoutes.FOLLOWERS) { launchSingleTop = true }
                        }
                    )
                }

                composable(VaultRoutes.FOLLOWERS) {
                    FollowersScreen(
                        allItems = followers,
                        initialFilter = pendingFollowerFilter,
                        queueProgress = queueProgress,
                        onSetQueueIndex = { category, index -> viewModel.setQueueIndex(category, index) },
                        onClearQueueIndex = { category -> viewModel.clearQueueIndex(category) },
                        onFilterSelected = { viewModel.setFollowerFilter(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(VaultRoutes.MESSAGES) {
                    ThreadsListScreen(
                        threads = threads,
                        onOpenThread = { threadId ->
                            navController.navigate(VaultRoutes.chatRoute(threadId)) { launchSingleTop = true }
                        }
                    )
                }

                composable(
                    route = VaultRoutes.CHAT,
                    arguments = listOf(navArgument("threadId") { type = NavType.StringType })
                ) { entry ->
                    val rawId = entry.arguments?.getString("threadId").orEmpty()
                    val threadId = Uri.decode(rawId)
                    val thread by viewModel.observeThread(threadId).collectAsStateWithLifecycle(initialValue = null)
                    val messages by viewModel.observeMessages(threadId).collectAsStateWithLifecycle(initialValue = emptyList())
                    val threadMedia by viewModel.observeThreadMedia(threadId).collectAsStateWithLifecycle(initialValue = emptyList())
                    val threadReactions by viewModel.observeThreadReactions(threadId).collectAsStateWithLifecycle(initialValue = emptyList())

                    ChatDetailScreen(
                        thread = thread,
                        messages = messages,
                        media = threadMedia,
                        reactions = threadReactions,
                        onBack = { navController.popBackStack() },
                        onExportMedia = { src, dst -> viewModel.exportMedia(src, dst) }
                    )
                }

                composable(VaultRoutes.GALLERY) {
                    GalleryScreen(
                        totalCount = mediaCount,
                        mediaCountsByType = mediaCounts,
                        mediaCountsBySource = mediaSourceCounts,
                        observeFilteredCount = { type, source ->
                            viewModel.observeMediaCount(type, source)
                        },
                        loadPage = { type, source, limit, offset, sortOrder ->
                            viewModel.loadMediaPage(type, source, limit, offset, sortOrder)
                        },
                        onExportMedia = { src, dst -> viewModel.exportMedia(src, dst) }
                    )
                }

                composable(VaultRoutes.ACTIVITY) {
                    ActivityScreen(
                        countsByCategory = activityCounts,
                        linkCountsByCategory = activityLinkCounts,
                        selectedCategoryKey = pendingActivityCategory,
                        queueProgress = queueProgress,
                        onSetQueueIndex = { key, index -> viewModel.setQueueIndex(key, index) },
                        onClearQueueIndex = { key -> viewModel.clearQueueIndex(key) },
                        onSelectCategory = { viewModel.setActivityCategory(it) },
                        loadPage = { category, query, limit, offset ->
                            viewModel.loadActivitiesPage(category, query, limit, offset)
                        },
                        loadActionableItems = { category ->
                            viewModel.loadActionableActivities(category)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(VaultRoutes.SEARCH) {
                    SearchScreen(
                        query = searchQuery,
                        results = searchResults,
                        onQueryChange = { viewModel.updateGlobalSearch(it) },
                        onOpenThread = { threadId ->
                            navController.navigate(VaultRoutes.chatRoute(threadId)) { launchSingleTop = true }
                        },
                        onExportMedia = { src, dst -> viewModel.exportMedia(src, dst) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(VaultRoutes.DIAGNOSTICS) {
                    DiagnosticsScreen(
                        settings = settings,
                        logs = parseLogs,
                        followerCounts = followerCounts,
                        mediaCounts = mediaCounts,
                        extensionlessAudioCount = extlessAudio,
                        extensionlessPhotoCount = extlessPhotos,
                        activityCounts = activityCounts,
                        threadsCount = threadCount,
                        messagesCount = messageCount,
                        onExportDiagnostics = { uri -> viewModel.exportDiagnosticsJson(uri) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(VaultRoutes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        knownSenders = knownSenders,
                        isIndexing = activeProgress != null && activeProgress?.phase != "error",
                        onOpenHomeProgress = { navigateTopTab(VaultRoutes.HOME) },
                        onLoadKnownSenders = { viewModel.loadKnownSenders() },
                        onLanguageChange = { viewModel.setLanguage(it) },
                        onThemeChange = { viewModel.setThemeMode(it) },
                        onSaveMyNames = { names, done -> viewModel.saveMyNames(names, done) },
                        onZipFilesPicked = { uris ->
                            viewModel.onZipFilesPicked(uris)
                            navigateTopTab(VaultRoutes.HOME)
                        },
                        onFolderPicked = { uri ->
                            viewModel.onExportFolderPicked(uri)
                            navigateTopTab(VaultRoutes.HOME)
                        },
                        onReindex = { full ->
                            viewModel.reindex(full)
                            navigateTopTab(VaultRoutes.HOME)
                        },
                        onDeleteLocalIndex = {
                            viewModel.deleteLocalIndex()
                            navController.navigate(VaultRoutes.WELCOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onExportIndexJson = { uri -> viewModel.exportFullIndexJson(uri) }
                    )
                }
            }
        }

        if (showCornerMenu) {
            CornerMenuOverlay(
                expanded = menuExpanded,
                onToggleExpanded = { menuExpanded = !menuExpanded },
                onDismiss = { menuExpanded = false },
                currentUsername = selfAccount?.username,
                totalLoggedFiles = totalLogged,
                destinations = menuDestinations,
                onSelectDestination = { navigateSection(it) },
                onToggleTheme = {
                    viewModel.setThemeMode(if (isDark) "light" else "dark")
                }
            )
        }
    }
}
