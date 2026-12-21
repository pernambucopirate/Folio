@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*
import io.github.pernambucopirate.folio.ui.theme.Accent
import java.text.Collator
import java.text.Normalizer

enum class LibFilter(val label: String) {
    ALL(tr("Todos")), READING(tr("Lendo")), WANT(tr("Quero ler")), READ(tr("Lidos")), ABANDONED(tr("Abandonados")), FAVORITES(tr("Favoritos"))
}

enum class LibSort(val label: String) {
    RECENT(tr("Mais recentes")), TITLE(tr("Título (A–Z)")), AUTHOR(tr("Autor (A–Z)")), PROGRESS(tr("Progresso")), RATING(tr("Nota")),
    PAGES_DESC(tr("Mais páginas")), PAGES_ASC(tr("Menos páginas")), YEAR_DESC(tr("Publicação (recentes)")), YEAR_ASC(tr("Publicação (antigos)"))
}

private fun String.folded(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

private fun LibFilter.matches(b: Book): Boolean = when (this) {
    LibFilter.ALL -> true
    LibFilter.READING -> b.status == ReadingStatus.READING
    LibFilter.WANT -> b.status == ReadingStatus.WANT_TO_READ
    LibFilter.READ -> b.status == ReadingStatus.READ
    LibFilter.ABANDONED -> b.status == ReadingStatus.ABANDONED
    LibFilter.FAVORITES -> b.favorite
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    var filter by rememberSaveable { mutableStateOf(LibFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(LibSort.RECENT) }
    var grid by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var showPick by remember { mutableStateOf(false) }
    var filters by remember { mutableStateOf(LibraryFilters()) }
    var showFilters by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    val lastActivity = remember(data) {
        data.sessions.groupBy { it.bookId }.mapValues { (_, l) -> l.maxOf { it.timestamp } }
    }
    val quoteBooks = remember(data.quotes) { data.quotes.map { it.bookId }.toSet() }
    // Livros que passam pela busca e pelos filtros avançados (antes da aba de status).
    val base = remember(data, query, filters) {
        val q = query.trim().folded()
        data.books.filter { filters.matches(it, quoteBooks) && LibraryFiltering.matchesQuery(it, q) { s -> s.folded() } }
    }
    val books = remember(base, filter, sort) {
        val collator = Collator.getInstance(Fmt.ptBR)
        val filtered = base.filter { filter.matches(it) }
        when (sort) {
            LibSort.RECENT -> filtered.sortedByDescending { maxOf(lastActivity[it.id] ?: 0L, it.addedAt, it.finishedAt ?: 0L) }
            LibSort.TITLE -> filtered.sortedWith(compareBy(collator) { it.title })
            LibSort.AUTHOR -> filtered.sortedWith(compareBy(collator) { it.author.ifBlank { "￿" } })
            LibSort.PROGRESS -> filtered.sortedByDescending { it.progress }
            LibSort.RATING -> filtered.sortedByDescending { it.rating }
            LibSort.PAGES_DESC -> filtered.sortedByDescending { it.totalPages }
            LibSort.PAGES_ASC -> filtered.sortedBy { it.totalPages }
            LibSort.YEAR_DESC -> filtered.sortedByDescending { it.yearInt ?: Int.MIN_VALUE }
            LibSort.YEAR_ASC -> filtered.sortedBy { it.yearInt ?: Int.MAX_VALUE }
        }
    }
    val addBook = { vm.resetSearch(); nav.addBook() }

    LaunchedEffect(searchOpen) { if (searchOpen) runCatching { focus.requestFocus() } }

    Scaffold(
        topBar = {
            if (searchOpen) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { searchOpen = false; query = "" }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Fechar busca"))
                        }
                    },
                    title = {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(tr("Título, autor, gênero, ISBN…")) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focus),
                        )
                    },
                    actions = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, tr("Limpar")) }
                    },
                )
            } else {
                TopAppBar(
                    title = { Text(tr("Minha estante")) },
                    actions = {
                        IconButton(onClick = { showPick = true }) { Icon(Icons.Filled.Casino, tr("Sortear próxima leitura")) }
                        IconButton(onClick = { searchOpen = true }) { Icon(Icons.Filled.Search, tr("Buscar na estante")) }
                        IconButton(onClick = { showFilters = true }) {
                            BadgedBox(badge = { if (!filters.isEmpty) Badge { Text("${filters.activeCount}") } }) {
                                Icon(Icons.Filled.Tune, tr("Filtros"))
                            }
                        }
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.SortByAlpha, tr("Ordenar")) }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                LibSort.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.label) },
                                        onClick = { sort = s; sortMenu = false },
                                        leadingIcon = { if (s == sort) Icon(Icons.Filled.Check, null) },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { grid = !grid }) {
                            Icon(if (grid) Icons.Filled.ViewAgenda else Icons.Filled.ViewModule, if (grid) tr("Ver em lista") else tr("Ver em grade"))
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                text = { Text(tr("Adicionar")) },
                icon = { Icon(Icons.Filled.Add, null) },
                onClick = addBook,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(LibFilter.entries) { f ->
                    val count = base.count { f.matches(it) }
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text("${f.label} · $count") },
                    )
                }
            }

            if (!filters.isEmpty) {
                ActiveFiltersRow(filters, data) { filters = it }
            }
            val summaryBooks = when (filter) {
                LibFilter.READING, LibFilter.READ, LibFilter.WANT -> books
                else -> null
            }
            if (summaryBooks != null && summaryBooks.isNotEmpty()) {
                ShelfSummaryBar(filter, LibraryFiltering.summary(summaryBooks), data.settings.dailyPageGoal)
            }

            when {
                data.books.isEmpty() -> EmptyState(
                    icon = Icons.Filled.CollectionsBookmark,
                    title = tr("Sua estante está vazia"),
                    message = tr("Busque livros pelo título, autor ou ISBN, ou cadastre manualmente."),
                    actionLabel = tr("Adicionar primeiro livro"),
                    onAction = addBook,
                )
                books.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Search,
                    title = tr("Nada por aqui"),
                    message = when {
                        query.isNotBlank() -> tr("Nenhum livro corresponde a \"{0}\".", query)
                        !filters.isEmpty -> tr("Nenhum livro corresponde aos filtros escolhidos.")
                        else -> tr("Nenhum livro nesta prateleira ainda.")
                    },
                    actionLabel = if (!filters.isEmpty) tr("Limpar filtros") else null,
                    onAction = if (!filters.isEmpty) ({ filters = LibraryFilters() }) else null,
                )
                grid -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(books, key = { it.id }) { b -> GridBookItem(b) { nav.book(b.id) } }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(books, key = { it.id }) { b -> ListBookItem(b) { nav.book(b.id) } }
                }
            }
        }
    }

    if (showFilters) {
        LibraryFilterSheet(
            data = data,
            current = filters,
            preview = { f -> data.books.count { f.matches(it, quoteBooks) && filter.matches(it) } },
            onApply = { filters = it; showFilters = false },
            onDismiss = { showFilters = false },
        )
    }

    if (showPick) {
        RandomPickDialog(
            books = data.books.filter { it.status == ReadingStatus.WANT_TO_READ },
            onDismiss = { showPick = false },
            onStart = { b -> vm.setStatus(b.id, ReadingStatus.READING); nav.book(b.id) },
            onOpen = { b -> nav.book(b.id) },
        )
    }
}

@Composable
private fun GridBookItem(book: Book, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
    ) {
        Box {
            BookCover(book, Modifier.fillMaxWidth())
            if (book.favorite) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF6B8A), modifier = Modifier.size(14.dp))
                }
            }
            if (book.status == ReadingStatus.READING) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(book.percentText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
        if (book.status == ReadingStatus.READING) {
            Spacer(Modifier.height(6.dp))
            PillProgress(book.progress, Modifier.fillMaxWidth(), height = 4.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(book.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (book.author.isNotBlank()) {
            Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (book.rating > 0) {
            Spacer(Modifier.height(2.dp))
            RatingBar(book.rating, onRate = null, size = 13.dp)
        }
    }
}

@Composable
private fun ListBookItem(book: Book, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(book, Modifier.width(56.dp), corner = 6.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        book.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (book.favorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.Favorite, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                    }
                }
                if (book.author.isNotBlank()) {
                    Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(book.status)
                    Spacer(Modifier.width(8.dp))
                    when {
                        book.status == ReadingStatus.READING || book.status == ReadingStatus.ABANDONED -> Text(
                            "${book.percentText} · ${book.pageText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        book.rating > 0 -> RatingBar(book.rating, onRate = null, size = 14.dp)
                        else -> Text(Fmt.pages(book.totalPages), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (book.status == ReadingStatus.READING) {
                    Spacer(Modifier.height(8.dp))
                    PillProgress(book.progress, Modifier.fillMaxWidth(), height = 5.dp)
                }
            }
        }
    }
}
