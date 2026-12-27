package com.curestream.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curestream.mobile.ui.components.ThemeSelector

@Composable
fun SettingsScreen(
    onHistory: () -> Unit,
    onDiagnostics: () -> Unit,
    onChangeServer: () -> Unit,
    onLogout: () -> Unit,
    themeViewModel: ThemeViewModel = hiltViewModel(),
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val theme by themeViewModel.preference.collectAsStateWithLifecycle()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Configuración", style = MaterialTheme.typography.headlineLarge)
        if (state.username.isNotBlank()) Text("Sesión: ${state.username}")
        Text("Tema", style = MaterialTheme.typography.headlineMedium)
        ThemeSelector(theme) {
            themeViewModel.setPreference(it)
            viewModel.setTheme(it)
        }
        Button(onClick = onHistory) { Text("Historial") }
        Button(onClick = onDiagnostics) { Text("Diagnóstico") }
        Button(onClick = onChangeServer) { Text("Cambiar servidor") }
        Button(onClick = onLogout) { Text("Cerrar sesión") }
    }
}

@Composable
fun DiagnosticsScreen(onLogout: () -> Unit, onChangeServer: () -> Unit, viewModel: DiagnosticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Diagnóstico", style = MaterialTheme.typography.headlineLarge)
        Text(state.message)
        Button(onClick = viewModel::refresh) { Text("Reintentar conexión") }
        Button(onClick = onChangeServer) { Text("Cambiar servidor") }
        Button(onClick = onLogout) { Text("Cerrar sesión") }
        state.logs.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
