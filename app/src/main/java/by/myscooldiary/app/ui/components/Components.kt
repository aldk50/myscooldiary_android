package by.myscooldiary.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import by.myscooldiary.app.R
import by.myscooldiary.app.domain.MarkKind
import by.myscooldiary.app.domain.MarkValue
import by.myscooldiary.app.domain.Period
import by.myscooldiary.app.util.DateParser
import java.util.Locale

@Composable
fun periodTitle(period: Period): String = stringResource(
    when (period) {
        Period.FIRST_QUARTER -> R.string.quarter_1
        Period.SECOND_QUARTER -> R.string.quarter_2
        Period.THIRD_QUARTER -> R.string.quarter_3
        Period.FOURTH_QUARTER -> R.string.quarter_4
        Period.EXAM -> R.string.exam
        Period.YEAR -> R.string.year
    },
)

@Composable
fun periodShortTitle(period: Period): String = stringResource(
    when (period) {
        Period.FIRST_QUARTER -> R.string.quarter_1_short
        Period.SECOND_QUARTER -> R.string.quarter_2_short
        Period.THIRD_QUARTER -> R.string.quarter_3_short
        Period.FOURTH_QUARTER -> R.string.quarter_4_short
        Period.EXAM -> R.string.exam_short
        Period.YEAR -> R.string.year
    },
)

/** Screen title with the class/student line underneath. */
@Composable
fun ScreenTitle(title: String, className: String?, studentName: String?) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        ClassStudentSubtitle(className, studentName)
    }
}

/** `7 "А" · Иванов Иван` shown under the screen title. */
@Composable
fun ClassStudentSubtitle(
    className: String?,
    studentName: String?,
    modifier: Modifier = Modifier,
) {
    val parts = listOfNotNull(
        className?.trim()?.takeIf { it.isNotEmpty() },
        studentName?.trim()?.takeIf { it.isNotEmpty() },
    )
    if (parts.isEmpty()) return
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier,
    )
}

@Composable
fun MarkBadge(mark: MarkValue, modifier: Modifier = Modifier) {
    // Numeric marks are always green, independent
    // of the selected accent color.
    val numericGreen = Color(0xFF2ECC71)
    val foreground: Color
    val background: Color
    val isAbsent = mark.kind == MarkKind.ABSENT ||
        (!mark.isNumeric && mark.display().equals("н", ignoreCase = true))
    if (mark.isNumeric) {
        // Low marks use the same red as an absence; the rest stay green.
        val lowMark = mark.numeric.any { it in 1..3 }
        val color = if (lowMark) Color(0xFFE74C3C) else numericGreen
        foreground = color
        background = color.copy(alpha = if (lowMark) 0.12f else 0.15f)
    } else {
        when {
            isAbsent -> {
                val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                foreground = if (darkTheme) Color(0xFFF5F5F5) else Color(0xFF1A1A1A)
                // Same subtle 15% tint as a numeric badge, but neutral gray.
                background = Color.Gray.copy(alpha = 0.15f)
            }
            mark.kind == MarkKind.PASS -> {
                foreground = Color(0xFF27AE60)
                background = foreground.copy(alpha = 0.15f)
            }
            mark.kind == MarkKind.EXEMPT -> {
                foreground = Color(0xFF3498DB)
                background = foreground.copy(alpha = 0.12f)
            }
            mark.kind == MarkKind.MASTERED -> {
                foreground = Color(0xFF9B59B6)
                background = foreground.copy(alpha = 0.12f)
            }
            else -> {
                foreground = MaterialTheme.colorScheme.onSurfaceVariant
                background = MaterialTheme.colorScheme.surfaceVariant
            }
        }
    }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 40.dp, minHeight = 36.dp)
            .background(background, RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = mark.display(),
            color = foreground,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LoadingState(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (iconPainter != null) {
            Icon(iconPainter, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun CachedBanner(updatedAt: Long?, modifier: Modifier = Modifier) {
    val text = if (updatedAt != null) {
        stringResource(
            R.string.cached_banner,
            DateParser.cachedAt(updatedAt, Locale.getDefault()),
        )
    } else {
        stringResource(R.string.cached_banner_no_date)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFFFF3CD))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 14.sp),
            color = Color(0xFF664D03),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** A right-aligned value row used by the analytics screens. */
@Composable
fun ValueRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = valueColor)
    }
}
