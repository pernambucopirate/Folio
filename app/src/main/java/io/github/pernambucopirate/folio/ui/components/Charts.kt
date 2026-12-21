@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.ChartBar
import io.github.pernambucopirate.folio.data.Fmt
import io.github.pernambucopirate.folio.data.HeatCell
import java.time.DayOfWeek
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

private fun niceCeil(v: Int): Int {
    if (v <= 10) return 10
    val mag = 10.0.pow(floor(log10(v.toDouble())))
    for (m in listOf(1.0, 2.0, 4.0, 5.0, 10.0)) {
        val c = m * mag
        if (c >= v) return c.toInt()
    }
    return (10 * mag).toInt()
}

/** Gráfico de barras de uma série (páginas), com linha de meta opcional e leitura ao tocar. */
@Composable
fun BarChart(
    bars: List<ChartBar>,
    modifier: Modifier = Modifier,
    goal: Int? = null,
    height: Dp = 170.dp,
    emptyHint: String = tr("Toque numa barra para ver os detalhes"),
) {
    var selected by remember(bars) { mutableStateOf<Int?>(null) }
    val cs = MaterialTheme.colorScheme
    val barColor = cs.primary
    val stubColor = cs.surfaceVariant
    val gridColor = cs.outlineVariant
    val goalColor = cs.secondary
    val selectedRing = cs.onSurface
    val maxVal = maxOf(bars.maxOfOrNull { it.value } ?: 0, goal ?: 0, 1)
    val top = niceCeil(maxVal)
    val yLabelWidth = 36.dp
    val inset = 8.dp

    Column(modifier) {
        val sel = selected?.let { bars.getOrNull(it) }
        Text(
            sel?.detail?.replaceFirstChar { it.uppercase() } ?: emptyHint,
            style = MaterialTheme.typography.labelLarge,
            color = if (sel != null) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            Column(
                Modifier
                    .width(yLabelWidth)
                    .fillMaxHeight()
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(Fmt.number(top), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text(Fmt.number(top / 2), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Text("0", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(bars) {
                        detectTapGestures { o ->
                            if (bars.isEmpty()) return@detectTapGestures
                            val slot = size.width / bars.size.toFloat()
                            val i = (o.x / slot).toInt().coerceIn(0, bars.lastIndex)
                            selected = if (selected == i || bars[i].isFuture) null else i
                        }
                    }
            ) {
                val n = bars.size
                if (n == 0) return@Canvas
                val plotTop = inset.toPx()
                val plotBottom = size.height - inset.toPx()
                val plotH = plotBottom - plotTop
                // Grade discreta
                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = plotBottom - plotH * f
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }
                val slot = size.width / n
                val gap = 2.dp.toPx()
                val barW = minOf(slot - gap, 30.dp.toPx()).coerceAtLeast(1f)
                val r = minOf(4.dp.toPx(), barW / 2f)
                bars.forEachIndexed { i, b ->
                    if (b.isFuture) return@forEachIndexed
                    val x = i * slot + (slot - barW) / 2f
                    if (b.value <= 0) {
                        drawRect(stubColor, Offset(x, plotBottom - 2.dp.toPx()), Size(barW, 2.dp.toPx()))
                    } else {
                        val h = (b.value.toFloat() / top * plotH).coerceAtLeast(3.dp.toPx())
                        val color = if (selected != null && selected != i) barColor.copy(alpha = 0.35f) else barColor
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = x, top = plotBottom - h, right = x + barW, bottom = plotBottom,
                                    topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
                                    bottomRightCornerRadius = CornerRadius.Zero, bottomLeftCornerRadius = CornerRadius.Zero,
                                )
                            )
                        }
                        drawPath(path, color)
                        if (selected == i) {
                            drawPath(path, selectedRing.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx()))
                        }
                    }
                }
                if (goal != null && goal > 0) {
                    val y = plotBottom - plotH * (goal.toFloat() / top)
                    drawLine(
                        goalColor, Offset(0f, y), Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = yLabelWidth, top = 4.dp)
        ) {
            bars.forEach { b ->
                Text(
                    b.label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (b.isCurrent) cs.primary else cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
            }
        }
        if (goal != null && goal > 0) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .width(16.dp)
                        .height(2.dp)
                        .background(goalColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(tr("Meta diária: {0}", Fmt.pages(goal)), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

/** Calendário de leitura (mapa de calor), uma coluna por semana. */
@Composable
fun ReadingHeatmap(cells: List<HeatCell>, weeks: Int, modifier: Modifier = Modifier) {
    var selected by remember(cells) { mutableStateOf<HeatCell?>(null) }
    val cs = MaterialTheme.colorScheme
    val levels = listOf(
        cs.surfaceVariant,
        cs.primary.copy(alpha = 0.28f),
        cs.primary.copy(alpha = 0.50f),
        cs.primary.copy(alpha = 0.75f),
        cs.primary,
    )
    val ring = cs.onSurface
    val frozenColor = io.github.pernambucopirate.folio.ui.theme.Accent.diamond.copy(alpha = 0.7f)

    Column(modifier) {
        val sel = selected
        Text(
            if (sel == null) tr("Toque num dia para ver os detalhes")
            else buildString {
                append(Fmt.weekdayLong(sel.date.dayOfWeek).replaceFirstChar { it.uppercase() })
                append(", ").append(Fmt.dayMonth(sel.date)).append(" · ").append(Fmt.pages(sel.pages))
                if (sel.minutes > 0) append(" · ").append(Fmt.minutes(sel.minutes))
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (sel != null) cs.onSurface else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelW = 28.dp
            val gap = 3.dp
            val cell = ((maxWidth - labelW) - gap * (weeks - 1)) / weeks
            val pitch = cell + gap
            Column {
                // Meses
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                ) {
                    var lastLabelCol = -10
                    for (w in 0 until weeks) {
                        val week = cells.subList(w * 7, minOf(w * 7 + 7, cells.size))
                        val firstOfMonth = week.firstOrNull { it.date.dayOfMonth == 1 }
                        val labelDate = when {
                            w == 0 -> week.firstOrNull()?.date
                            firstOfMonth != null -> firstOfMonth.date
                            else -> null
                        }
                        if (labelDate != null && w - lastLabelCol >= 3) {
                            lastLabelCol = w
                            Text(
                                Fmt.monthShort(labelDate.month),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.offset(x = labelW + pitch * w),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                Row {
                    Column(Modifier.width(labelW)) {
                        for (r in 0 until 7) {
                            Box(Modifier.height(pitch), contentAlignment = Alignment.CenterStart) {
                                if (r == 1 || r == 3 || r == 5) {
                                    Text(
                                        Fmt.weekdayShort(DayOfWeek.of(r)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    Canvas(
                        Modifier
                            .size(width = pitch * weeks - gap, height = pitch * 7 - gap)
                            .pointerInput(cells) {
                                detectTapGestures { o ->
                                    val p = pitch.toPx()
                                    val c = (o.x / p).toInt()
                                    val r = (o.y / p).toInt()
                                    val hit = cells.getOrNull(c * 7 + r)
                                    selected = if (hit == null || hit.future || hit == selected) null else hit
                                }
                            }
                    ) {
                        val p = pitch.toPx()
                        val c = cell.toPx()
                        val radius = CornerRadius(3.dp.toPx())
                        cells.forEachIndexed { i, hc ->
                            if (hc.future) return@forEachIndexed
                            val tl = Offset((i / 7) * p, (i % 7) * p)
                            val fill = if (hc.frozen && hc.level == 0) frozenColor else levels[hc.level.coerceIn(0, 4)]
                            drawRoundRect(fill, topLeft = tl, size = Size(c, c), cornerRadius = radius)
                            if (hc == selected) {
                                drawRoundRect(ring, topLeft = tl, size = Size(c, c), cornerRadius = radius, style = Stroke(1.5.dp.toPx()))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(tr("menos"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    levels.forEach { color ->
                        Box(
                            Modifier
                                .padding(horizontal = 2.dp)
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(tr("mais"), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

/** Barras horizontais rotuladas (gêneros, notas). Uma única cor: é magnitude, não identidade. */
@Composable
fun HorizontalBars(
    items: List<Pair<String, Int>>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    labelWidth: Dp = 110.dp,
) {
    val max = (items.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (label, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    modifier = Modifier.width(labelWidth),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(Modifier.weight(1f)) {
                    PillProgress(
                        progress = value.toFloat() / max,
                        modifier = Modifier.fillMaxWidth(),
                        height = 10.dp,
                        color = color,
                    )
                }
                Text(
                    Fmt.number(value),
                    modifier = Modifier.width(40.dp),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
