package by.myscooldiary.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import by.myscooldiary.app.R

object ThemeModes {
    const val DARK = "dark"
    const val LIGHT = "light"
    const val SYSTEM = "system"
}

data class AccentPreset(val id: String, val nameRes: Int, val color: Color)

object AccentPresets {
    val items = listOf(
        AccentPreset("green", R.string.accent_green, Color(0xFF2ECC71)),
        AccentPreset("blue", R.string.accent_blue, Color(0xFF3498DB)),
        AccentPreset("purple", R.string.accent_purple, Color(0xFF9B59B6)),
        AccentPreset("orange", R.string.accent_orange, Color(0xFFE67E22)),
        AccentPreset("red", R.string.accent_red, Color(0xFFE74C3C)),
    )

    val defaultId: String get() = items.first().id

    fun colorFor(id: String): Color = items.firstOrNull { it.id == id }?.color ?: items.first().color

    fun nameFor(id: String): Int = items.firstOrNull { it.id == id }?.nameRes ?: items.first().nameRes
}

@Composable
fun AppTheme(themeMode: String, accentId: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeModes.LIGHT -> false
        ThemeModes.DARK -> true
        else -> isSystemInDarkTheme()
    }
    val accent = AccentPresets.colorFor(accentId)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val colors = base.copy(
        primary = accent,
        onPrimary = if (dark) Color(0xFF07150E) else Color.White,
        primaryContainer = accent.copy(alpha = 0.18f),
        onPrimaryContainer = if (dark) Color(0xFFD8F5E4) else Color(0xFF103B24),
        secondary = accent,
        onSecondary = if (dark) Color(0xFF07150E) else Color.White,
        // Material3 defaults for containers are purple/lavender. Derive every
        // tinted surface from the selected accent instead.
        secondaryContainer = accent.copy(alpha = if (dark) 0.22f else 0.16f),
        onSecondaryContainer = if (dark) Color(0xFFD8F5E4) else Color(0xFF103B24),
        tertiary = accent,
        onTertiary = if (dark) Color(0xFF07150E) else Color.White,
        tertiaryContainer = accent.copy(alpha = if (dark) 0.28f else 0.20f),
        onTertiaryContainer = if (dark) Color(0xFFD8F5E4) else Color(0xFF103B24),
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        }
    }

    MaterialTheme(colorScheme = colors, content = content)
}
