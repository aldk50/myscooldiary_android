package by.myscooldiary.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettings(
    val themeMode: String = "dark",
    val accentId: String = "green",
    val activeChildId: String? = null,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("myscooldiary_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        AppSettings(
            themeMode = prefs.getString(KEY_THEME, "dark") ?: "dark",
            accentId = prefs.getString(KEY_ACCENT, "green") ?: "green",
            activeChildId = prefs.getString(KEY_CHILD, null),
        ),
    )
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    fun setTheme(mode: String) {
        prefs.edit().putString(KEY_THEME, mode).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setAccent(id: String) {
        prefs.edit().putString(KEY_ACCENT, id).apply()
        _state.update { it.copy(accentId = id) }
    }

    fun setActiveChild(id: String?) {
        prefs.edit().putString(KEY_CHILD, id).apply()
        _state.update { it.copy(activeChildId = id) }
    }

    fun clearActiveChild() = setActiveChild(null)

    /** Once per app version, reset the default pupil to the youngest class. */
    fun shouldResetDefaultChild(version: String): Boolean {
        if (prefs.getString(KEY_CHILD_VERSION, null) == version) return false
        prefs.edit().putString(KEY_CHILD_VERSION, version).apply()
        return true
    }

    private companion object {
        const val KEY_THEME = "app.themeMode"
        const val KEY_ACCENT = "app.accentId"
        const val KEY_CHILD = "myscooldiary.activeChildProfileId"
        const val KEY_CHILD_VERSION = "myscooldiary.activeChildDefaultVersion"
    }
}
