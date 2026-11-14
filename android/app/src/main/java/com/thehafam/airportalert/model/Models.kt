package com.thehafam.airportalert.model

import kotlinx.serialization.Serializable

const val FREE_WATCH_LIMIT = 1

enum class Level(val value: Int) {
    NORMAL(0), DELAY(1), GROUND_STOP(2), CLOSED(3);
    companion object { fun of(v: Int) = entries.firstOrNull { it.value == v } ?: NORMAL }
}

@Serializable
data class AirportEvent(
    val type: String,
    val reason: String = "",
    val avgMin: Int? = null,
    val minMin: Int? = null,
    val maxMin: Int? = null,
    val trend: String? = null,
    val endTime: String? = null,
    val start: String? = null,
    val reopen: String? = null,
)

data class AirportStatus(
    val code: String,
    val name: String,
    val level: Level,
    val events: List<AirportEvent>,
    val faaUpdatedAt: String,
    val fetchedAt: Long,
)

/** assets/us-airports.json 축약 키 */
@Serializable
data class Airport(val c: String, val n: String, val city: String, val st: String, val lat: Double, val lon: Double, val t: String)

data class UserDoc(val pro: Boolean = false, val watchlist: List<String> = emptyList(), val notify: Boolean = true)

data class Entitlement(val isPro: Boolean) {
    val watchLimit: Int? get() = if (isPro) null else FREE_WATCH_LIMIT
    val canViewAllAirports: Boolean get() = isPro
    fun canWatch(count: Int): Boolean = isPro || count <= FREE_WATCH_LIMIT
}
