package com.thehafam.airportalert.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.thehafam.airportalert.data.repo.WatchlistRepository
import com.thehafam.airportalert.data.sync.StatusSyncWorker
import com.thehafam.airportalert.di.AppScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 백그라운드: notification payload는 시스템이 자동 표시 → 이 콜백 미호출.
 * 포그라운드: 직접 표시 + 즉시 동기화.
 */
@AndroidEntryPoint
class AlertMessagingService : FirebaseMessagingService() {
    @Inject lateinit var watchlist: WatchlistRepository
    @Inject @field:AppScope lateinit var scope: CoroutineScope

    override fun onNewToken(token: String) {
        scope.launch { watchlist.resync().onFailure { Log.w(TAG, "token resync failed", it) } }
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        StatusSyncWorker.syncNow(applicationContext)
        val n = msg.notification ?: return
        Notifications.show(this, msg.data["code"].orEmpty(), n.title.orEmpty(), n.body.orEmpty())
    }

    private companion object { const val TAG = "AlertMessagingService" }
}
