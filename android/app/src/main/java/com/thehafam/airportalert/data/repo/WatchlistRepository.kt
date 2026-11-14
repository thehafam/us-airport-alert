package com.thehafam.airportalert.data.repo

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

class WatchlistException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { FREE_LIMIT, NETWORK, UNKNOWN }
}

@Singleton
class WatchlistRepository @Inject constructor(
    private val users: UserRepository,
    private val entitlements: EntitlementRepository,
    private val functions: FirebaseFunctions,
    private val messaging: FirebaseMessaging,
) {
    val watchlist: Flow<List<String>> = users.user.map { it?.watchlist.orEmpty() }.distinctUntilChanged()
    val notifyEnabled: Flow<Boolean> = users.user.map { it?.notify ?: true }.distinctUntilChanged()

    private val current get() = users.user.value

    suspend fun add(code: String) = set(current?.watchlist.orEmpty().plus(code).distinct(), current?.notify ?: true)
    suspend fun remove(code: String) = set(current?.watchlist.orEmpty().minus(code), current?.notify ?: true)
    suspend fun setNotify(enabled: Boolean) = set(current?.watchlist.orEmpty(), enabled)

    /** FCM 토큰 갱신 시 서버 topic 구독 재동기화 */
    suspend fun resync(): Result<Unit> = users.awaitUser()?.let { set(it.watchlist, it.notify) } ?: Result.success(Unit)

    /** 서버(setWatchlist)가 한도·구독을 최종 판정. 클라 사전체크는 UX용. */
    suspend fun set(codes: List<String>, notify: Boolean): Result<Unit> = try {
        if (!entitlements.current().canWatch(codes.size)) throw WatchlistException(WatchlistException.Reason.FREE_LIMIT)
        users.ensureSignedIn()
        val token = messaging.token.await()
        functions.getHttpsCallable("setWatchlist")
            .call(mapOf("airports" to codes, "token" to token, "notify" to notify))
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e.toWatchlistException())
    }

    private fun Exception.toWatchlistException(): WatchlistException = when {
        this is WatchlistException -> this
        this is FirebaseFunctionsException && code == Code.PERMISSION_DENIED && message == "FREE_LIMIT" ->
            WatchlistException(WatchlistException.Reason.FREE_LIMIT, this)
        this is FirebaseFunctionsException && code in setOf(Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED) ->
            WatchlistException(WatchlistException.Reason.NETWORK, this)
        this is FirebaseNetworkException || this is IOException ->
            WatchlistException(WatchlistException.Reason.NETWORK, this)
        else -> WatchlistException(WatchlistException.Reason.UNKNOWN, this)
    }
}
