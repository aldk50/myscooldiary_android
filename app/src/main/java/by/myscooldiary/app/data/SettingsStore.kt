package by.myscooldiary.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AppSettings(
    val themeMode: String = "system",
    val accentId: String = "green",
    val activeChildId: String? = null,
    val autoLoginEnabled: Boolean = true,
    val updateCheckEnabled: Boolean = true,
    val updateWifiOnly: Boolean = true,
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("myscooldiary_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        AppSettings(
            themeMode = prefs.getString(KEY_THEME, "system") ?: "system",
            accentId = prefs.getString(KEY_ACCENT, "green") ?: "green",
            activeChildId = prefs.getString(KEY_CHILD, null),
            autoLoginEnabled = prefs.getBoolean(KEY_AUTO_LOGIN, true),
            updateCheckEnabled = prefs.getBoolean(KEY_UPDATE_CHECK, true),
            updateWifiOnly = prefs.getBoolean(KEY_UPDATE_WIFI_ONLY, true),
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

    fun setAutoLoginEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_LOGIN, enabled).apply()
        _state.update { it.copy(autoLoginEnabled = enabled) }
    }

    fun setUpdateCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_UPDATE_CHECK, enabled).apply()
        _state.update { it.copy(updateCheckEnabled = enabled) }
    }

    fun setUpdateWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_UPDATE_WIFI_ONLY, enabled).apply()
        _state.update { it.copy(updateWifiOnly = enabled) }
    }

    private companion object {
        const val KEY_THEME = "app.themeMode"
        const val KEY_ACCENT = "app.accentId"
        const val KEY_CHILD = "myscooldiary.activeChildProfileId"
        const val KEY_AUTO_LOGIN = "myscooldiary.autoLoginEnabled"
        const val KEY_UPDATE_CHECK = "myscooldiary.updateCheckEnabled"
        const val KEY_UPDATE_WIFI_ONLY = "myscooldiary.updateWifiOnly"
    }
}
