package com.curestream.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.ui.theme.PlaceholderGray
import com.curestream.mobile.ui.theme.PlaceholderText

@Composable
fun ServerScreen(onSaved: () -> Unit, viewModel: ServerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Servidor Jellyfin")
        OutlinedTextField(state.host, viewModel::onHost, label = { Text("IP o nombre") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(state.port, viewModel::onPort, label = { Text("Puerto") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { viewModel.save(onSaved) }, enabled = !state.loading) { Text("Guardar y continuar") }
        if (state.loading) CircularProgressIndicator()
        state.message?.let { Text(it) }
    }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Entrar")
        OutlinedTextField(state.username, viewModel::onUsername, label = { Text("Usuario") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            state.password,
            viewModel::onPassword,
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { viewModel.login(onLoggedIn) }, enabled = !state.loading) { Text("Iniciar sesión") }
        if (state.loading) CircularProgressIndicator()
        state.error?.let { Text(it) }
    }
}

@Composable
fun LibraryScreen(wide: Boolean, onOpen: (String) -> Unit, viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Biblioteca")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            state.views.forEach { view ->
                Button(onClick = { viewModel.openView(view.id) }) { Text(view.name) }
            }
        }
        when {
            state.loading -> CircularProgressIndicator()
            state.error != null -> Text(state.error ?: "")
            state.items.isEmpty() -> Text("Esta biblioteca está vacía. Añade medios en Jellyfin y vuelve a escanear.")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(if (wide) 160.dp else 120.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.id }) { item ->
                    Poster(item, viewModel.imageUrl(item.id), viewModel.authHeader()) { onOpen(item.id) }
                }
            }
        }
    }
}

@Composable
fun DetailScreen(
    itemId: String,
    wide: Boolean,
    onOpen: (String) -> Unit,
    onPlay: (String) -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId) { viewModel.load(itemId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val item = state.item
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            state.loading -> CircularProgressIndicator()
            state.error != null -> Text(state.error ?: "")
            item == null -> Text("No se encontró el título.")
            else -> {
                if (item.type != "Episode") {
                    Cover(
                        item.name,
                        item.hasPrimaryImage,
                        viewModel.imageUrl(item.id),
                        viewModel.authHeader(),
                        Modifier.width(160.dp),
                    )
                } else {
                    val seasonId = state.season?.id
                    if (state.season?.hasPrimaryImage == true && seasonId != null) {
                        Cover(
                            item.name,
                            true,
                            viewModel.imageUrl(seasonId),
                            viewModel.authHeader(),
                            Modifier.width(160.dp),
                            placeholder = false,
                        )
                    }
                }
                Text(item.name)
                Text(
                    listOfNotNull(
                        if (item.type == "BoxSet") "Saga" else releaseLabel(item),
                        item.seriesName,
                        if (item.played) "Visto" else null,
                    ).joinToString(" · "),
                )
                if (item.type != "BoxSet") Text(item.overview ?: "Sin sinopsis.")
                if (item.type == "Movie" || item.type == "Episode") {
                    Button(onClick = { onPlay(item.id) }) {
                        Text(if (item.playbackPositionTicks > 0) "Continuar" else "Reproducir")
                    }
                }
                if (item.type == "BoxSet") {
                    if (state.seriesInSaga.isEmpty()) {
                        Text("Esta saga no tiene series.")
                    } else {
                        val columns = if (wide) 4 else 2
                        state.seriesInSaga.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { series ->
                                    Box(Modifier.weight(1f)) {
                                        Poster(series, viewModel.imageUrl(series.id), viewModel.authHeader()) { onOpen(series.id) }
                                    }
                                }
                                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (item.type == "Series") {
                    if (state.seasons.isEmpty()) {
                        Text("Esta serie no tiene temporadas.")
                    } else {
                        val columns = if (wide) 4 else 2
                        state.seasons.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { season ->
                                    Box(Modifier.weight(1f)) {
                                        Poster(season, viewModel.imageUrl(season.id), viewModel.authHeader()) { onOpen(season.id) }
                                    }
                                }
                                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (item.type == "Season") {
                    if (state.episodes.isEmpty()) {
                        Text("Esta temporada no tiene episodios.")
                    } else {
                        state.episodes.forEach { episode ->
                            EpisodeRow(
                                episode = episode,
                                seasonCoverUrl = if (item.hasPrimaryImage) viewModel.imageUrl(item.id) else null,
                                authHeader = viewModel.authHeader(),
                                onOpen = { onOpen(episode.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerScreen(
    itemId: String,
    onClose: () -> Unit,
    onPlay: (String) -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId) { viewModel.load(itemId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val playback = state.playback
    var fullscreen by remember { mutableStateOf(false) }
    val orientationBeforeFullscreen = remember { intArrayOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) }
    BackHandler(enabled = fullscreen) { fullscreen = false }
    DisposableEffect(fullscreen) {
        val activity = context.findActivity()
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) {
            if (orientationBeforeFullscreen[0] == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                orientationBeforeFullscreen[0] = activity.orientationConstant()
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insets?.hide(WindowInsetsCompat.Type.systemBars())
            insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            activity?.requestedOrientation = orientationBeforeFullscreen[0]
            orientationBeforeFullscreen[0] = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (orientationBeforeFullscreen[0] != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
                activity?.requestedOrientation = orientationBeforeFullscreen[0]
                orientationBeforeFullscreen[0] = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            insets?.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    Column(Modifier.fillMaxSize().padding(if (fullscreen) 0.dp else 12.dp)) {
        if (!fullscreen) Text(state.title)
        if (state.error != null && !fullscreen) Text(state.error ?: "")
        if (playback != null) {
            val player = remember(playback.streamUrl) {
                val dataSource = DefaultHttpDataSource.Factory()
                    .setDefaultRequestProperties(mapOf("Authorization" to viewModel.authHeader()))
                ExoPlayer.Builder(context).build().apply {
                    val source = ProgressiveMediaSource.Factory(dataSource)
                        .createMediaSource(Media3Item.fromUri(playback.streamUrl))
                    setMediaSource(source)
                    prepare()
                    seekTo(playback.startPositionMs)
                    playWhenReady = true
                }
            }
            DisposableEffect(player) {
                onDispose {
                    viewModel.stop(player.currentPosition)
                    player.release()
                }
            }
            LaunchedEffect(player) {
                while (true) {
                    kotlinx.coroutines.delay(10_000)
                    viewModel.progress(player.currentPosition, !player.isPlaying)
                }
            }
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        this.player = player
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view ->
                    view.player = player
                    view.setFullscreenButtonClickListener { entering -> fullscreen = entering }
                    view.setFullscreenButtonState(fullscreen)
                },
                modifier = if (fullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().height(260.dp),
            )
            if (!fullscreen) {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.previous()?.let(onPlay) }) { Text("Anterior") }
                        Button(onClick = { viewModel.next()?.let(onPlay) }) { Text("Siguiente") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { fullscreen = true }) { Text("Pantalla completa") }
                        Button(onClick = onClose) { Text("Cerrar") }
                    }
                }
            }
        } else if (state.error == null) {
            CircularProgressIndicator()
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Activity?.orientationConstant(): Int {
    return if (this?.resources?.configuration?.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    } else {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}

@Composable
fun DiagnosticsScreen(onLogout: () -> Unit, viewModel: DiagnosticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Diagnóstico")
        Text(state.message)
        Button(onClick = viewModel::refresh) { Text("Reintentar conexión") }
        Button(onClick = onLogout) { Text("Cerrar sesión") }
        state.logs.forEach { Text(it) }
    }
}

@Composable
private fun Poster(item: MediaItem, imageUrl: String, authHeader: String, onClick: () -> Unit) {
    Column(
        Modifier
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Cover(item.name, item.hasPrimaryImage, imageUrl, authHeader, Modifier.fillMaxWidth())
        Text(item.name)
        releaseLabel(item)?.let { Text(it) }
    }
}

private fun releaseLabel(item: MediaItem): String? {
    val raw = item.premiereDate
    if (!raw.isNullOrBlank() && raw.length >= 19) {
        val parsed = runCatching {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
            parser.timeZone = java.util.TimeZone.getTimeZone("UTC")
            parser.parse(raw.take(19))
        }.getOrNull()
        if (parsed != null) {
            return java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale("es", "ES")).format(parsed)
        }
    }
    return item.year?.toString()
}

@Composable
private fun Cover(
    name: String,
    hasImage: Boolean,
    imageUrl: String,
    authHeader: String,
    modifier: Modifier,
    placeholder: Boolean = true,
) {
    val context = LocalContext.current
    var failed by remember(imageUrl) { mutableStateOf(false) }
    if (hasImage && !failed) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(imageUrl)
                .addHeader("Authorization", authHeader)
                .build(),
            contentDescription = name,
            modifier = modifier.aspectRatio(2f / 3f),
            contentScale = ContentScale.Crop,
            onError = { failed = true },
        )
    } else if (placeholder) {
        Box(
            modifier = modifier.aspectRatio(2f / 3f).background(PlaceholderGray).padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(name, color = PlaceholderText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: MediaItem,
    seasonCoverUrl: String?,
    authHeader: String,
    onOpen: () -> Unit,
) {
    val context = LocalContext.current
    var failed by remember(seasonCoverUrl) { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (seasonCoverUrl != null && !failed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(seasonCoverUrl)
                    .addHeader("Authorization", authHeader)
                    .build(),
                contentDescription = episode.name,
                modifier = Modifier.width(56.dp).aspectRatio(2f / 3f),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
            )
        }
        Text(episode.name, modifier = Modifier.padding(top = 8.dp))
    }
}
