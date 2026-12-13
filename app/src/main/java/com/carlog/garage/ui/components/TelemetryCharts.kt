package com.carlog.garage.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.carlog.garage.domain.analytics.CategorySpendSummary
import com.carlog.garage.domain.analytics.EfficiencyDataPoint
import com.carlog.garage.domain.analytics.MonthlySpendPoint
import com.carlog.garage.domain.model.DistanceUnit
import com.carlog.garage.domain.model.FuelUnit
import com.carlog.garage.ui.theme.CarLogThemeExtras
import com.carlog.garage.ui.theme.TelemetryTextStyles
import com.carlog.garage.ui.util.Formatters

@Composable
fun EfficiencyTrendChartCard(
    points: List<EfficiencyDataPoint>,
    averageEfficiency: Double?,
    bestEfficiency: Double?,
    worstEfficiency: Double?,
    distanceUnit: DistanceUnit,
    fuelUnit: FuelUnit,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = CarLogThemeExtras.colors.chartGridLine
    val avgColor = CarLogThemeExtras.colors.positiveAccent
    val surfaceColor = MaterialTheme.colorScheme.surface
    val unitLabel = Formatters.efficiencyUnit(distanceUnit, fuelUnit)

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Efficiency Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Full-tank mileage ($unitLabel)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (averageEfficiency != null) {
                    Surface(
                        color = CarLogThemeExtras.colors.positiveContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Avg ${Formatters.efficiencyShort(averageEfficiency)} $unitLabel",
                            style = TelemetryTextStyles.CompactBadge,
                            color = CarLogThemeExtras.colors.onPositiveContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (points.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Log at least 3 full-tank fill-ups to plot your mileage curve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                val minVal = (points.minOf { it.efficiency } - 1.2).coerceAtLeast(0.0)
                val maxVal = points.maxOf { it.efficiency } + 1.2
                val range = (maxVal - minVal).coerceAtLeast(1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                ) {
                    val leftPad = 8.dp.toPx()
                    val rightPad = 8.dp.toPx()
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Subtle horizontal grid lines
                    val gridSteps = 3
                    for (i in 0..gridSteps) {
                        val y = topPad + chartH * (i.toFloat() / gridSteps.toFloat())
                        drawLine(
                            color = gridColor,
                            start = Offset(leftPad, y),
                            end = Offset(leftPad + chartW, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Average dashed benchmark line
                    if (averageEfficiency != null) {
                        val avgRatio = ((averageEfficiency - minVal) / range).toFloat().coerceIn(0f, 1f)
                        val avgY = topPad + chartH * (1f - avgRatio)
                        drawLine(
                            color = avgColor.copy(alpha = 0.65f),
                            start = Offset(leftPad, avgY),
                            end = Offset(leftPad + chartW, avgY),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    }

                    val stepX = chartW / (points.size - 1).coerceAtLeast(1)
                    val coords = points.mapIndexed { idx, pt ->
                        val x = leftPad + stepX * idx
                        val ratio = ((pt.efficiency - minVal) / range).toFloat().coerceIn(0f, 1f)
                        val y = topPad + chartH * (1f - ratio)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        coords.forEachIndexed { index, offset ->
                            if (index == 0) moveTo(offset.x, offset.y)
                            else {
                                val prev = coords[index - 1]
                                val controlX = (prev.x + offset.x) / 2f
                                cubicTo(controlX, prev.y, controlX, offset.y, offset.x, offset.y)
                            }
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, topPad + chartH)
                        lineTo(coords.first().x, topPad + chartH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = 0.24f),
                                lineColor.copy(alpha = 0.01f)
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    coords.forEach { pt ->
                        drawCircle(
                            color = surfaceColor,
                            radius = 5.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = lineColor,
                            radius = 3.2.dp.toPx(),
                            center = pt
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = points.first().label,
                        style = TelemetryTextStyles.CompactBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (bestEfficiency != null && worstEfficiency != null) {
                        Text(
                            text = "Low ${Formatters.efficiencyShort(worstEfficiency)} • Peak ${Formatters.efficiencyShort(bestEfficiency)}",
                            style = TelemetryTextStyles.CompactBadge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = points.last().label,
                        style = TelemetryTextStyles.CompactBadge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlySpendChartCard(
    months: List<MonthlySpendPoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val fuelColor = CarLogThemeExtras.colors.fuelAccent
    val expenseColor = MaterialTheme.colorScheme.primary
    val gridColor = CarLogThemeExtras.colors.chartGridLine

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Monthly Spend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Fuel vs. general vehicle costs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChartLegendDot(color = fuelColor, label = "Fuel")
                    ChartLegendDot(color = expenseColor, label = "Other")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (months.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Monthly spend bars appear as soon as you record fuel or expenses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                val maxTotal = months.maxOf { it.totalCost }.coerceAtLeast(1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                ) {
                    val topPad = 8.dp.toPx()
                    val bottomPad = 4.dp.toPx()
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    for (i in 0..2) {
                        val y = topPad + chartH * (i / 2f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val slotWidth = size.width / months.size
                    val barWidth = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
                    val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                    months.forEachIndexed { idx, month ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val left = centerX - barWidth / 2f
                        val fuelH = ((month.fuelCost / maxTotal) * chartH).toFloat()
                        val expH = ((month.expenseCost / maxTotal) * chartH).toFloat()

                        val fuelTop = topPad + chartH - fuelH
                        if (fuelH > 0f) {
                            drawRoundRect(
                                color = fuelColor,
                                topLeft = Offset(left, fuelTop),
                                size = Size(barWidth, fuelH),
                                cornerRadius = corner
                            )
                        }
                        if (expH > 0f) {
                            val expTop = (fuelTop - expH - 2.dp.toPx()).coerceAtLeast(topPad)
                            val clampedH = (fuelTop - 2.dp.toPx() - expTop).coerceAtLeast(2.dp.toPx())
                            drawRoundRect(
                                color = expenseColor,
                                topLeft = Offset(left, expTop),
                                size = Size(barWidth, clampedH),
                                cornerRadius = corner
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    months.forEach { month ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = month.monthLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.compactCurrency(month.totalCost, currencySymbol),
                                style = TelemetryTextStyles.CompactBadge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseCategoryBreakdownCard(
    categories: List<CategorySpendSummary>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val palette = CarLogThemeExtras.colors.categoryPalette

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Spend by Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                categories.forEachIndexed { index, summary ->
                    val weight = summary.shareFraction.coerceAtLeast(0.03f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxSize()
                            .background(palette[index % palette.size])
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEachIndexed { index, summary ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(palette[index % palette.size])
                        )
                        Text(
                            text = "${summary.category} ${Formatters.currency(summary.totalAmount, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
