package com.curestream.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curestream.mobile.ui.components.CoverImage
import com.curestream.mobile.ui.components.EmptyState
import com.curestream.mobile.ui.components.ErrorState
import com.curestream.mobile.ui.components.EpisodeCard
import com.curestream.mobile.ui.components.LoadingState
import com.curestream.mobile.ui.components.MediaCard
import com.curestream.mobile.ui.durationLabel
import com.curestream.mobile.ui.releaseLabel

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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            state.loading -> LoadingState("Cargando ficha...")
            state.error != null -> ErrorState(state.error ?: "") { viewModel.load(itemId) }
            item == null -> EmptyState("No se encontró el título.")
            else -> {
                item.backdropItemId?.let { backdropId ->
                    CoverImage(item.name, viewModel.backdropUrl(backdropId), viewModel.authHeader(), Modifier.fillMaxWidth(), aspect = 16f / 9f)
                }
                if (item.type != "Episode") {
                    CoverImage(
                        item.name,
                        if (item.hasPrimaryImage) viewModel.imageUrl(item.id) else null,
                        viewModel.authHeader(),
                        Modifier.width(160.dp),
                    )
                } else {
                    val seasonItem = state.season
                    if (seasonItem?.hasPrimaryImage == true) {
                        CoverImage(item.name, viewModel.imageUrl(seasonItem.id), viewModel.authHeader(), Modifier.width(160.dp))
                    }
                }
                Text(item.name, style = MaterialTheme.typography.headlineLarge)
                Text(
                    listOfNotNull(
                        if (item.type == "BoxSet") "Saga" else releaseLabel(item),
                        durationLabel(item.runTimeTicks),
                        item.officialRating,
                        item.seriesName,
                        if (item.played) "Visto" else null,
                        item.genres.takeIf { it.isNotEmpty() }?.joinToString(", "),
                    ).joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.type != "BoxSet") Text(item.overview ?: "Sin sinopsis.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.type == "Movie" || item.type == "Episode") {
                        Button(onClick = { onPlay(item.id) }) {
                            Text(if (item.playbackPositionTicks > 0) "Continuar" else "Reproducir")
                        }
                    }
                    Button(onClick = viewModel::toggleFavorite) {
                        Text(if (item.isFavorite) "Quitar de Mi lista" else "Añadir a Mi lista")
                    }
                }
                if (item.type == "BoxSet") {
                    if (state.seriesInSaga.isEmpty()) EmptyState("Esta saga no tiene series.")
                    else state.seriesInSaga.forEach { series ->
                        MediaCard(series, viewModel.imageUrl(series.id), viewModel.authHeader(), { onOpen(series.id) })
                    }
                }
                if (item.type == "Series") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.seasons.forEach { season ->
                            FilterChip(
                                selected = state.selectedSeasonId == season.id,
                                onClick = { viewModel.selectSeason(season.id) },
                                label = { Text(season.name) },
                            )
                        }
                    }
                    if (state.episodes.isEmpty()) EmptyState("Esta serie no tiene episodios en la temporada.")
                    else state.episodes.forEach { episode ->
                        val season = state.seasons.firstOrNull { it.id == state.selectedSeasonId }
                        EpisodeCard(
                            episode = episode,
                            seasonCoverUrl = if (season?.hasPrimaryImage == true) viewModel.imageUrl(season.id) else null,
                            authHeader = viewModel.authHeader(),
                            onOpen = { onOpen(episode.id) },
                        )
                    }
                }
                if (item.type == "Season") {
                    if (state.episodes.isEmpty()) EmptyState("Esta temporada no tiene episodios.")
                    else state.episodes.forEach { episode ->
                        EpisodeCard(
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
