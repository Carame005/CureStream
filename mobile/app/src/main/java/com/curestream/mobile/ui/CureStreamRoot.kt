package com.curestream.mobile.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.curestream.mobile.ui.screens.DetailScreen
import com.curestream.mobile.ui.screens.DiagnosticsScreen
import com.curestream.mobile.ui.screens.LibraryScreen
import com.curestream.mobile.ui.screens.LoginScreen
import com.curestream.mobile.ui.screens.PlayerScreen
import com.curestream.mobile.ui.screens.ServerScreen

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
        else -> "library"
    }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in setOf("library", "diagnostics")

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "library",
                        onClick = { nav.navigate("library") },
                        icon = { Text("Inicio") },
                        label = { Text("Biblioteca") },
                    )
                    NavigationBarItem(
                        selected = route == "diagnostics",
                        onClick = { nav.navigate("diagnostics") },
                        icon = { Text("Diag") },
                        label = { Text("Diagnóstico") },
                    )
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
                LoginScreen(onLoggedIn = {
                    viewModel.refresh()
                    nav.navigate("library") { popUpTo("login") { inclusive = true } }
                })
            }
            composable("library") {
                LibraryScreen(
                    wide = widthSizeClass != WindowWidthSizeClass.Compact,
                    onOpen = { nav.navigate("detail/$it") },
                )
            }
            composable("detail/{itemId}") { entry ->
                val id = entry.arguments?.getString("itemId").orEmpty()
                DetailScreen(
                    itemId = id,
                    wide = widthSizeClass != WindowWidthSizeClass.Compact,
                    onOpen = { nav.navigate("detail/$it") },
                    onPlay = { nav.navigate("player/$it") },
                )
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
                DiagnosticsScreen(onLogout = {
                    viewModel.logout()
                    nav.navigate("login") { popUpTo(0) }
                })
            }
        }
    }
}
