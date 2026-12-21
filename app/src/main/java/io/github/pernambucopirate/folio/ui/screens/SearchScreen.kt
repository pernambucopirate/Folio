@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import io.github.pernambucopirate.folio.media.Media
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.BookDraft
import io.github.pernambucopirate.folio.data.Fmt
import io.github.pernambucopirate.folio.data.SearchResult
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.BookCover
import io.github.pernambucopirate.folio.ui.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(vm: AppViewModel, nav: Nav) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    var scanMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { if (vm.searchQuery.isEmpty()) runCatching { focus.requestFocus() } }

    fun doSearch() {
        keyboard?.hide()
        vm.search()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Adicionar livro")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            OutlinedTextField(
                value = vm.searchQuery,
                onValueChange = { vm.searchQuery = it },
                placeholder = { Text(tr("Título, autor ou ISBN")) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (vm.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { vm.searchQuery = "" }) { Icon(Icons.Filled.Close, tr("Limpar")) }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() }),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focus),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { doSearch() }, enabled = vm.searchQuery.isNotBlank() && !vm.searching, modifier = Modifier.weight(1f)) {
                    Text(tr("Buscar online"))
                }
                OutlinedButton(
                    onClick = {
                        vm.draft = BookDraft(title = vm.searchQuery.trim())
                        nav.newBookForm()
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Manual"))
                }
            }
            FilledTonalButton(
                onClick = {
                    scanMessage = null
                    Media.scanIsbn(
                        context,
                        onResult = { code ->
                            if (!code.isNullOrBlank()) {
                                vm.searchQuery = code
                                doSearch()
                            }
                        },
                        onError = { scanMessage = it },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Escanear código de barras (ISBN)"))
            }
            scanMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
            }
            Spacer(Modifier.height(8.dp))

            when {
                vm.searching -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(48.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                vm.searchError != null -> EmptyState(
                    icon = Icons.Filled.CloudOff,
                    title = tr("Sem conexão"),
                    message = vm.searchError ?: "",
                    actionLabel = tr("Cadastrar manualmente"),
                    onAction = {
                        vm.draft = BookDraft(title = vm.searchQuery.trim())
                        nav.newBookForm()
                    },
                )

                vm.searched && vm.searchResults.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Search,
                    title = tr("Nenhum resultado"),
                    message = tr("Tente outras palavras ou cadastre o livro manualmente."),
                )

                vm.searchResults.isEmpty() -> Text(
                    tr("Busque pelo título, autor ou ISBN. Capa, autor e número de páginas são preenchidos automaticamente ") +
                        tr("(Google Livros e Open Library) e você pode ajustar tudo antes de salvar."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                )

                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(vm.searchResults) { r ->
                        ResultItem(r) {
                            vm.draft = r.toDraft()
                            nav.newBookForm()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultItem(r: SearchResult, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(r.title, r.author, r.coverUrl, Modifier.width(56.dp), corner = 6.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (r.author.isNotBlank()) {
                    Text(r.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val meta = listOfNotNull(
                    if (r.pages > 0) Fmt.pages(r.pages) else tr("páginas não informadas"),
                    r.displayYear.takeIf { it.isNotBlank() },
                    r.publisher.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                Spacer(Modifier.height(4.dp))
                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.AddCircle, contentDescription = tr("Adicionar"), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
