package com.thehafam.airportalert.data.repo

import android.content.Context
import com.thehafam.airportalert.model.Airport
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AirportCatalog @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val json: Json,
) {
    private val mutex = Mutex()
    private var cache: Map<String, Airport>? = null

    suspend fun all(): Map<String, Airport> = cache ?: mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            ctx.assets.open("us-airports.json").use { json.decodeFromString<List<Airport>>(it.readBytes().decodeToString()) }
                .associateBy { it.c }
        }.also { cache = it }
    }

    suspend fun get(code: String): Airport? = all()[code]

    /** 코드 정확일치 > 코드 접두 > 대형공항 우선 */
    suspend fun search(query: String, limit: Int = 30): List<Airport> {
        val q = query.trim().uppercase()
        if (q.isEmpty()) return emptyList()
        val list = all().values
        return withContext(Dispatchers.Default) {
            list.asSequence()
                .filter { it.c.startsWith(q) || it.n.uppercase().contains(q) || it.city.uppercase().contains(q) }
                .sortedWith(compareBy<Airport>({ it.c != q }, { !it.c.startsWith(q) }, { it.t }, { it.c }))
                .take(limit).toList()
        }
    }
}
