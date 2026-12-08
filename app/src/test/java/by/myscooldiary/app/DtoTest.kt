package by.myscooldiary.app

import by.myscooldiary.app.data.api.dto.ChildDto
import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.MeDto
import by.myscooldiary.app.data.api.dto.WeekActivityDto
import by.myscooldiary.app.domain.MarkKind
import by.myscooldiary.app.util.DateParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class DtoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        namingStrategy = JsonNamingStrategy.Builtins.SnakeCase
    }

    @Test
    fun lessonsFixture_decodesFlexibleFields() {
        val raw = javaClass.classLoader!!.getResourceAsStream("fixtures/lessons.json")!!
            .bufferedReader().use { it.readText() }
        val days = json.decodeFromString<List<DiaryDayDto>>(raw)
        assertEquals(1, days.size)
        assertEquals(2, days.first().slots.size)
        val first = days.first().slots.first()
        assertEquals("Математика", first.title)
        assertEquals("5/4", first.lessonMark!!.raw)
        assertEquals(MarkKind.DOUBLE, first.lessonMark!!.markKind)
        assertEquals("2026-12-01", days.first().date?.toString()?.trim('"'))
    }

    @Test
    fun flatMeProfile_withNumericIds_isSupported() {
        val me = json.decodeFromString<MeDto>(
            """
            {
              "school_id": 12,
              "profile_id": 34,
              "person_kind": "PARENT",
              "full_name": "Иванова И.",
              "students_for_parent": [
                {"profile_id": 56, "name": "Иван", "school_id": 12, "class_uuid": 78}
              ]
            }
            """.trimIndent(),
        )
        assertEquals("12", me.schoolId.toString().trim('"'))
        assertEquals("34", me.effectiveProfileId.toString().trim('"'))
        assertEquals("PARENT", me.effectivePersonKind)
        assertEquals(1, me.effectiveChildren.size)
        assertEquals("56", me.effectiveChildren.first().id.toString().trim('"'))
    }

    @Test
    fun weekActivities_acceptEpochMillis() {
        val week = json.decodeFromString<WeekActivityDto>(
            """{"uuid":"w1","summary":"1 неделя","start_ts":1764585600000,"end_ts":1765190399999}""",
        )
        assertEquals("w1", week.id)
        assertEquals("1 неделя", week.title)
        assertEquals(1764585600000L, DateParser.parse(week.startTs.toString())!!)
    }

    @Test
    fun childDto_prefersShortName() {
        val child = json.decodeFromString<ChildDto>(
            """{"profile_id":"1","name":"Маша","full_name":"Машкова Мария"}""",
        )
        assertEquals("Маша", child.displayName)
    }
}
