package by.myscooldiary.app.data.api.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class BellEntry(
    val number: Int? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val title: String? = null,
    val classNumber: Int? = null,
    /** A schedule can cover a range such as "2-3, 5-11 классов". */
    val classNumbers: List<Int> = emptyList(),
    val classId: String? = null,
    val shift: Int? = null,
)

/** The bell endpoint is undocumented; accept several possible envelopes. */
object BellsParser {
    private val rangePattern = Regex("(\\d{1,2}:\\d{2})\\s*[-–—]\\s*(\\d{1,2}:\\d{2})")
    private val classRangePattern = Regex("(\\d{1,2})(?:\\s*[-–]\\s*(\\d{1,2}))?")
    private val uuidKeyPattern = Regex("^[0-9a-fA-F-]{8,}$")

    fun parse(root: JsonElement): List<BellEntry> {
        val result = mutableListOf<BellEntry>()
        collect(root, result, null, null, null, null)
        return result
            .distinctBy { "${it.shift}-${it.classNumbers}-${it.classId}-${it.number}-${it.startTime}-${it.endTime}" }
            .filter { it.startTime != null || it.endTime != null }
            .sortedBy { it.number ?: Int.MAX_VALUE }
    }

    private fun collect(
        element: JsonElement,
        out: MutableList<BellEntry>,
        numberHint: Int?,
        classNumbersHint: List<Int>?,
        classIdHint: String?,
        shiftHint: Int?,
    ) {
        when (element) {
            is JsonArray -> {
                if (element.size in 2..3 && element.all { it is JsonPrimitive }) {
                    val values = element.map { it.asFlexibleString().orEmpty() }
                    val range = rangePattern.find(values.joinToString(" - "))
                    if (range != null) {
                        out += BellEntry(
                            number = numberHint ?: values.firstNotNullOfOrNull { it.toIntOrNull() },
                            startTime = range.groupValues[1],
                            endTime = range.groupValues[2],
                            classNumbers = classNumbersHint.orEmpty(),
                            classNumber = classNumbersHint?.firstOrNull(),
                            classId = classIdHint,
                            shift = shiftHint,
                        )
                        return
                    }
                }
                element.forEachIndexed { index, item ->
                    collect(
                        item,
                        out,
                        numberHint ?: (index + 1).takeIf { element.size <= 15 && item is JsonObject },
                        classNumbersHint,
                        classIdHint,
                        shiftHint,
                    )
                }
            }

            is JsonObject -> {
                val ownNumbers = parseLevels(element["levels"] ?: element["level"] ?: element["class_numbers"])
                    ?: parseClassNumbers(
                        pick(
                            element,
                            "class_number", "classNumber", "class_range", "classRange",
                            "grade", "grade_number", "form", "klass", "class", "class_name", "classes",
                        ),
                    )
                    ?: parseClassNumbers(pick(element, "title", "name", "description", "note"))
                val classNumbers = ownNumbers ?: classNumbersHint
                val classId = pick(element, "class_id", "class_uuid", "classId", "classUuid") ?: classIdHint
                val shift = parseShift(pick(element, "shift", "shift_number", "shiftNumber", "smena", "change"))
                    ?: shiftHint

                val entry = parseEntry(element, numberHint, classNumbers, classId, shift)
                if (entry != null && (entry.startTime != null || entry.endTime != null)) {
                    out += entry
                } else {
                    element.entries.forEach { (key, value) ->
                        val keyNumber = key.toIntOrNull()
                        val keyClassId = when {
                            keyNumber != null -> key
                            uuidKeyPattern.matches(key) -> key
                            else -> null
                        }
                        collect(
                            value,
                            out,
                            numberHint ?: keyNumber,
                            classNumbers ?: keyNumber?.let { listOf(it) },
                            classId ?: keyClassId,
                            shift ?: shiftFromKey(key),
                        )
                    }
                }
            }

            is JsonPrimitive -> {
                val range = rangePattern.find(element.content)
                if (range != null) {
                    out += BellEntry(
                        number = numberHint,
                        startTime = range.groupValues[1],
                        endTime = range.groupValues[2],
                        classNumbers = classNumbersHint.orEmpty(),
                        classNumber = classNumbersHint?.firstOrNull(),
                        classId = classIdHint,
                        shift = shiftHint,
                    )
                }
            }

            else -> Unit
        }
    }

    private fun parseEntry(
        obj: JsonObject,
        numberHint: Int?,
        classNumbers: List<Int>?,
        classId: String?,
        shift: Int?,
    ): BellEntry? {
        val number = pick(obj, "number", "lesson_number", "lessonNumber", "ordinal", "index")
            ?.toIntOrNull()
            ?: numberHint
        val start = pick(
            obj,
            "start_time", "startTime", "time_start", "timeFrom", "time_from",
            "lesson_start", "lessonStart", "start", "from", "begin", "time1",
        )
        val end = pick(
            obj,
            "end_time", "endTime", "time_end", "timeTo", "time_to",
            "lesson_end", "lessonEnd", "end", "to", "finish", "time2",
        )
        if (start == null && end == null) return null
        return BellEntry(
            number = number,
            startTime = start,
            endTime = end,
            title = pick(obj, "title", "name", "label", "description"),
            classNumber = classNumbers?.firstOrNull(),
            classNumbers = classNumbers.orEmpty(),
            classId = classId,
            shift = shift,
        )
    }

    private fun parseLevels(element: JsonElement?): List<Int>? = when (element) {
        is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }
            .takeIf { it.isNotEmpty() }
        is JsonPrimitive -> element.content.toIntOrNull()?.let { listOf(it) }
        else -> null
    }

    private fun parseClassNumbers(raw: String?): List<Int>? {
        if (raw.isNullOrBlank()) return null
        val lower = raw.lowercase()
        if (!lower.contains("класс") && !lower.contains("class") && lower.toIntOrNull() == null) {
            return null
        }
        val numbers = mutableSetOf<Int>()
        classRangePattern.findAll(raw).forEach { match ->
            val start = match.groupValues[1].toIntOrNull() ?: return@forEach
            val end = match.groupValues[2].toIntOrNull() ?: start
            if (start in 1..11 && end in start..11) numbers += start..end
        }
        return numbers.toList().takeIf { it.isNotEmpty() }
    }

    private fun parseShift(raw: String?): Int? = when (raw?.lowercase()) {
        "1", "first", "first_shift", "первая", "1 смена" -> 1
        "2", "second", "second_shift", "вторая", "2 смена" -> 2
        else -> raw?.toIntOrNull()?.takeIf { it in 1..2 }
    }

    private fun shiftFromKey(key: String): Int? = when {
        key.contains("second") || key.contains("втор") -> 2
        key.contains("first") || key.contains("перв") -> 1
        else -> null
    }

    private fun pick(obj: JsonObject, vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        when (val value = obj[key] ?: return@firstNotNullOfOrNull null) {
            is JsonPrimitive -> value.content.takeIf { it.isNotBlank() }
            is JsonObject -> listOf("time", "value", "text", "start_time", "start")
                .firstNotNullOfOrNull { value[it].asFlexibleString() }
            else -> null
        }
    }
}
