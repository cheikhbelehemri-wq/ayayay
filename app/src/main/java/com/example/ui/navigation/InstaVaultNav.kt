package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.VaultViewModel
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

private data class BottomNavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun InstaVaultNavHost(
    viewModel: VaultViewModel
) {
    val strings = LocalVaultStrings.current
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
    val extlessAudio by viewModel.extensionlessAudioCount.collectAsStateWithLifecycle()
    val activityCount by viewModel.activityCount.collectAsStateWithLifecycle()
    val activityCounts by viewModel.activityCountsByCategory.collectAsStateWithLifecycle()
    val parseLogs by viewModel.parseLogs.collectAsStateWithLifecycle()
    val htmlProcessed by viewModel.htmlProcessedCount.collectAsStateWithLifecycle()
    val htmlErrors by viewModel.htmlErrorCount.collectAsStateWithLifecycle()
    val totalLogged by viewModel.totalLoggedCount.collectAsStateWithLifecycle()
    val activeProgress by viewModel.activeProgress.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val knownSenders by viewModel.knownSenders.collectAsStateWithLifecycle()
    val pendingFollowerFilter by viewModel.pendingFollowerFilter.collectAsStateWithLifecycle()
    val pendingActivityCategory by viewModel.pendingActivityCategory.collectAsStateWithLifecycle()

    val startDest = if (settings.lastIndexedAt > 0L || totalLogged > 0) VaultRoutes.HOME else VaultRoutes.WELCOME

    val bottomItems = listOf(
        BottomNavDest(VaultRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        BottomNavDest(VaultRoutes.MESSAGES, strings.navMessages, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
        BottomNavDest(VaultRoutes.GALLERY, strings.navGallery, Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, "nav_gallery"),
        BottomNavDest(VaultRoutes.ACTIVITY, strings.navActivity, Icons.Filled.History, Icons.Outlined.History, "nav_activity"),
        BottomNavDest(VaultRoutes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    val showBottomBar = currentRoute in bottomItems.map { it.route }

    val followersOnlyCount = followerCounts.firstOrNull { it.kind == "follower" }?.count ?: 0
    val followingOnlyCount = followerCounts.firstOrNull { it.kind == "following" }?.count ?: 0
    val savedCount = activityCounts.filter { it.category == "saved_post" || it.category == "saved_music" }.sumOf { it.count }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (dest.route == VaultRoutes.ACTIVITY) {
                                    viewModel.pendingActivityCategory.value = "all"
                                }
                                navController.navigate(dest.route) {
                                    popUpTo(VaultRoutes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag(dest.tag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDest,
            modifier = Modifier.padding(innerPadding)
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
                    activityCount = activityCount,
                    savedCount = savedCount,
                    htmlProcessed = htmlProcessed,
                    htmlErrors = htmlErrors,
                    activeProgress = activeProgress,
                    onCancelIndexing = { viewModel.cancelIndexing() },
                    onReindex = { viewModel.reindex(fullReindex = true) },
                    onNavigateSection = { section ->
                        when (section) {
                            "profile" -> navController.navigate(VaultRoutes.PROFILE)
                            "followers" -> {
                                viewModel.pendingFollowerFilter.value = "all"
                                navController.navigate(VaultRoutes.FOLLOWERS)
                            }
                            "messages" -> navController.navigate(VaultRoutes.MESSAGES)
                            "gallery" -> navController.navigate(VaultRoutes.GALLERY)
                            "activity" -> {
                                viewModel.pendingActivityCategory.value = "all"
                                navController.navigate(VaultRoutes.ACTIVITY)
                            }
                            "saved" -> {
                                viewModel.pendingActivityCategory.value = "saved_post"
                                navController.navigate(VaultRoutes.ACTIVITY)
                            }
                            "search" -> navController.navigate(VaultRoutes.SEARCH)
                            "diagnostics" -> navController.navigate(VaultRoutes.DIAGNOSTICS)
                            "settings" -> navController.navigate(VaultRoutes.SETTINGS)
                        }
                    }
                )
            }

            composable(VaultRoutes.PROFILE) {
                ProfileScreen(
                    account = selfAccount,
                    followersCount = followersOnlyCount,
                    followingCount = followingOnlyCount,
                    onBack = { navController.popBackStack() },
                    onOpenFollowers = { filter ->
                        viewModel.pendingFollowerFilter.value = filter
                        navController.navigate(VaultRoutes.FOLLOWERS)
                    }
                )
            }

            composable(VaultRoutes.FOLLOWERS) {
                FollowersScreen(
                    allItems = followers,
                    initialFilter = pendingFollowerFilter,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(VaultRoutes.MESSAGES) {
                ThreadsListScreen(
                    threads = threads,
                    onOpenThread = { threadId ->
                        navController.navigate(VaultRoutes.chatRoute(threadId))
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
                    totalCountProvider = { type, source ->
                        when {
                            source != "all" -> mediaCount
                            type == "all" -> mediaCount
                            else -> mediaCounts.firstOrNull { it.type == type }?.count ?: 0
                        }
                    },
                    loadPage = { type, source, limit, offset ->
                        viewModel.loadMediaPage(type, source, limit, offset)
                    },
                    onExportMedia = { src, dst -> viewModel.exportMedia(src, dst) }
                )
            }

            composable(VaultRoutes.ACTIVITY) {
                ActivityScreen(
                    countsByCategory = activityCounts,
                    initialCategory = pendingActivityCategory,
                    loadPage = { category, query, limit, offset ->
                        viewModel.loadActivitiesPage(category, query, limit, offset)
                    }
                )
            }

            composable(VaultRoutes.SEARCH) {
                SearchScreen(
                    query = searchQuery,
                    results = searchResults,
                    onQueryChange = { viewModel.updateGlobalSearch(it) },
                    onOpenThread = { threadId ->
                        navController.navigate(VaultRoutes.chatRoute(threadId))
                    },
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
                    onLoadKnownSenders = { viewModel.loadKnownSenders() },
                    onLanguageChange = { viewModel.setLanguage(it) },
                    onThemeChange = { viewModel.setThemeMode(it) },
                    onSaveMyNames = { names, done -> viewModel.saveMyNames(names, done) },
                    onZipFilesPicked = { uris -> viewModel.onZipFilesPicked(uris) },
                    onFolderPicked = { uri -> viewModel.onExportFolderPicked(uri) },
                    onReindex = { full -> viewModel.reindex(full) },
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
}
