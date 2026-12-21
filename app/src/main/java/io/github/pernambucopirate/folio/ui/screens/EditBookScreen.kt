@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private fun localToUtcMidnight(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcMidnightToLocalNoon(utc: Long): Long =
    Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate()
        .atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditBookScreen(vm: AppViewModel, data: LibraryData, nav: Nav, bookId: String?) {
    val existing = remember(bookId) { bookId?.let { data.book(it) } }
    if (bookId != null && existing == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    val draft = remember { if (existing == null) vm.draft else null }
    val scope = rememberCoroutineScope()

    var title by rememberSaveable { mutableStateOf(existing?.title ?: draft?.title.orEmpty()) }
    var author by rememberSaveable { mutableStateOf(existing?.author ?: draft?.author.orEmpty()) }
    var pagesText by rememberSaveable {
        mutableStateOf((existing?.totalPages ?: draft?.totalPages ?: 0).let { if (it > 0) it.toString() else "" })
    }
    // Lista de gêneros guardada como texto separado por "|" (sobrevive à rotação de tela).
    var genresText by rememberSaveable {
        mutableStateOf(
            (existing?.allGenres
                ?: draft?.genre.orEmpty().split(',', ';', '/').map { StatsEngine.normalizeGenre(it) }.filter { it.isNotBlank() })
                .joinToString("|")
        )
    }
    val genres = genresText.split('|').filter { it.isNotBlank() }
    var publisher by rememberSaveable { mutableStateOf(existing?.publisher ?: draft?.publisher.orEmpty()) }
    var year by rememberSaveable { mutableStateOf(existing?.year ?: draft?.year.orEmpty()) }
    var editionYear by rememberSaveable { mutableStateOf(existing?.editionYear ?: draft?.editionYear.orEmpty()) }
    // Início da leitura: "today", "date" ou "unknown"
    var startMode by rememberSaveable {
        mutableStateOf(
            when {
                existing == null -> "today"
                existing.startUnknown || existing.startedAt == null -> "unknown"
                else -> "date"
            }
        )
    }
    var startDate by rememberSaveable { mutableStateOf(existing?.startedAt) }
    var showStartPicker by remember { mutableStateOf(false) }
    var isbn by rememberSaveable { mutableStateOf(existing?.isbn ?: draft?.isbn.orEmpty()) }
    var koreaderFile by rememberSaveable { mutableStateOf(existing?.koreaderFile.orEmpty()) }
    var cover by rememberSaveable { mutableStateOf(existing?.coverUrl ?: draft?.coverUrl) }
    var format by rememberSaveable { mutableStateOf(existing?.format ?: BookFormat.PHYSICAL) }
    var status by rememberSaveable { mutableStateOf(ReadingStatus.WANT_TO_READ) }
    var currentPageText by rememberSaveable { mutableStateOf("") }
    var trackByPercent by rememberSaveable { mutableStateOf(existing?.trackByPercent ?: false) }
    var finishedAt by rememberSaveable { mutableStateOf<Long?>(existing?.finishedAt) }
    var finishUnknown by rememberSaveable { mutableStateOf(existing?.finishUnknown ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var triedSave by remember { mutableStateOf(false) }
    var loadingCover by remember { mutableStateOf(false) }

    val pages = pagesText.toIntOrNull() ?: 0
    val titleError = triedSave && title.isBlank()
    val pagesError = triedSave && (pages <= 0 || pages > 30000)
    // No modo porcentagem, o campo recebe a % (Kindle) e a página é estimada.
    val startPercent: Double? = if (trackByPercent) currentPageText.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) else null
    val currentPage = if (trackByPercent) {
        startPercent?.let { LibraryOps.pageForPercent(it, pages) } ?: 0
    } else currentPageText.toIntOrNull()?.coerceIn(0, pages.coerceAtLeast(0)) ?: 0

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            loadingCover = true
            scope.launch {
                vm.importCover(uri)?.let { cover = it }
                loadingCover = false
            }
        }
    }

    val genreSuggestions = remember(data) {
        (data.customGenres + data.books.flatMap { it.allGenres } + COMMON_GENRES).distinctBy { it.lowercase() }
    }

    fun save() {
        triedSave = true
        if (title.isBlank() || pages <= 0 || pages > 30000) return
        val now = System.currentTimeMillis()
        if (existing != null) {
            val updated = existing.copy(
                title = title.trim(), author = author.trim(), totalPages = pages,
                // Se a página veio de uma %, recalcula para o novo total de páginas.
                currentPage = existing.exactPercent?.let { LibraryOps.pageForPercent(it, pages) }
                    ?: existing.currentPage.coerceAtMost(pages),
                genres = genres, genre = genres.joinToString(", "), publisher = publisher.trim(), year = year.trim(), isbn = isbn.trim(),
                coverUrl = cover, format = format, trackByPercent = trackByPercent,
                koreaderFile = koreaderFile.trim(),
                koreaderSyncedAt = if (koreaderFile.trim() != existing.koreaderFile) 0L else existing.koreaderSyncedAt,
                editionYear = editionYear.trim(),
            ).let { b ->
                if (existing.status == ReadingStatus.WANT_TO_READ) b
                else when (startMode) {
                    "unknown" -> b.copy(startedAt = null, startUnknown = true)
                    "today" -> b.copy(startedAt = existing.startedAt?.takeIf { LibraryOps.epochDayOf(it) == LibraryOps.epochDayOf(now) } ?: now, startUnknown = false)
                    else -> b.copy(startedAt = startDate ?: existing.startedAt ?: now, startUnknown = false)
                }
            }
            vm.saveBook(updated, existing.coverUrl)
            nav.back()
        } else {
            val id = LibraryOps.newId()
            var book = Book(
                id = id, title = title.trim(), author = author.trim(), totalPages = pages,
                genres = genres, genre = genres.joinToString(", "), publisher = publisher.trim(), year = year.trim(), isbn = isbn.trim(),
                coverUrl = cover, format = format, addedAt = now, trackByPercent = trackByPercent,
                koreaderFile = koreaderFile.trim(),
                editionYear = editionYear.trim(),
            )
            val chosenStart: Long? = when (startMode) {
                "unknown" -> null
                "date" -> startDate ?: now
                else -> now
            }
            val unknownStart = startMode == "unknown"
            val startExact = startPercent?.takeIf { it > 0.0 && it < 100.0 }
            book = when (status) {
                ReadingStatus.READING -> book.copy(status = ReadingStatus.READING, startedAt = chosenStart, startUnknown = unknownStart, currentPage = currentPage, exactPercent = startExact)
                ReadingStatus.READ -> book.copy(
                    status = ReadingStatus.READ, startedAt = chosenStart, startUnknown = unknownStart, currentPage = pages,
                    // Sem data de término: guarda um marcador (now) para o livro contar como lido, mas sem dia nas estatísticas.
                    finishDates = listOf(if (finishUnknown) (existing?.finishDates?.firstOrNull() ?: now) else (finishedAt ?: now)),
                    finishUnknown = finishUnknown,
                )
                ReadingStatus.ABANDONED -> book.copy(status = ReadingStatus.ABANDONED, startedAt = chosenStart, startUnknown = unknownStart, currentPage = currentPage, exactPercent = startExact)
                ReadingStatus.WANT_TO_READ -> book
            }
            vm.saveBook(book, null)
            vm.draft = null
            vm.resetSearch()
            nav.bookAfterCreate(id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing != null) tr("Editar livro") else tr("Novo livro")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
                actions = { TextButton(onClick = { save() }) { Text(tr("Salvar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Capa
            Row(verticalAlignment = Alignment.CenterVertically) {
                BookCover(title.ifBlank { tr("Sem título") }, author, cover, Modifier.width(96.dp))
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !loadingCover,
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (loadingCover) tr("Carregando…") else tr("Escolher capa"))
                    }
                    if (cover != null) {
                        TextButton(onClick = { cover = null }) { Text(tr("Usar capa gerada")) }
                    }
                }
            }

            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text(tr("Título *")) },
                isError = titleError,
                supportingText = if (titleError) { { Text(tr("Informe o título")) } } else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = author, onValueChange = { author = it },
                label = { Text(tr("Autor(a)")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = pagesText, onValueChange = { pagesText = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text(tr("Número de páginas *")) },
                isError = pagesError,
                supportingText = {
                    Text(
                        when {
                            pagesError -> tr("Informe o total de páginas (usado para calcular a porcentagem)")
                            trackByPercent -> tr("Use o nº de páginas da edição impressa: é a base para estimar a página pela %")
                            else -> tr("A porcentagem lida é calculada a partir deste número")
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            GenreSelector(
                selected = genres,
                suggestions = genreSuggestions,
                icons = data.genreIcons,
                onChange = { genresText = it.joinToString("|") },
                onCreate = { vm.addCustomGenre(it) },
            )

            Text(tr("Formato"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookFormat.entries.forEach { f ->
                    FilterChip(
                        selected = format == f,
                        onClick = {
                            format = f
                            // E-book costuma mostrar só a porcentagem: já sugere esse modo.
                            if (existing == null && f == BookFormat.EBOOK) trackByPercent = true
                        },
                        label = { Text(f.label) },
                    )
                }
            }
            Surface(
                onClick = { trackByPercent = !trackByPercent; currentPageText = "" },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Atualizar por porcentagem"), style = MaterialTheme.typography.titleSmall)
                        Text(
                            tr("Para Kindle e e-readers: você informa a % e o app calcula a página aproximada."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(checked = trackByPercent, onCheckedChange = { trackByPercent = it; currentPageText = "" })
                }
            }

            if (existing == null) {
                Text(tr("Status"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingStatus.entries.forEach { s ->
                        FilterChip(selected = status == s, onClick = {
                            status = s
                            // Livro já lido: o padrão é não inventar uma data de início.
                            startMode = if (s == ReadingStatus.READ) "unknown" else if (startMode == "unknown" && startDate == null) "today" else startMode
                        }, label = { Text(s.label) })
                    }
                }
                when (status) {
                    ReadingStatus.READING, ReadingStatus.ABANDONED -> OutlinedTextField(
                        value = currentPageText,
                        onValueChange = { v ->
                            currentPageText = if (trackByPercent) v.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5)
                            else v.filter { c -> c.isDigit() }.take(5)
                        },
                        label = { Text(if (trackByPercent) tr("Quantos % você já leu?") else tr("Em que página você está?")) },
                        suffix = if (trackByPercent) { { Text("%") } } else null,
                        supportingText = {
                            Text(
                                when {
                                    pages <= 0 -> tr("Opcional")
                                    trackByPercent -> tr("≈ página {0} de {1} — leituras de antes de hoje não entram nas estatísticas diárias", currentPage, pages)
                                    else -> tr("{0}% lido — páginas lidas antes de hoje não entram nas estatísticas diárias", currentPage * 100 / pages)
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = if (trackByPercent) KeyboardType.Decimal else KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ReadingStatus.READ -> {
                        OutlinedButton(
                            onClick = { finishUnknown = false; showDatePicker = true },
                            enabled = !finishUnknown,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Event, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (finishUnknown) tr("Sem data de término")
                                else tr("Terminei em: ") + Fmt.date(finishedAt ?: System.currentTimeMillis())
                            )
                        }
                        FilterChip(
                            selected = finishUnknown,
                            onClick = { finishUnknown = !finishUnknown; if (finishUnknown) finishedAt = null },
                            label = { Text(tr("Sem data de término")) },
                        )
                        if (finishUnknown) {
                            Text(
                                tr("Conta como lido, mas o dia da conclusão não entra nas estatísticas por dia nem na retrospectiva."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    ReadingStatus.WANT_TO_READ -> {}
                }
            }

            val showStart = if (existing == null) status != ReadingStatus.WANT_TO_READ else existing.status != ReadingStatus.WANT_TO_READ
            if (showStart) {
                Text(tr("Início da leitura"), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = startMode == "today", onClick = { startMode = "today" }, label = { Text(tr("Hoje")) })
                    FilterChip(
                        selected = startMode == "date",
                        onClick = { showStartPicker = true },
                        label = { Text(if (startMode == "date" && startDate != null) Fmt.date(startDate!!) else tr("Escolher data")) },
                        leadingIcon = { Icon(Icons.Filled.Event, null, Modifier.size(16.dp)) },
                    )
                    FilterChip(selected = startMode == "unknown", onClick = { startMode = "unknown" }, label = { Text(tr("Sem data de início")) })
                }
                Text(
                    when (startMode) {
                        "unknown" -> tr("O app não vai inventar uma data. As páginas que você já leu ficam fora das estatísticas por dia — só conta o que registrar daqui em diante.")
                        "date" -> tr("Usada no tempo de leitura do livro. As páginas já lidas não entram como lidas num único dia.")
                        else -> tr("Comecei hoje.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(tr("Mais detalhes (opcional)"), style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = publisher, onValueChange = { publisher = it },
                label = { Text(tr("Editora")) }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = year, onValueChange = { year = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text(tr("Ano de publicação original")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = editionYear, onValueChange = { editionYear = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text(tr("Ano de publicação da edição")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("O ano original é o usado nos filtros por século da estante."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = { if (year.isBlank()) year = editionYear else editionYear = year },
                    enabled = year.isNotBlank() || editionYear.isNotBlank(),
                ) {
                    Icon(Icons.Filled.Link, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Mesmo ano"))
                }
            }
            OutlinedTextField(
                value = isbn, onValueChange = { isbn = it.take(17) },
                label = { Text("ISBN") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = koreaderFile, onValueChange = { koreaderFile = it },
                label = { Text(tr("Arquivo no KOReader (Kindle)")) },
                placeholder = { Text(tr("ex.: Duna - Frank Herbert.epub")) },
                supportingText = {
                    Text(tr("Nome exato do arquivo, com a extensão. No KOReader, em Sincronização de progresso, use a correspondência por nome de arquivo."))
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (existing != null) tr("Salvar alterações") else tr("Adicionar à estante"))
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localToUtcMidnight(startDate ?: System.currentTimeMillis()))
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDate = utcMidnightToLocalNoon(it); startMode = "date" }
                    showStartPicker = false
                }) { Text(tr("OK")) }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text(tr("Cancelar")) } },
        ) {
            DatePicker(state = state)
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = localToUtcMidnight(finishedAt ?: System.currentTimeMillis()))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { finishedAt = utcMidnightToLocalNoon(it); finishUnknown = false }
                    showDatePicker = false
                }) { Text(tr("OK")) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(tr("Cancelar")) } },
        ) {
            DatePicker(state = state)
        }
    }
}
