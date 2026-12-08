package by.myscooldiary.app.ui.bells

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import by.myscooldiary.app.R
import by.myscooldiary.app.data.api.dto.BellEntry
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.LoadingState
import by.myscooldiary.app.ui.components.ScreenTitle
import by.myscooldiary.app.util.hhmm
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.LocalTime

private sealed interface BellRowItem {
    data class Lesson(val bell: BellEntry, val isCurrent: Boolean) : BellRowItem
    data class Break(val visible: Boolean, val active: Boolean) : BellRowItem
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BellsScreen(
    state: AppState,
    viewModel: AppViewModel,
    onOpenDrawer: () -> Unit,
) {
    LaunchedEffect(Unit) { viewModel.loadBells() }

    var nowMinutes by remember { mutableIntStateOf(currentMinutes()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(15_000L)
            nowMinutes = currentMinutes()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    ScreenTitle(
                        stringResource(R.string.tab_bells),
                        state.className,
                        state.studentName,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer) {
                        Icon(
                            Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.open_menu),
                        )
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.pullToRefresh() },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            when {
                state.isLoadingBells && state.bells.isEmpty() ->
                    LoadingState(stringResource(R.string.loading), Modifier.fillMaxSize())

                state.bells.isEmpty() -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_schedule),
                    title = stringResource(R.string.no_bells),
                    description = stringResource(R.string.no_bells_desc),
                    modifier = Modifier.fillMaxSize(),
                )

                else -> {
                    val rows = buildRows(state.bells, nowMinutes)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        items(rows.size, key = { rowKey(rows[it]) }) { index ->
                            when (val row = rows[index]) {
                                is BellRowItem.Lesson -> BellRow(
                                    bell = row.bell,
                                    isCurrent = row.isCurrent,
                                    modifier = Modifier.animateItemPlacement(),
                                )

                                is BellRowItem.Break -> AnimatedVisibility(
                                    visible = row.visible,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically(),
                                    modifier = Modifier.animateItemPlacement(),
                                ) {
                                    BreakRow(row.active)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun rowKey(item: BellRowItem): String = when (item) {
    is BellRowItem.Lesson -> "lesson-${item.bell.number}-${item.bell.startTime}"
    is BellRowItem.Break -> "break"
}

/**
 * Builds the visible list with a single floating "Перемена" row.
 *
 * During a lesson the row sits right after that lesson but is dimmed — it has
 * "jumped over" the lesson and waits for it to end. In the gap it is shown in
 * place and highlighted. Once the last lesson starts there is no more break,
 * so the row is hidden and fades out.
 */
private fun buildRows(bells: List<BellEntry>, now: Int): List<BellRowItem> {
    val currentLesson = bells.indexOfFirst { bell ->
        val start = minutesOf(bell.startTime)
        val end = minutesOf(bell.endTime)
        start != null && end != null && now in start..end
    }
    val last = bells.lastIndex
    val breakIndex = when {
        currentLesson in 0 until last -> currentLesson
        currentLesson == last -> null
        else -> (0 until last).firstOrNull { index ->
            val end = minutesOf(bells[index].endTime)
            val start = minutesOf(bells[index + 1].startTime)
            end != null && start != null && now in end until start
        }
    }
    val visible = breakIndex != null
    val active = visible && currentLesson < 0
    val insertion = breakIndex ?: last

    val rows = mutableListOf<BellRowItem>()
    bells.forEachIndexed { index, bell ->
        rows += BellRowItem.Lesson(bell, currentLesson == index)
        if (index == insertion) rows += BellRowItem.Break(visible, active)
    }
    return rows
}

@Composable
private fun BreakRow(active: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = if (accent.luminance() > 0.35f) Color(0xFF07150E) else Color.White
    val targetContainer = if (active) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val targetContent = if (active) onAccent else MaterialTheme.colorScheme.onSurfaceVariant
    val container by animateColorAsState(targetContainer, label = "breakContainer")
    val content by animateColorAsState(targetContent, label = "breakContent")

    Card(
        modifier = Modifier.fillMaxWidth().height(26.dp).padding(vertical = 1.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.break_time),
                style = MaterialTheme.typography.labelSmall,
                color = content,
            )
        }
    }
}

@Composable
private fun BellRow(bell: BellEntry, isCurrent: Boolean, modifier: Modifier = Modifier) {
    // `primary` is derived from the currently selected accent in AppTheme.
    // `onPrimaryContainer` is a fixed dark-green token, so it must not be used
    // here — the highlight has to follow the accent the user picked.
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = if (accent.luminance() > 0.35f) Color(0xFF07150E) else Color.White
    val container = if (isCurrent) {
        accent
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val content = if (isCurrent) onAccent else MaterialTheme.colorScheme.onSurface

    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 3.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                bell.number?.toString() ?: "•",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
            )
            Spacer(Modifier.width(16.dp))
            Text(
                listOfNotNull(hhmm(bell.startTime), hhmm(bell.endTime))
                    .joinToString(" — ")
                    .ifEmpty { bell.title.orEmpty() },
                style = MaterialTheme.typography.bodyLarge,
                color = content,
            )
            Spacer(Modifier.weight(1f))
            bell.title?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.7f),
                )
            }
        }
    }
}

private fun currentMinutes(): Int =
    LocalTime.now().let { it.hour * 60 + it.minute }

private fun minutesOf(value: String?): Int? {
    val parts = hhmm(value)?.split(":")?.map { it.toIntOrNull() } ?: return null
    if (parts.size != 2 || parts[0] == null || parts[1] == null) return null
    return parts[0]!! * 60 + parts[1]!!
}
