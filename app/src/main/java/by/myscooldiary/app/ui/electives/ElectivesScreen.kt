package by.myscooldiary.app.ui.electives

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import by.myscooldiary.app.R
import by.myscooldiary.app.data.api.dto.BellEntry
import by.myscooldiary.app.data.api.dto.asFlexibleString
import by.myscooldiary.app.data.api.dto.asInt
import by.myscooldiary.app.data.model.Elective
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.util.DateParser
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
private val DISPLAY_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectivesScreen(
    state: AppState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val allElectives by viewModel.electives.collectAsState()
    val studentId = state.studentId
    val electives = remember(allElectives, studentId) {
        allElectives.filter { it.studentId == studentId }.sortedBy { it.name.lowercase() }
    }

    var editing by remember { mutableStateOf<Elective?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Elective?>(null) }

    LaunchedEffect(studentId) {
        android.util.Log.e("ElectiveFocus", "screenOpen studentId=$studentId")
        // Bells are needed to suggest lesson numbers.
        if (state.bells.isEmpty()) viewModel.loadBells()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.electives_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (studentId != null) {
                FloatingActionButton(onClick = {
                    editing = null
                    showForm = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.elective_add))
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (studentId == null) {
                EmptyState(
                    title = stringResource(R.string.electives_title),
                    description = stringResource(R.string.student_unknown),
                    modifier = Modifier.fillMaxSize(),
                )
                return@Column
            }

            if (electives.isEmpty() && !showForm) {
                EmptyState(
                    title = stringResource(R.string.electives_empty_title),
                    description = stringResource(R.string.electives_empty_desc),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(electives, key = { it.id }) { item ->
                        ElectiveCard(
                            elective = item,
                            onEdit = {
                                editing = item
                                showForm = true
                            },
                            onDelete = { pendingDelete = item },
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showForm && studentId != null) {
        ElectiveFormDialog(
            initial = editing,
            studentId = studentId,
            bells = state.bells,
            state = state,
            onDismiss = { showForm = false; editing = null },
            onSave = { elective ->
                viewModel.upsertElective(elective)
                showForm = false
                editing = null
            },
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.elective_delete_title)) },
            text = { Text(stringResource(R.string.elective_delete_message, toDelete.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteElective(toDelete.id)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ElectiveCard(
    elective: Elective,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    androidx.compose.material3.ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(elective.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = weekdaysLabel(elective.weekdays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.elective_lesson_number_value, elective.lessonNumber),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${formatIsoDate(elective.startDate)} — ${formatIsoDate(elective.endDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ElectiveFormDialog(
    initial: Elective?,
    studentId: String,
    bells: List<BellEntry>,
    state: AppState,
    onDismiss: () -> Unit,
    onSave: (Elective) -> Unit,
) {
    val isEdit = initial != null
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var selectedDays by remember(initial?.id) { mutableStateOf(initial?.weekdays?.toSet() ?: emptySet()) }
    var lessonNumber by remember(initial?.id) { mutableStateOf<Int?>(initial?.lessonNumber) }
    var startDate by remember(initial?.id) { mutableStateOf(initial?.startDate ?: LocalDate.now().format(ISO_DATE)) }
    var endDate by remember(initial?.id) { mutableStateOf(initial?.endDate ?: LocalDate.now().plusMonths(4).format(ISO_DATE)) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    var nameFocused by remember { mutableStateOf(false) }
    // AlertDialog has its own window/composition locals; capture them from inside the dialog.
    val dialogKeyboardController = remember { mutableStateOf<androidx.compose.ui.platform.SoftwareKeyboardController?>(null) }
    val dialogFocusManager = remember { mutableStateOf<androidx.compose.ui.focus.FocusManager?>(null) }

    fun clearNameFocus(reason: String) {
        android.util.Log.e("ElectiveFocus", "clearNameFocus reason=$reason nameFocused=$nameFocused hasKC=${dialogKeyboardController.value != null} hasFM=${dialogFocusManager.value != null}")
        dialogKeyboardController.value?.hide()
        dialogFocusManager.value?.clearFocus()
    }

    val availableLessonNumbers = remember(bells, selectedDays, state.weekDays, startDate, endDate) {
        computeAvailableLessonNumbers(
            bells = bells,
            selectedDays = selectedDays,
            state = state,
        )
    }

    // Ensure selected lesson number remains valid.
    LaunchedEffect(availableLessonNumbers, initial?.id) {
        if (availableLessonNumbers.isEmpty()) return@LaunchedEffect
        if (lessonNumber == null || lessonNumber !in availableLessonNumbers) {
            lessonNumber = availableLessonNumbers.first()
        }
    }

    LaunchedEffect(showStartPicker, showEndPicker) {
        android.util.Log.e("ElectiveFocus", "pickerState start=$showStartPicker end=$showEndPicker")
        if (showStartPicker || showEndPicker) {
            clearNameFocus(reason = "pickerOpen")
        }
    }

    val canSave = name.trim().isNotEmpty() &&
        selectedDays.isNotEmpty() &&
        lessonNumber != null &&
        isValidPeriod(startDate, endDate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isEdit) R.string.elective_edit_title else R.string.elective_add_title)) },
        text = {
            val kc = LocalSoftwareKeyboardController.current
            val fm = LocalFocusManager.current
            LaunchedEffect(kc, fm) {
                dialogKeyboardController.value = kc
                dialogFocusManager.value = fm
            }
            val density = androidx.compose.ui.platform.LocalDensity.current
            val imeBottom = androidx.compose.foundation.layout.WindowInsets.Companion.ime.getBottom(density)
            val imeVisible = imeBottom > 0
            var wasImeVisible by remember { mutableStateOf(false) }
            LaunchedEffect(imeVisible) {
                if (imeVisible) wasImeVisible = true
            }
            // When system Back hides Gboard but leaves the field focused, drop focus too.
            // Only after IME was actually visible, to avoid clearing focus while IME is opening.
            LaunchedEffect(imeVisible, nameFocused) {
                if (wasImeVisible && !imeVisible && nameFocused) {
                    android.util.Log.e("ElectiveFocus", "imeHiddenButFocused -> clearFocus")
                    fm.clearFocus()
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.elective_name)) },
                    singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged {
                                android.util.Log.e("ElectiveFocus", "nameFocusChanged focused=${it.isFocused}")
                                nameFocused = it.isFocused
                            },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                        onDone = { android.util.Log.e("ElectiveFocus", "imeAction=Done"); clearNameFocus(reason = "imeDone") },
                        onGo = { android.util.Log.e("ElectiveFocus", "imeAction=Go"); clearNameFocus(reason = "imeGo") },
                        onSearch = { android.util.Log.e("ElectiveFocus", "imeAction=Search"); clearNameFocus(reason = "imeSearch") },
                        onSend = { android.util.Log.e("ElectiveFocus", "imeAction=Send"); clearNameFocus(reason = "imeSend") },
                        onNext = { android.util.Log.e("ElectiveFocus", "imeAction=Next"); clearNameFocus(reason = "imeNext") },
                    ),
                    )


                Text(stringResource(R.string.elective_period), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { clearNameFocus(reason = "startDateClick"); showStartPicker = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text(formatIsoDate(startDate), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { clearNameFocus(reason = "endDateClick"); showEndPicker = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text(formatIsoDate(endDate), maxLines = 1)
                    }
                }

                Text(stringResource(R.string.elective_weekdays), style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    (1..6).forEach { day ->
                        val selected = day in selectedDays
                        val label = shortWeekday(day)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedDays = if (selected) selectedDays - day else selectedDays + day
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text(stringResource(R.string.elective_lesson_number), style = MaterialTheme.typography.labelLarge)
                if (bells.isEmpty()) {
                    Text(
                        stringResource(R.string.elective_bells_not_loaded),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (selectedDays.isEmpty()) {
                    Text(
                        stringResource(R.string.elective_select_days_first),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (availableLessonNumbers.isEmpty()) {
                    Text(
                        stringResource(R.string.elective_no_slots_available),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableLessonNumbers.forEach { number ->
                            FilterChip(
                                selected = lessonNumber == number,
                                onClick = { lessonNumber = number },
                                label = { Text(number.toString()) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val number = lessonNumber ?: return@TextButton
                    onSave(
                        Elective(
                            id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                            studentId = studentId,
                            name = name.trim(),
                            weekdays = selectedDays.sorted(),
                            lessonNumber = number,
                            startDate = startDate,
                            endDate = endDate,
                        )
                    )
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )

    if (showStartPicker) {
        DatePickerDialogFor(
            initialDate = startDate,
            onDismiss = { showStartPicker = false },
            onConfirm = { picked ->
                startDate = picked
                if (!isValidPeriod(startDate, endDate)) endDate = picked
                showStartPicker = false
            },
        )
    }
    if (showEndPicker) {
        DatePickerDialogFor(
            initialDate = endDate,
            onDismiss = { showEndPicker = false },
            onConfirm = { picked ->
                endDate = picked
                if (!isValidPeriod(startDate, endDate)) startDate = picked
                showEndPicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerDialogFor(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initialMillis = remember(initialDate) {
        runCatching {
            LocalDate.parse(initialDate, ISO_DATE)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis ?: return@TextButton
                val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                onConfirm(date.format(ISO_DATE))
            }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

private fun computeAvailableLessonNumbers(
    bells: List<BellEntry>,
    selectedDays: Set<Int>,
    state: AppState,
): List<Int> {
    if (bells.isEmpty() || selectedDays.isEmpty()) return emptyList()

    // Collect lesson numbers that exist in bells.
    val bellNumbers = bells.mapNotNull { it.number }.distinct().sorted()
    if (bellNumbers.isEmpty()) return emptyList()

    // Determine the last main lesson number for each selected weekday from the loaded week.
    val lastMainByDay = mutableMapOf<Int, Int>()
    for (day in state.weekDays) {
        val rawDate = day.date.asFlexibleString() ?: continue
        val millis = DateParser.parse(rawDate) ?: runCatching {
            LocalDate.parse(rawDate, ISO_DATE).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrNull() ?: continue
        val dayDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        val dow = dayDate.dayOfWeek.value // 1=Mon..7=Sun
        if (dow !in selectedDays) continue
        val maxLesson = day.slots.mapNotNull { it.number.asInt() }.maxOrNull() ?: 0
        lastMainByDay[dow] = maxOf(lastMainByDay[dow] ?: 0, maxLesson)
    }

    // If no schedule data at all, we cannot safely place electives after main lessons.
    val hasAnySchedule = state.weekDays.any { it.slots.isNotEmpty() }
    if (!hasAnySchedule) return emptyList()

    // For selected days that have no slots in current week, treat as "no main lessons" (0) only if other days exist.
    val threshold = selectedDays.maxOf { day -> lastMainByDay[day] ?: 0 }

    // Show only lessons after the end of main lessons.
    return bellNumbers.filter { it > threshold }
}

private fun isValidPeriod(startIso: String, endIso: String): Boolean {
    val start = runCatching { LocalDate.parse(startIso, ISO_DATE) }.getOrNull() ?: return false
    val end = runCatching { LocalDate.parse(endIso, ISO_DATE) }.getOrNull() ?: return false
    return !end.isBefore(start)
}

private fun formatIsoDate(iso: String): String {
    val date = runCatching { LocalDate.parse(iso, ISO_DATE) }.getOrNull() ?: return iso
    return date.format(DISPLAY_DATE)
}

private fun weekdaysLabel(days: List<Int>): String {
    val locale = Locale.forLanguageTag("ru")
    return days.sorted().mapNotNull { d ->
        runCatching { DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, locale) }.getOrNull()
            ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }.joinToString(", ")
}

private fun shortWeekday(day: Int): String {
    return when (day) {
        1 -> "Пн"
        2 -> "Вт"
        3 -> "Ср"
        4 -> "Чт"
        5 -> "Пт"
        6 -> "Сб"
        else -> day.toString()
    }
}
