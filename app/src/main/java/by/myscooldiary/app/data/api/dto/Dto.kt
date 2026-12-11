package by.myscooldiary.app.data.api.dto

import by.myscooldiary.app.domain.MarkKind
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The API is not consistent about scalar types: ids arrive as strings, ints
 * or doubles, dates as epoch millis or ISO strings. Keeping raw JsonElement
 * fields and converting on access makes decoding tolerant to the inconsistent
 * scalar types returned by the API.
 */
fun JsonElement?.asFlexibleString(): String? = when (this) {
    is JsonPrimitive -> content.takeIf { it.isNotBlank() }
    else -> null
}

fun JsonElement?.asInt(): Int? = asFlexibleString()?.toIntOrNull()

fun JsonElement?.asStringList(): List<String>? = when (this) {
    is JsonArray -> mapNotNull { it.asFlexibleString() }
    is JsonPrimitive -> listOfNotNull(content.takeIf { it.isNotBlank() })
    else -> null
}

@Serializable
data class LoginResponseDto(
    @SerialName("authToken") val authToken: JsonElement? = null,
    @SerialName("auth_token") val authTokenSnake: JsonElement? = null,
    @SerialName("refreshToken") val refreshToken: JsonElement? = null,
    @SerialName("refresh_token") val refreshTokenSnake: JsonElement? = null,
    val token: JsonElement? = null,
    @SerialName("accessToken") val accessToken: JsonElement? = null,
    @SerialName("access_token") val accessTokenSnake: JsonElement? = null,
) {
    val resolvedAuthToken: String?
        get() = listOf(authToken, authTokenSnake, accessToken, accessTokenSnake, token)
            .firstNotNullOfOrNull { it.asFlexibleString() }

    val resolvedRefreshToken: String?
        get() = listOf(refreshToken, refreshTokenSnake)
            .firstNotNullOfOrNull { it.asFlexibleString() }
}

@Serializable
data class ChildDto(
    val profileId: JsonElement? = null,
    val name: JsonElement? = null,
    val fullName: JsonElement? = null,
    val schoolId: JsonElement? = null,
    val classUuid: JsonElement? = null,
    val level: JsonElement? = null,
    val classLevel: JsonElement? = null,
    val classNumber: JsonElement? = null,
    val grade: JsonElement? = null,
    val className: JsonElement? = null,
) {
    val id: String? get() = profileId.asFlexibleString()
    val displayName: String get() = name.asFlexibleString() ?: fullName.asFlexibleString() ?: id ?: ""
    val classLevelValue: Int? get() = listOf(level, classLevel, classNumber, grade, className)
        .firstNotNullOfOrNull { raw ->
            raw.asFlexibleString()?.let { Regex("\\d{1,2}").find(it)?.value?.toIntOrNull() }
        }
}

@Serializable
data class PersonDto(
    val profileId: JsonElement? = null,
    val role: JsonElement? = null,
    val roles: JsonElement? = null,
    val personKind: JsonElement? = null,
    val fullName: JsonElement? = null,
    val classUuid: JsonElement? = null,
    val studentsForParent: List<ChildDto>? = null,
)

@Serializable
data class MeDto(
    val schoolId: JsonElement? = null,
    val person: PersonDto? = null,
    val profileId: JsonElement? = null,
    val role: JsonElement? = null,
    val roles: JsonElement? = null,
    val personKind: JsonElement? = null,
    val fullName: JsonElement? = null,
    val classUuid: JsonElement? = null,
    val studentsForParent: List<ChildDto>? = null,
    val activeChild: JsonElement? = null,
) {
    val effectivePersonKind: String?
        get() = person?.personKind.asFlexibleString() ?: personKind.asFlexibleString()
            ?: person?.role.asFlexibleString() ?: role.asFlexibleString()

    val effectiveProfileId: String?
        get() = person?.profileId.asFlexibleString() ?: profileId.asFlexibleString()

    val effectiveFullName: String?
        get() = person?.fullName.asFlexibleString() ?: fullName.asFlexibleString()

    val effectiveClassUuid: String?
        get() = person?.classUuid.asFlexibleString() ?: classUuid.asFlexibleString()

    val effectiveChildren: List<ChildDto>
        get() {
            val nested = person?.studentsForParent
            return if (!nested.isNullOrEmpty()) nested else studentsForParent ?: emptyList()
        }

    val effectiveRoles: List<String>
        get() = person?.roles.asStringList()
            ?: roles.asStringList()
            ?: listOfNotNull(person?.role.asFlexibleString() ?: role.asFlexibleString())
}

@Serializable
data class SchoolYearDto(val year: JsonElement? = null)

@Serializable
data class TimeActivityDto(
    val type: JsonElement? = null,
    val title: JsonElement? = null,
    val startDate: JsonElement? = null,
    val endDate: JsonElement? = null,
) {
    val isQuarter: Boolean
        get() {
            val kind = type.asFlexibleString()?.uppercase().orEmpty()
            val label = title.asFlexibleString()?.lowercase().orEmpty()
            return kind.contains("QUARTER") || label.contains("четверт") || label.contains("quarter")
        }
}

@Serializable
data class WeekActivityDto(
    val uuid: JsonElement? = null,
    val summary: JsonElement? = null,
    val startTs: JsonElement? = null,
    val endTs: JsonElement? = null,
) {
    val id: String get() = uuid.asFlexibleString().orEmpty()
    val title: String get() = summary.asFlexibleString().orEmpty()
}

@Serializable
data class ClassesResponseDto(
    val classes: List<JsonElement>? = null,
    val classesByDate: Map<String, JsonElement>? = null,
) {
    /** Prefer the class for the requested date, then any available class. */
    fun resolveClass(date: String): String? = resolveClassEntry(date)?.uuid?.takeIf { it.isNotEmpty() }

    fun resolveClassEntry(date: String): ResolvedClass? {
        // `classesByDate` maps a date to UUID strings (or to full objects).
        // A UUID like "1cd8..." must never be treated as the class name —
        // otherwise its first digit is mistaken for class number 1. Resolve
        // the id against the full `classes` list to read the real `level`.
        val uuid = classesByDate?.get(date)?.firstClassUuid()
            ?: classesByDate?.values?.firstNotNullOfOrNull { it.firstClassUuid() }
        if (!uuid.isNullOrEmpty()) {
            val full = classes?.firstNotNullOfOrNull { it.findClass(uuid) }
            if (full != null) return full
            return ResolvedClass(uuid, null, null)
        }
        return classes?.firstNotNullOfOrNull { it.firstClass() }
    }

    private fun JsonElement?.firstClassUuid(): String? = when (this) {
        is JsonArray -> firstNotNullOfOrNull { it.firstClassUuid() }
        is JsonObject -> this["uuid"].asFlexibleString()
            ?: this["id"].asFlexibleString()
            ?: this["class_uuid"].asFlexibleString()
        is JsonPrimitive -> content.takeIf { it.isNotBlank() }
        else -> null
    }

    private fun JsonElement.findClass(uuid: String): ResolvedClass? = when (this) {
        is JsonArray -> firstNotNullOfOrNull { it.findClass(uuid) }
        is JsonObject -> {
            val id = this["uuid"].asFlexibleString()
                ?: this["id"].asFlexibleString()
                ?: this["class_uuid"].asFlexibleString()
            if (id == uuid) toResolved() else null
        }
        else -> null
    }

    private fun JsonElement?.firstClass(): ResolvedClass? = when (this) {
        is JsonArray -> firstNotNullOfOrNull { it.firstClass() }
        is JsonObject -> toResolved()
        else -> null
    }

    private fun JsonObject.toResolved(): ResolvedClass? {
        val uuid = this["uuid"].asFlexibleString()
            ?: this["id"].asFlexibleString()
            ?: this["class_uuid"].asFlexibleString()
            ?: return null
        val name = listOf(
            "name", "title", "class_name", "className", "label",
            "class_number", "number", "class",
        ).firstNotNullOfOrNull { this[it].asFlexibleString() }
        val number = this["level"]?.asFlexibleString()?.toIntOrNull()
            ?: listOf("class_number", "classNumber", "number", "grade", "name", "title", "class")
                .firstNotNullOfOrNull { this[it].asFlexibleString() }
                ?.let { Regex("\\d{1,2}").find(it)?.value?.toIntOrNull() }
        return ResolvedClass(uuid = uuid, name = name, number = number)
    }
}

data class ResolvedClass(val uuid: String, val name: String?, val number: Int? = null)

@Serializable
data class LessonMarkDto(
    val mark: JsonElement? = null,
    val kind: JsonElement? = null,
) {
    val markKind: MarkKind get() = MarkKind.from(kind.asFlexibleString())
    val raw: String get() = mark.asFlexibleString().orEmpty()
    val hasValue: Boolean get() = kind != null || raw.isNotBlank()
}

@Serializable
data class LessonSlotDto(
    val number: JsonElement? = null,
    val startTime: JsonElement? = null,
    val endTime: JsonElement? = null,
    val subjectId: JsonElement? = null,
    val subjectTitle: JsonElement? = null,
    val sectionTitle: JsonElement? = null,
    val teacherName: JsonElement? = null,
    val roomId: JsonElement? = null,
    val homework: JsonElement? = null,
    val topic: JsonElement? = null,
    val lessonMark: LessonMarkDto? = null,
) {
    val numberText: String get() = number.asInt()?.let { "$it." } ?: "•"
    val title: String get() = subjectTitle.asFlexibleString() ?: sectionTitle.asFlexibleString().orEmpty()
    val subjectKey: String? get() = subjectId.asFlexibleString()
    val details: String
        get() = listOfNotNull(
            teacherName.asFlexibleString(),
            roomId.asFlexibleString()?.let { "каб. $it" },
        ).joinToString(" • ")
}

@Serializable
data class DiaryDayDto(
    val dayOfWeek: JsonElement? = null,
    val date: JsonElement? = null,
    val slots: List<LessonSlotDto> = emptyList(),
)

@Serializable
data class SubjectDto(
    val id: JsonElement? = null,
    val uuid: JsonElement? = null,
    val subjectTitle: JsonElement? = null,
    val title: JsonElement? = null,
    val name: JsonElement? = null,
    val subject: JsonElement? = null,
    val subjectName: JsonElement? = null,
    val sectionTitle: JsonElement? = null,
    val teacher: JsonElement? = null,
) {
    val key: String? get() = id.asFlexibleString() ?: uuid.asFlexibleString()
    val resolvedTitle: String
        get() = listOf(subjectTitle, title, name, subject, subjectName, sectionTitle)
            .firstNotNullOfOrNull { it.asFlexibleString() }.orEmpty()
}

@Serializable
data class FinalMarkDto(
    val mark: JsonElement? = null,
    val kind: JsonElement? = null,
)

@Serializable
data class FinalMarksDto(
    val marks: Map<String, Map<String, FinalMarkDto>>? = null,
)
