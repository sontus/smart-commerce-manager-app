package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ScmTheme

/**
 * Reusable SaaS data list item card with icon badge, primary/secondary text,
 * monospace trailing figure, optional status pill, and accessible touch target.
 */
@Composable
fun ScmDataListItem(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingValue: String? = null,
    statusLabel: String? = null,
    statusTone: StatusTone = StatusTone.NEUTRAL,
    onClick: (() -> Unit)? = null,
) {
    ScmSurfaceCard(
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (!trailingValue.isNullOrBlank()) {
                    Text(
                        text = trailingValue,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                if (!statusLabel.isNullOrBlank()) {
                    if (!trailingValue.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    ScmStatusChip(label = statusLabel, tone = statusTone)
                }
            }
            if (onClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

data class ScmTableRowData(
    val primaryCell: String,
    val secondaryCell: String,
    val valueCell: String,
    val tone: StatusTone = StatusTone.NEUTRAL,
)

/**
 * Clean Material 3 SaaS data table card for structured records and analytics summaries.
 */
@Composable
fun ScmDataTableCard(
    title: String,
    columnHeaders: Triple<String, String, String>,
    rows: List<ScmTableRowData>,
    modifier: Modifier = Modifier,
    badgeLabel: String? = null,
) {
    ScmSurfaceCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (!badgeLabel.isNullOrBlank()) {
                ScmStatusChip(label = badgeLabel, tone = StatusTone.WARNING)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = columnHeaders.first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.4f),
            )
            Text(
                text = columnHeaders.second,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = columnHeaders.third,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.primaryCell,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1.4f),
                )
                Text(
                    text = row.secondaryCell,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val valueColor = when (row.tone) {
                    StatusTone.SUCCESS -> ScmTheme.semanticColors.success
                    StatusTone.WARNING -> ScmTheme.semanticColors.warning
                    StatusTone.DANGER -> ScmTheme.semanticColors.danger
                    StatusTone.PRIMARY -> MaterialTheme.colorScheme.primary
                    StatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
                }
                Text(
                    text = row.valueCell,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = valueColor,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun ScmKpiRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ScmSpacing.sm),
    ) {
        ScmShimmerSkeleton(height = 104.dp, modifier = Modifier.weight(1f))
        ScmShimmerSkeleton(height = 104.dp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun ScmListSkeleton(
    itemCount: Int = 3,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ScmSpacing.sm),
    ) {
        repeat(itemCount) {
            ScmShimmerSkeleton(height = 68.dp)
        }
    }
}

@Composable
fun ScmErrorStateCard(
    title: String,
    description: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    ScmSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = ScmSpacing.lg,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ScmTheme.semanticColors.dangerContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = ScmTheme.semanticColors.danger,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(16.dp))
                ScmPrimaryButton(
                    text = stringResource(R.string.action_retry),
                    onClick = onRetry,
                    leadingIcon = Icons.Rounded.Refresh,
                )
            }
        }
    }
}

/**
 * Smooth Compose Canvas line & area trend chart for executive dashboards and reports.
 */
@Composable
fun ScmLineTrendChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    gridColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp),
    ) {
        if (points.size < 2) return@Canvas
        val maxVal = (points.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val minVal = (points.minOrNull() ?: 0f).coerceAtMost(0f)
        val range = (maxVal - minVal).coerceAtLeast(1f)

        // Subtle horizontal grid lines
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(
                color = gridColor.copy(alpha = 0.6f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f,
            )
        }

        val stepX = size.width / (points.size - 1)
        val offsets = points.mapIndexed { index, value ->
            val x = index * stepX
            val normalizedY = ((value - minVal) / range).coerceIn(0.05f, 0.95f)
            val y = size.height - (normalizedY * size.height)
            Offset(x, y)
        }

        val linePath = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            for (i in 1 until offsets.size) {
                val prev = offsets[i - 1]
                val curr = offsets[i]
                val controlX = (prev.x + curr.x) / 2f
                cubicTo(controlX, prev.y, controlX, curr.y, curr.x, curr.y)
            }
        }

        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(offsets.last().x, size.height)
            lineTo(offsets.first().x, size.height)
            close()
        }

        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.24f),
                    lineColor.copy(alpha = 0.02f),
                ),
            ),
        )

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round),
        )

        offsets.forEach { pt ->
            drawCircle(color = Color.White, radius = 7f, center = pt)
            drawCircle(color = lineColor, radius = 4.5f, center = pt)
        }
    }
}
