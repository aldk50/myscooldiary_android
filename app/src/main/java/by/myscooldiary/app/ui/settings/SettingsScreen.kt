package by.myscooldiary.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import by.myscooldiary.app.BuildConfig
import by.myscooldiary.app.R
import by.myscooldiary.app.data.AppSettings
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.ScreenTitle
import by.myscooldiary.app.ui.theme.AccentPresets
import by.myscooldiary.app.ui.theme.ThemeModes
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: AppState,
    settings: AppSettings,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.toggleError.collect { resId ->
            Toast.makeText(context, context.getString(resId), Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(Unit) {
        viewModel.updateMessage.collect { resId ->
            Toast.makeText(context, context.getString(resId), Toast.LENGTH_SHORT).show()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    ScreenTitle(
                        stringResource(R.string.tab_settings),
                        null,
                        null,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cancel),
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                SectionTitle(stringResource(R.string.theme))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeModes.all.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode.id,
                            onClick = { viewModel.setTheme(mode.id) },
                            label = { Text(stringResource(mode.nameRes)) },
                        )
                    }
                }
            }

            item {
                SectionTitle(stringResource(R.string.accent))
                AccentPresets.items.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setAccent(preset.id) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(22.dp).background(preset.color, CircleShape),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(preset.nameRes), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.weight(1f))
                        if (settings.accentId == preset.id) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item {
                SectionTitle(stringResource(R.string.account))
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.user))
                    Spacer(Modifier.weight(1f))
                    Text(
                        state.accountName?.takeIf { it.isNotBlank() } ?: "—",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SettingsToggle(
                    title = stringResource(R.string.auto_login),
                    description = stringResource(R.string.auto_login_desc),
                    checked = settings.autoLoginEnabled,
                    onCheckedChange = { viewModel.setAutoLoginEnabled(it) },
                )
            }

            item {
                SectionTitle(stringResource(R.string.updates))
                SettingsToggle(
                    title = stringResource(R.string.update_check),
                    description = stringResource(R.string.update_check_desc),
                    checked = settings.updateCheckEnabled,
                    onCheckedChange = { viewModel.setUpdateCheckEnabled(it) },
                )
                if (settings.updateCheckEnabled) {
                    SettingsToggle(
                        title = stringResource(R.string.update_wifi_only),
                        description = stringResource(R.string.update_wifi_only_desc),
                        checked = settings.updateWifiOnly,
                        onCheckedChange = { viewModel.setUpdateWifiOnly(it) },
                    )
                    Button(
                        onClick = { viewModel.checkForUpdates(force = true) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    ) {
                        Text(stringResource(R.string.update_check_now))
                    }
                }
            }

            item {
                Spacer(Modifier.padding(vertical = 8.dp))
                Button(
                    onClick = { viewModel.logout() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.logout))
                }
            }

            item {
                SectionTitle(stringResource(R.string.about))
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(stringResource(R.string.version))
                    Spacer(Modifier.weight(1f))
                    Text(
                        BuildConfig.VERSION_NAME,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(R.string.disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Text(
                    text = "Icons from SVG Repo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .clickable { uriHandler.openUri("https://www.svgrepo.com") },
                )
                Text(
                    text = "GitHub: aldk50/myscooldiary_android",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .clickable {
                            uriHandler.openUri("https://github.com/aldk50/myscooldiary_android")
                        },
                )
            }
        }
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

private val ThemeModes.all: List<ThemeModeItem>
    get() = listOf(
        ThemeModeItem(ThemeModes.DARK, R.string.theme_dark),
        ThemeModeItem(ThemeModes.LIGHT, R.string.theme_light),
        ThemeModeItem(ThemeModes.SYSTEM, R.string.theme_system),
    )

private data class ThemeModeItem(val id: String, val nameRes: Int)
