package com.thehafam.airportalert.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Firestore → Room 캐시. UI는 항상 Room만 구독 (오프라인/콜드스타트 즉시 표시) */
@Entity(tableName = "airport_status")
data class StatusEntity(
    @PrimaryKey val code: String,
    val name: String,
    val level: Int,
    val eventsJson: String,
    val faaUpdatedAt: String,
    val fetchedAt: Long,
)

@Dao
interface StatusDao {
    @Query("SELECT * FROM airport_status WHERE code IN (:codes)")
    fun observe(codes: List<String>): Flow<List<StatusEntity>>

    @Query("SELECT * FROM airport_status WHERE level > 0 ORDER BY level DESC, code")
    fun observeActive(): Flow<List<StatusEntity>>

    @Upsert suspend fun upsert(items: List<StatusEntity>)

    @Query("UPDATE airport_status SET level = 0, eventsJson = '[]' WHERE level > 0 AND code NOT IN (:keep)")
    suspend fun clearActiveExcept(keep: List<String>)

    @Transaction
    suspend fun replaceActive(items: List<StatusEntity>) {
        clearActiveExcept(items.map { it.code })
        upsert(items)
    }
}

@Database(entities = [StatusEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
}
