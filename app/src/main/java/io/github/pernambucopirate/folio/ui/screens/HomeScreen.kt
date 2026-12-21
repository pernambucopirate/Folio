@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr
import io.github.pernambucopirate.folio.i18n.trn

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*
import io.github.pernambucopirate.folio.ui.theme.Accent
import java.time.LocalTime

@Composable
fun HomeScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    val engine = remember(data) { StatsEngine(data) }
    val lastActivity = remember(data) {
        data.sessions.groupBy { it.bookId }.mapValues { (_, l) -> l.maxOf { it.timestamp } }
    }
    val reading = remember(data) {
        data.books.filter { it.status == ReadingStatus.READING }
            .sortedByDescending { lastActivity[it.id] ?: it.startedAt ?: it.addedAt }
    }
    val wantToRead = remember(data) {
        data.books.filter { it.status == ReadingStatus.WANT_TO_READ }.sortedByDescending { it.addedAt }.take(12)
    }
    var progressBookId by remember { mutableStateOf<String?>(null) }
    var showPick by remember { mutableStateOf(false) }
    val quoteOfDay = remember(data) {
        val pool = data.quotes.filter { it.favorite }.ifEmpty { data.quotes }
        if (pool.isEmpty()) null else pool[(java.time.LocalDate.now().toEpochDay() % pool.size).toInt()]
    }
    val addBook = { vm.resetSearch(); nav.addBook() }

    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> tr("Bom dia")
        in 12..17 -> tr("Boa tarde")
        else -> tr("Boa noite")
    }
    val name = data.settings.userName.trim()
    val side = Modifier.padding(horizontal = 16.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                side
                    .statusBarsPadding()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (name.isNotEmpty()) "$greeting, $name!" else "$greeting!",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(Fmt.header(engine.today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { nav.settings() }) { Icon(Icons.Outlined.Settings, contentDescription = tr("Ajustes")) }
            }
        }

        item { HeroCard(engine, side) }

        data.activeSession?.let { active ->
            data.book(active.bookId)?.let { b ->
                item { ActiveSessionBanner(b, active, side) { nav.session(b.id) } }
            }
        }

        item { SectionHeader(tr("Lendo agora"), side, action = tr("Adicionar"), onAction = addBook) }
        item {
            if (reading.isEmpty()) {
                Card(
                    side.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.AutoStories, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(tr("Nenhuma leitura em andamento"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (wantToRead.isEmpty()) tr("Adicione um livro para começar a acompanhar seu progresso.")
                            else tr("Escolha um livro da sua lista \"Quero ler\" para começar."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { if (wantToRead.isEmpty()) addBook() else nav.tab("library") }) {
                            Text(if (wantToRead.isEmpty()) tr("Adicionar livro") else tr("Abrir estante"))
                        }
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(reading, key = { it.id }) { b ->
                        ReadingCard(
                            book = b,
                            modifier = if (reading.size == 1) Modifier.fillParentMaxWidth() else Modifier.width(300.dp),
                            onOpen = { nav.book(b.id) },
                            onProgress = { progressBookId = b.id },
                            onTimer = { nav.session(b.id) },
                        )
                    }
                }
            }
        }

        if (data.books.any { it.plan != null && it.status != ReadingStatus.READ }) {
            item { HomePlansCard(data, side, onOpen = { nav.book(it) }, onProgress = { progressBookId = it }) }
        }
        item { ChallengeCard(engine.yearChallenge(), side) { nav.settings() } }

        item {
            val week = engine.summary(StatsPeriod.WEEK)
            val month = engine.summary(StatsPeriod.MONTH)
            Row(side, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Filled.DateRange, Fmt.number(week.pages), tr("páginas em 7 dias"), Modifier.weight(1f))
                StatTile(Icons.Filled.Event, Fmt.number(month.pages), tr("páginas no mês"), Modifier.weight(1f), tint = MaterialTheme.colorScheme.secondary)
                StatTile(Icons.Filled.LocalFireDepartment, Fmt.number(engine.longestStreak), tr("maior sequência"), Modifier.weight(1f), tint = Accent.flameDeep)
            }
        }

        item { LevelCard(engine.level(), side) { nav.tab("achievements") } }

        val today = engine.today
        if (today.monthValue == 12 || today.monthValue == 1) {
            val wrappedYear = if (today.monthValue == 12) today.year else today.year - 1
            item {
                Card(
                    onClick = { nav.wrapped(wrappedYear) },
                    modifier = side.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Celebration, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Sua retrospectiva de {0}", wrappedYear), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Livros, páginas, recordes e trechos do ano"), style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    }
                }
            }
        }

        quoteOfDay?.let { q ->
            item { SectionHeader(tr("Trecho do dia"), side, action = tr("Ver todos"), onAction = { nav.quotes() }) }
            item {
                QuoteCard(
                    quote = q,
                    book = data.book(q.bookId),
                    modifier = side,
                    onFavorite = { vm.toggleQuoteFavorite(q.id) },
                    onEdit = { nav.book(q.bookId) },
                    onDelete = { nav.quotes() },
                    onOpenBook = { nav.book(q.bookId) },
                )
            }
        }

        if (wantToRead.isNotEmpty()) {
            item { SectionHeader(tr("Próximas leituras"), side, action = tr("🎲 Sortear"), onAction = { showPick = true }) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(wantToRead, key = { it.id }) { b ->
                        Column(
                            Modifier
                                .width(92.dp)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { nav.book(b.id) }
                        ) {
                            BookCover(b, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(b.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                side.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Lightbulb, null)
                    Spacer(Modifier.width(12.dp))
                    Text(Motivation.tipOfTheDay(engine.today), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    if (showPick) {
        RandomPickDialog(
            books = data.books.filter { it.status == ReadingStatus.WANT_TO_READ },
            onDismiss = { showPick = false },
            onStart = { b -> vm.setStatus(b.id, ReadingStatus.READING); nav.book(b.id) },
            onOpen = { b -> nav.book(b.id) },
        )
    }

    progressBookId?.let { id ->
        data.book(id)?.let { b ->
            ProgressDialog(
                book = b,
                onDismiss = { progressBookId = null },
                onSave = { vm.saveProgress(id, it) },
                suggestBaseline = remember(b.id) { vm.suggestBaseline(b) },
            )
        }
    }
}

@Composable
private fun HeroCard(engine: StatsEngine, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    val on = cs.onPrimary
    val goalProgress = engine.todayPages.toFloat() / engine.goal
    Box(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(cs.primary, lerp(cs.primary, cs.tertiary, 0.45f))))
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocalFireDepartment, null,
                            tint = if (engine.currentStreak > 0) Accent.flame else on.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("${engine.currentStreak}", style = MaterialTheme.typography.displaySmall, color = on)
                    }
                    Text(
                        if (engine.currentStreak == 1) tr("dia seguido lendo") else tr("dias seguidos lendo"),
                        style = MaterialTheme.typography.labelLarge,
                        color = on.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(6.dp))
                    val freezes = engine.data.streakFreezes
                    IconBadge(
                        Icons.Filled.AcUnit,
                        if (freezes > 0) trn("{n} congelamento", "{n} congelamentos", freezes)
                        else tr("próximo ❄: {0}/{1} metas", engine.data.freezeGoalDays, StreakOps.DAYS_PER_FREEZE),
                        container = on.copy(alpha = 0.16f),
                        content = on,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(Motivation.headline(engine), style = MaterialTheme.typography.bodyLarge, color = on, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(12.dp))
                ProgressRing(
                    progress = goalProgress,
                    modifier = Modifier.size(104.dp),
                    stroke = 10.dp,
                    color = if (engine.todayPages >= engine.goal) Accent.gold else on,
                    track = on.copy(alpha = 0.22f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${engine.todayPages}", style = MaterialTheme.typography.headlineSmall, color = on)
                        Text(tr("de {0} pág.", engine.goal), style = MaterialTheme.typography.labelSmall, color = on.copy(alpha = 0.85f))
                        Text(tr("hoje"), style = MaterialTheme.typography.labelSmall, color = on.copy(alpha = 0.85f))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                engine.lastSevenDays().forEach { (date, active, frozen) ->
                    val isToday = date == engine.today
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            Fmt.weekdayInitial(date.dayOfWeek),
                            style = MaterialTheme.typography.labelSmall,
                            color = on.copy(alpha = if (isToday) 1f else 0.75f),
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (active) on else if (frozen) Accent.diamond else Color.Transparent)
                                .border(BorderStroke(if (isToday) 2.dp else 1.dp, on.copy(alpha = if (isToday) 1f else 0.45f)), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (frozen && !active) {
                                Icon(Icons.Filled.AcUnit, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            if (active) {
                                Icon(
                                    if (isToday) Icons.Filled.LocalFireDepartment else Icons.Filled.Check,
                                    null,
                                    tint = if (isToday) Accent.flameDeep else cs.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionBanner(book: Book, active: ActiveSession, modifier: Modifier, onClick: () -> Unit) {
    val now = rememberNow()
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val focusOn = active.focus != FocusMode.NONE && !active.broken
            val timeUp = Focus.timeUp(active, now)
            Icon(
                when {
                    active.paused -> Icons.Filled.Pause
                    focusOn && active.focus == FocusMode.HEAVY -> Icons.Filled.Lock
                    focusOn -> Icons.Filled.CenterFocusStrong
                    else -> Icons.Filled.Timer
                },
                null,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        focusOn && timeUp -> tr("Foco concluído! Registre a página")
                        active.paused -> tr("Sessão pausada")
                        focusOn -> active.focus.label + tr(" em andamento")
                        else -> tr("Sessão em andamento")
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(book.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                if (focusOn && !timeUp) Fmt.stopwatch(Focus.remainingMs(active, now)) else Fmt.stopwatch(active.elapsedMs(now)),
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun ReadingCard(book: Book, modifier: Modifier, onOpen: () -> Unit, onProgress: () -> Unit, onTimer: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(14.dp)) {
            BookCover(book, Modifier.width(78.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (book.author.isNotBlank()) {
                    Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(book.percentText, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        book.pageText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                PillProgress(book.progress, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = onProgress, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Progresso"))
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onTimer) { Icon(Icons.Filled.Timer, contentDescription = tr("Cronometrar leitura")) }
                }
            }
        }
    }
}

@Composable
private fun ChallengeCard(c: YearChallenge, modifier: Modifier, onEdit: () -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Flag, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Desafio de {0}", c.year), style = MaterialTheme.typography.titleMedium)
                    Text(tr("{0} de {1}", c.done, Fmt.books(c.goal)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onEdit) { Text(tr("Meta")) }
            }
            Spacer(Modifier.height(12.dp))
            PillProgress(c.progress, Modifier.fillMaxWidth(), height = 10.dp, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(8.dp))
            Text(Motivation.challengeMessage(c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LevelCard(level: LevelInfo, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Accent.gold, Accent.flame))),
                contentAlignment = Alignment.Center,
            ) {
                Text("${level.level}", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Nível {0} · {1}", level.level, level.title), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                PillProgress(level.progress, Modifier.fillMaxWidth(), height = 6.dp, color = Accent.gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    level.nextLevelXp?.let { tr("{0} XP · faltam {1} para o próximo nível", Fmt.number(level.xp), Fmt.number(it - level.xp)) }
                        ?: tr("{0} XP · nível máximo!", Fmt.number(level.xp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
