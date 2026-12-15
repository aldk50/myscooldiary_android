package by.myscooldiary.app.util

import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.LessonSlotDto
import by.myscooldiary.app.data.api.dto.asFlexibleString

private const val FIRST_CLASS_LESSON_MINUTES = 35
private const val LESSON_MINUTES = 45

/** The API may return lesson slots out of chronological order. */
object LessonTime {
    fun minutes(raw: String?): Int? {
        val time = hhmm(raw) ?: return null
        val parts = time.split(":").map { it.toIntOrNull() }
        if (parts.size != 2 || parts[0] == null || parts[1] == null) return null
        return parts[0]!! * 60 + parts[1]!!
    }

    fun sortedSlots(day: DiaryDayDto): List<LessonSlotDto> =
        day.slots.sortedWith(
            compareBy<LessonSlotDto> { minutes(it.startTime.asFlexibleString()) ?: Int.MAX_VALUE }
                .thenBy { it.number.asFlexibleString()?.toIntOrNull() ?: Int.MAX_VALUE },
        )

    /** Latest end time, not the last item in the (possibly unsorted) list. */
    fun endTime(day: DiaryDayDto, classNumber: Int?): String? {
        val ends = day.slots.mapNotNull { minutes(it.endTime.asFlexibleString()) }
        if (ends.isNotEmpty()) return format(ends.max())
        val starts = day.slots.mapNotNull { minutes(it.startTime.asFlexibleString()) }
        if (starts.isEmpty()) return null
        val length = if (classNumber == 1) FIRST_CLASS_LESSON_MINUTES else LESSON_MINUTES
        return format(starts.max() + length)
    }

    private fun format(totalMinutes: Int): String {
        val normalized = ((totalMinutes % 1440) + 1440) % 1440
        return "%02d:%02d".format(normalized / 60, normalized % 60)
    }
}
