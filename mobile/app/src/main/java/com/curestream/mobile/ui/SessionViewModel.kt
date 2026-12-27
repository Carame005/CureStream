package com.curestream.mobile.ui

import androidx.lifecycle.ViewModel
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.model.Session
import com.curestream.mobile.domain.repository.JellyfinRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

data class SessionState(
    val server: ServerConfig? = null,
    val session: Session? = null,
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val repository: JellyfinRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SessionState(repository.savedServer(), repository.currentSession()))
    val state: StateFlow<SessionState> = _state

    fun refresh() {
        _state.value = SessionState(repository.savedServer(), repository.currentSession())
    }

    fun logout() {
        repository.logout()
        refresh()
    }
}
