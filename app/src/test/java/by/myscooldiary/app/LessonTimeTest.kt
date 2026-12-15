package by.myscooldiary.app

import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.LessonSlotDto
import by.myscooldiary.app.data.api.dto.asFlexibleString
import by.myscooldiary.app.util.LessonTime
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class LessonTimeTest {
    private fun slot(number: Int, start: String, end: String? = null) = LessonSlotDto(
        number = JsonPrimitive(number),
        startTime = JsonPrimitive(start),
        endTime = end?.let { JsonPrimitive(it) },
        subjectTitle = JsonPrimitive("Предмет $number"),
    )

    @Test
    fun sortsUnsortedSlotsByStartTime() {
        val day = DiaryDayDto(
            dayOfWeek = JsonPrimitive(2),
            date = JsonPrimitive("2026-12-15"),
            slots = listOf(
                slot(7, "14:00", "14:45"),
                slot(4, "10:55", "11:40"),
                slot(1, "08:00", "08:45"),
            ),
        )
        val sorted = LessonTime.sortedSlots(day)
        assertEquals(listOf(1, 4, 7), sorted.map { it.number.asFlexibleString()?.toInt() })
        assertEquals("08:00", sorted.first().startTime.asFlexibleString())
    }

    @Test
    fun endTimeUsesLatestSlotNotLastInList() {
        val day = DiaryDayDto(
            slots = listOf(
                slot(7, "14:00", "14:45"),
                slot(1, "08:00", "08:45"),
            ),
        )
        assertEquals("14:45", LessonTime.endTime(day, 9))
    }

    @Test
    fun endTimeFallsBackToLatestStartPlusLessonLength() {
        val day = DiaryDayDto(
            slots = listOf(slot(1, "08:00"), slot(2, "09:00")),
        )
        assertEquals("09:45", LessonTime.endTime(day, 9))
        assertEquals("09:35", LessonTime.endTime(day, 1))
    }
}
