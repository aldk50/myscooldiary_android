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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import by.myscooldiary.app.data.api.dto.asInt
import by.myscooldiary.app.data.model.Elective
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.domain.MarkValue
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.ScreenTitle
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.LoadingState
import by.myscooldiary.app.ui.components.MarkBadge
import by.myscooldiary.app.util.DateParser
import by.myscooldiary.app.util.LessonTime
import by.myscooldiary.app.util.hhmm
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DiaryScreen(
    state: AppState,
    viewModel: AppViewModel,
    onOpenDrawer: () -> Unit,
) {
    val locale = Locale.getDefault()
    val allElectives by viewModel.electives.collectAsState()
    val studentElectives = remember(allElectives, state.studentId) {
        allElectives.filter { it.studentId == state.studentId }
    }
    val weeks = remember(state.weeks) {
        state.weeks.sortedWith(
            compareBy<by.myscooldiary.app.data.api.dto.WeekActivityDto> {
                DateParser.parse(it.startTs.asFlexibleString()) ?: Long.MAX_VALUE
            }.thenBy { it.id },
        )
    }
    val currentIndex = weeks.indexOfFirst { it.id == state.currentWeekUuid }.takeIf { it >= 0 }
    val actualIndex = weeks.indexOfFirst { it.id == state.actualWeekUuid }.takeIf { it >= 0 }
    val currentWeek = currentIndex?.let { weeks.getOrNull(it) } ?: weeks.firstOrNull()
    var weekNavDirection by remember { mutableStateOf(0) } // -1 = left, +1 = right, 0 = default
    val visibleDays = remember(state.weekDays, studentElectives, state.bells) {
        val hasAnyMainLessons = state.weekDays.any { it.slots.isNotEmpty() }
        state.weekDays
            .map { day ->
                val sorted = LessonTime.sortedSlots(day)
                val merged = if (!hasAnyMainLessons) sorted
                else mergeElectives(day = day, mainSlots = sorted, electives = studentElectives, bells = state.bells)
                day.copy(slots = merged)
            }
            .filter { it.slots.isNotEmpty() }
            .sortedBy { DateParser.parse(it.date.asFlexibleString()) ?: Long.MAX_VALUE }
    }
    LaunchedEffect(studentElectives.isNotEmpty(), state.bells.isEmpty(), state.studentId) {
        if (studentElectives.isNotEmpty() && state.bells.isEmpty()) {
            viewModel.loadBells()
        }
    }
    val listState = rememberLazyListState()
    val focusIndex = remember(visibleDays, state.currentWeekUuid, state.actualWeekUuid, state.classNumber, weekNavDirection) {
        fun headerIndex(targetDayIndex: Int): Int {
            var index = 0
            for (i in 0 until targetDayIndex) {
                val d = visibleDays[i]
                index += 1 + d.slots.size + if (LessonTime.endTime(d, state.classNumber) != null) 1 else 0
            }
            return index
        }

        if (state.currentWeekUuid == null || visibleDays.isEmpty()) -1
        else if (state.currentWeekUuid == state.actualWeekUuid) {
            val today = java.time.LocalDate.now(java.time.ZoneId.systemDefault())
            var index = 0
            var result = -1
            for (day in visibleDays) {
                val localDate = DateParser.parse(day.date.asFlexibleString())
                    ?.let {
                        java.time.Instant.ofEpochMilli(it)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toLocalDate()
                    }
                if (result < 0 && localDate != null && !localDate.isBefore(today)) result = index
                if (localDate == today) {
                    result = index
                    break
                }
                index += 1 + day.slots.size + if (LessonTime.endTime(day, state.classNumber) != null) 1 else 0
            }
            result
        } else when (weekNavDirection) {
            -1 -> headerIndex(visibleDays.lastIndex)
            else -> 0
        }
    }
    LaunchedEffect(focusIndex, state.currentWeekUuid) {
        if (focusIndex >= 0) {
            listState.scrollToItem(focusIndex)
        }
    }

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
                        IconButton(onClick = {
                            weekNavDirection = 0
                            viewModel.resetToCurrentWeek()
                        }) {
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
                weeks.isEmpty() && visibleDays.isEmpty() && !state.isLoadingWeek -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_book),
                    title = stringResource(R.string.no_diary),
                    description = stringResource(R.string.no_diary_desc),
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.refresh(force = true) },
                    modifier = Modifier.fillMaxSize(),
                )

                else -> Column(modifier = Modifier.fillMaxSize()) {
                    if (weeks.isNotEmpty()) {
                        WeekSelectorCard(
                            currentIndex = currentIndex,
                            currentWeek = currentWeek,
                            weeks = weeks,
                            viewModel = viewModel,
                            onDirection = { weekNavDirection = it },
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp),
                        )
                    }

                    when {
                        state.isLoadingWeek && visibleDays.isEmpty() ->
                            LoadingState(stringResource(R.string.loading_week), Modifier.fillMaxSize())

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
                            state = listState,
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                        ) {
                            visibleDays.forEach { day ->
                                item(key = "header-${day.date?.asFlexibleString()}") { DayHeader(day, locale) }
                                items(day.slots.size) { index ->
                                    val slot = day.slots[index]
                                    androidx.compose.runtime.key("slot-${day.date?.asFlexibleString()}-${slot.numberText}-$index-${slot.title}") {
                                        LessonRow(slot)
                                    }
                                }
                                val dayKey = day.date?.asFlexibleString().orEmpty()
                                val endTime = LessonTime.endTime(day, state.classNumber)
                                if (endTime != null) {
                                    item(key = "end-$dayKey") { LessonsEndRow(endTime) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekSelectorCard(
    currentIndex: Int?,
    currentWeek: by.myscooldiary.app.data.api.dto.WeekActivityDto?,
    weeks: List<by.myscooldiary.app.data.api.dto.WeekActivityDto>,
    viewModel: AppViewModel,
    onDirection: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(32.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onDirection(-1); move(currentIndex, -1, weeks, viewModel) },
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
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 14.sp),
                )
            }
            IconButton(
                onClick = { onDirection(1); move(currentIndex, 1, weeks, viewModel) },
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
                        hhmm(time) ?: time,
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

private fun mergeElectives(
    day: DiaryDayDto,
    mainSlots: List<LessonSlotDto>,
    electives: List<Elective>,
    bells: List<by.myscooldiary.app.data.api.dto.BellEntry>,
): List<LessonSlotDto> {
    if (electives.isEmpty()) return mainSlots
    val dayDate = parseDayLocalDate(day.date.asFlexibleString()) ?: return mainSlots
    val dow = dayDate.dayOfWeek.value
    val iso = dayDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
    val mainNumbers = mainSlots.mapNotNull { it.number.asInt() }.toSet()

    val extra = electives.filter { elective ->
        dow in elective.weekdays &&
            elective.lessonNumber !in mainNumbers &&
            isWithinPeriod(iso, elective.startDate, elective.endDate)
    }.map { elective ->
        val bell = bells.firstOrNull { it.number == elective.lessonNumber }
        LessonSlotDto(
            number = JsonPrimitive(elective.lessonNumber),
            startTime = bell?.startTime?.let { JsonPrimitive(it) },
            endTime = bell?.endTime?.let { JsonPrimitive(it) },
            subjectTitle = JsonPrimitive(elective.name),
            sectionTitle = JsonPrimitive("Факультатив"),
        )
    }

    if (extra.isEmpty()) return mainSlots
    return (mainSlots + extra).sortedWith(
        compareBy<LessonSlotDto> { it.number.asInt() ?: Int.MAX_VALUE }
            .thenBy { it.startTime.asFlexibleString().orEmpty() }
    )
}

private fun parseDayLocalDate(raw: String?): LocalDate? {
    if (raw.isNullOrBlank()) return null
    val millis = DateParser.parse(raw)
    if (millis != null) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    return runCatching { LocalDate.parse(raw, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        ?: runCatching { LocalDate.parse(raw, DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrNull()
}

private fun isWithinPeriod(dayIso: String, start: String, end: String): Boolean {
    val day = runCatching { LocalDate.parse(dayIso, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull() ?: return false
    val startDate = parseIsoOrDmy(start) ?: return false
    val endDate = parseIsoOrDmy(end) ?: return false
    return !day.isBefore(startDate) && !day.isAfter(endDate)
}

private fun parseIsoOrDmy(value: String): LocalDate? {
    return runCatching { LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        ?: runCatching { LocalDate.parse(value, DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrNull()
}
