package com.curestream.mobile.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.domain.model.PlaybackSession
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.model.ThemePreference
import com.curestream.mobile.domain.repository.JellyfinRepository
import com.curestream.mobile.log.JsonLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServerUi(val host: String = "192.168.68.66", val port: String = "8096", val loading: Boolean = false, val message: String? = null)
data class LoginUi(val username: String = "", val password: String = "", val loading: Boolean = false, val error: String? = null)
data class HomeUi(
    val loading: Boolean = true,
    val error: String? = null,
    val resume: List<MediaItem> = emptyList(),
    val latest: List<MediaItem> = emptyList(),
    val series: List<MediaItem> = emptyList(),
    val movies: List<MediaItem> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
)
data class CatalogUi(
    val loading: Boolean = true,
    val error: String? = null,
    val items: List<MediaItem> = emptyList(),
    val query: String = "",
    val genre: String = "",
    val year: String = "",
    val sort: String = "name",
)
data class DetailUi(
    val loading: Boolean = true,
    val error: String? = null,
    val item: MediaItem? = null,
    val season: MediaItem? = null,
    val seasons: List<MediaItem> = emptyList(),
    val selectedSeasonId: String? = null,
    val episodes: List<MediaItem> = emptyList(),
    val seriesInSaga: List<MediaItem> = emptyList(),
)
data class PlayerUi(
    val title: String = "Reproducción",
    val error: String? = null,
    val playback: PlaybackSession? = null,
    val episodes: List<MediaItem> = emptyList(),
)
data class DiagnosticsUi(val message: String = "Sin comprobar", val logs: List<String> = emptyList())
data class CollectionUi(val loading: Boolean = true, val error: String? = null, val items: List<MediaItem> = emptyList(), val query: String = "")
data class SettingsUi(val theme: ThemePreference = ThemePreference.System, val username: String = "")

@HiltViewModel
class ThemeViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _preference = MutableStateFlow(repository.themePreference())
    val preference: StateFlow<ThemePreference> = _preference
    fun setPreference(preference: ThemePreference) {
        repository.saveThemePreference(preference)
        _preference.value = preference
    }
}

@HiltViewModel
class ServerViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(
        (repository.lastServerInput() ?: repository.savedServer()).let { saved ->
            ServerUi(
                host = saved?.host ?: "192.168.68.66",
                port = (saved?.port ?: 8096).toString(),
            )
        },
    )
    val state: StateFlow<ServerUi> = _state
    fun onHost(value: String) { _state.value = _state.value.copy(host = value) }
    fun onPort(value: String) { _state.value = _state.value.copy(port = value.filter { it.isDigit() }.take(5)) }
    fun save(onSaved: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, message = null)
            val port = _state.value.port.toIntOrNull()
            if (port == null || port !in 1..65535) {
                _state.value = _state.value.copy(loading = false, message = "Puerto inválido")
                return@launch
            }
            val result = repository.saveServer(ServerConfig(_state.value.host.trim(), port))
            _state.value = _state.value.copy(loading = false, message = result.message)
            if (result.reachable) onSaved()
        }
    }
}

@HiltViewModel
class LoginViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUi())
    val state: StateFlow<LoginUi> = _state
    fun onUsername(value: String) { _state.value = _state.value.copy(username = value) }
    fun onPassword(value: String) { _state.value = _state.value.copy(password = value) }
    fun login(onLoggedIn: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                repository.login(_state.value.username, _state.value.password)
                _state.value = _state.value.copy(loading = false, password = "")
                onLoggedIn()
            } catch (error: Exception) {
                _state.value = _state.value.copy(loading = false, error = error.message ?: "No se pudo entrar")
            }
        }
    }
}

suspend fun loadSeriesCatalog(repository: JellyfinRepository, parentId: String): List<MediaItem> {
    val items = repository.items(parentId)
    val grouped = mutableSetOf<String>()
    val cards = mutableListOf<MediaItem>()
    for (boxset in repository.boxSets()) {
        val members = repository.items(boxset.id).filter { it.type == "Series" }
        if (members.isEmpty()) continue
        cards += boxset
        grouped += members.map { it.id }
    }
    cards += items.filter { it.id !in grouped }
    return cards
}

@HiltViewModel
class HomeViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(HomeUi())
    val state: StateFlow<HomeUi> = _state
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun backdropUrl(item: MediaItem): String? {
        val id = item.backdropItemId ?: return if (item.hasPrimaryImage) repository.imageUrl(item.id) else null
        return repository.backdropUrl(id)
    }
    fun authHeader() = repository.authHeader()
    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val views = repository.views().filter { it.collectionType != "boxsets" }
                val seriesView = views.firstOrNull { it.collectionType == "tvshows" }
                val moviesView = views.firstOrNull { it.collectionType == "movies" }
                _state.value = HomeUi(
                    loading = false,
                    resume = resumeWithLastWatched(),
                    latest = repository.latest(),
                    series = seriesView?.let { loadSeriesCatalog(repository, it.id) }.orEmpty(),
                    movies = moviesView?.let { repository.items(it.id) }.orEmpty(),
                    favorites = repository.favorites(),
                )
            } catch (error: Exception) {
                _state.value = HomeUi(loading = false, error = error.message ?: "No se pudo cargar el inicio")
            }
        }
    }
    private suspend fun resumeWithLastWatched(): List<MediaItem> {
        val items = repository.resume()
        val (itemId, positionMs) = repository.lastWatched() ?: return items
        val existing = items.firstOrNull { it.id == itemId }
        val detail = existing ?: runCatching { repository.item(itemId) }.getOrNull() ?: return items
        if (detail.type != "Episode" && detail.type != "Movie") return items
        val updated = detail.copy(
            playbackPositionTicks = positionMs * 10_000,
            played = false,
            playedPercentage = null,
        )
        return listOf(updated) + items.filter { it.id != itemId }
    }
}

@HiltViewModel
class CatalogViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(CatalogUi())
    val state: StateFlow<CatalogUi> = _state
    private var kind: String = "movies"
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun load(kind: String) {
        this.kind = kind
        refresh()
    }
    fun onQuery(value: String) { _state.value = _state.value.copy(query = value) }
    fun onGenre(value: String) { _state.value = _state.value.copy(genre = value) }
    fun onYear(value: String) { _state.value = _state.value.copy(year = value) }
    fun onSort(value: String) { _state.value = _state.value.copy(sort = value) }
    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val views = repository.views()
                val view = views.firstOrNull {
                    if (kind == "series") it.collectionType == "tvshows" else it.collectionType == "movies"
                }
                val items = when {
                    view == null -> emptyList()
                    kind == "series" -> loadSeriesCatalog(repository, view.id)
                    else -> repository.items(view.id)
                }
                _state.value = _state.value.copy(loading = false, items = items)
            } catch (error: Exception) {
                _state.value = _state.value.copy(loading = false, error = error.message ?: "No se pudo cargar el catálogo")
            }
        }
    }
}

fun CatalogUi.visibleItems(): List<MediaItem> {
    val query = query.trim().lowercase()
    return items.filter { item ->
        (query.isEmpty() || item.name.lowercase().contains(query)) &&
            (genre.isEmpty() || item.genres.contains(genre)) &&
            (year.isEmpty() || item.year?.toString() == year)
    }.sortedWith { a, b ->
        when (sort) {
            "year" -> (b.year ?: 0).compareTo(a.year ?: 0)
            "added" -> (b.dateCreated ?: "").compareTo(a.dateCreated ?: "")
            else -> a.name.compareTo(b.name, ignoreCase = true)
        }
    }
}

@HiltViewModel
class SearchViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(CollectionUi(loading = false))
    val state: StateFlow<CollectionUi> = _state
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun onQuery(value: String) {
        _state.value = _state.value.copy(query = value)
        search()
    }
    fun search() {
        viewModelScope.launch {
            val term = _state.value.query
            if (term.isBlank()) {
                _state.value = _state.value.copy(loading = false, items = emptyList(), error = null)
                return@launch
            }
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                _state.value = _state.value.copy(loading = false, items = repository.search(term))
            } catch (error: Exception) {
                _state.value = _state.value.copy(loading = false, error = error.message)
            }
        }
    }
}

@HiltViewModel
class FavoritesViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(CollectionUi())
    val state: StateFlow<CollectionUi> = _state
    init { refresh() }
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun refresh() {
        viewModelScope.launch {
            _state.value = CollectionUi(loading = true)
            try {
                _state.value = CollectionUi(loading = false, items = repository.favorites())
            } catch (error: Exception) {
                _state.value = CollectionUi(loading = false, error = error.message)
            }
        }
    }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(CollectionUi())
    val state: StateFlow<CollectionUi> = _state
    init { refresh() }
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun refresh() {
        viewModelScope.launch {
            _state.value = CollectionUi(loading = true)
            try {
                _state.value = CollectionUi(loading = false, items = repository.history())
            } catch (error: Exception) {
                _state.value = CollectionUi(loading = false, error = error.message)
            }
        }
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(
        SettingsUi(theme = repository.themePreference(), username = repository.currentSession()?.username.orEmpty()),
    )
    val state: StateFlow<SettingsUi> = _state
    fun setTheme(preference: ThemePreference) {
        repository.saveThemePreference(preference)
        _state.value = _state.value.copy(theme = preference)
    }
}

@HiltViewModel
class DetailViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(DetailUi())
    val state: StateFlow<DetailUi> = _state
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun backdropUrl(id: String) = repository.backdropUrl(id)
    fun authHeader() = repository.authHeader()
    fun load(itemId: String) {
        viewModelScope.launch {
            _state.value = DetailUi(loading = true)
            try {
                val item = repository.item(itemId)
                val seriesInSaga = if (item.type == "BoxSet") {
                    repository.items(item.id).filter { it.type == "Series" }
                } else emptyList()
                val seasons = if (item.type == "Series") repository.seasons(item.id) else emptyList()
                val selected = seasons.firstOrNull()
                val episodes = when {
                    item.type == "Season" -> {
                        val seriesId = item.seriesId ?: error("La temporada no está asociada a una serie")
                        repository.episodes(seriesId, item.id)
                    }
                    item.type == "Series" && selected != null -> repository.episodes(item.id, selected.id)
                    else -> emptyList()
                }
                val season = if (item.type == "Episode" && item.seasonId != null) repository.item(item.seasonId) else null
                _state.value = DetailUi(
                    loading = false,
                    item = item,
                    season = season,
                    seasons = seasons,
                    selectedSeasonId = selected?.id ?: item.id.takeIf { item.type == "Season" },
                    episodes = episodes,
                    seriesInSaga = seriesInSaga,
                )
            } catch (error: Exception) {
                _state.value = DetailUi(loading = false, error = error.message)
            }
        }
    }
    fun selectSeason(seasonId: String) {
        val item = _state.value.item ?: return
        if (item.type != "Series") return
        viewModelScope.launch {
            _state.value = _state.value.copy(selectedSeasonId = seasonId, episodes = repository.episodes(item.id, seasonId))
        }
    }
    fun toggleFavorite() {
        val item = _state.value.item ?: return
        viewModelScope.launch {
            repository.setFavorite(item.id, !item.isFavorite)
            _state.value = _state.value.copy(item = item.copy(isFavorite = !item.isFavorite))
        }
    }
}

@HiltViewModel
class PlayerViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(PlayerUi())
    val state: StateFlow<PlayerUi> = _state
    fun authHeader() = repository.authHeader()
    fun load(itemId: String) {
        viewModelScope.launch {
            try {
                val item = repository.item(itemId)
                val prepared = repository.preparePlayback(itemId)
                val last = repository.lastWatched()
                val localStart = if (last?.first == itemId) last.second else 0L
                val limit = item.runTimeTicks?.let { it / 10_000 * 9 / 10 }
                val playback = if (localStart > prepared.startPositionMs && (limit == null || localStart <= limit)) {
                    prepared.copy(startPositionMs = localStart)
                } else {
                    prepared
                }
                val episodes = if (item.seriesId != null && item.seasonId != null) {
                    repository.episodes(item.seriesId, item.seasonId)
                } else emptyList()
                _state.value = PlayerUi(title = item.name, playback = playback, episodes = episodes)
                repository.saveLastWatched(itemId, playback.startPositionMs)
            } catch (error: Exception) {
                _state.value = PlayerUi(error = error.message ?: "No se pudo reproducir")
            }
        }
    }
    fun progress(positionMs: Long, paused: Boolean) {
        val playback = _state.value.playback ?: return
        repository.saveLastWatched(playback.itemId, positionMs)
        viewModelScope.launch { runCatching { repository.reportProgress(playback, positionMs, paused) } }
    }
    fun stop(positionMs: Long) {
        val playback = _state.value.playback ?: return
        repository.saveLastWatched(playback.itemId, positionMs)
        viewModelScope.launch { runCatching { repository.reportStopped(playback, positionMs) } }
    }
    fun previous(): String? = sibling(-1)
    fun next(): String? = sibling(1)
    private fun sibling(offset: Int): String? {
        val playback = _state.value.playback ?: return null
        val episodes = _state.value.episodes
        val index = episodes.indexOfFirst { it.id == playback.itemId }
        return episodes.getOrNull(index + offset)?.id
    }
}

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val repository: JellyfinRepository,
    private val logger: JsonLogger,
) : ViewModel() {
    private val _state = MutableStateFlow(DiagnosticsUi())
    val state: StateFlow<DiagnosticsUi> = _state
    init { refresh() }
    fun refresh() {
        viewModelScope.launch {
            val server = repository.savedServer()
            val health = if (server == null) null else repository.health(server)
            _state.value = DiagnosticsUi(
                message = health?.message ?: "Servidor no configurado",
                logs = logger.recent(),
            )
        }
    }
}
