package by.myscooldiary.app.data.cache

import by.myscooldiary.app.data.db.CachedEntry
import by.myscooldiary.app.data.db.CachedEntryDao
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

data class Cached<T>(val value: T, val updatedAt: Long)

class RoomCache(@PublishedApi internal val dao: CachedEntryDao) {
    @PublishedApi
    internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend inline fun <reified T> save(key: String, value: T, updatedAt: Long) {
        dao.upsert(CachedEntry(key, json.encodeToString(serializer<T>(), value), updatedAt))
    }

    suspend inline fun <reified T> load(key: String): Cached<T>? {
        val entry = dao.get(key) ?: return null
        return Cached(json.decodeFromString(serializer<T>(), entry.value), entry.updatedAt)
    }

    suspend fun clear() = dao.clear()

    suspend fun latestUpdatedAt(): Long? = dao.latestUpdatedAt()

    suspend fun trimWeeks(pattern: String, keep: List<String>) {
        if (keep.isNotEmpty()) dao.trimWeeks(pattern, keep)
    }
}
