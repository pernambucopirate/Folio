@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.components.AchievementMedal
import io.github.pernambucopirate.folio.ui.components.PillProgress
import io.github.pernambucopirate.folio.ui.theme.Accent

private fun AchievementState.progressLabel(): String =
    if (def.icon == AchIcon.TIMER) tr("{0} de {1}", Fmt.minutes(current), Fmt.minutes(def.target))
    else tr("{0} de {1}", Fmt.number(current), Fmt.number(def.target))

@Composable
fun AchievementsScreen(data: LibraryData) {
    val engine = remember(data) { StatsEngine(data) }
    val states = remember(engine) { Achievements.states(engine) }
    val unlocked = remember(states) { states.filter { it.unlocked }.sortedByDescending { it.unlockedAt } }
    val locked = remember(states) { states.filter { !it.unlocked }.sortedByDescending { it.progress } }
    val level = remember(engine) { engine.level() }
    var selected by remember { mutableStateOf<AchievementState?>(null) }
    val cs = MaterialTheme.colorScheme

    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                Modifier
                    .statusBarsPadding()
                    .padding(top = 16.dp)
            ) {
                Text(tr("Conquistas"), style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(14.dp))
                // Cartão de nível
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(Brush.linearGradient(listOf(Color(0xFF3A2A12), Color(0xFF6B4A1A))))
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Accent.gold, Accent.flame))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("NÍVEL"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                                Text("${level.level}", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(level.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Spacer(Modifier.height(8.dp))
                            PillProgress(level.progress, Modifier.fillMaxWidth(), height = 8.dp, color = Accent.gold, track = Color.White.copy(alpha = 0.2f))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                level.nextLevelXp?.let { tr("{0} / {1} XP", Fmt.number(level.xp), Fmt.number(it)) } ?: tr("{0} XP · nível máximo", Fmt.number(level.xp)),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("XP: 1 por página · 100 por livro · 5 por dia de leitura · 1 por minuto de foco (2 no pesado)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("{0} de {1} desbloqueadas", unlocked.size, states.size), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                PillProgress(unlocked.size.toFloat() / states.size.coerceAtLeast(1), Modifier.fillMaxWidth(), height = 8.dp, color = cs.secondary)
            }
        }

        if (unlocked.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(tr("Desbloqueadas"), style = MaterialTheme.typography.titleLarge)
            }
            items(unlocked, key = { it.def.id }) { s -> AchievementCell(s) { selected = s } }
        }
        if (locked.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(tr("Próximas"), style = MaterialTheme.typography.titleLarge)
            }
            items(locked, key = { it.def.id }) { s -> AchievementCell(s) { selected = s } }
        }
    }

    selected?.let { s ->
        AlertDialog(
            onDismissRequest = { selected = null },
            icon = { AchievementMedal(s.def.icon, s.def.tier, s.unlocked, size = 72.dp) },
            title = { Text(s.def.title, textAlign = TextAlign.Center) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(s.def.description, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    if (s.unlocked) {
                        Text(tr("Desbloqueada em {0}", Fmt.date(s.unlockedAt!!)), style = MaterialTheme.typography.labelLarge, color = cs.primary)
                    } else {
                        PillProgress(s.progress, Modifier.fillMaxWidth(), height = 8.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(s.progressLabel(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(tr("Fechar")) } },
        )
    }
}

@Composable
private fun AchievementCell(s: AchievementState, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AchievementMedal(s.def.icon, s.def.tier, s.unlocked, size = 64.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            s.def.title,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (s.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        if (s.unlocked) {
            Text(Fmt.dayMonth(Fmt.localDate(s.unlockedAt!!)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            PillProgress(s.progress, Modifier.width(64.dp), height = 4.dp)
        }
    }
}
