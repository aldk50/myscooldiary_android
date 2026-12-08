package by.myscooldiary.app.data.cache

import by.myscooldiary.app.domain.Period
import by.myscooldiary.app.domain.SubjectAnalytics
import by.myscooldiary.app.domain.SubjectSummary
import kotlinx.serialization.Serializable

/** Serializable form of [SubjectSummary] — survives process death offline. */
@Serializable
data class CachedSubjectGrade(
    val key: String,
    val average: Double? = null,
    val numericCount: Int = 0,
    val totalMarkCount: Int = 0,
    val neededToReach: Int? = null,
    val quarterGrades: Map<String, Int> = emptyMap(),
    val yearGrade: Int? = null,
    val examGrade: Int? = null,
) {
    fun toSummary(): SubjectSummary = SubjectSummary(
        analytics = SubjectAnalytics(average, numericCount, totalMarkCount, neededToReach),
        quarterGrades = quarterGrades.mapNotNull { (raw, value) ->
            Period.from(raw)?.to(value)
        }.toMap(),
        yearGrade = yearGrade,
        examGrade = examGrade,
    )
}

@Serializable
data class CachedGradeSummary(val subjects: List<CachedSubjectGrade> = emptyList()) {
    fun keys(): List<String> = subjects.map { it.key }

    fun summaries(): List<SubjectSummary> = subjects.map { it.toSummary() }
}

fun List<Pair<String, SubjectSummary>>.toCache(): CachedGradeSummary = CachedGradeSummary(
    subjects = map { (key, summary) ->
        CachedSubjectGrade(
            key = key,
            average = summary.analytics.average,
            numericCount = summary.analytics.numericCount,
            totalMarkCount = summary.analytics.totalMarkCount,
            neededToReach = summary.analytics.neededToReach,
            quarterGrades = summary.quarterGrades.mapKeys { it.key.raw },
            yearGrade = summary.yearGrade,
            examGrade = summary.examGrade,
        )
    },
)
