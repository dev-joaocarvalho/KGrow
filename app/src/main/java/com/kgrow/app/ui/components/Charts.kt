package com.kgrow.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class ChartPoint(val x: Long, val y: Double, val label: String)

/** Grafico de linha com area, toque para inspecionar pontos. */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    valueFormatter: (Double) -> String = { it.toString() },
) {
    if (points.isEmpty()) return
    val grid = MaterialTheme.colorScheme.outlineVariant
    val bg = MaterialTheme.colorScheme.surfaceContainer
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val anim = remember(points) { Animatable(0f) }
    LaunchedEffect(points) { anim.animateTo(1f, tween(700)) }

    val minY = points.minOf { it.y }
    val maxY = points.maxOf { it.y }
    val range = (maxY - minY).takeIf { it > 0 } ?: (maxY.coerceAtLeast(1.0) * 0.2)
    val lo = minY - range * 0.15
    val hi = maxY + range * 0.15

    Column(modifier) {
        val sel = points.getOrNull(selected)
        if (sel != null) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(valueFormatter(sel.y), style = MaterialTheme.typography.headlineSmall, color = color)
                Spacer(Modifier.width(8.dp))
                Text(sel.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(points) {
                    fun pick(x: Float) {
                        if (points.size == 1) { selected = 0; return }
                        val step = size.width / (points.size - 1).toFloat()
                        selected = (x / step).let { kotlin.math.round(it).toInt() }.coerceIn(0, points.lastIndex)
                    }
                    detectTapGestures { pick(it.x) }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures { change, _ ->
                        val step = if (points.size > 1) size.width / (points.size - 1).toFloat() else 1f
                        selected = kotlin.math.round(change.position.x / step).toInt().coerceIn(0, points.lastIndex)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..3) {
                val y = h * i / 3f
                drawLine(grid, Offset(0f, y), Offset(w, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            fun px(i: Int) = if (points.size == 1) w / 2 else w * i / (points.size - 1).toFloat()
            fun py(v: Double) = (h - ((v - lo) / (hi - lo) * h)).toFloat()
            val visible = (points.size * anim.value).toInt().coerceAtLeast(1)
            val line = Path()
            val area = Path()
            for (i in 0 until visible) {
                val x = px(i); val y = py(points[i].y)
                if (i == 0) { line.moveTo(x, y); area.moveTo(x, h); area.lineTo(x, y) }
                else {
                    val xp = px(i - 1); val yp = py(points[i - 1].y)
                    val cx = (xp + x) / 2
                    line.cubicTo(cx, yp, cx, y, x, y)
                    area.cubicTo(cx, yp, cx, y, x, y)
                }
            }
            area.lineTo(px(visible - 1), h); area.close()
            drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
            drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            if (selected in 0 until visible) {
                val x = px(selected); val y = py(points[selected].y)
                drawLine(color.copy(alpha = 0.4f), Offset(x, 0f), Offset(x, h), 1.5f)
                drawCircle(bg, 7.dp.toPx(), Offset(x, y))
                drawCircle(color, 5.dp.toPx(), Offset(x, y))
            }
        }
        if (points.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Barras verticais simples (ex.: treinos por semana). */
@Composable
fun BarChart(
    values: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    height: Dp = 120.dp,
    highlightLast: Boolean = true,
    goal: Double? = null,
) {
    val color = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.surfaceContainerHighest
    val goalColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxV = (values.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(goal ?: 0.0).coerceAtLeast(1.0)
    val anim = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { anim.animateTo(1f, tween(600)) }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.56f
            values.forEachIndexed { i, (_, v) ->
                val bh = (v / maxV * size.height * anim.value).toFloat()
                val x = slot * i + (slot - barW) / 2
                drawRoundRect(dim, Offset(x, 0f), Size(barW, size.height), CornerRadius(barW / 3))
                if (bh > 0) drawRoundRect(
                    if (!highlightLast || i == values.lastIndex) color else color.copy(alpha = 0.55f),
                    Offset(x, size.height - bh), Size(barW, bh), CornerRadius(barW / 3),
                )
            }
            if (goal != null && goal > 0) {
                val y = (size.height - goal / maxV * size.height).toFloat()
                drawLine(goalColor, Offset(0f, y), Offset(size.width, y), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            values.forEach { (label, _) ->
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** Barras horizontais para distribuicao por grupo muscular. */
@Composable
fun HorizontalBars(values: List<Pair<String, Double>>, modifier: Modifier = Modifier, format: (Double) -> String) {
    val maxV = values.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    val anim = remember(values) { Animatable(0f) }
    LaunchedEffect(values) { anim.animateTo(1f, tween(600)) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        values.forEach { (label, v) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(
                    Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth((v / maxV * anim.value).toFloat().coerceIn(0.02f, 1f))
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), MaterialTheme.colorScheme.primary))),
                    )
                }
                Text(format(v), Modifier.width(44.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

/** Anel de progresso (meta semanal). */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, stroke: Dp = 10.dp, content: @Composable BoxScope.() -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val anim = remember { Animatable(0f) }
    LaunchedEffect(progress) { anim.animateTo(progress.coerceIn(0f, 1f), tween(800)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val d = size.minDimension - s
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * anim.value, false, tl, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Mapa de calor estilo calendario (ultimas semanas). */
@Composable
fun ActivityHeatmap(days: List<Pair<java.time.LocalDate, Int>>, columns: Int, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height((7 * 16).dp)) {
        val gap = 4.dp.toPx()
        val cell = ((size.width - gap * (columns - 1)) / columns).coerceAtMost((size.height - gap * 6) / 7)
        days.forEachIndexed { i, (_, count) ->
            val col = i / 7
            val row = i % 7
            val c = when {
                count <= 0 -> empty
                count == 1 -> color.copy(alpha = 0.7f)
                else -> color
            }
            drawRoundRect(c, Offset(col * (cell + gap), row * (cell + gap)), Size(cell, cell), CornerRadius(cell / 4))
        }
    }
}
