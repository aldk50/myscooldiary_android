package by.myscooldiary.app.data

import android.content.Context

/** Persists update-check decisions independently of the app settings. */
class UpdateStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("myscooldiary_updates", Context.MODE_PRIVATE)

    fun skippedVersion(): String? = prefs.getString(KEY_SKIPPED, null)

    fun skipVersion(tag: String) {
        prefs.edit().putString(KEY_SKIPPED, tag).apply()
    }

    fun shouldCheck(force: Boolean, nowMillis: Long): Boolean {
        if (force) return true
        if (prefs.getBoolean(KEY_REMIND_NEXT_LAUNCH, false)) return true
        return nowMillis - prefs.getLong(KEY_LAST_CHECK, 0L) >= CHECK_INTERVAL_MS
    }

    fun markChecked() {
        prefs.edit()
            .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
            .remove(KEY_REMIND_NEXT_LAUNCH)
            .apply()
    }

    fun remindNextLaunch() {
        prefs.edit().putBoolean(KEY_REMIND_NEXT_LAUNCH, true).apply()
    }

    fun pendingDownloadId(): Long? {
        val id = prefs.getLong(KEY_PENDING_DOWNLOAD, -1L)
        return id.takeIf { it >= 0 }
    }

    fun setPendingDownloadId(id: Long) {
        prefs.edit().putLong(KEY_PENDING_DOWNLOAD, id).apply()
    }

    fun clearPendingDownload() {
        prefs.edit().remove(KEY_PENDING_DOWNLOAD).apply()
    }

    private companion object {
        const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        const val KEY_LAST_CHECK = "update.lastCheckAt"
        const val KEY_REMIND_NEXT_LAUNCH = "update.remindNextLaunch"
        const val KEY_SKIPPED = "update.skippedVersion"
        const val KEY_PENDING_DOWNLOAD = "update.pendingDownloadId"
    }
}
