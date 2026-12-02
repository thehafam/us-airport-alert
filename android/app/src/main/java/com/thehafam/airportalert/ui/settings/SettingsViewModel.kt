package com.thehafam.airportalert.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thehafam.airportalert.data.repo.EntitlementRepository
import com.thehafam.airportalert.data.repo.WatchlistRepository
import com.thehafam.airportalert.model.Entitlement
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val watchlist: WatchlistRepository,
    entitlements: EntitlementRepository,
) : ViewModel() {
    val entitlement: StateFlow<Entitlement> = entitlements.entitlement
    val notify: StateFlow<Boolean> = watchlist.notifyEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val airports: StateFlow<List<String>> = watchlist.watchlist.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    fun setNotify(on: Boolean) = viewModelScope.launch {
        watchlist.setNotify(on).onFailure { _messages.send("Couldn't update notifications. Try again.") }
    }

    fun remove(code: String) = viewModelScope.launch {
        watchlist.remove(code).onFailure { _messages.send("Couldn't remove $code. Try again.") }
    }
}
