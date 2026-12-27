package com.curestream.mobile.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.curestream.mobile.ui.components.CureStreamBottomBar
import com.curestream.mobile.ui.screens.CatalogScreen
import com.curestream.mobile.ui.screens.DetailScreen
import com.curestream.mobile.ui.screens.DiagnosticsScreen
import com.curestream.mobile.ui.screens.FavoritesScreen
import com.curestream.mobile.ui.screens.HistoryScreen
import com.curestream.mobile.ui.screens.HomeScreen
import com.curestream.mobile.ui.screens.LoginScreen
import com.curestream.mobile.ui.screens.PlayerScreen
import com.curestream.mobile.ui.screens.SearchScreen
import com.curestream.mobile.ui.screens.ServerScreen
import com.curestream.mobile.ui.screens.SettingsScreen

@Composable
fun CureStreamRoot(
    widthSizeClass: WindowWidthSizeClass,
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val start = when {
        state.server == null -> "server"
        state.session == null -> "login"
        else -> "home"
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in setOf("home", "search", "movies", "series", "favorites")
    val wide = widthSizeClass != WindowWidthSizeClass.Compact

    fun openDetail(id: String) = nav.navigate("detail/$id")
    fun openPlayer(id: String) = nav.navigate("player/$id")
    fun openSettings() = nav.navigate("settings")

    Scaffold(
        bottomBar = {
            if (showBar) {
                CureStreamBottomBar(route) { dest ->
                    nav.navigate(dest) {
                        popUpTo("home") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = start,
            modifier = Modifier.padding(padding),
        ) {
            composable("server") {
                ServerScreen(onSaved = {
                    viewModel.refresh()
                    nav.navigate("login") { popUpTo("server") { inclusive = true } }
                })
            }
            composable("login") {
                LoginScreen(
                    onLoggedIn = {
                        viewModel.refresh()
                        nav.navigate("home") { popUpTo("login") { inclusive = true } }
                    },
                    onChangeServer = { nav.navigate("server") },
                )
            }
            composable("home") {
                HomeScreen(onOpen = ::openDetail, onPlay = ::openPlayer, onProfile = ::openSettings)
            }
            composable("search") {
                SearchScreen(onOpen = ::openDetail, onProfile = ::openSettings)
            }
            composable("movies") {
                CatalogScreen("movies", wide, onOpen = ::openDetail, onProfile = ::openSettings)
            }
            composable("series") {
                CatalogScreen("series", wide, onOpen = ::openDetail, onProfile = ::openSettings)
            }
            composable("favorites") {
                FavoritesScreen(onOpen = ::openDetail, onProfile = ::openSettings)
            }
            composable("history") {
                HistoryScreen(onOpen = ::openDetail, onProfile = ::openSettings)
            }
            composable("settings") {
                SettingsScreen(
                    onHistory = { nav.navigate("history") },
                    onDiagnostics = { nav.navigate("diagnostics") },
                    onChangeServer = { nav.navigate("server") },
                    onLogout = {
                        viewModel.logout()
                        nav.navigate("login") { popUpTo(0) }
                    },
                )
            }
            composable("detail/{itemId}") { entry ->
                val id = entry.arguments?.getString("itemId").orEmpty()
                DetailScreen(itemId = id, wide = wide, onOpen = ::openDetail, onPlay = ::openPlayer)
            }
            composable("player/{itemId}") { entry ->
                val id = entry.arguments?.getString("itemId").orEmpty()
                PlayerScreen(itemId = id, onClose = { nav.popBackStack() }, onPlay = {
                    nav.navigate("player/$it") {
                        popUpTo("player/$id") { inclusive = true }
                    }
                })
            }
            composable("diagnostics") {
                DiagnosticsScreen(
                    onLogout = {
                        viewModel.logout()
                        nav.navigate("login") { popUpTo(0) }
                    },
                    onChangeServer = { nav.navigate("server") },
                )
            }
        }
    }
}
