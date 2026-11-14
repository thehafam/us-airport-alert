package com.thehafam.airportalert.data.repo

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.thehafam.airportalert.di.AppScope
import com.thehafam.airportalert.model.UserDoc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** 익명 로그인 + users/{uid} 문서 단일 구독 (Entitlement/Watchlist가 공유) */
@Singleton
class UserRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    @AppScope scope: CoroutineScope,
) {
    private val signInLock = Mutex()

    suspend fun ensureSignedIn(): String = auth.currentUser?.uid ?: signInLock.withLock {
        auth.currentUser?.uid ?: requireNotNull(auth.signInAnonymously().await().user).uid
    }

    private val uidFlow: Flow<String?> = callbackFlow {
        val l = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(l)
        awaitClose { auth.removeAuthStateListener(l) }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val user: StateFlow<UserDoc?> = uidFlow
        .flatMapLatest { uid -> if (uid == null) flowOf(null) else userDocFlow(uid) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun awaitUser(timeoutMs: Long = 10_000): UserDoc? =
        withTimeoutOrNull(timeoutMs) { user.filterNotNull().first() }

    private fun userDocFlow(uid: String): Flow<UserDoc?> = callbackFlow<UserDoc?> {
        val reg = db.document("users/$uid").addSnapshotListener { snap, e ->
            if (e != null) { Log.w(TAG, "user doc listen failed", e); return@addSnapshotListener }
            trySend(snap?.toUserDoc() ?: UserDoc())
        }
        awaitClose { reg.remove() }
    }.catch { Log.w(TAG, "user flow", it); emit(null) }

    private fun DocumentSnapshot.toUserDoc() = UserDoc(
        pro = getBoolean("pro") == true,
        watchlist = (get("watchlist") as? List<*>)?.filterIsInstance<String>().orEmpty(),
        notify = getBoolean("notify") != false,
    )

    private companion object { const val TAG = "UserRepository" }
}
