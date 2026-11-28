package com.news360.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.news360.app.ui.article.ArticleScreen
import com.news360.app.ui.discover.DiscoverScreen
import com.news360.app.ui.home.HomeScreen
import com.news360.app.ui.library.DownloadsScreen
import com.news360.app.ui.library.SavedScreen
import com.news360.app.ui.search.SearchScreen
import com.news360.app.ui.settings.CategoriesScreen
import com.news360.app.ui.settings.PersonaliseScreen
import com.news360.app.ui.settings.SettingsScreen
import com.news360.app.ui.settings.SourcesScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("discover", "Discover", Icons.Filled.Explore),
    Tab("saved", "Saved", Icons.Filled.Bookmark),
    Tab("downloads", "Downloads", Icons.Filled.Download),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

private const val ARTICLE = "article/{id}"

@Composable
fun AppNav(pendingArticleId: String?, onPendingConsumed: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val showBar = tabs.any { t -> dest?.hierarchy?.any { it.route == t.route } == true }

    LaunchedEffect(pendingArticleId) {
        if (pendingArticleId != null) {
            nav.navigate("article/$pendingArticleId")
            onPendingConsumed()
        }
    }

    val openArticle: (String) -> Unit = { nav.navigate("article/$it") }
    val openSearch: () -> Unit = { nav.navigate("search") }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = dest?.hierarchy?.any { it.route == t.route } == true,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        Box(Modifier.padding(pad).then(if (showBar) Modifier else Modifier.navigationBarsPadding()).fillMaxSize()) {
            NavHost(
                navController = nav,
                startDestination = "home",
                enterTransition = { fadeIn(tween(180)) },
                exitTransition = { fadeOut(tween(120)) },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = { fadeOut(tween(120)) },
            ) {
                composable("home") { HomeScreen(onOpenArticle = openArticle, onSearch = openSearch) }
                composable("discover") { DiscoverScreen(onOpenArticle = openArticle, onSearch = openSearch) }
                composable("saved") { SavedScreen(onOpenArticle = openArticle, onSearch = openSearch) }
                composable("downloads") { DownloadsScreen(onOpenArticle = openArticle, onSearch = openSearch) }
                composable("settings") {
                    SettingsScreen(
                        onSearch = openSearch,
                        onSources = { nav.navigate("sources") },
                        onCategories = { nav.navigate("categories") },
                        onPersonalise = { nav.navigate("personalise") },
                    )
                }
                composable(
                    ARTICLE,
                    arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    enterTransition = { slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(260)) },
                    exitTransition = { slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(200)) },
                    popEnterTransition = { slideInHorizontally(tween(260)) { -it / 6 } + fadeIn(tween(260)) },
                    popExitTransition = { slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(200)) },
                ) {
                    ArticleScreen(
                        onBack = { nav.popBackStack() },
                        onNavigate = { id ->
                            // Previous / next replace the current article instead of growing the back stack.
                            nav.navigate("article/$id") { popUpTo(ARTICLE) { inclusive = true } }
                        },
                    )
                }
                composable("search") { SearchScreen(onBack = { nav.popBackStack() }, onOpenArticle = openArticle) }
                composable("sources") { SourcesScreen(onBack = { nav.popBackStack() }) }
                composable("categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
                composable("personalise") { PersonaliseScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}
