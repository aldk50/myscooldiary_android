package by.myscooldiary.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Elective(
    val id: String,
    val studentId: String,
    val name: String,
    /** ISO-8601 day numbers: 1 = Monday ... 6 = Saturday. */
    val weekdays: List<Int>,
    /** Lesson number (matches bell/slot number). */
    val lessonNumber: Int,
    /** Inclusive start date, ISO local date (yyyy-MM-dd). */
    val startDate: String,
    /** Inclusive end date, ISO local date (yyyy-MM-dd). */
    val endDate: String,
)
