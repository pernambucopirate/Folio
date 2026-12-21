@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.components.*

/** Barra de resumo no topo de "Lendo", "Lidos" e "Quero ler". */
@Composable
internal fun ShelfSummaryBar(filter: LibFilter, s: ShelfSummary, dailyGoal: Int) {
    val cs = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = cs.primaryContainer.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            when (filter) {
                LibFilter.READING -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Lendo agora"), style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer)
                            Text(
                                tr("{0} de {1}", Fmt.number(s.readPages), Fmt.pages(s.totalPages)),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                tr("{0} somados · faltam {1}", Fmt.books(s.books), Fmt.pages((s.totalPages - s.readPages).coerceAtLeast(0))),
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            )
                        }
                        Text(Fmt.percent(s.percent), style = MaterialTheme.typography.headlineMedium, color = cs.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    PillProgress(s.progress, Modifier.fillMaxWidth(), height = 6.dp)
                }
                LibFilter.READ -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoStories, null, tint = cs.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Total de páginas lidas"), style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer)
                            Text(Fmt.pages(s.readPages), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                tr("em {0} · média de {1} por livro", Fmt.books(s.books), Fmt.pages(if (s.books == 0) 0 else s.readPages / s.books)),
                                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    val left = (s.totalPages - s.readPages).coerceAtLeast(0)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bookmarks, null, tint = cs.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Fila de leitura"), style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer)
                            Text(Fmt.pages(left), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            if (dailyGoal > 0) {
                                Text(
                                    tr("{0} · ≈ {1} na sua meta de {2}/dia", Fmt.books(s.books), Fmt.days((left + dailyGoal - 1) / dailyGoal), Fmt.pages(dailyGoal)),
                                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Chips dos filtros ativos (toque para remover). */
@Composable
internal fun ActiveFiltersRow(f: LibraryFilters, data: LibraryData, onChange: (LibraryFilters) -> Unit) {
    val authorNames = remember(data.books) {
        data.books.flatMap { it.authorList }.associateBy { normalizeAuthor(it) }
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        @Composable
        fun chip(text: String, remove: () -> LibraryFilters) {
            InputChip(
                selected = true,
                onClick = { onChange(remove()) },
                label = { Text(text) },
                trailingIcon = { Icon(Icons.Filled.Close, tr("Remover"), Modifier.size(16.dp)) },
            )
        }
        f.genres.forEach { g -> chip(g) { f.copy(genres = f.genres - g) } }
        if (f.noGenre) chip(tr("Sem gênero")) { f.copy(noGenre = false) }
        f.authors.forEach { a -> chip(authorNames[a] ?: a) { f.copy(authors = f.authors - a) } }
        f.centuries.forEach { c -> chip(tr("Séc. {0}", romanCentury(c))) { f.copy(centuries = f.centuries - c) } }
        f.pageRanges.forEach { p -> chip(tr("{0} pág.", p.label)) { f.copy(pageRanges = f.pageRanges - p) } }
        f.formats.forEach { fm -> chip(fm.label) { f.copy(formats = f.formats - fm) } }
        if (f.minRating > 0) chip(tr("{0}★ ou mais", f.minRating)) { f.copy(minRating = 0) }
        if (f.withReview) chip(tr("Com resenha")) { f.copy(withReview = false) }
        if (f.withQuotes) chip(tr("Com trechos")) { f.copy(withQuotes = false) }
        if (f.rereads) chip(tr("Relidos")) { f.copy(rereads = false) }
        TextButton(onClick = { onChange(LibraryFilters()) }) { Text(tr("Limpar")) }
    }
}

/** Painel inferior com todos os filtros da estante. */
@Composable
internal fun LibraryFilterSheet(
    data: LibraryData,
    current: LibraryFilters,
    preview: (LibraryFilters) -> Int,
    onApply: (LibraryFilters) -> Unit,
    onDismiss: () -> Unit,
) {
    var f by remember { mutableStateOf(current) }
    var allAuthors by remember { mutableStateOf(false) }
    var authorQuery by remember { mutableStateOf("") }
    val opts = remember(data.books) { LibraryFiltering.options(data.books) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Filtros"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (!f.isEmpty) TextButton(onClick = { f = LibraryFilters() }) { Text(tr("Limpar tudo")) }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterSection(tr("Gênero"), Icons.Filled.Category) {
                    if (opts.genres.isEmpty()) HintText(tr("Nenhum livro com gênero ainda."))
                    opts.genres.forEach { (g, n) ->
                        val on = g in f.genres
                        FilterChip(
                            selected = on,
                            onClick = { f = f.copy(genres = if (on) f.genres - g else f.genres + g, noGenre = false) },
                            label = { Text("$g · $n") },
                            leadingIcon = { Icon(genreIcon(g, data.genreIcons), null, Modifier.size(16.dp)) },
                        )
                    }
                    FilterChip(
                        selected = f.noGenre,
                        onClick = { f = f.copy(noGenre = !f.noGenre, genres = emptySet()) },
                        label = { Text(tr("Sem gênero")) },
                    )
                }

                FilterSection(tr("Autor"), Icons.Filled.Person) {
                    if (opts.authors.size > 12) {
                        OutlinedTextField(
                            value = authorQuery, onValueChange = { authorQuery = it },
                            placeholder = { Text(tr("Procurar autor")) },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    val q = authorQuery.trim().lowercase()
                    val list = opts.authors.filter { q.isEmpty() || it.second.lowercase().contains(q) }
                    val shown = if (allAuthors || q.isNotEmpty()) list else list.take(12)
                    if (opts.authors.isEmpty()) HintText(tr("Nenhum autor cadastrado."))
                    shown.forEach { (key, name, n) ->
                        val on = key in f.authors
                        FilterChip(
                            selected = on,
                            onClick = { f = f.copy(authors = if (on) f.authors - key else f.authors + key) },
                            label = { Text("$name · $n") },
                            leadingIcon = { AuthorAvatar(name, data.authorPhotos[key], size = 20.dp) },
                        )
                    }
                    if (!allAuthors && q.isEmpty() && list.size > 12) {
                        TextButton(onClick = { allAuthors = true }) { Text(tr("Ver todos ({0})", list.size)) }
                    }
                }

                FilterSection(tr("Século da publicação original"), Icons.Filled.HistoryEdu) {
                    if (opts.centuries.isEmpty()) HintText(tr("Preencha o ano de publicação original dos livros para filtrar por século."))
                    opts.centuries.forEach { (c, n) ->
                        val on = c in f.centuries
                        FilterChip(
                            selected = on,
                            onClick = { f = f.copy(centuries = if (on) f.centuries - c else f.centuries + c) },
                            label = { Text(tr("Séc. {0} · {1}", romanCentury(c), n)) },
                        )
                    }
                }

                FilterSection(tr("Número de páginas"), Icons.Filled.Description) {
                    PageRange.entries.forEach { p ->
                        val on = p in f.pageRanges
                        FilterChip(
                            selected = on,
                            onClick = { f = f.copy(pageRanges = if (on) f.pageRanges - p else f.pageRanges + p) },
                            label = { Text(p.label) },
                        )
                    }
                }

                FilterSection(tr("Formato"), Icons.Filled.Devices) {
                    BookFormat.entries.forEach { fm ->
                        val on = fm in f.formats
                        FilterChip(
                            selected = on,
                            onClick = { f = f.copy(formats = if (on) f.formats - fm else f.formats + fm) },
                            label = { Text(fm.label) },
                        )
                    }
                }

                FilterSection(tr("Nota mínima"), Icons.Filled.Star) {
                    (1..5).forEach { r ->
                        FilterChip(
                            selected = f.minRating == r,
                            onClick = { f = f.copy(minRating = if (f.minRating == r) 0 else r) },
                            label = { Text(if (r == 5) "5★" else "$r★ +") },
                        )
                    }
                }

                FilterSection(tr("Outros"), Icons.Filled.MoreHoriz) {
                    FilterChip(selected = f.withReview, onClick = { f = f.copy(withReview = !f.withReview) }, label = { Text(tr("Com resenha")) })
                    FilterChip(selected = f.withQuotes, onClick = { f = f.copy(withQuotes = !f.withQuotes) }, label = { Text(tr("Com trechos salvos")) })
                    FilterChip(selected = f.rereads, onClick = { f = f.copy(rereads = !f.rereads) }, label = { Text(tr("Relidos")) })
                }
                Spacer(Modifier.height(8.dp))
            }
            val count = preview(f)
            Button(
                onClick = { onApply(f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
            ) {
                Text(if (count == 1) tr("Ver 1 livro") else tr("Ver {0} livros", Fmt.number(count)))
            }
        }
    }
}

@Composable
private fun FilterSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable FlowRowScope.() -> Unit) {
    Column(Modifier.padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = content,
        )
    }
}

@Composable
private fun HintText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
