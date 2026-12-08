package by.myscooldiary.app.domain

/**
 * Mark kinds returned by the diary API. Unknown values are kept instead of
 * failing the whole screen.
 */
enum class MarkKind(val raw: String) {
    SINGLE("SINGLE"),
    DOUBLE("DOUBLE"),
    ABSENT("ABSENT"),
    PASS("PASS"),
    EXEMPT("EXEMPT"),
    MASTERED("MASTERED"),
    NOT_TAKEN("NOT_TAKEN"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun from(raw: String?): MarkKind = entries.firstOrNull { it.raw == raw } ?: UNKNOWN
    }
}

data class MarkValue(val raw: String, val kind: MarkKind) {
    val numeric: List<Int> = parseNumeric(raw, kind)
    val isNumeric: Boolean get() = numeric.isNotEmpty()

    /** Short label shown in a badge. */
    fun display(): String = when {
        isNumeric -> numeric.joinToString("/")
        raw.isNotBlank() -> raw
        else -> when (kind) {
            MarkKind.ABSENT -> "Н"
            MarkKind.PASS -> "З"
            MarkKind.EXEMPT -> "О"
            MarkKind.MASTERED -> "О"
            MarkKind.NOT_TAKEN -> "—"
            else -> "?"
        }
    }

    companion object {
        fun inferKind(raw: String): MarkKind = when {
            raw.isBlank() -> MarkKind.UNKNOWN
            raw.contains('/') -> MarkKind.DOUBLE
            raw.toIntOrNull() != null -> MarkKind.SINGLE
            else -> MarkKind.UNKNOWN
        }

        private fun parseNumeric(raw: String, kind: MarkKind): List<Int> {
            if (kind != MarkKind.SINGLE && kind != MarkKind.DOUBLE) return emptyList()
            return raw.split('/')
                .map { it.trim().toIntOrNull() }
                .filter { it != null && it in 1..10 }
                .map { it!! }
        }
    }
}

enum class Period(val raw: String) {
    FIRST_QUARTER("FIRST_QUARTER"),
    SECOND_QUARTER("SECOND_QUARTER"),
    THIRD_QUARTER("THIRD_QUARTER"),
    FOURTH_QUARTER("FOURTH_QUARTER"),
    EXAM("EXAM"),
    YEAR("YEAR");

    companion object {
        fun from(raw: String?): Period? = entries.firstOrNull { it.raw == raw }
    }
}

val quarterPeriods: List<Period> = listOf(
    Period.FIRST_QUARTER,
    Period.SECOND_QUARTER,
    Period.THIRD_QUARTER,
    Period.FOURTH_QUARTER,
)

data class PeriodRange(val period: Period, val start: Long, val end: Long)

data class DatedMark(val date: Long, val value: MarkValue)

data class SubjectAnalytics(
    val average: Double?,
    val numericCount: Int,
    val totalMarkCount: Int,
    val neededToReach: Int?,
)

data class SubjectSummary(
    val analytics: SubjectAnalytics,
    val quarterGrades: Map<Period, Int> = emptyMap(),
    val yearGrade: Int? = null,
    val examGrade: Int? = null,
)
