package by.myscooldiary.app.ui.diary

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.myscooldiary.app.R
import by.myscooldiary.app.data.api.dto.DiaryDayDto
import by.myscooldiary.app.data.api.dto.LessonSlotDto
import by.myscooldiary.app.data.api.dto.asFlexibleString
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.domain.MarkValue
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.ScreenTitle
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.LoadingState
import by.myscooldiary.app.ui.components.MarkBadge
import by.myscooldiary.app.util.DateParser
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DiaryScreen(
    state: AppState,
    viewModel: AppViewModel,
    onOpenDrawer: () -> Unit,
) {
    val locale = Locale.getDefault()
    val weeks = remember(state.weeks) {
        state.weeks.sortedWith(
            compareBy<by.myscooldiary.app.data.api.dto.WeekActivityDto> {
                DateParser.parse(it.startTs.asFlexibleString()) ?: Long.MAX_VALUE
            }.thenBy { it.id },
        )
    }
    val currentIndex = weeks.indexOfFirst { it.id == state.currentWeekUuid }.takeIf { it >= 0 }
    val currentWeek = currentIndex?.let { weeks.getOrNull(it) } ?: weeks.firstOrNull()
    val visibleDays = remember(state.weekDays) { state.weekDays.filter { it.slots.isNotEmpty() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    ScreenTitle(
                        stringResource(R.string.tab_diary),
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
                actions = {
                    // Only offer the reset while viewing another week.
                    val actual = state.actualWeekUuid
                    if (actual != null && state.currentWeekUuid != actual) {
                        IconButton(onClick = { viewModel.resetToCurrentWeek() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_undo),
                                contentDescription = stringResource(R.string.reset_to_current),
                            )
                        }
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
                state.isLoadingWeek && visibleDays.isEmpty() ->
                    LoadingState(stringResource(R.string.loading_week), Modifier.fillMaxSize())

                weeks.isEmpty() && visibleDays.isEmpty() -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_book),
                    title = stringResource(R.string.no_diary),
                    description = stringResource(R.string.no_diary_desc),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.refresh(force = true) },
                    modifier = Modifier.fillMaxSize(),
                )

                visibleDays.isEmpty() -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_calendar),
                    title = stringResource(R.string.no_lessons),
                    description = stringResource(R.string.no_lessons_desc),
                    actionLabel = stringResource(R.string.retry),
                    onAction = {
                        state.currentWeekUuid?.let { viewModel.loadWeek(it) }
                            ?: viewModel.refresh(force = true)
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                ) {
                    stickyHeader(key = "week-switcher") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(32.dp)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { move(currentIndex, -1, weeks, viewModel) },
                                    enabled = canMove(currentIndex, -1, weeks),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_previous),
                                        contentDescription = stringResource(R.string.previous_week),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        currentWeek?.title?.takeIf { it.isNotBlank() }
                                            ?: stringResource(R.string.week),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            lineHeight = 14.sp,
                                        ),
                                    )
                                }
                                IconButton(
                                    onClick = { move(currentIndex, 1, weeks, viewModel) },
                                    enabled = canMove(currentIndex, 1, weeks),
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_next),
                                        contentDescription = stringResource(R.string.next_week),
                                    )
                                }
                            }
                        }
                    }

                    visibleDays.forEach { day ->
                        item(key = "header-${day.date?.asFlexibleString()}") { DayHeader(day, locale) }
                        items(day.slots, key = { "slot-${day.date?.asFlexibleString()}-${it.numberText}" }) { slot ->
                            LessonRow(slot)
                        }
                        val dayKey = day.date?.asFlexibleString().orEmpty()
                        val endTime = lessonsEndTime(day, state.classNumber)
                        if (endTime != null) {
                            item(key = "end-$dayKey") { LessonsEndRow(endTime) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonsEndRow(time: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            stringResource(R.string.lessons_end, time),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun canMove(
    index: Int?,
    delta: Int,
    weeks: List<by.myscooldiary.app.data.api.dto.WeekActivityDto>,
): Boolean {
    val base = index ?: 0
    return base + delta in weeks.indices
}

private fun move(
    index: Int?,
    delta: Int,
    weeks: List<by.myscooldiary.app.data.api.dto.WeekActivityDto>,
    viewModel: AppViewModel,
) {
    val target = (index ?: 0) + delta
    weeks.getOrNull(target)?.id?.takeIf { it.isNotEmpty() }?.let { viewModel.loadWeek(it) }
}

@Composable
private fun DayHeader(day: DiaryDayDto, locale: Locale) {
    val date = day.date.asFlexibleString()?.let { DateParser.parse(it) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = date?.let { DateParser.dayTitle(it, locale) }
                ?: day.dayOfWeek?.asFlexibleString()?.let { stringResource(R.string.day_number, it.toIntOrNull() ?: 0) }
                ?: stringResource(R.string.day_unknown),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (date != null && DateParser.isToday(date)) {
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.today),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.weight(1f))
        if (date != null) {
            Text(
                DateParser.dayDate(date, locale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LessonRow(slot: LessonSlotDto) {
    var showTopicDialog by remember { mutableStateOf(false) }
    val topic = slot.topic.asFlexibleString()?.trim()?.takeIf { it.isNotEmpty() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { showTopicDialog = true })
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Column(modifier = Modifier.width(44.dp)) {
                Text(
                    slot.numberText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                slot.startTime.asFlexibleString()?.let { time ->
                    Text(
                        formatLessonTime(time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(slot.title.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
                if (slot.details.isNotBlank()) {
                    Text(
                        slot.details,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // The lesson topic is only shown in the double-tap dialog.
                slot.homework.asFlexibleString()?.let { homework ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.homework, homework),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            slot.lessonMark?.takeIf { it.hasValue }?.let { mark ->
                MarkBadge(
                    MarkValue(mark.raw, mark.markKind),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }

    if (showTopicDialog) {
        AlertDialog(
            onDismissRequest = { showTopicDialog = false },
            title = { Text(slot.title.ifBlank { "—" }) },
            text = { Text(topic ?: stringResource(R.string.no_topic)) },
            confirmButton = {
                TextButton(onClick = { showTopicDialog = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

private const val FIRST_CLASS_LESSON_MINUTES = 35
private const val LESSON_MINUTES = 45

/** API does not always send end_time: fall back to last start + one lesson. */
private fun lessonsEndTime(day: DiaryDayDto, classNumber: Int?): String? {
    val rawEnd = day.slots.mapNotNull { it.endTime.asFlexibleString() }.lastOrNull()
    if (rawEnd != null) return formatLessonTime(rawEnd)
    val rawStart = day.slots.mapNotNull { it.startTime.asFlexibleString() }.lastOrNull()
        ?: return null
    val minutes = if (classNumber == 1) FIRST_CLASS_LESSON_MINUTES else LESSON_MINUTES
    return addMinutes(formatLessonTime(rawStart), minutes)
}

private fun addMinutes(hhmm: String, minutes: Int): String {
    val parts = hhmm.split(":").map { it.toIntOrNull() }
    if (parts.size != 2 || parts[0] == null || parts[1] == null) return hhmm
    val total = parts[0]!! * 60 + parts[1]!! + minutes
    return "%02d:%02d".format(total / 60 % 24, total % 60)
}

private val timePattern = Regex("(\\d{1,2}):(\\d{2})")

private fun formatLessonTime(raw: String): String {
    val match = timePattern.find(raw)
    return if (match != null) {
        "${match.groupValues[1].padStart(2, '0')}:${match.groupValues[2]}"
    } else {
        raw.trim().take(5)
    }
}
