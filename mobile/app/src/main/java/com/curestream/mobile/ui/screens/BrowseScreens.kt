package com.curestream.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.curestream.mobile.ui.components.AppHeader
import com.curestream.mobile.ui.components.EmptyState
import com.curestream.mobile.ui.components.ErrorState
import com.curestream.mobile.ui.components.HeroBanner
import com.curestream.mobile.ui.components.LoadingState
import com.curestream.mobile.ui.components.MediaCard
import com.curestream.mobile.ui.components.MediaCarousel
import com.curestream.mobile.ui.components.SearchBar
import com.curestream.mobile.ui.playable

@Composable
fun HomeScreen(onOpen: (String) -> Unit, onPlay: (String) -> Unit, onProfile: () -> Unit, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppHeader("CureStream", onProfile)
        when {
            state.loading -> LoadingState("Cargando inicio...")
            state.error != null -> ErrorState(state.error ?: "", onRetry = viewModel::refresh)
            else -> {
                val hero = state.resume.firstOrNull() ?: state.latest.firstOrNull() ?: state.series.firstOrNull() ?: state.movies.firstOrNull()
                if (hero == null) {
                    EmptyState("La biblioteca está vacía. Añade medios en Jellyfin y vuelve a escanear.", "Actualizar", viewModel::refresh)
                } else {
                    HeroBanner(
                        item = hero,
                        imageUrl = viewModel.backdropUrl(hero),
                        authHeader = viewModel.authHeader(),
                        onPlay = if (playable(hero)) ({ onPlay(hero.id) }) else null,
                        onInfo = { onOpen(hero.id) },
                    )
                    MediaCarousel("Continuar viendo", state.resume, { viewModel.imageUrl(it.id) }, viewModel.authHeader(), { onPlay(it.id) }, continueWatching = true)
                    MediaCarousel("Añadido recientemente", state.latest, { viewModel.imageUrl(it.id) }, viewModel.authHeader(), { onOpen(it.id) })
                    MediaCarousel("Series", state.series, { viewModel.imageUrl(it.id) }, viewModel.authHeader(), { onOpen(it.id) })
                    MediaCarousel("Películas", state.movies, { viewModel.imageUrl(it.id) }, viewModel.authHeader(), { onOpen(it.id) })
                    MediaCarousel("Mi lista", state.favorites, { viewModel.imageUrl(it.id) }, viewModel.authHeader(), { onOpen(it.id) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    kind: String,
    wide: Boolean,
    onOpen: (String) -> Unit,
    onProfile: () -> Unit,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    LaunchedEffect(kind) { viewModel.load(kind) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filtersOpen by remember { mutableStateOf(false) }
    val visible = state.visibleItems()
    Column(Modifier.fillMaxSize()) {
        AppHeader(if (kind == "series") "Series" else "Películas", onProfile)
        SearchBar(state.query, viewModel::onQuery, Modifier.padding(horizontal = 16.dp))
        Button(onClick = { filtersOpen = true }, modifier = Modifier.padding(16.dp)) { Text("Filtros") }
        when {
            state.loading -> LoadingState()
            state.error != null -> ErrorState(state.error ?: "", viewModel::refresh)
            visible.isEmpty() -> EmptyState(if (state.items.isEmpty()) "Esta biblioteca está vacía." else "No hay títulos con esos filtros.", "Actualizar", viewModel::refresh)
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(if (wide) 150.dp else 120.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.id }) { item ->
                    MediaCard(item, viewModel.imageUrl(item.id), viewModel.authHeader(), { onOpen(item.id) })
                }
            }
        }
    }
    if (filtersOpen) {
        ModalBottomSheet(onDismissRequest = { filtersOpen = false }) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Género")
                FilterChip(selected = state.genre.isEmpty(), onClick = { viewModel.onGenre("") }, label = { Text("Todos") })
                state.items.flatMap { it.genres }.distinct().sorted().forEach { genre ->
                    FilterChip(selected = state.genre == genre, onClick = { viewModel.onGenre(genre) }, label = { Text(genre) })
                }
                Text("Año")
                FilterChip(selected = state.year.isEmpty(), onClick = { viewModel.onYear("") }, label = { Text("Todos") })
                state.items.mapNotNull { it.year }.distinct().sortedDescending().forEach { year ->
                    FilterChip(selected = state.year == year.toString(), onClick = { viewModel.onYear(year.toString()) }, label = { Text(year.toString()) })
                }
                Text("Orden")
                FilterChip(selected = state.sort == "name", onClick = { viewModel.onSort("name") }, label = { Text("Alfabético") })
                FilterChip(selected = state.sort == "year", onClick = { viewModel.onSort("year") }, label = { Text("Año") })
                FilterChip(selected = state.sort == "added", onClick = { viewModel.onSort("added") }, label = { Text("Fecha de incorporación") })
            }
        }
    }
}

@Composable
fun SearchScreen(onOpen: (String) -> Unit, onProfile: () -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectionScaffold("Buscar", onProfile, state, viewModel::imageUrl, viewModel.authHeader(), onOpen, viewModel::search) {
        SearchBar(state.query, viewModel::onQuery, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
fun FavoritesScreen(onOpen: (String) -> Unit, onProfile: () -> Unit, viewModel: FavoritesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectionScaffold("Mi lista", onProfile, state, viewModel::imageUrl, viewModel.authHeader(), onOpen, viewModel::refresh)
}

@Composable
fun HistoryScreen(onOpen: (String) -> Unit, onProfile: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectionScaffold("Historial", onProfile, state, viewModel::imageUrl, viewModel.authHeader(), onOpen, viewModel::refresh)
}

@Composable
private fun CollectionScaffold(
    title: String,
    onProfile: () -> Unit,
    state: CollectionUi,
    imageUrl: (String) -> String,
    authHeader: String,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    extra: @Composable (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        AppHeader(title, onProfile)
        extra?.invoke()
        when {
            state.loading -> LoadingState()
            state.error != null -> ErrorState(state.error ?: "", onRetry)
            state.items.isEmpty() -> EmptyState("No hay títulos que mostrar.", "Actualizar", onRetry)
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(120.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { it.id }) { item ->
                    MediaCard(item, imageUrl(item.id), authHeader, { onOpen(item.id) })
                }
            }
        }
    }
}
