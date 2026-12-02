package com.thehafam.airportalert.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thehafam.airportalert.data.repo.AirportCatalog
import com.thehafam.airportalert.data.repo.EntitlementRepository
import com.thehafam.airportalert.data.repo.UserRepository
import com.thehafam.airportalert.data.repo.WatchlistException
import com.thehafam.airportalert.data.repo.WatchlistRepository
import com.thehafam.airportalert.model.Airport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SearchEvent {
    data object Saved : SearchEvent
    data class ConfirmReplace(val newCode: String, val oldCode: String) : SearchEvent
    data object Paywall : SearchEvent
    data class Error(val message: String) : SearchEvent
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalog: AirportCatalog,
    private val watchlist: WatchlistRepository,
    private val entitlements: EntitlementRepository,
    private val users: UserRepository,
) : ViewModel() {

    val query = MutableStateFlow("")
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _events = Channel<SearchEvent>(Channel.BUFFERED)
    val events: Flow<SearchEvent> = _events.receiveAsFlow()

    val results: StateFlow<List<Airport>> = query.debounce(200).mapLatest { catalog.search(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watched: StateFlow<List<String>> = watchlist.watchlist
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun onSelect(code: String) {
        val cur = watched.value
        if (code in cur || _saving.value) return
        if (!entitlements.current().canWatch(cur.size + 1)) {
            _events.trySend(SearchEvent.ConfirmReplace(code, cur.first()))
            return
        }
        save(cur + code)
    }

    fun replaceWith(code: String) = save(listOf(code))

    private fun save(codes: List<String>) = viewModelScope.launch {
        _saving.value = true
        watchlist.set(codes, users.user.value?.notify ?: true)
            .onSuccess { _events.send(SearchEvent.Saved) }
            .onFailure { e ->
                _events.send(
                    when ((e as? WatchlistException)?.reason) {
                        WatchlistException.Reason.FREE_LIMIT -> SearchEvent.Paywall
                        WatchlistException.Reason.NETWORK -> SearchEvent.Error("No connection. Try again.")
                        else -> SearchEvent.Error("Couldn't save. Try again.")
                    },
                )
            }
        _saving.value = false
    }
}
