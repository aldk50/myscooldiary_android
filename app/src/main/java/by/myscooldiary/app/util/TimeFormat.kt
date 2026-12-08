package by.myscooldiary.app.util

private val timePattern = Regex("(\\d{1,2}):(\\d{2})")

/** Keep only HH:MM — the API may send seconds or a full ISO timestamp. */
fun hhmm(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val match = timePattern.find(raw)
    return if (match != null) {
        "${match.groupValues[1].padStart(2, '0')}:${match.groupValues[2]}"
    } else {
        raw.trim().take(5)
    }
}
