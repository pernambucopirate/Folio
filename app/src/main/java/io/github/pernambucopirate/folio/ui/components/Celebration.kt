@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.Achievements
import io.github.pernambucopirate.folio.data.Book
import io.github.pernambucopirate.folio.data.Celebration
import io.github.pernambucopirate.folio.data.Fmt
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.data.StatsEngine
import io.github.pernambucopirate.folio.ui.theme.Accent
import java.time.LocalDate
import kotlin.math.sin
import kotlin.random.Random

private data class Particle(
    val x: Float, val delay: Float, val speed: Float, val drift: Float,
    val size: Float, val color: Color, val rot: Float, val spin: Float,
)

@Composable
fun ConfettiOverlay(modifier: Modifier = Modifier) {
    val palette = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiary,
        Accent.gold, Accent.flame, Accent.diamond,
    )
    val particles = remember {
        List(90) {
            Particle(
                x = Random.nextFloat(),
                delay = Random.nextFloat() * 0.35f,
                speed = 0.7f + Random.nextFloat() * 0.6f,
                drift = Random.nextFloat() * 2f - 1f,
                size = 14f + Random.nextFloat() * 14f,
                color = palette[Random.nextInt(palette.size)],
                rot = Random.nextFloat() * 360f,
                spin = 360f + Random.nextFloat() * 720f,
            )
        }
    }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(3000, easing = LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val time = t.value
        particles.forEach { p ->
            val local = ((time - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val y = -40f + local * p.speed * size.height * 1.15f
            val x = p.x * size.width + sin(local * 8f + p.rot) * 50f * p.drift
            rotate(p.rot + local * p.spin, pivot = Offset(x, y)) {
                drawRect(
                    p.color.copy(alpha = (1f - local * 0.5f).coerceIn(0f, 1f)),
                    topLeft = Offset(x - p.size / 2f, y - p.size / 4f),
                    size = Size(p.size, p.size / 2f),
                )
            }
        }
    }
}

/** Mostra, uma de cada vez, as comemorações pendentes (livro concluído, conquista nova). */
@Composable
fun CelebrationHost(
    celebrations: List<Celebration>,
    data: LibraryData,
    onRate: (bookId: String, rating: Int) -> Unit,
    onDismiss: (Celebration) -> Unit,
) {
    val current = celebrations.firstOrNull() ?: return
    key(current) {
        val dismiss = { onDismiss(current) }
        BackHandler(onBack = dismiss)
        val scale = remember { Animatable(0.7f) }
        LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
            contentAlignment = Alignment.Center,
        ) {
            Card(
                modifier = Modifier
                    .padding(28.dp)
                    .widthIn(max = 420.dp)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                Column(
                    Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (current) {
                        is Celebration.AchievementUnlocked -> AchievementContent(current.id)
                        is Celebration.StreakSaved -> {
                            Text(tr("SEQUÊNCIA SALVA!"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(16.dp))
                            AchievementMedal(io.github.pernambucopirate.folio.data.AchIcon.SNOW, 4, unlocked = true, size = 96.dp)
                            Spacer(Modifier.height(16.dp))
                            Text(tr("{0} dias seguidos", current.streak), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (current.days == 1) tr("Você não leu em um dia, mas um congelamento ❄ manteve sua sequência viva.")
                                else tr("Você ficou {0} dias sem ler, mas {1} congelamentos ❄ mantiveram sua sequência viva.", current.days, current.days),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        is Celebration.BookFinished -> {
                            val book = data.book(current.bookId)
                            if (book != null) BookFinishedContent(book, data, onRate) else Text(tr("Livro concluído!"))
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text(tr("Continuar lendo")) }
                }
            }
            ConfettiOverlay()
        }
    }
}

@Composable
private fun AchievementContent(id: String) {
    val def = Achievements.def(id) ?: return
    Text(tr("NOVA CONQUISTA"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    Spacer(Modifier.height(16.dp))
    AchievementMedal(def.icon, def.tier, unlocked = true, size = 96.dp)
    Spacer(Modifier.height(16.dp))
    Text(def.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(def.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun BookFinishedContent(book: Book, data: LibraryData, onRate: (String, Int) -> Unit) {
    val engine = remember(data) { StatsEngine(data) }
    val year = LocalDate.now().year
    val doneThisYear = engine.finishesInRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
    val days = book.startedAt?.let { s ->
        book.finishedAt?.let { f -> (engine.dayOf(f) - engine.dayOf(s) + 1).toInt().coerceAtLeast(1) }
    }
    Text(tr("LIVRO CONCLUÍDO!"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
    Spacer(Modifier.height(16.dp))
    BookCover(book, Modifier.width(110.dp), corner = 10.dp)
    Spacer(Modifier.height(16.dp))
    Text(book.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, maxLines = 3)
    Spacer(Modifier.height(6.dp))
    val parts = buildList {
        add(Fmt.pages(book.totalPages))
        if (days != null) add(tr("em {0}", Fmt.days(days)))
    }
    Text(parts.joinToString(" "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    Text(
        tr("É o {0}º livro de {1} · meta: {2}", doneThisYear, year, data.settings.yearlyBookGoal),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    val plan = remember(data) {
        data.planResults.lastOrNull { it.bookId == book.id && book.finishedAt != null && it.finishedAt >= book.finishedAt!! - 60_000L }
    }
    if (plan != null) {
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (plan.onTime) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                when {
                    plan.onTime && plan.daysEarly > 0 -> tr("📅 Plano cumprido {0} antes do prazo!", Fmt.days(plan.daysEarly))
                    plan.onTime -> tr("📅 Plano cumprido bem no prazo!")
                    else -> tr("📅 Terminou {0} depois do previsto — mas terminou!", Fmt.days(-plan.daysEarly))
                } + if (plan.totalDays > 0) tr("\nMeta batida em {0} de {1}", plan.keptDays, Fmt.days(plan.totalDays)) else "",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(tr("Que nota você dá?"), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(6.dp))
    RatingBar(book.rating, onRate = { onRate(book.id, it) }, size = 36.dp)
}
