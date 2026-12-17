package com.mw.liveactivitytracker.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Stores usage sessions offline when connectivity is unavailable.
 * Deterministic [sessionId] prevents duplicate uploads on retries.
 */
@Entity(tableName = "pending_usage_sync")
data class PendingUsageSyncEntity(
    @PrimaryKey val sessionId: String,
    val deviceId: String,
    val packageName: String,
    val appName: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val queuedAtMs: Long
)

@Dao
interface PendingUsageSyncDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoreDuplicates(items: List<PendingUsageSyncEntity>)

    @Query("SELECT * FROM pending_usage_sync ORDER BY startTimeMs ASC LIMIT :limit")
    suspend fun getPendingBatch(limit: Int = 100): List<PendingUsageSyncEntity>

    @Query("SELECT COUNT(*) FROM pending_usage_sync")
    suspend fun countPending(): Int

    @Query("DELETE FROM pending_usage_sync WHERE sessionId IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM pending_usage_sync")
    suspend fun clearAll()
}

@Database(
    entities = [PendingUsageSyncEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pendingUsageSyncDao(): PendingUsageSyncDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mw_activity_tracker.db"
                ).build().also { instance = it }
            }
        }
    }
}
