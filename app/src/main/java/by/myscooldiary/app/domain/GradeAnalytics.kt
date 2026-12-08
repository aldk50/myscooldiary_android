package by.myscooldiary.app.domain

/** Pure grade calculations used by the analytics screens. */
object GradeAnalytics {
    fun numericValues(marks: List<MarkValue>): List<Int> = marks.flatMap { it.numeric }

    fun average(marks: List<MarkValue>): Double? {
        val values = numericValues(marks)
        if (values.isEmpty()) return null
        return values.sum().toDouble() / values.size.toDouble()
    }

    /**
     * Number of future marks (with [assumedMark]) needed to reach [target].
     * Returns 0 when the target is already reached, null when unreachable.
     */
    fun neededToReach(values: List<Int>, target: Int, assumedMark: Int = 10): Int? {
        if (values.isEmpty()) return if (assumedMark >= target) 1 else null
        val n = values.size
        val sum = values.sum()
        val required = target * n
        if (sum >= required) return 0
        if (assumedMark <= target) return null
        val numerator = required - sum
        val denominator = assumedMark - target
        return (numerator + denominator - 1) / denominator
    }

    fun analyze(marks: List<MarkValue>, target: Int, assumedMark: Int = 10): SubjectAnalytics {
        val values = numericValues(marks)
        return SubjectAnalytics(
            average = average(marks),
            numericCount = values.size,
            totalMarkCount = marks.size,
            neededToReach = neededToReach(values, target, assumedMark),
        )
    }
}
