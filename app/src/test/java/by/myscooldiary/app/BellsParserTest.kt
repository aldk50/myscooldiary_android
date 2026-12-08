package by.myscooldiary.app

import by.myscooldiary.app.data.api.dto.BellsParser
import by.myscooldiary.app.data.api.dto.ClassesResponseDto
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BellsParserTest {
    @Test
    fun parsesBareArrayWithSeconds() {
        val root = Json.parseToJsonElement(
            """[{"number":1,"start_time":"08:00:00","end_time":"08:45:00"},{"number":2,"start_time":"09:00","end_time":"09:45"}]""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(2, bells.size)
        assertEquals("08:00:00", bells[0].startTime)
        assertEquals("08:45:00", bells[0].endTime)
    }

    @Test
    fun parsesEnvelopeAndStringRanges() {
        val root = Json.parseToJsonElement(
            """{"bells":[{"lesson_number":3,"time_start":"10:00","time_end":"10:45"},"11:00 - 11:45"]}""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(2, bells.size)
        assertEquals(3, bells[0].number)
        assertEquals("10:00", bells[0].startTime)
        assertEquals("11:00", bells[1].startTime)
    }

    @Test
    fun duplicateLessonNumbers_arePreserved() {
        // Several shifts/days can share the same lesson number. The screen
        // must key its list by position, not by this number.
        val root = Json.parseToJsonElement(
            """{"bells":[{"number":1,"start_time":"08:00","end_time":"08:45"},{"number":1,"start_time":"09:00","end_time":"09:45"}]}""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(2, bells.size)
        assertEquals(1, bells[0].number)
        assertEquals(1, bells[1].number)
        assertEquals(setOf("08:00", "09:00"), bells.map { it.startTime }.toSet())
    }

    @Test
    fun keepsClassNumberFromEnvelope() {
        val root = Json.parseToJsonElement(
            """{"bells":[{"class_number":7,"bells":[{"number":1,"start_time":"08:00","end_time":"08:45"}]}]}""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(1, bells.size)
        assertEquals(7, bells[0].classNumber)
    }

    @Test
    fun parsesClassRangeFromTitle() {
        val root = Json.parseToJsonElement(
            """{"bells":[{"title":"Расписание учебных занятий 2-3, 5-11 классов","number":1,"start_time":"08:00","end_time":"08:45"}]}""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(1, bells.size)
        assertTrue(3 in bells[0].classNumbers)
        assertTrue(7 in bells[0].classNumbers)
        assertFalse(1 in bells[0].classNumbers)
    }

    @Test
    fun parsesRealScheduleWithLevelsAndShift() {
        val root = Json.parseToJsonElement(
            """[
                {"uuid":"s1","title":"Расписание учебных занятий 2-3, 5-11 классов","shift":1,"levels":[2,3,5,6,7,8,9,10,11],
                 "days_of_week":[{"days":[1,2,3,4,5],"time_of_bells":[
                    {"number":1,"start_time":"08:00:00","end_time":"08:45:00"},
                    {"number":2,"start_time":"08:55:00","end_time":"09:40:00"}]}]},
                {"uuid":"s2","title":"Расписание учебных занятий 1-х классов","shift":1,"levels":[1],
                 "days_of_week":[{"days":[1,2,3,4,5],"time_of_bells":[
                    {"number":1,"start_time":"08:00:00","end_time":"08:35:00"}]}]}
            ]""",
        )
        val bells = BellsParser.parse(root)
        assertEquals(3, bells.size)
        assertTrue(3 in bells[0].classNumbers)
        assertFalse(1 in bells[0].classNumbers)
        assertEquals(1, bells[0].shift)
        assertEquals("08:00:00", bells[0].startTime)
        assertTrue(bells.any { it.classNumbers == listOf(1) })
    }

    @Test
    fun classUuidFromClassesByDate_isResolvedToRealClassLevel() {
        val dto = Json.decodeFromString<ClassesResponseDto>(
            """{"classes":[{"uuid":"1cd8a130","label":"В","level":3,"class_number":"3В"}],
                "classesByDate":{"2026-12-07":["1cd8a130"]}}""",
        )
        val resolved = dto.resolveClassEntry("2026-12-07")
        assertEquals("1cd8a130", resolved?.uuid)
        assertEquals(3, resolved?.number)
    }

    @Test
    fun ignoresEmptyResponse() {
        assertEquals(0, BellsParser.parse(Json.parseToJsonElement("{}")).size)
    }
}
