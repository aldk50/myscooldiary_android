package by.myscooldiary.app

import by.myscooldiary.app.util.DateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DateParserTest {
    @Test
    fun parsesIsoAndEpoch() {
        assertNotNull(DateParser.parse("2026-12-01"))
        assertNotNull(DateParser.parse("2026-12-01T10:20:30"))
        assertNotNull(DateParser.parse("2026-12-01T10:20:30.123Z"))
        assertNotNull(DateParser.parse("01.12.2026"))
        assertEquals(1_764_585_600_000L, DateParser.parse("1764585600000"))
        assertEquals(1_764_585_600_000L, DateParser.parse("1764585600"))
        assertNull(DateParser.parse(""))
        assertNull(DateParser.parse("not a date"))
    }

    @Test
    fun formatsApiDateInUtc() {
        val stamp = DateParser.parse("2026-12-01T10:20:30Z")!!
        assertEquals("2026-12-01", DateParser.apiDate(stamp))
    }

    @Test
    fun cachedBannerUsesNumericDate() {
        val stamp = DateParser.parse("2026-12-01T10:20:30Z")!!
        val text = DateParser.cachedAt(stamp, Locale.getDefault())
        assertTrue(text.matches(Regex("^\\d{2} [^ ]+ \\d{4} г\\., \\d{2}:\\d{2}$")))
    }

    @Test
    fun formatsRussianDayTitle() {
        val stamp = DateParser.parse("2026-12-01")!!
        val title = DateParser.dayTitle(stamp, Locale("ru"))
        assertEquals("Вторник", title)
    }
}
