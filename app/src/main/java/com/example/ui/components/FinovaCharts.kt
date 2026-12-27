package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.CurrencyHelper
import com.example.ui.theme.*
import kotlin.math.max

/**
 * Video-inspired interactive rounded capsule bar chart for the Terracotta / Forest Green performance card.
 * Inactive bars render in translucent cream; tapping any bar pops it in solid crisp white with its value at top.
 */
@Composable
fun InteractivePerformanceBarChart(
    series: List<Triple<String, Double, Double>>,
    currency: String,
    hideBalances: Boolean,
    showExpenses: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (series.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            Text("—", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.titleLarge)
        }
        return
    }
    var selectedIdx by remember(series, showExpenses) {
        mutableIntStateOf(
            series.indices.maxByOrNull { if (showExpenses) series[it].third else series[it].second } ?: series.lastIndex
        )
    }
    val values = remember(series, showExpenses) {
        series.map { if (showExpenses) it.third else it.second }
    }
    val maxVal = remember(values) { max(1.0, values.maxOrNull() ?: 1.0) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(166.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            series.forEachIndexed { idx, (label, _, _) ->
                val v = values[idx]
                val fractionTarget = (v / maxVal).toFloat().coerceIn(0.18f, 1.0f)
                val animatedFraction by animateFloatAsState(
                    targetValue = fractionTarget,
                    animationSpec = tween(420),
                    label = "perfBar$idx"
                )
                val selected = idx == selectedIdx
                val barColor = if (selected) FinovaWhite else FinovaWhite.copy(alpha = 0.24f)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedIdx = idx },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .fillMaxHeight(animatedFraction)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
                            .background(barColor),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (selected) {
                            Text(
                                text = CurrencyHelper.formatCompact(v, currency, hideBalances)
                                    .replace("RD$", "")
                                    .replace("$", "")
                                    .trim(),
                                color = FinovaTerracottaDeep,
                                style = MoneyTextStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = label,
                        color = if (selected) FinovaWhite else FinovaWhite.copy(alpha = 0.65f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val activeTriple = series.getOrNull(selectedIdx)
        if (activeTriple != null) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = Color.White.copy(alpha = 0.16f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeTriple.first,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ing: ${CurrencyHelper.formatCompact(activeTriple.second, currency, hideBalances)}",
                        style = MoneyTextStyle.copy(fontSize = 11.sp),
                        color = FinovaSage
                    )
                    Text(
                        text = "Gas: ${CurrencyHelper.formatCompact(activeTriple.third, currency, hideBalances)}",
                        style = MoneyTextStyle.copy(fontSize = 11.sp),
                        color = Color(0xFFFFD8C8)
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseBarChart(
    series: List<Triple<String, Double, Double>>,
    currency: String,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val positiveColor = FinovaColors.current.positive
    val negativeColor = FinovaColors.current.negative
    val chartStyle = FinovaDesign.current.config.chartStyle
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val animProgress by animateFloatAsState(targetValue = 1f, animationSpec = tween(650), label = "barAnim")
    val maxVal = remember(series) {
        max(1.0, series.maxOfOrNull { max(it.second, it.third) } ?: 1.0)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(172.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height - 8.dp.toPx()
                val w = size.width
                if (chartStyle != "MINIMAL") {
                    for (i in 0..3) {
                        val y = (h / 3f) * i + 4.dp.toPx()
                        drawLine(
                            color = gridColor.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                if (series.isEmpty()) return@Canvas
                val slotW = w / series.size.toFloat()
                val barW = (slotW * if (chartStyle == "MINIMAL") 0.20f else 0.30f).coerceIn(7.dp.toPx(), 20.dp.toPx())
                val gap = 5.dp.toPx()
                val corner = 99.dp.toPx()

                series.forEachIndexed { idx, (_, income, expense) ->
                    val centerX = slotW * idx + slotW / 2f
                    val incH = ((income / maxVal).toFloat() * h * animProgress).coerceAtLeast(6.dp.toPx())
                    val expH = ((expense / maxVal).toFloat() * h * animProgress).coerceAtLeast(6.dp.toPx())
                    val incTop = h - incH + 4.dp.toPx()
                    val expTop = h - expH + 4.dp.toPx()

                    if (chartStyle == "GRADIENT") {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(positiveColor, positiveColor.copy(alpha = 0.45f)),
                                startY = incTop,
                                endY = h + 4.dp.toPx()
                            ),
                            topLeft = Offset(centerX - barW - gap / 2f, incTop),
                            size = Size(barW, incH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(negativeColor, negativeColor.copy(alpha = 0.45f)),
                                startY = expTop,
                                endY = h + 4.dp.toPx()
                            ),
                            topLeft = Offset(centerX + gap / 2f, expTop),
                            size = Size(barW, expH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    } else {
                        drawRoundRect(
                            color = positiveColor,
                            topLeft = Offset(centerX - barW - gap / 2f, incTop),
                            size = Size(barW, incH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                        drawRoundRect(
                            color = negativeColor,
                            topLeft = Offset(centerX + gap / 2f, expTop),
                            size = Size(barW, expH),
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            series.forEach { (label, _, _) ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = positiveColor, label = CurrencyHelper.formatCompact(series.lastOrNull()?.second ?: 0.0, currency, hideBalances))
            LegendDot(color = negativeColor, label = CurrencyHelper.formatCompact(series.lastOrNull()?.third ?: 0.0, currency, hideBalances))
        }
    }
}

@Composable
fun CategoryDonutChart(
    categories: List<Pair<String, Double>>,
    currency: String,
    hideBalances: Boolean,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val design = FinovaDesign.current
    val chartStyle = design.config.chartStyle
    val total = remember(categories) { categories.sumOf { it.second }.coerceAtLeast(0.0) }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val palette = remember(design.accent) { listOf(design.accent) + ChartPalette.drop(1) }
    val anim by animateFloatAsState(targetValue = 1f, animationSpec = tween(750), label = "donutAnim")

    if (categories.isEmpty() || total <= 0.0) {
        Box(modifier = modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            Text("—", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(138.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val strokeWidth = if (chartStyle == "MINIMAL") 11.dp.toPx() else 20.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                var startAngle = -90f
                categories.take(6).forEachIndexed { idx, (_, amt) ->
                    val sweep = ((amt / total).toFloat() * 360f) * anim
                    val color = palette[idx % palette.size]
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 3.5f).coerceAtLeast(1f),
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    startAngle += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = CurrencyHelper.formatCompact(total, currency, hideBalances),
                    style = MoneyTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.take(5).forEachIndexed { idx, (name, amt) ->
                val pct = ((amt / total) * 100.0).toInt()
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).background(palette[idx % palette.size], CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$pct%",
                        style = MoneyTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun TrendLineChart(
    points: List<Pair<String, Double>>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val chartStyle = FinovaDesign.current.config.chartStyle
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val anim by animateFloatAsState(targetValue = 1f, animationSpec = tween(700), label = "lineAnim")

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(138.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (points.size < 2) return@Canvas
                val minVal = points.minOf { it.second }
                val maxVal = points.maxOf { it.second }
                val range = (maxVal - minVal).takeIf { it > 0.01 } ?: 1.0
                val padTop = 10.dp.toPx()
                val padBottom = 10.dp.toPx()
                val usableH = size.height - padTop - padBottom
                val stepX = size.width / (points.size - 1).coerceAtLeast(1)

                if (chartStyle != "MINIMAL") {
                    for (i in 0..2) {
                        val y = padTop + (usableH / 2f) * i
                        drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    }
                }

                val coords = points.mapIndexed { idx, (_, value) ->
                    val x = idx * stepX
                    val norm = ((value - minVal) / range).toFloat()
                    Offset(x, padTop + usableH * (1f - norm * anim))
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val c1 = Offset((coords[i].x + coords[i + 1].x) / 2f, coords[i].y)
                        val c2 = Offset((coords[i].x + coords[i + 1].x) / 2f, coords[i + 1].y)
                        cubicTo(c1.x, c1.y, c2.x, c2.y, coords[i + 1].x, coords[i + 1].y)
                    }
                }
                if (chartStyle != "MINIMAL") {
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, size.height)
                        lineTo(coords.first().x, size.height)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = if (chartStyle == "GRADIENT") 0.30f else 0.14f), Color.Transparent)
                        )
                    )
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                coords.forEachIndexed { idx, pt ->
                    if (idx == coords.lastIndex || idx == 0) {
                        drawCircle(color = FinovaWhite, radius = 6.dp.toPx(), center = pt)
                        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { (label, _) ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun DebtAllocationRing(
    percentage: Double,
    label: String,
    modifier: Modifier = Modifier
) {
    val clamped = percentage.coerceIn(0.0, 100.0).toFloat()
    val ringColor = when {
        clamped >= 40f -> FinovaColors.current.negative
        clamped >= 25f -> FinovaColors.current.warning
        else -> FinovaColors.current.positive
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val anim by animateFloatAsState(targetValue = clamped, animationSpec = tween(700), label = "debtRing")

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(94.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val stroke = 11.dp.toPx()
                drawArc(trackColor, 0f, 360f, false, style = Stroke(stroke))
                drawArc(ringColor, -90f, (anim / 100f) * 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            Text(
                text = "${anim.toInt()}%",
                style = MoneyTextStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = ringColor
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MultiLineDebtChart(
    avalancheCurve: List<Double>,
    snowballCurve: List<Double>,
    modifier: Modifier = Modifier
) {
    val avalancheColor = FinovaColors.current.positive
    val snowballColor = FinovaColors.current.negative
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(145.dp)) {
            val maxVal = max(1.0, max(avalancheCurve.maxOrNull() ?: 1.0, snowballCurve.maxOrNull() ?: 1.0))
            for (i in 0..2) {
                val y = (size.height / 2f) * i
                drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            fun drawCurve(values: List<Double>, color: Color, strokeWidth: Float) {
                if (values.size < 2) return
                val step = size.width / (values.size - 1).coerceAtLeast(1)
                val path = Path().apply {
                    values.forEachIndexed { i, v ->
                        val x = i * step
                        val y = size.height - ((v / maxVal).toFloat() * (size.height - 12.dp.toPx())) - 6.dp.toPx()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(path, color = color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawCurve(snowballCurve, snowballColor, 2.4.dp.toPx())
            drawCurve(avalancheCurve, avalancheColor, 3.0.dp.toPx())
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(avalancheColor, "Avalancha")
            LegendDot(snowballColor, "Bola de Nieve")
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
