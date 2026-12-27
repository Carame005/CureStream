package com.curestream.mobile.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.curestream.mobile.domain.model.MediaItem
import com.curestream.mobile.domain.model.PlaybackSession
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.repository.JellyfinRepository
import com.curestream.mobile.log.JsonLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServerUi(val host: String = "192.168.68.66", val port: String = "8096", val loading: Boolean = false, val message: String? = null)
data class LoginUi(val username: String = "", val password: String = "", val loading: Boolean = false, val error: String? = null)
data class LibraryUi(
    val loading: Boolean = true,
    val error: String? = null,
    val views: List<MediaItem> = emptyList(),
    val items: List<MediaItem> = emptyList(),
)
data class DetailUi(
    val loading: Boolean = true,
    val error: String? = null,
    val item: MediaItem? = null,
    val season: MediaItem? = null,
    val seasons: List<MediaItem> = emptyList(),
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

@HiltViewModel
class ServerViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(ServerUi(host = repository.savedServer()?.host ?: "192.168.68.66"))
    val state: StateFlow<ServerUi> = _state
    fun onHost(value: String) { _state.value = _state.value.copy(host = value) }
    fun onPort(value: String) { _state.value = _state.value.copy(port = value) }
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

@HiltViewModel
class LibraryViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(LibraryUi())
    val state: StateFlow<LibraryUi> = _state
    init { refresh() }
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            try {
                val views = repository.views().filter { it.collectionType != "boxsets" }
                val first = views.firstOrNull()
                val items = first?.let { loadView(it) }.orEmpty()
                _state.value = LibraryUi(loading = false, views = views, items = items)
            } catch (error: Exception) {
                _state.value = LibraryUi(loading = false, error = error.message ?: "No se pudo cargar la biblioteca")
            }
        }
    }
    fun openView(id: String) {
        viewModelScope.launch {
            try {
                val view = _state.value.views.firstOrNull { it.id == id }
                val items = if (view != null) loadView(view) else repository.items(id)
                _state.value = _state.value.copy(items = items, error = null)
            } catch (error: Exception) {
                _state.value = _state.value.copy(error = error.message)
            }
        }
    }

    private suspend fun loadView(view: MediaItem): List<MediaItem> {
        val items = repository.items(view.id)
        if (view.collectionType != "tvshows") return items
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
}

@HiltViewModel
class DetailViewModel @Inject constructor(private val repository: JellyfinRepository) : ViewModel() {
    private val _state = MutableStateFlow(DetailUi())
    val state: StateFlow<DetailUi> = _state
    fun imageUrl(id: String) = repository.imageUrl(id)
    fun authHeader() = repository.authHeader()
    fun load(itemId: String) {
        viewModelScope.launch {
            _state.value = DetailUi(loading = true)
            try {
                val item = repository.item(itemId)
                val seriesInSaga = if (item.type == "BoxSet") {
                    repository.items(item.id).filter { it.type == "Series" }
                } else {
                    emptyList()
                }
                val seasons = if (item.type == "Series") repository.seasons(item.id) else emptyList()
                val episodes = if (item.type == "Season") {
                    val seriesId = item.seriesId ?: error("La temporada no está asociada a una serie")
                    repository.episodes(seriesId, item.id)
                } else {
                    emptyList()
                }
                val season = if (item.type == "Episode" && item.seasonId != null) {
                    repository.item(item.seasonId)
                } else {
                    null
                }
                _state.value = DetailUi(
                    loading = false,
                    item = item,
                    season = season,
                    seasons = seasons,
                    episodes = episodes,
                    seriesInSaga = seriesInSaga,
                )
            } catch (error: Exception) {
                _state.value = DetailUi(loading = false, error = error.message)
            }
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
                val playback = repository.preparePlayback(itemId)
                val episodes = if (item.seriesId != null && item.seasonId != null) {
                    repository.episodes(item.seriesId, item.seasonId)
                } else emptyList()
                _state.value = PlayerUi(title = item.name, playback = playback, episodes = episodes)
            } catch (error: Exception) {
                _state.value = PlayerUi(error = error.message ?: "No se pudo reproducir")
            }
        }
    }
    fun progress(positionMs: Long, paused: Boolean) {
        val playback = _state.value.playback ?: return
        viewModelScope.launch { runCatching { repository.reportProgress(playback, positionMs, paused) } }
    }
    fun stop(positionMs: Long) {
        val playback = _state.value.playback ?: return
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
