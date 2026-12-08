package by.myscooldiary.app.ui.grades

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import by.myscooldiary.app.R
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.domain.Period
import by.myscooldiary.app.domain.quarterPeriods
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.MarkBadge
import by.myscooldiary.app.ui.components.ValueRow
import by.myscooldiary.app.ui.components.periodTitle
import by.myscooldiary.app.util.DateParser
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailScreen(
    subjectKey: String,
    state: AppState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
) {
    val summaryIndex = state.summarySubjectIds.indexOf(subjectKey)
    val summary = if (summaryIndex >= 0) state.summary.getOrNull(summaryIndex) else null
    val marks = state.subjectMarks[subjectKey].orEmpty().sortedBy { it.date }
    val locale = Locale.getDefault()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(viewModel.subjectTitle(subjectKey)) },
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
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (summary == null) {
                EmptyState(
                    icon = Icons.Filled.CheckCircle,
                    title = stringResource(R.string.no_grades),
                    description = stringResource(R.string.no_grades_desc),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    item {
                        SectionTitle(stringResource(R.string.average_score))
                        ValueRow(
                            stringResource(R.string.average_score),
                            summary.analytics.average?.let { String.format(locale, "%.1f", it) } ?: "—",
                        )
                        ValueRow(
                            stringResource(R.string.numeric_marks),
                            summary.analytics.numericCount.toString(),
                        )
                    }

                    item {
                        SectionTitle(stringResource(R.string.goal))
                        GoalRow(summary.analytics.neededToReach)
                    }

                    item { SectionTitle(stringResource(R.string.marks_section)) }
                    if (marks.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.no_marks),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(marks) { mark ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MarkBadge(mark.value)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    DateParser.fullDate(mark.date, locale),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    item { SectionTitle(stringResource(R.string.finals_section_detail)) }
                    val finals = quarterPeriods.mapNotNull { period ->
                        summary.quarterGrades[period]?.let { period to it }
                    } + listOfNotNull(
                        summary.examGrade?.let { Period.EXAM to it },
                        summary.yearGrade?.let { Period.YEAR to it },
                    )
                    if (finals.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.no_finals),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    } else {
                        items(finals, key = { it.first.name }) { (period, grade) ->
                            ValueRow(periodTitle(period), grade.toString())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun GoalRow(needed: Int?) {
    when {
        needed == 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.goal_reached),
                color = MaterialTheme.colorScheme.primary,
            )
        }

        needed == null -> Text(
            stringResource(R.string.goal_impossible),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        else -> Text(
            stringResource(R.string.marks_to_goal, needed),
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}
