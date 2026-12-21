@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.data.Quote
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.ConfirmDialog
import io.github.pernambucopirate.folio.ui.components.EmptyState
import io.github.pernambucopirate.folio.ui.components.QuoteCard
import io.github.pernambucopirate.folio.ui.components.QuoteEditorDialog

@Composable
fun QuotesScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var bookFilter by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Quote?>(null) }
    var deleting by remember { mutableStateOf<Quote?>(null) }

    val booksWithQuotes = remember(data) {
        data.quotes.map { it.bookId }.distinct().mapNotNull { data.book(it) }.sortedBy { it.title.lowercase() }
    }
    val shown = remember(data, query, onlyFavorites, bookFilter) {
        val q = query.trim().lowercase()
        data.quotes
            .filter { !onlyFavorites || it.favorite }
            .filter { bookFilter == null || it.bookId == bookFilter }
            .filter { q.isEmpty() || it.text.lowercase().contains(q) || it.note.lowercase().contains(q) || data.book(it.bookId)?.title?.lowercase()?.contains(q) == true }
            .sortedByDescending { it.createdAt }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Trechos favoritos")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (data.quotes.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.FormatQuote,
                    title = tr("Nenhum trecho ainda"),
                    message = tr("Abra um livro e toque em \"Adicionar trecho\". Dá para fotografar a página e o texto é lido sozinho."),
                )
                return@Column
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(tr("Buscar nos trechos")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterChip(selected = onlyFavorites, onClick = { onlyFavorites = !onlyFavorites }, label = { Text(tr("Favoritos")) }) }
                item { FilterChip(selected = bookFilter == null, onClick = { bookFilter = null }, label = { Text(tr("Todos os livros")) }) }
                items(booksWithQuotes, key = { it.id }) { b ->
                    FilterChip(selected = bookFilter == b.id, onClick = { bookFilter = b.id }, label = { Text(b.title, maxLines = 1) })
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(tr("{0} trecho(s)", shown.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(shown, key = { it.id }) { q ->
                    QuoteCard(
                        quote = q,
                        book = data.book(q.bookId),
                        onFavorite = { vm.toggleQuoteFavorite(q.id) },
                        onEdit = { editing = q },
                        onDelete = { deleting = q },
                        onOpenBook = { nav.book(q.bookId) },
                    )
                }
            }
        }
    }

    editing?.let { q ->
        data.book(q.bookId)?.let { b ->
            QuoteEditorDialog(
                book = b,
                initial = q,
                onDismiss = { editing = null },
                onSave = { vm.saveQuote(it) },
                recognize = { uri, ok, err -> vm.recognizeText(uri, ok, err) },
            )
        }
    }
    deleting?.let { q ->
        ConfirmDialog(
            title = tr("Excluir trecho?"),
            message = q.text.take(140),
            confirmLabel = tr("Excluir"),
            destructive = true,
            onDismiss = { deleting = null },
            onConfirm = { vm.deleteQuote(q.id) },
        )
    }
}
