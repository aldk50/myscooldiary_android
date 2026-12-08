package by.myscooldiary.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Tolerant parsing/formatting shared by the repository and the screens. */
object DateParser {
    private val apiDate = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val requestDate = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.US)

    fun parse(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        runCatching { return Instant.parse(value).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        runCatching { return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC).toEpochMilli() }
        runCatching { return LocalDate.parse(value, apiDate).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }
        runCatching { return LocalDate.parse(value, requestDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }

        val number = value.toDoubleOrNull() ?: return null
        if (number <= 1_000_000_000) return null
        return if (number > 10_000_000_000) number.toLong() else (number * 1000).toLong()
    }

    /** `yyyy-MM-dd` in UTC — used for `classes_by_date` cache keys. */
    fun apiDate(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).format(apiDate)

    /** `dd.MM.yyyy` in the device time zone — required by the classes endpoint. */
    fun requestDate(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(requestDate)

    fun weekRange(start: Long, end: Long, locale: Locale): String {
        val style = DateTimeFormatter.ofPattern("d MMM", locale)
        val from = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).format(style)
        val to = Instant.ofEpochMilli(end).atZone(ZoneId.systemDefault()).format(style)
        return "$from — $to"
    }

    fun dayTitle(epochMillis: Long, locale: Locale): String {
        val formatter = DateTimeFormatter.ofPattern("EEEE", locale).withLocale(locale)
        val title = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(formatter)
        return title.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    fun dayDate(epochMillis: Long, locale: Locale): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM", locale))

    fun fullDate(epochMillis: Long, locale: Locale): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))

    fun cachedAt(epochMillis: Long, locale: Locale): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy 'г.', HH:mm", locale))

    fun isToday(epochMillis: Long): Boolean =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()
}
