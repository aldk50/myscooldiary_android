package by.myscooldiary.app.data

import android.content.Context
import by.myscooldiary.app.data.model.Elective
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class ElectivesStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("myscooldiary-electives", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _electives = MutableStateFlow(loadAll())
    val electives: StateFlow<List<Elective>> = _electives.asStateFlow()

    fun forStudent(studentId: String?): List<Elective> {
        if (studentId.isNullOrBlank()) return emptyList()
        return _electives.value.filter { it.studentId == studentId }
    }

    fun upsert(elective: Elective) {
        val current = _electives.value.toMutableList()
        val index = current.indexOfFirst { it.id == elective.id }
        if (index >= 0) current[index] = elective else current += elective
        persist(current)
    }

    fun delete(id: String) {
        persist(_electives.value.filterNot { it.id == id })
    }

    fun newId(): String = UUID.randomUUID().toString()

    private fun loadAll(): List<Elective> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<Elective>>(raw) }.getOrDefault(emptyList())
    }

    private fun persist(items: List<Elective>) {
        prefs.edit().putString(KEY, json.encodeToString(items)).apply()
        _electives.value = items
    }

    private companion object {
        const val KEY = "electives_v1"
    }
}
