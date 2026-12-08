package by.myscooldiary.app.domain

import by.myscooldiary.app.data.api.dto.FinalMarksDto
import by.myscooldiary.app.data.api.dto.asFlexibleString

object PeriodGrouping {
    fun filter(marks: List<DatedMark>, range: PeriodRange): List<MarkValue> =
        marks.filter { it.date in range.start..range.end }.map { it.value }

    fun subjectSummary(
        current: List<DatedMark>,
        range: PeriodRange?,
        final: Map<Period, Int>,
        target: Int,
        assumedMark: Int = 10,
    ): SubjectSummary {
        val selected = if (range != null) filter(current, range) else current.map { it.value }
        return SubjectSummary(
            analytics = GradeAnalytics.analyze(selected, target, assumedMark),
            quarterGrades = final.filterKeys { it in quarterPeriods },
            yearGrade = final[Period.YEAR],
            examGrade = final[Period.EXAM],
        )
    }

    fun finalGrades(subjectId: String, dto: FinalMarksDto?): Map<Period, Int> {
        val byPeriod = dto?.marks?.get(subjectId) ?: return emptyMap()
        val result = mutableMapOf<Period, Int>()
        for ((periodRaw, mark) in byPeriod) {
            val period = Period.from(periodRaw) ?: continue
            val value = mark.mark.asFlexibleString()?.toIntOrNull() ?: continue
            result[period] = value
        }
        return result
    }
}
