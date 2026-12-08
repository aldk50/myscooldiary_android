package by.myscooldiary.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.myscooldiary.app.R

private val OfflineColor = Color(0xFF2196F3)
private val RestoredColor = Color(0xFFC8E6C9)

object ConnectivityBannerSpec {
    const val OFFLINE_MS = 3_000L
    /** Time the green "connection restored" strip stays visible. */
    const val RESTORED_MS = 4_000L
}

enum class BannerKind { NONE, OFFLINE, RESTORED }

data class BannerState(val kind: BannerKind = BannerKind.NONE, val expanded: Boolean = false)

/** Pure transition logic, kept separate from Compose for unit tests. */
class ConnectivityBannerTransitions {
    fun initial(online: Boolean): BannerState =
        if (online) BannerState() else BannerState(BannerKind.OFFLINE, true)

    fun changed(online: Boolean): BannerState =
        BannerState(if (online) BannerKind.RESTORED else BannerKind.OFFLINE, true)

    fun afterTimeout(kind: BannerKind): BannerState = when (kind) {
        BannerKind.RESTORED -> BannerState()
        else -> BannerState(kind, expanded = false)
    }

    /** The green banner is tied to the cached-data banner, not to a timer. */
    fun duration(kind: BannerKind): Long = when (kind) {
        BannerKind.OFFLINE -> ConnectivityBannerSpec.OFFLINE_MS
        BannerKind.RESTORED -> ConnectivityBannerSpec.RESTORED_MS
        BannerKind.NONE -> 0L
    }
}

@Composable
fun ConnectivityBanner(state: BannerState, modifier: Modifier = Modifier) {
    if (state.kind == BannerKind.NONE) return

    val color = if (state.kind == BannerKind.OFFLINE) OfflineColor else RestoredColor
    val text = if (state.kind == BannerKind.OFFLINE) {
        stringResource(R.string.no_connection)
    } else {
        stringResource(R.string.connection_restored)
    }

    AnimatedVisibility(
        visible = state.expanded,
        modifier = modifier,
        enter = slideInVertically(initialOffsetY = { h: Int -> h }) + expandVertically(),
        exit = slideOutVertically(targetOffsetY = { h: Int -> h }) + shrinkVertically(),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().background(color).padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                ),
                color = if (state.kind == BannerKind.OFFLINE) Color.White else Color(0xFF1B5E20),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
