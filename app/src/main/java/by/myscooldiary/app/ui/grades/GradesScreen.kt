package by.myscooldiary.app.ui.grades

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import by.myscooldiary.app.R
import by.myscooldiary.app.data.repository.AppState
import by.myscooldiary.app.domain.Period
import by.myscooldiary.app.domain.SubjectSummary
import by.myscooldiary.app.ui.AppViewModel
import by.myscooldiary.app.ui.components.ScreenTitle
import by.myscooldiary.app.ui.components.EmptyState
import by.myscooldiary.app.ui.components.LoadingState
import by.myscooldiary.app.ui.components.periodShortTitle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(
    state: AppState,
    viewModel: AppViewModel,
    onOpenDrawer: () -> Unit,
    onSubject: (String) -> Unit,
) {
    val rows = rememberRows(state)
    var selectedTab by remember { mutableIntStateOf(0) }
    val hasFinals = rows.any { it.second.quarterGrades.isNotEmpty() || it.second.yearGrade != null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    ScreenTitle(
                        stringResource(R.string.tab_grades),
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
                rows.isEmpty() && state.isLoadingGrades ->
                    LoadingState(stringResource(R.string.loading_grades), Modifier.fillMaxSize())

                rows.isEmpty() -> EmptyState(
                    iconPainter = painterResource(R.drawable.ic_app_bar_chart),
                    title = stringResource(R.string.no_grades),
                    description = stringResource(R.string.no_grades_desc),
                    modifier = Modifier.fillMaxSize(),
                )

                else -> Column(Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text(stringResource(R.string.tab_current_grades)) },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text(stringResource(R.string.finals_section)) },
                        )
                    }

                    when (selectedTab) {
                        0 -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            items(rows, key = { it.first }) { (key, summary) ->
                                GradeRow(
                                    title = viewModel.subjectTitle(key),
                                    summary = summary,
                                    onClick = { onSubject(key) },
                                )
                            }
                        }

                        1 -> if (hasFinals) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                item { FinalGradesHeader() }
                                items(rows, key = { "final-${it.first}" }) { (key, summary) ->
                                    FinalGradesRow(viewModel.subjectTitle(key), summary)
                                }
                            }
                        } else {
                            EmptyState(
                                iconPainter = painterResource(R.drawable.ic_app_bar_chart),
                                title = stringResource(R.string.finals_section),
                                description = stringResource(R.string.no_finals),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberRows(state: AppState): List<Pair<String, SubjectSummary>> =
    androidx.compose.runtime.remember(state.summary, state.summarySubjectIds) {
        state.summarySubjectIds.zip(state.summary)
    }

@Composable
private fun GradeRow(title: String, summary: SubjectSummary, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.marks_count, summary.analytics.numericCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                summary.analytics.average?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FinalGradesHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.subject),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        quarterPeriods.forEach { period ->
            Text(
                periodShortTitle(period),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(32.dp),
            )
        }
        Text(
            stringResource(R.string.year),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(38.dp),
        )
    }
}

@Composable
private fun FinalGradesRow(title: String, summary: SubjectSummary) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        quarterPeriods.forEach { period ->
            FinalGradeCell(summary.quarterGrades[period], Modifier.width(32.dp))
        }
        FinalGradeCell(summary.yearGrade, Modifier.width(38.dp))
    }
}

@Composable
private fun FinalGradeCell(value: Int?, modifier: Modifier) {
    Text(
        value?.toString() ?: "—",
        style = MaterialTheme.typography.bodyMedium,
        color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

private val quarterPeriods = listOf(
    Period.FIRST_QUARTER,
    Period.SECOND_QUARTER,
    Period.THIRD_QUARTER,
    Period.FOURTH_QUARTER,
)
