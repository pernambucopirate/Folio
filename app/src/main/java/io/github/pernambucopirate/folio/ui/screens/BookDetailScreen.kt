@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(vm: AppViewModel, data: LibraryData, nav: Nav, bookId: String) {
    val book = data.book(bookId)
    if (book == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    val engine = remember(data) { StatsEngine(data) }
    val sessions = remember(data, bookId) { data.sessions.filter { it.bookId == bookId }.sortedByDescending { it.timestamp } }
    var showProgress by remember { mutableStateOf(false) }
    var showReview by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<ReadingSession?>(null) }
    var menu by remember { mutableStateOf(false) }
    var quoteEditor by remember { mutableStateOf<Quote?>(null) }
    var newQuote by remember { mutableStateOf(false) }
    var quoteToDelete by remember { mutableStateOf<Quote?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val quotes = remember(data, bookId) { data.quotes.filter { it.bookId == bookId }.sortedByDescending { it.createdAt } }
    val cs = MaterialTheme.colorScheme

    Box(
        Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            // ---------- Cabeçalho ----------
            item {
                Box(Modifier.fillMaxWidth()) {
                    Box(Modifier.matchParentSize()) {
                        val model = coverModel(book.coverUrl)
                        if (model != null) {
                            AsyncImage(
                                model = model,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .blur(30.dp)
                                    .alpha(0.5f),
                            )
                        } else {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(cs.primaryContainer.copy(alpha = 0.6f))
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, cs.background)))
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BookCover(book, Modifier.width(140.dp), corner = 10.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(book.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        if (book.author.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(book.author, style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            InfoPill(Fmt.pages(book.totalPages))
                            book.allGenres.forEach { InfoPill(it) }
                            InfoPill(book.format.label)
                            when {
                                book.year.isNotBlank() && book.editionYear.isNotBlank() && book.year != book.editionYear ->
                                    InfoPill(tr("{0} · ed. {1}", book.year, book.editionYear))
                                book.year.isNotBlank() -> InfoPill(book.year)
                                book.editionYear.isNotBlank() -> InfoPill(tr("ed. {0}", book.editionYear))
                            }
                            if (book.publisher.isNotBlank()) InfoPill(book.publisher)
                        }
                    }
                }
            }

            if (book.totalPages <= 0) {
                item {
                    Card(
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = cs.secondaryContainer),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, null)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                tr("Informe o número de páginas para acompanhar o progresso deste livro."),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { nav.editBook(book.id) }) { Text(tr("Editar")) }
                        }
                    }
                }
            }

            // ---------- Status ----------
            item {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReadingStatus.entries.forEach { s ->
                        FilterChip(
                            selected = book.status == s,
                            onClick = { vm.setStatus(book.id, s) },
                            label = { Text(s.label) },
                            leadingIcon = if (book.status == s) { { Icon(Icons.Filled.Check, null, Modifier.size(18.dp)) } } else null,
                        )
                    }
                }
            }

            // ---------- Progresso ----------
            item {
                Card(
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (book.status == ReadingStatus.WANT_TO_READ) {
                            Icon(Icons.Filled.Bookmark, null, tint = cs.secondary, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(tr("Na sua lista de próximas leituras"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                tr("Quando começar, registre as páginas e acompanhe a porcentagem lida."),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.setStatus(book.id, ReadingStatus.READING) }) {
                                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Começar a ler"))
                                }
                                FilledTonalButton(onClick = { nav.session(book.id) }) {
                                    Icon(Icons.Filled.Timer, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Cronometrar"))
                                }
                            }
                        } else {
                            ProgressRing(book.progress, Modifier.size(176.dp), stroke = 14.dp) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(book.percentText, style = MaterialTheme.typography.displayMedium, color = cs.primary)
                                    Text(tr("concluído"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                (if (book.pageIsApprox) tr("Aprox. página ") else tr("Página ")) + tr("{0} de {1}", book.currentPage, book.totalPages),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (book.pageIsApprox) {
                                Text(
                                    tr("Calculada pela porcentagem informada"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            Text(
                                if (book.pagesLeft > 0) tr("Faltam {0}", Fmt.pages(book.pagesLeft)) else tr("Leitura concluída 🎉"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(16.dp))
                            when (book.status) {
                                ReadingStatus.READING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { showProgress = true }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (book.trackByPercent) tr("Atualizar %") else tr("Progresso"))
                                    }
                                    FilledTonalButton(onClick = { nav.session(book.id) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Timer, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Cronometrar"))
                                    }
                                }
                                ReadingStatus.READ -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { vm.setStatus(book.id, ReadingStatus.READING) }) {
                                        Icon(Icons.Filled.Replay, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Reler"))
                                    }
                                    OutlinedButton(onClick = { showProgress = true }) { Text(tr("Corrigir página")) }
                                }
                                ReadingStatus.ABANDONED -> Button(onClick = { vm.setStatus(book.id, ReadingStatus.READING) }) {
                                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Retomar leitura"))
                                }
                                else -> {}
                            }
                        }
                    }
                }
            }

            // ---------- KOReader ----------
            if (book.koreaderFile.isNotBlank()) {
                item {
                    DetailCard(tr("Sincronizado com o KOReader")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Sync, null, tint = cs.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(book.koreaderFile, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    if (book.koreaderSyncedAt > 0) tr("Última leitura no Kindle: {0}", Fmt.date(book.koreaderSyncedAt))
                                    else tr("Ainda sem progresso recebido"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(
                                onClick = { vm.syncKoreader { msg -> scope.launch { snackbar.showSnackbar(msg) } } },
                                enabled = !vm.kosyncBusy,
                            ) { Text(if (vm.kosyncBusy) "…" else tr("Sincronizar")) }
                        }
                    }
                }
            }

            // ---------- Ritmo / previsão ----------
            engine.estimate(book)?.let { est ->
                item {
                    DetailCard(tr("Seu ritmo")) {
                        if (est.daysLeft != null && est.finishDate != null) {
                            InfoRow(
                                Icons.Filled.Event,
                                tr("Previsão de término"),
                                "~${Fmt.days(est.daysLeft)} · ${Fmt.dayMonth(est.finishDate)}",
                            )
                            InfoRow(Icons.Filled.Speed, tr("Ritmo recente"), tr("{0} pág./dia", Fmt.decimal(est.pagesPerDay, 0)))
                        } else {
                            InfoRow(Icons.Filled.Event, tr("Previsão de término"), tr("Registre leituras para calcular"))
                        }
                        InfoRow(Icons.Filled.TrackChanges, tr("Para terminar em 1 semana"), tr("{0} pág./dia", est.pagesPerDayForWeek))
                        est.hoursLeft?.let { h ->
                            InfoRow(Icons.Filled.Timer, tr("Tempo de leitura restante"), "~${Fmt.minutes((h * 60).toInt().coerceAtLeast(1))}")
                        }
                    }
                }
            }

            // ---------- Plano de leitura ----------
            if (book.status != ReadingStatus.READ || book.plan != null) {
                item { PlanCard(vm, data, book) }
            }

            // ---------- Avaliação ----------
            item {
                DetailCard(tr("Sua avaliação")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RatingBar(book.rating, onRate = { vm.setRating(book.id, it) }, size = 34.dp)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { vm.toggleFavorite(book.id) }) {
                            Icon(
                                if (book.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = tr("Favorito"),
                                tint = if (book.favorite) cs.tertiary else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ---------- Anotações ----------
            item {
                DetailCard(tr("Anotações e resenha")) {
                    Surface(
                        onClick = { showReview = true },
                        shape = MaterialTheme.shapes.small,
                        color = cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            book.review.ifBlank { tr("Toque para escrever o que achou, citações favoritas, anotações…") },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (book.review.isBlank()) cs.onSurfaceVariant else cs.onSurface,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // ---------- Trechos ----------
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (quotes.isNotEmpty()) tr("Trechos ({0})", quotes.size) else tr("Trechos"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { newQuote = true }) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Adicionar trecho"))
                    }
                }
            }
            if (quotes.isEmpty()) {
                item {
                    Text(
                        tr("Guarde frases marcantes: fotografe a página e o texto é lido automaticamente."),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            } else {
                items(quotes.take(5), key = { "q_" + it.id }) { q ->
                    QuoteCard(
                        quote = q,
                        book = book,
                        showBook = false,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        onFavorite = { vm.toggleQuoteFavorite(q.id) },
                        onEdit = { quoteEditor = q },
                        onDelete = { quoteToDelete = q },
                    )
                }
                if (quotes.size > 5) {
                    item {
                        TextButton(onClick = { nav.quotes() }, modifier = Modifier.padding(horizontal = 12.dp)) { Text(tr("Ver todos os trechos")) }
                    }
                }
            }

            // ---------- Informações ----------
            item {
                DetailCard(tr("Detalhes da leitura")) {
                    InfoRow(Icons.Filled.Add, tr("Adicionado em"), Fmt.date(book.addedAt))
                    when {
                        book.startedAt != null -> InfoRow(Icons.Filled.PlayArrow, tr("Início da leitura"), Fmt.date(book.startedAt))
                        book.startUnknown -> InfoRow(Icons.Filled.PlayArrow, tr("Início da leitura"), tr("Sem data de início"))
                    }
                    if (book.year.isNotBlank()) InfoRow(Icons.Filled.HistoryEdu, tr("Publicação original"), book.year)
                    if (book.editionYear.isNotBlank()) InfoRow(Icons.Filled.Book, tr("Esta edição"), book.editionYear)
                    if (book.finishUnknown && book.finishDates.isNotEmpty()) {
                        InfoRow(Icons.Filled.CheckCircle, tr("Concluído em"), tr("Sem data de término"))
                    } else if (book.finishDates.isNotEmpty()) {
                        InfoRow(Icons.Filled.CheckCircle, tr("Concluído em"), Fmt.date(book.finishDates.max()))
                        if (book.timesRead > 1) InfoRow(Icons.Filled.Repeat, tr("Vezes lido"), "${book.timesRead}")
                    }
                    val minutes = engine.bookMinutes(book.id)
                    if (minutes > 0) InfoRow(Icons.Filled.Timer, tr("Tempo cronometrado"), Fmt.minutes(minutes))
                    InfoRow(Icons.Filled.Description, tr("Registros de leitura"), "${sessions.size}")
                    if (book.isbn.isNotBlank()) InfoRow(Icons.Filled.Info, "ISBN", book.isbn)
                }
            }

            // ---------- Mídias relacionadas ----------
            item { RelatedMediaSection(vm, book) }

            // ---------- Histórico ----------
            if (sessions.isNotEmpty()) {
                item {
                    Text(
                        tr("Histórico"),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
                    )
                }
                items(sessions.take(100), key = { it.id }) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(cs.primary)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Fmt.date(LocalDate.ofEpochDay(s.epochDay)), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                buildString {
                                    append("p. ${s.fromPage} → ${s.toPage}")
                                    if (s.minutes > 0) append(" · ${Fmt.minutes(s.minutes)}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Text(
                            if (s.pages > 0) tr("+{0} pág.", s.pages) else "—",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                        )
                        IconButton(onClick = { sessionToDelete = s }) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("Remover registro"), tint = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Barra superior transparente sobre o cabeçalho
        TopAppBar(
            title = {},
            navigationIcon = {
                IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) }
            },
            actions = {
                IconButton(onClick = { nav.editBook(book.id) }) { Icon(Icons.Filled.Edit, tr("Editar")) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Mais opções")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(tr("Excluir livro")) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    if (showProgress) {
        ProgressDialog(
            book = book,
            onDismiss = { showProgress = false },
            onSave = { vm.saveProgress(book.id, it) },
            suggestBaseline = remember(book.id) { vm.suggestBaseline(book) },
        )
    }
    if (showReview) {
        TextInputDialog(
            title = tr("Anotações e resenha"),
            initial = book.review,
            label = tr("O que você achou?"),
            multiline = true,
            onDismiss = { showReview = false },
            onConfirm = { vm.setReview(book.id, it) },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = tr("Excluir livro?"),
            message = tr("\"{0}\" e todo o histórico de leitura dele serão apagados. Suas conquistas continuam.", book.title),
            confirmLabel = tr("Excluir"),
            destructive = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                nav.back()
                vm.deleteBook(book.id)
            },
        )
    }
    if (newQuote || quoteEditor != null) {
        QuoteEditorDialog(
            book = book,
            initial = quoteEditor,
            onDismiss = { newQuote = false; quoteEditor = null },
            onSave = { vm.saveQuote(it) },
            recognize = { uri, ok, err -> vm.recognizeText(uri, ok, err) },
        )
    }
    quoteToDelete?.let { q ->
        ConfirmDialog(
            title = tr("Excluir trecho?"),
            message = q.text.take(140),
            confirmLabel = tr("Excluir"),
            destructive = true,
            onDismiss = { quoteToDelete = null },
            onConfirm = { vm.deleteQuote(q.id) },
        )
    }

    sessionToDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text(tr("Registro de {0}", Fmt.date(LocalDate.ofEpochDay(s.epochDay)))) },
            text = {
                Text(
                    "${Fmt.pages(s.pages)} (p. ${s.fromPage} → ${s.toPage}).\n\n" +
                        tr("• Só tirar das estatísticas: mantém a página atual (use quando eram páginas lidas antes, não neste dia).\n") +
                        tr("• Desfazer leitura: apaga o registro; se for o mais recente, a página volta para {0}.", s.fromPage)
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.discountSession(s.id); sessionToDelete = null }) { Text(tr("Só tirar das estatísticas")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { sessionToDelete = null }) { Text(tr("Cancelar")) }
                    TextButton(onClick = { vm.deleteSession(s.id); sessionToDelete = null }) {
                        Text(tr("Desfazer leitura"), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DetailCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End)
    }
}
