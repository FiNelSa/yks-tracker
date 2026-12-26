package com.example.yks.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Totals of the last [weeks] weeks, oldest first, keyed by their Monday. The last one is the current week. */
fun weeklyTotals(perDay: Map<LocalDate, Long>, today: LocalDate, weeks: Int = 8): List<Pair<LocalDate, Long>> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (weeks - 1 downTo 0).map { back ->
        val start = monday.minusWeeks(back.toLong())
        start to (0L..6L).sumOf { perDay[start.plusDays(it)] ?: 0L }
    }
}

/** One mark. [axis] is its short date, [name] says what it is when tapped, [text] is its value as shown. */
data class ChartPoint(val axis: String, val name: String, val value: Double, val text: String)

/**
 * Small chart of one series, oldest point first: bars from zero, or a line scaled to its own range.
 * The latest and the best value are labelled; tapping a mark names it below the chart.
 */
@Composable
fun MiniChart(title: String, points: List<ChartPoint>, bars: Boolean, modifier: Modifier = Modifier) {
    val look = LocalLook.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = look.text)
    var picked by remember(points) { mutableStateOf<Int?>(null) }
    val latest = points.lastIndex
    val best = points.indices.last { i -> points.all { it.value <= points[i].value } }
    val focus = picked ?: latest
    val spoken = "$title. ${tr("Latest")}: ${points[latest].text}. ${tr("Best")}: ${points[best].text}."

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(92.dp).semantics { contentDescription = spoken }.pointerInput(points) {
                detectTapGestures { tap ->
                    val i = (tap.x / (size.width / points.size.toFloat())).toInt().coerceIn(points.indices)
                    picked = i.takeIf { it != picked }
                }
            }
        ) {
            val slot = size.width / points.size
            val top = 22.dp.toPx()
            val bottom = size.height - (if (bars) 1.dp else 6.dp).toPx()
            val low = if (bars) 0.0 else points.minOf { it.value }
            val span = (points.maxOf { it.value } - low).takeIf { it > 0 } ?: 1.0
            val marks = points.mapIndexed { i, p ->
                Offset(slot * (i + 0.5f), bottom - ((p.value - low) / span).toFloat() * (bottom - top))
            }
            drawLine(look.separator, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            if (bars) drawBars(marks, minOf(slot - 2.dp.toPx(), 24.dp.toPx()), bottom, look, focus)
            else drawTrend(marks, look, focus)

            // Focused value first; the best one only where it doesn't run into it.
            var taken: Rect? = null
            listOf(focus, best).distinct().filter { points[it].value > 0 || !bars }.forEach { i ->
                val text = measurer.measure(points[i].text, labelStyle, maxLines = 1)
                val x = (marks[i].x - text.size.width / 2f).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
                val y = (marks[i].y - text.size.height - 7.dp.toPx()).coerceAtLeast(0f)
                val box = Rect(x, y, x + text.size.width, y + text.size.height)
                if (taken?.inflate(4.dp.toPx())?.overlaps(box) != true) drawText(text, topLeft = box.topLeft)
                taken = box
            }
        }
        val caption = MaterialTheme.typography.labelSmall
        val point = picked?.let { points[it] }
        if (point != null) Text("${point.name}: ${point.text}", style = caption, color = look.text)
        else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(points.first().axis, style = caption, color = look.label2)
            Text(points.last().axis, style = caption, color = look.label2)
        }
    }
}

private fun DrawScope.drawBars(marks: List<Offset>, width: Float, bottom: Float, look: Look, focus: Int) {
    val corner = CornerRadius(4.dp.toPx())
    marks.forEachIndexed { i, m ->
        if (m.y >= bottom) return@forEachIndexed
        val bar = Path().apply {
            addRoundRect(RoundRect(Rect(m.x - width / 2, m.y, m.x + width / 2, bottom), topLeft = corner, topRight = corner))
        }
        drawPath(bar, if (i == focus) look.accent else look.accent.copy(alpha = 0.45f))
    }
}

private fun DrawScope.drawTrend(marks: List<Offset>, look: Look, focus: Int) {
    val line = Path().apply { marks.forEachIndexed { i, m -> if (i == 0) moveTo(m.x, m.y) else lineTo(m.x, m.y) } }
    drawPath(line, look.accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    marks.forEachIndexed { i, m ->
        val r = (if (i == focus) 5.dp else 4.dp).toPx()
        drawCircle(look.solid, r + 2.dp.toPx(), m)
        drawCircle(look.accent, r, m)
    }
}
