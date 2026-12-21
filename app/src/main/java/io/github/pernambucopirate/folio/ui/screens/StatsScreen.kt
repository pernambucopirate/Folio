@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.components.*
import io.github.pernambucopirate.folio.ui.theme.Accent

@Composable
fun StatsScreen(vm: io.github.pernambucopirate.folio.ui.AppViewModel, data: LibraryData, nav: io.github.pernambucopirate.folio.ui.Nav) {
    var period by rememberSaveable { mutableStateOf(StatsPeriod.WEEK) }
    val engine = remember(data) { StatsEngine(data) }
    val summary = remember(engine, period) { engine.summary(period) }
    val bars = remember(engine, period) { engine.chart(period) }
    val weeks = 18
    val heat = remember(engine) { engine.heatmap(weeks) }
    val insights = remember(engine) { engine.insights() }
    val records = remember(engine) { engine.records() }
    var genresByPages by rememberSaveable { mutableStateOf(false) }
    var authorsByPages by rememberSaveable { mutableStateOf(false) }
    val genres = remember(engine, genresByPages) { engine.genreRanking(genresByPages) }
    val authors = remember(engine, authorsByPages) { engine.authorRanking(authorsByPages) }
    val ratings = remember(engine) { engine.ratingDistribution() }
    val cs = MaterialTheme.colorScheme
    val side = Modifier.padding(horizontal = 16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                tr("Estatísticas"),
                style = MaterialTheme.typography.headlineMedium,
                modifier = side
                    .statusBarsPadding()
                    .padding(top = 16.dp),
            )
        }
        item {
            val years = remember(data) { YearReviews.yearsWithData(data) }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(years) { y ->
                    Card(
                        onClick = { nav.wrapped(y) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Celebration, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(tr("Retrospectiva {0}", y), style = MaterialTheme.typography.titleSmall)
                                Text(tr("Seu ano em cartões"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(StatsPeriod.entries) { p ->
                    FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p.label) })
                }
            }
        }

        // Números do período
        item {
            Column(side, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Filled.AutoStories, Fmt.number(summary.pages), tr("páginas lidas"), Modifier.weight(1f))
                    StatTile(Icons.Filled.CheckCircle, Fmt.number(summary.booksFinished), tr("livros concluídos"), Modifier.weight(1f), tint = cs.tertiary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Filled.Speed, Fmt.decimal(summary.avgPagesPerDay, 1), tr("páginas por dia (média)"), Modifier.weight(1f), tint = cs.secondary)
                    StatTile(Icons.Filled.Timer, if (summary.minutes > 0) Fmt.minutes(summary.minutes) else "—", tr("tempo cronometrado"), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Filled.Event, "${summary.activeDays}/${summary.days}", tr("dias com leitura"), Modifier.weight(1f), tint = cs.secondary)
                    StatTile(Icons.Filled.LocalFireDepartment, Fmt.days(engine.currentStreak), tr("sequência atual"), Modifier.weight(1f), tint = Accent.flameDeep)
                }
            }
        }

        // Gráfico
        item {
            StatsCard(
                when (period) {
                    StatsPeriod.WEEK -> tr("Páginas por dia")
                    StatsPeriod.MONTH -> tr("Páginas por dia em {0}", Fmt.monthLong(engine.today.month))
                    StatsPeriod.YEAR -> tr("Páginas por mês em {0}", engine.today.year)
                    StatsPeriod.ALL -> tr("Páginas por mês (últimos 12)")
                },
                side,
            ) {
                BarChart(
                    bars = bars,
                    goal = if (period == StatsPeriod.WEEK || period == StatsPeriod.MONTH) engine.goal else null,
                )
                summary.bestDay?.let { (d, p) ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr("Melhor dia do período: {0} com {1}", Fmt.dayMonth(d), Fmt.pages(p)),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        // Calendário
        item {
            StatsCard(tr("Calendário de leitura"), side) {
                ReadingHeatmap(heat, weeks)
                Spacer(Modifier.height(8.dp))
                val daysRead = heat.count { !it.future && (it.pages > 0 || it.minutes > 0) }
                val totalDays = heat.count { !it.future }
                Text(
                    tr("Você leu em {0} dos últimos {1} dias · maior sequência: {2}", daysRead, totalDays, Fmt.days(engine.longestStreak)),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Descobertas
        item {
            StatsCard(tr("Seus hábitos"), side) {
                val year = engine.summary(StatsPeriod.YEAR)
                val projected = (year.avgPagesPerDay * engine.today.lengthOfYear()).toInt()
                var any = false
                insights.favoriteWeekday?.let {
                    any = true
                    HabitRow(Icons.Filled.Event, tr("Dia em que mais lê"), Fmt.weekdayLong(it))
                }
                insights.favoriteTimeOfDay?.let {
                    any = true
                    HabitRow(Icons.Filled.Schedule, tr("Costuma ler"), it)
                }
                insights.pagesPerHour?.let {
                    any = true
                    HabitRow(Icons.Filled.Speed, tr("Velocidade de leitura"), tr("~{0} pág./hora", Fmt.decimal(it, 0)))
                }
                insights.avgDaysPerBook?.let {
                    any = true
                    HabitRow(Icons.Filled.AutoStories, tr("Tempo médio por livro"), "~${Fmt.days(Math.round(it).toInt().coerceAtLeast(1))}")
                }
                if (year.pages > 0) {
                    any = true
                    HabitRow(Icons.Filled.TrackChanges, tr("Projeção para {0}", engine.today.year), "~${Fmt.pages(projected)}")
                }
                engine.averageRating?.let {
                    any = true
                    HabitRow(Icons.Filled.Star, tr("Nota média que você dá"), "${Fmt.decimal(it, 1)} ★")
                }
                if (!any) {
                    Text(
                        tr("Registre algumas leituras para descobrir seus hábitos: dia favorito, horário, velocidade e mais."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            GenreRankingCard(
                items = genres,
                byPages = genresByPages,
                onToggle = { genresByPages = it },
                icons = data.genreIcons,
                onIcon = { g, key -> vm.setGenreIcon(g, key) },
                onManage = { nav.genres() },
                modifier = side,
            )
        }

        if (authors.isNotEmpty()) {
            item {
                AuthorRankingCard(
                    items = authors,
                    byPages = authorsByPages,
                    onToggle = { authorsByPages = it },
                    photos = data.authorPhotos,
                    onPhoto = { a, uri -> vm.setAuthorPhoto(a, uri) },
                    onRemovePhoto = { vm.removeAuthorPhoto(it) },
                    modifier = side,
                )
            }
        }

        if (ratings.any { it > 0 }) {
            item {
                StatsCard(tr("Suas notas"), side) {
                    HorizontalBars(
                        (5 downTo 1).map { "★".repeat(it) to ratings[it - 1] },
                        color = Accent.gold,
                        labelWidth = 84.dp,
                    )
                }
            }
        }

        item {
            StatsCard(tr("Recordes"), side) {
                var any = false
                records.longestBook?.let {
                    any = true
                    HabitRow(Icons.Filled.FitnessCenter, tr("Livro mais longo"), tr("{0} · {1} pág.", it.title, Fmt.number(it.totalPages)))
                }
                records.fastestBook?.let { (b, d) ->
                    any = true
                    HabitRow(Icons.Filled.Bolt, tr("Leitura mais rápida"), "${b.title} · ${Fmt.days(d)}")
                }
                records.bestDay?.let { (d, p) ->
                    any = true
                    HabitRow(Icons.Filled.Whatshot, tr("Melhor dia"), tr("{0} · {1} pág.", Fmt.date(d), Fmt.number(p)))
                }
                if (records.longestStreak > 0) {
                    any = true
                    HabitRow(Icons.Filled.LocalFireDepartment, tr("Maior sequência"), Fmt.days(records.longestStreak))
                }
                if (records.longestSessionMinutes > 0) {
                    any = true
                    HabitRow(Icons.Filled.Timer, tr("Sessão mais longa"), Fmt.minutes(records.longestSessionMinutes))
                }
                if (!any) {
                    Text(tr("Seus recordes aparecem aqui conforme você lê."), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
            }
        }

        item {
            StatsCard(tr("Desde o começo"), side) {
                HabitRow(Icons.Filled.AutoStories, tr("Páginas registradas"), Fmt.number(engine.totalPages))
                HabitRow(Icons.Filled.CheckCircle, tr("Leituras concluídas"), Fmt.number(engine.totalFinishes))
                HabitRow(Icons.Filled.CollectionsBookmark, tr("Livros na estante"), Fmt.number(data.books.size))
                HabitRow(Icons.Filled.Event, tr("Dias com leitura"), Fmt.number(engine.activeDays.size))
                if (engine.totalMinutes > 0) HabitRow(Icons.Filled.Timer, tr("Tempo cronometrado"), Fmt.minutes(engine.totalMinutes))
                if (engine.focusSessions > 0) {
                    HabitRow(Icons.Filled.CenterFocusStrong, tr("Sessões de foco concluídas"), Fmt.number(engine.focusSessions))
                    HabitRow(Icons.Filled.Lock, tr("Tempo em foco"), Fmt.minutes(engine.focusMinutes))
                    HabitRow(Icons.Filled.Star, tr("Sessões sem sair do app"), Fmt.number(engine.perfectFocus))
                }
            }
        }
    }
}

@Composable
private fun StatsCard(title: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun HabitRow(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
