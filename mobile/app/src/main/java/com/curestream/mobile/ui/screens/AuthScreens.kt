package com.curestream.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curestream.mobile.ui.components.LoadingState

@Composable
fun ServerScreen(onSaved: () -> Unit, viewModel: ServerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Servidor Jellyfin", style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(state.host, viewModel::onHost, label = { Text("IP o nombre") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            state.port,
            viewModel::onPort,
            label = { Text("Puerto") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.save(onSaved) }, enabled = !state.loading) { Text("Guardar y continuar") }
        if (state.loading) LoadingState("Comprobando servidor...")
        state.message?.let { Text(it) }
    }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onChangeServer: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Entrar", style = MaterialTheme.typography.headlineLarge)
        OutlinedTextField(state.username, viewModel::onUsername, label = { Text("Usuario") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            state.password,
            viewModel::onPassword,
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.login(onLoggedIn) }, enabled = !state.loading) { Text("Iniciar sesión") }
        Button(onClick = onChangeServer) { Text("Cambiar servidor") }
        if (state.loading) LoadingState("Entrando...")
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
