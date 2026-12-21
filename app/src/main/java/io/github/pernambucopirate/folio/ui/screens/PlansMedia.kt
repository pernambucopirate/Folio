@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.components.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

private const val DAY_MS = 86_400_000L
private fun dayText(day: Long) = Fmt.dayMonth(LocalDate.ofEpochDay(day))
private fun todayEpoch() = LocalDate.now().toEpochDay()

// =====================================================================
// Planos de leitura
// =====================================================================

/** Cartão do plano na página do livro (ou o convite para criar um). */
@Composable
internal fun PlanCard(vm: AppViewModel, data: LibraryData, book: Book) {
    var editing by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val st = remember(data, book.id) { Plans.status(book, data.sessions, todayEpoch()) }

    Card(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (st != null) cs.secondaryContainer.copy(alpha = 0.55f) else cs.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Today, null, tint = cs.primary)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Plano de leitura"), style = MaterialTheme.typography.titleMedium)
                    if (st != null) {
                        Text(
                            planTitle(st.plan) + " · " + Plans.restLabel(st.plan.restDays),
                            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                        )
                    }
                }
                if (st != null) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Opções do plano")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Ajustar plano")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text(tr("Encerrar plano")) }, leadingIcon = { Icon(Icons.Filled.Close, null) }, onClick = { menu = false; confirmRemove = true })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (st == null) {
                Text(
                    tr("Defina um mínimo de páginas por dia ou uma data para terminar — o app calcula a meta diária, mostra se você está adiantado ou atrasado e acompanha cada dia."),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { editing = true }, enabled = book.totalPages > 0 && book.pagesLeft > 0) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Criar plano"))
                }
            } else {
                PlanStatusBody(st)
            }
        }
    }

    if (editing) {
        PlanEditorDialog(
            book = book,
            data = data,
            current = book.plan,
            onDismiss = { editing = false },
            onSave = { type, ppd, target, rest -> vm.createPlan(book.id, type, ppd, target, rest); editing = false },
        )
    }
    if (confirmRemove) {
        ConfirmDialog(
            title = tr("Encerrar o plano?"),
            message = tr("O acompanhamento diário deste livro para. Seus registros de leitura continuam."),
            confirmLabel = tr("Encerrar"),
            destructive = true,
            onDismiss = { confirmRemove = false },
            onConfirm = { vm.removePlan(book.id) },
        )
    }
}

private fun planTitle(p: ReadingPlan): String = when (p.type) {
    PlanType.PAGES_PER_DAY -> tr("{0} pág./dia", p.pagesPerDay)
    PlanType.FINISH_BY -> tr("terminar até {0}", dayText(p.targetDay))
}

@Composable
private fun PlanStatusBody(st: PlanStatus) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProgressRing(st.todayProgress, Modifier.size(84.dp), stroke = 9.dp, color = if (st.todayDone) io.github.pernambucopirate.folio.ui.theme.Accent.gold else cs.primary) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (st.todayDone && st.todayTarget > 0) Icon(Icons.Filled.Check, null, tint = io.github.pernambucopirate.folio.ui.theme.Accent.gold)
                else if (st.isRestToday) Icon(Icons.Filled.Weekend, null, tint = cs.onSurfaceVariant)
                else {
                    Text("${st.todayRead}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(tr("de {0}", st.todayTarget), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                when {
                    st.isRestToday -> tr("Hoje é dia de folga 😌")
                    st.todayDone -> tr("Meta de hoje cumprida! (+{0} pág.)", st.todayRead)
                    else -> tr("Faltam {0} hoje", Fmt.pages(st.todayRemaining))
                },
                style = MaterialTheme.typography.titleSmall,
            )
            val (diffText, diffColor) = when {
                st.overdue -> tr("Prazo vencido — faltam {0}", Fmt.pages(st.pagesLeft)) to cs.error
                st.diff > 0 -> tr("{0} adiantado", Fmt.pages(st.diff)) to cs.primary
                st.diff < 0 -> tr("{0} atrasado", Fmt.pages(-st.diff)) to cs.error
                else -> tr("Em dia com o plano") to cs.onSurfaceVariant
            }
            Text(diffText, style = MaterialTheme.typography.bodyMedium, color = diffColor)
            if (st.plan.type == PlanType.FINISH_BY) {
                Text(
                    if (st.readingDaysLeft > 0) tr("Prazo {0} · {1} pág./dia nos próximos {2}", dayText(st.targetDay), st.neededPerDay, Fmt.days(st.readingDaysLeft))
                    else tr("Prazo era {0}", dayText(st.targetDay)),
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                )
                st.projectedFinishDay?.let {
                    Text(tr("No seu ritmo, termina em {0}", dayText(it)), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            } else {
                st.projectedFinishDay?.let {
                    Text(
                        tr("Mantendo {0}/dia, termina em {1}", st.plannedPerDay, dayText(it)) +
                            if (it != st.targetDay) tr(" (previsto: {0})", dayText(st.targetDay)) else "",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    PlanDaysStrip(st.history, st.today)
    Spacer(Modifier.height(8.dp))
    Text(
        buildString {
            append(tr("Meta batida em {0} de {1}", st.keptDays, Fmt.days(st.totalDays)))
            if (st.streak > 0) append(tr(" · sequência de {0} 🔥", st.streak))
        },
        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
    )
}

/** Faixa com os últimos dias do plano (bolinhas: cumprido, perdido, folga, hoje). */
@Composable
private fun PlanDaysStrip(days: List<PlanDay>, today: Long) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { d ->
            val date = LocalDate.ofEpochDay(d.day)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.weekdayInitial(date.dayOfWeek), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.height(3.dp))
                val (bg, fg) = when {
                    d.rest -> cs.surfaceContainerHighest to cs.onSurfaceVariant
                    d.met -> cs.primary to cs.onPrimary
                    d.day == today -> Color.Transparent to cs.primary
                    else -> cs.errorContainer to cs.onErrorContainer
                }
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(bg)
                        .then(if (d.day == today) Modifier.border(2.dp, cs.primary, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        d.met -> Icon(Icons.Filled.Check, null, tint = fg, modifier = Modifier.size(16.dp))
                        d.rest -> Text("–", color = fg, style = MaterialTheme.typography.labelMedium)
                        else -> Text("${date.dayOfMonth}", color = fg, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** Editor do plano: páginas por dia ou data para terminar, com prévia ao vivo. */
@Composable
internal fun PlanEditorDialog(
    book: Book,
    data: LibraryData,
    current: ReadingPlan?,
    onDismiss: () -> Unit,
    onSave: (PlanType, Int, Long, List<Int>) -> Unit,
) {
    val today = todayEpoch()
    val readToday = remember(data) { data.sessions.filter { it.bookId == book.id && it.epochDay == today }.sumOf { it.pages } }
    val left = (book.totalPages - book.currentPage + readToday).coerceAtLeast(0)
    var type by rememberSaveable { mutableStateOf(current?.type ?: PlanType.PAGES_PER_DAY) }
    var ppdText by rememberSaveable {
        mutableStateOf((current?.pagesPerDay?.takeIf { it > 0 } ?: data.settings.dailyPageGoal.coerceIn(5, 100)).toString())
    }
    var target by rememberSaveable { mutableStateOf(current?.targetDay?.takeIf { it > today } ?: (today + 14)) }
    var rest by rememberSaveable { mutableStateOf(current?.restDays?.joinToString(",").orEmpty()) }
    val restList = rest.split(',').mapNotNull { it.toIntOrNull() }
    var pickDate by remember { mutableStateOf(false) }
    val ppd = ppdText.toIntOrNull()?.coerceIn(1, 2000) ?: 0

    val preview = when (type) {
        PlanType.PAGES_PER_DAY -> if (ppd > 0) Plans.previewPagesPerDay(left, ppd, today, restList) else null
        PlanType.FINISH_BY -> Plans.previewFinishBy(left, today, target, restList)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (current == null) tr("Novo plano de leitura") else tr("Ajustar plano")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    tr("{0} · faltam {1}", book.title, Fmt.pages(left)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = type == PlanType.PAGES_PER_DAY, onClick = { type = PlanType.PAGES_PER_DAY }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text(tr("Páginas por dia"))
                    }
                    SegmentedButton(selected = type == PlanType.FINISH_BY, onClick = { type = PlanType.FINISH_BY }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text(tr("Terminar até"))
                    }
                }
                if (type == PlanType.PAGES_PER_DAY) {
                    OutlinedTextField(
                        value = ppdText,
                        onValueChange = { ppdText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(tr("Mínimo de páginas por dia")) },
                        suffix = { Text(tr("pág.")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 20, 30, 50, 75).forEach { n ->
                            FilterChip(selected = ppd == n, onClick = { ppdText = n.toString() }, label = { Text("$n") })
                        }
                    }
                } else {
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Event, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Terminar até ") + Fmt.date(LocalDate.ofEpochDay(target)))
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val endOfMonth = LocalDate.ofEpochDay(today).withDayOfMonth(LocalDate.ofEpochDay(today).lengthOfMonth()).toEpochDay()
                        listOf(tr("1 semana") to today + 6, tr("2 semanas") to today + 13, tr("1 mês") to LocalDate.ofEpochDay(today).plusMonths(1).toEpochDay() - 1)
                            .plus(if (endOfMonth > today) listOf(tr("Fim do mês") to endOfMonth) else emptyList())
                            .forEach { (label, day) ->
                                FilterChip(selected = target == day, onClick = { target = day }, label = { Text(label) })
                            }
                    }
                }

                Text(tr("Dias de leitura"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(7, 1, 2, 3, 4, 5, 6).forEach { dow ->
                        val reading = dow !in restList
                        FilterChip(
                            selected = reading,
                            onClick = {
                                val n = if (reading) restList + dow else restList - dow
                                if (n.size < 7) rest = n.joinToString(",")
                            },
                            label = { Text(Fmt.weekdayShort(DayOfWeek.of(dow)).take(3)) },
                        )
                    }
                }
                Text(
                    tr("Desmarque os dias de folga: eles não contam como dias perdidos."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                preview?.let { p ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            if (type == PlanType.PAGES_PER_DAY) {
                                Text(tr("Você termina em {0}", dayText(p.finishDay)), style = MaterialTheme.typography.titleMedium)
                                Text(tr("{0} de leitura com {1} pág./dia", Fmt.days(p.readingDays), p.perDay), style = MaterialTheme.typography.bodySmall)
                            } else {
                                Text(tr("Média de {0} por dia", Fmt.pages(p.perDay)), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    tr("{0} de leitura até {1}", Fmt.days(p.readingDays), dayText(p.finishDay)) +
                                        if (p.perDay > 100) tr(" — é um ritmo puxado!") else "",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                if (readToday > 0) {
                    Text(
                        tr("As {0} que você já leu hoje contam para o plano.", Fmt.pages(readToday)),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(type, ppd, target, restList) },
                enabled = left > 0 && (type == PlanType.FINISH_BY || ppd > 0),
            ) { Text(if (current == null) tr("Criar plano") else tr("Salvar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = target * DAY_MS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis / DAY_MS >= today
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { target = it / DAY_MS }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(tr("Cancelar")) } },
        ) { DatePicker(state = state) }
    }
}

/** Cartão "Planos de hoje" na tela inicial. */
@Composable
internal fun HomePlansCard(data: LibraryData, modifier: Modifier, onOpen: (String) -> Unit, onProgress: (String) -> Unit) {
    val today = todayEpoch()
    val plans = remember(data) {
        data.books.filter { it.plan != null && it.status != ReadingStatus.READ }
            .mapNotNull { b -> Plans.status(b, data.sessions, today)?.let { b to it } }
    }
    if (plans.isEmpty()) return
    val cs = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Today, null, tint = cs.primary)
                Spacer(Modifier.width(8.dp))
                Text(tr("Planos de hoje"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val done = plans.count { it.second.todayDone }
                Text("$done/${plans.size}", style = MaterialTheme.typography.labelLarge, color = cs.primary)
            }
            Spacer(Modifier.height(8.dp))
            plans.forEach { (b, st) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(b.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BookCover(b, Modifier.width(36.dp), corner = 4.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                st.isRestToday -> tr("Folga hoje")
                                st.todayDone -> tr("Cumprido ✓ · {0}", planTitle(st.plan))
                                else -> tr("Faltam {0} · {1}", Fmt.pages(st.todayRemaining), planTitle(st.plan))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (st.todayDone) cs.primary else cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        PillProgress(st.todayProgress, Modifier.fillMaxWidth(), height = 4.dp)
                    }
                    if (!st.todayDone) {
                        IconButton(onClick = { onProgress(b.id) }) { Icon(Icons.Filled.Add, tr("Registrar leitura"), tint = cs.primary) }
                    }
                }
            }
        }
    }
}

// =====================================================================
// Mídias relacionadas
// =====================================================================

private fun mediaIcon(t: MediaType): ImageVector = when (t) {
    MediaType.MOVIE -> Icons.Filled.Movie
    MediaType.SERIES, MediaType.MINISERIES -> Icons.Filled.Tv
    MediaType.ANIME, MediaType.ANIMATION -> Icons.Filled.Animation
    MediaType.GAME -> Icons.Filled.SportsEsports
    MediaType.PLAY -> Icons.Filled.TheaterComedy
    MediaType.AUDIO -> Icons.Filled.Headphones
    MediaType.COMIC -> Icons.Filled.AutoStories
    MediaType.OTHER -> Icons.Filled.Category
}

/** Seção "Mídias relacionadas" da página do livro. */
@Composable
internal fun RelatedMediaSection(vm: AppViewModel, book: Book) {
    var editing by remember { mutableStateOf<RelatedMedia?>(null) }
    var creating by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme

    Column(Modifier.padding(top = 16.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (book.relatedMedia.isNotEmpty()) tr("Mídias relacionadas ({0})", book.relatedMedia.size) else tr("Mídias relacionadas"),
                style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr("Adicionar"))
            }
        }
        if (book.relatedMedia.isEmpty()) {
            Surface(
                onClick = { creating = true },
                shape = MaterialTheme.shapes.medium,
                color = cs.surfaceContainerLow,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Movie, null, tint = cs.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        tr("Filmes, séries, jogos e outras adaptações deste livro — com capa, onde assistir e curiosidades."),
                        style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    )
                }
            }
        } else {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                book.relatedMedia.sortedWith(compareBy<RelatedMedia> { it.year.ifBlank { "9999" } }.thenBy { it.addedAt }).forEach { m ->
                    MediaTile(m) { viewing = m.id }
                }
            }
        }
    }

    viewing?.let { id ->
        val m = book.relatedMedia.firstOrNull { it.id == id }
        if (m != null) MediaDetailDialog(
            media = m,
            onDismiss = { viewing = null },
            onEdit = { viewing = null; editing = m },
            onToggleDone = { vm.toggleMediaDone(book.id, m.id) },
            onRate = { r -> vm.saveMedia(book.id, m.copy(rating = r), null) },
            onDelete = { vm.deleteMedia(book.id, m); viewing = null },
        )
    }
    if (creating || editing != null) {
        MediaEditorDialog(
            vm = vm,
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { m -> vm.saveMedia(book.id, m, editing?.coverUrl); creating = false; editing = null },
        )
    }
}

@Composable
private fun MediaTile(m: RelatedMedia, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.width(112.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHigh)) {
            val model = coverModel(m.coverUrl)
            if (model != null) {
                AsyncImage(model = model, contentDescription = m.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(mediaIcon(m.type), null, tint = nameColor(m.title), modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(m.title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                Modifier.align(Alignment.TopStart).padding(6.dp),
                shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), contentColor = Color.White,
            ) {
                Row(Modifier.padding(horizontal = 7.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(mediaIcon(m.type), null, Modifier.size(12.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(m.type.label, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (m.done) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(cs.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, tint = cs.onPrimary, modifier = Modifier.size(14.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(m.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            listOf(m.year, m.creator).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { m.relation.label },
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MediaDetailDialog(
    media: RelatedMedia,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleDone: () -> Unit,
    onRate: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row {
                    Box(Modifier.width(96.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        val model = coverModel(media.coverUrl)
                        if (model != null) AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(mediaIcon(media.type), null, tint = nameColor(media.title), modifier = Modifier.size(40.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(media.title, style = MaterialTheme.typography.titleLarge)
                        Text(
                            listOf(media.type.label, media.year).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        AssistChip(onClick = {}, label = { Text(media.relation.label) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                @Composable
                fun line(icon: ImageVector, label: String, value: String) {
                    if (value.isBlank()) return
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Icon(icon, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                line(Icons.Filled.Person, if (media.type == MediaType.GAME) tr("Estúdio") else tr("Direção / criação"), media.creator)
                line(Icons.Filled.Info, tr("Detalhes"), media.details)
                line(Icons.Filled.PlayCircle, tr("Onde assistir / jogar"), media.whereToWatch)
                line(Icons.Filled.Lightbulb, tr("Curiosidades e anotações"), media.notes)
                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = onToggleDone, shape = MaterialTheme.shapes.medium,
                    color = if (media.done) cs.primaryContainer else cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = media.done, onCheckedChange = { onToggleDone() })
                        Text(media.type.doneLabel, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (media.done) {
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Sua nota"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    RatingBar(media.rating, onRate = onRate, size = 28.dp)
                }
                if (media.link.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val url = if (media.link.startsWith("http")) media.link else "https://" + media.link
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Link, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Abrir link"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text(tr("Editar")) } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmDelete = true }) { Text(tr("Excluir"), color = cs.error) }
                TextButton(onClick = onDismiss) { Text(tr("Fechar")) }
            }
        },
    )
    if (confirmDelete) {
        ConfirmDialog(
            title = tr("Excluir “{0}”?", media.title),
            message = tr("A mídia sai da lista deste livro."),
            confirmLabel = tr("Excluir"),
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = onDelete,
        )
    }
}

/** Formulário de mídia relacionada (tela cheia). */
@Composable
private fun MediaEditorDialog(vm: AppViewModel, initial: RelatedMedia?, onDismiss: () -> Unit, onSave: (RelatedMedia) -> Unit) {
    var type by remember { mutableStateOf(initial?.type ?: MediaType.MOVIE) }
    var relation by remember { mutableStateOf(initial?.relation ?: MediaRelation.ADAPTATION) }
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var year by remember { mutableStateOf(initial?.year.orEmpty()) }
    var creator by remember { mutableStateOf(initial?.creator.orEmpty()) }
    var details by remember { mutableStateOf(initial?.details.orEmpty()) }
    var where by remember { mutableStateOf(initial?.whereToWatch.orEmpty()) }
    var link by remember { mutableStateOf(initial?.link.orEmpty()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var cover by remember { mutableStateOf(initial?.coverUrl) }
    var coverUrlText by remember { mutableStateOf(initial?.coverUrl?.takeIf { it.startsWith("http") }.orEmpty()) }
    var done by remember { mutableStateOf(initial?.done ?: false) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loading = true
            scope.launch { vm.importCover(uri)?.let { cover = it; coverUrlText = "" }; loading = false }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (initial == null) tr("Nova mídia relacionada") else tr("Editar mídia")) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Fechar")) } },
                    actions = {
                        TextButton(
                            enabled = title.isNotBlank(),
                            onClick = {
                                onSave(
                                    RelatedMedia(
                                        id = initial?.id ?: LibraryOps.newId(),
                                        type = type, relation = relation, title = title, year = year.trim(),
                                        creator = creator.trim(), whereToWatch = where.trim(), details = details.trim(),
                                        coverUrl = coverUrlText.trim().takeIf { it.startsWith("http") } ?: cover?.takeIf { !it.startsWith("http") },
                                        link = link, notes = notes, done = done, rating = initial?.rating ?: 0,
                                        addedAt = initial?.addedAt ?: System.currentTimeMillis(),
                                    )
                                )
                            },
                        ) { Text(tr("Salvar")) }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(tr("Tipo"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t, onClick = { type = t },
                            label = { Text(t.label) },
                            leadingIcon = { Icon(mediaIcon(t), null, Modifier.size(16.dp)) },
                        )
                    }
                }
                Text(tr("Relação com o livro"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MediaRelation.entries.forEach { r ->
                        FilterChip(selected = relation == r, onClick = { relation = r }, label = { Text(r.label) })
                    }
                }
                OutlinedTextField(
                    value = title, onValueChange = { title = it }, label = { Text(tr("Título *")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = year, onValueChange = { year = it.filter { c -> c.isDigit() || c == '–' || c == '-' }.take(9) },
                        label = { Text(tr("Ano")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = creator, onValueChange = { creator = it },
                        label = { Text(if (type == MediaType.GAME) tr("Estúdio") else tr("Direção / criação")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(2f),
                    )
                }
                OutlinedTextField(
                    value = details, onValueChange = { details = it },
                    label = { Text(tr("Detalhes")) },
                    placeholder = { Text(if (type == MediaType.SERIES || type == MediaType.ANIME) tr("ex.: 3 temporadas, 24 episódios") else tr("ex.: 155 min, elenco, prêmios")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = where, onValueChange = { where = it },
                    label = { Text(if (type == MediaType.GAME) tr("Plataformas") else tr("Onde assistir")) },
                    placeholder = { Text(if (type == MediaType.GAME) tr("ex.: PC, Xbox Series S") else tr("ex.: Max, Netflix, cinema")) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = link, onValueChange = { link = it },
                    label = { Text(tr("Link (IMDb, Letterboxd, Wikipédia, loja…)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes, onValueChange = { notes = it },
                    label = { Text(tr("Curiosidades e anotações")) },
                    placeholder = { Text(tr("Diferenças em relação ao livro, bastidores, o que achou…")) },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(tr("Capa / pôster"), style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(72.dp).aspectRatio(2f / 3f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        val model = coverModel(coverUrlText.trim().takeIf { it.startsWith("http") } ?: cover)
                        if (loading) CircularProgressIndicator(Modifier.size(24.dp))
                        else if (model != null) AsyncImage(model = model, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Icon(mediaIcon(type), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Icon(Icons.Filled.Image, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Escolher da galeria"))
                        }
                        if (cover != null || coverUrlText.isNotBlank()) {
                            TextButton(onClick = { cover = null; coverUrlText = "" }) { Text(tr("Remover capa")) }
                        }
                    }
                }
                OutlinedTextField(
                    value = coverUrlText, onValueChange = { coverUrlText = it },
                    label = { Text(tr("…ou endereço da imagem (https://…)")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                    onClick = { done = !done }, shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(type.doneLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Switch(checked = done, onCheckedChange = { done = it })
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
