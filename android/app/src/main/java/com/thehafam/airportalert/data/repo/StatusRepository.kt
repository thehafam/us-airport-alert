package com.thehafam.airportalert.data.repo

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.thehafam.airportalert.data.local.StatusDao
import com.thehafam.airportalert.data.local.StatusEntity
import com.thehafam.airportalert.model.AirportEvent
import com.thehafam.airportalert.model.AirportStatus
import com.thehafam.airportalert.model.Level
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 읽기: Room(observe*) / 쓰기: Firestore 리스너(liveSync*)·워커(refresh) → Room.
 * liveSync는 화면이 보일 때만 collect (repeatOnLifecycle) → 백그라운드 리스너 없음 = 배터리 절약.
 */
@Singleton
class StatusRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val dao: StatusDao,
    private val catalog: AirportCatalog,
    private val json: Json,
) {
    fun observe(codes: List<String>): Flow<List<AirportStatus>> =
        dao.observe(codes).map { list -> list.map { it.toModel() }.sortedBy { codes.indexOf(it.code) } }

    fun observeAllActive(): Flow<List<AirportStatus>> = dao.observeActive().map { l -> l.map { it.toModel() } }

    /** 관심공항 문서 실시간 구독 (무료/유료 공통) */
    fun liveSync(codes: List<String>): Flow<Unit> = merge(*codes.map { code ->
        callbackFlow {
            val reg = db.document("airportStatus/$code").addSnapshotListener { snap, e ->
                if (e != null) { Log.w(TAG, "listen $code", e); return@addSnapshotListener }
                if (snap != null) trySend(snap)
            }
            awaitClose { reg.remove() }
        }.onEach { dao.upsert(listOf(it.toEntity(code))) }.map { }
    }.toTypedArray())

    /** 전체 공항 활성 이벤트 구독 — Pro 전용 (Firestore 규칙에서도 차단) */
    fun liveSyncAll(): Flow<Unit> = callbackFlow {
        val reg = db.collection("airportStatus").whereGreaterThan("level", 0)
            .addSnapshotListener { snap, e ->
                if (e != null) { Log.w(TAG, "listen all", e); return@addSnapshotListener }
                if (snap != null) trySend(snap.documents)
            }
        awaitClose { reg.remove() }
    }.onEach { docs -> dao.replaceActive(docs.map { it.toEntity(it.id) }) }.map { }

    /** WorkManager/FCM 수신 시 1회 갱신 */
    suspend fun refresh(codes: List<String>) = coroutineScope {
        val entities = codes.map { code ->
            async { db.document("airportStatus/$code").get(Source.SERVER).await().toEntity(code) }
        }.awaitAll()
        dao.upsert(entities)
    }

    private suspend fun DocumentSnapshot.toEntity(code: String): StatusEntity {
        val events = (get("events") as? List<*>).orEmpty()
        return StatusEntity(
            code = code,
            name = getString("name") ?: catalog.get(code)?.n ?: code,
            level = (getLong("level") ?: 0L).toInt(), // 문서 없음 = 이벤트 이력 없음 = 정상
            eventsJson = JsonArray(events.map { it.toJson() }).toString(),
            faaUpdatedAt = getString("faaUpdatedAt").orEmpty(),
            fetchedAt = System.currentTimeMillis(),
        )
    }

    private fun StatusEntity.toModel() = AirportStatus(
        code = code, name = name, level = Level.of(level),
        events = runCatching { json.decodeFromString<List<AirportEvent>>(eventsJson) }
            .getOrElse { Log.w(TAG, "events decode $code", it); emptyList() },
        faaUpdatedAt = faaUpdatedAt, fetchedAt = fetchedAt,
    )

    private fun Any?.toJson(): JsonElement = when (this) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(entries.associate { (k, v) -> k.toString() to v.toJson() })
        is List<*> -> JsonArray(map { it.toJson() })
        is Number -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        else -> JsonPrimitive(toString())
    }

    private companion object { const val TAG = "StatusRepository" }
}
