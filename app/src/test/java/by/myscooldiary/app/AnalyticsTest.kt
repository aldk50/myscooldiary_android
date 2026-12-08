package by.myscooldiary.app

import by.myscooldiary.app.domain.GradeAnalytics
import by.myscooldiary.app.domain.MarkKind
import by.myscooldiary.app.domain.MarkValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnalyticsTest {
    @Test
    fun average_ignoresNonNumericMarks() {
        val marks = listOf(
            MarkValue("5", MarkKind.SINGLE),
            MarkValue("4", MarkKind.SINGLE),
            MarkValue("н", MarkKind.ABSENT),
            MarkValue("зач", MarkKind.PASS),
        )
        assertEquals(4.5, GradeAnalytics.average(marks)!!, 0.0001)
        assertEquals(2, GradeAnalytics.analyze(marks, target = 5).numericCount)
        assertEquals(4, GradeAnalytics.analyze(marks, target = 5).totalMarkCount)
    }

    @Test
    fun doubleMark_countsBothNumbers() {
        val mark = MarkValue("5/4", MarkKind.DOUBLE)
        assertEquals(listOf(5, 4), mark.numeric)
        assertEquals("5/4", mark.display())
    }

    @Test
    fun outOfRangeNumbers_areIgnored() {
        val mark = MarkValue("11/0", MarkKind.DOUBLE)
        assertEquals(emptyList<Int>(), mark.numeric)
    }

    @Test
    fun neededToReach_ceilDivision() {
        assertEquals(0, GradeAnalytics.neededToReach(listOf(5, 5), 5))
        assertEquals(1, GradeAnalytics.neededToReach(listOf(4, 4), 5))
        assertEquals(1, GradeAnalytics.neededToReach(emptyList(), 10))
        assertNull(GradeAnalytics.neededToReach(listOf(4), 5, assumedMark = 5))
    }

    @Test
    fun inferKind_handlesKnownFormats() {
        assertEquals(MarkKind.DOUBLE, MarkValue.inferKind("5/4"))
        assertEquals(MarkKind.SINGLE, MarkValue.inferKind("7"))
        assertEquals(MarkKind.UNKNOWN, MarkValue.inferKind("н"))
    }
}
