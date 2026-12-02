package com.thehafam.airportalert.ui.dashboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thehafam.airportalert.data.repo.EntitlementRepository
import com.thehafam.airportalert.data.repo.StatusRepository
import com.thehafam.airportalert.data.repo.UserRepository
import com.thehafam.airportalert.data.repo.WatchlistRepository
import com.thehafam.airportalert.model.AirportStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WatchedItem(val code: String, val status: AirportStatus?)

data class DashboardUi(
    val loading: Boolean = true,
    val isPro: Boolean = false,
    val watched: List<WatchedItem> = emptyList(),
    val allActive: List<AirportStatus> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    users: UserRepository,
    entitlements: EntitlementRepository,
    private val watchlist: WatchlistRepository,
    private val status: StatusRepository,
) : ViewModel() {

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            runCatching { users.ensureSignedIn() }.onFailure {
                Log.w(TAG, "sign-in failed", it)
                _messages.send("Offline — showing last known status")
            }
        }
    }

    private val codes: Flow<List<String>?> = users.user.map { it?.watchlist }.distinctUntilChanged()
    private val canViewAll = entitlements.entitlement.map { it.canViewAllAirports }.distinctUntilChanged()

    val ui: StateFlow<DashboardUi> = combine(
        codes.flatMapLatest { c ->
            if (c == null) flowOf(null)
            else status.observe(c).map { list -> c.map { code -> WatchedItem(code, list.find { it.code == code }) } }
        },
        canViewAll,
        canViewAll.flatMapLatest { if (it) status.observeAllActive() else flowOf(emptyList()) },
    ) { watched, pro, all ->
        DashboardUi(loading = watched == null, isPro = pro, watched = watched.orEmpty(), allActive = all)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUi())

    /** 화면 STARTED 동안만 collect → Firestore 실시간 리스너 */
    val liveSync: Flow<Unit> = combine(codes, canViewAll) { c, all -> c.orEmpty() to all }
        .flatMapLatest { (c, all) -> merge(status.liveSync(c), if (all) status.liveSyncAll() else emptyFlow()) }

    fun remove(code: String) = viewModelScope.launch {
        watchlist.remove(code).onFailure { _messages.send("Couldn't remove $code. Check your connection.") }
    }

    private companion object { const val TAG = "DashboardVM" }
}
