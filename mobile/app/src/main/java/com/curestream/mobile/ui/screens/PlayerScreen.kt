package com.curestream.mobile.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.curestream.mobile.ui.components.ErrorState
import com.curestream.mobile.ui.components.LoadingState
import kotlinx.coroutines.delay
import kotlin.math.max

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

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val error = state.error
        if (error != null) {
            ErrorState(error, onRetry = { viewModel.load(itemId) })
        } else if (playback == null) {
            LoadingState("Preparando reproducción...")
        } else {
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
                    delay(10_000)
                    viewModel.progress(player.currentPosition, !player.isPlaying)
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        keepScreenOn = true
                        setShutterBackgroundColor(AndroidColor.BLACK)
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view -> view.player = player },
                modifier = Modifier.fillMaxSize(),
            )

            val index = state.episodes.indexOfFirst { it.id == playback.itemId }
            val canPrev = index > 0
            val canNext = index >= 0 && index < state.episodes.size - 1

            var controlsVisible by remember { mutableStateOf(true) }
            var isPlaying by remember { mutableStateOf(true) }
            var positionMs by remember(playback.streamUrl) { mutableLongStateOf(playback.startPositionMs) }
            var durationMs by remember(playback.streamUrl) { mutableLongStateOf(0L) }
            var seeking by remember(playback.streamUrl) { mutableStateOf(false) }
            var interaction by remember { mutableIntStateOf(0) }

            fun showControls() {
                controlsVisible = true
                interaction++
            }

            LaunchedEffect(player) {
                while (true) {
                    isPlaying = player.isPlaying
                    val total = player.duration
                    if (total != C.TIME_UNSET && total > 0) durationMs = total
                    if (!seeking) positionMs = max(0L, player.currentPosition)
                    delay(500)
                }
            }

            LaunchedEffect(controlsVisible, isPlaying, interaction) {
                if (controlsVisible && isPlaying) {
                    delay(3500)
                    controlsVisible = false
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (controlsVisible) controlsVisible = false else showControls()
                    },
            )

            AnimatedVisibility(visible = controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.fillMaxSize()) {
                    Row(
                        Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                ),
                            )
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                        }
                        Text(
                            state.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                                ),
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val fraction = if (durationMs > 0) {
                            (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        Slider(
                            value = fraction,
                            onValueChange = { value ->
                                seeking = true
                                controlsVisible = true
                                interaction++
                                if (durationMs > 0) positionMs = (value * durationMs).toLong()
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0) player.seekTo(positionMs)
                                seeking = false
                                interaction++
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                            ),
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (canPrev) {
                                    IconButton(onClick = {
                                        showControls()
                                        viewModel.previous()?.let(onPlay)
                                    }) {
                                        Icon(
                                            Icons.Default.SkipPrevious,
                                            contentDescription = "Anterior",
                                            tint = Color.White,
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    showControls()
                                    val target = max(0L, player.currentPosition - 10_000)
                                    player.seekTo(target)
                                    positionMs = target
                                }) {
                                    Icon(
                                        Icons.Default.Replay10,
                                        contentDescription = "Atrás 10 segundos",
                                        tint = Color.White,
                                    )
                                }
                                IconButton(onClick = {
                                    showControls()
                                    if (player.isPlaying) player.pause() else player.play()
                                    isPlaying = !isPlaying
                                }) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                                        tint = Color.White,
                                    )
                                }
                                IconButton(onClick = {
                                    showControls()
                                    val limit = durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE
                                    val target = minOf(limit, player.currentPosition + 10_000)
                                    player.seekTo(target)
                                    positionMs = target
                                }) {
                                    Icon(
                                        Icons.Default.Forward10,
                                        contentDescription = "Adelante 10 segundos",
                                        tint = Color.White,
                                    )
                                }
                                if (canNext) {
                                    IconButton(onClick = {
                                        showControls()
                                        viewModel.next()?.let(onPlay)
                                    }) {
                                        Icon(
                                            Icons.Default.SkipNext,
                                            contentDescription = "Siguiente",
                                            tint = Color.White,
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "${formatPlayerTime(positionMs)} / ${formatPlayerTime(durationMs)}",
                                    color = Color.White.copy(alpha = 0.86f),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                IconButton(onClick = {
                                    showControls()
                                    fullscreen = !fullscreen
                                }) {
                                    Icon(
                                        if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                                        contentDescription = if (fullscreen) "Salir de pantalla completa" else "Pantalla completa",
                                        tint = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPlayerTime(ms: Long): String {
    val total = max(0L, ms / 1000)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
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
