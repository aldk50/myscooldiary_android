package by.myscooldiary.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

/**
 * One generic table for all API snapshots. It keeps the offline behaviour of
 * the original file cache while making writes atomic and queryable.
 */
@Entity(tableName = "cached_entries")
data class CachedEntry(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long,
)

@Dao
interface CachedEntryDao {
    @Query("SELECT * FROM cached_entries WHERE key = :key")
    suspend fun get(key: String): CachedEntry?

    @Upsert
    suspend fun upsert(entry: CachedEntry)

    @Query("DELETE FROM cached_entries")
    suspend fun clear()

    @Query("DELETE FROM cached_entries WHERE key LIKE :pattern AND key NOT IN (:keep)")
    suspend fun trimWeeks(pattern: String, keep: List<String>)

    @Query("SELECT COUNT(*) FROM cached_entries")
    suspend fun count(): Int

    @Query("SELECT MAX(updatedAt) FROM cached_entries")
    suspend fun latestUpdatedAt(): Long?
}

@Database(entities = [CachedEntry::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cachedEntries(): CachedEntryDao
}
