@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*

private const val TOP = 6

@Composable
private fun BooksPagesToggle(byPages: Boolean, onToggle: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = !byPages, onClick = { onToggle(false) },
            shape = SegmentedButtonDefaults.itemShape(0, 2),
        ) { Text(tr("Quantidade de livros")) }
        SegmentedButton(
            selected = byPages, onClick = { onToggle(true) },
            shape = SegmentedButtonDefaults.itemShape(1, 2),
        ) { Text(tr("Número de páginas")) }
    }
}

private fun rankValue(r: RankItem, byPages: Boolean) = if (byPages) r.pages else r.books
private fun rankText(r: RankItem, byPages: Boolean) = if (byPages) Fmt.pages(r.pages) else Fmt.books(r.books)

@Composable
private fun RankCard(title: String, subtitle: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** "Gêneros que você mais lê", com ícones e alternância livros/páginas. */
@Composable
internal fun GenreRankingCard(
    items: List<RankItem>,
    byPages: Boolean,
    onToggle: (Boolean) -> Unit,
    icons: Map<String, String>,
    onIcon: (String, String?) -> Unit,
    onManage: () -> Unit,
    modifier: Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<String?>(null) }
    RankCard(tr("Gêneros que você mais lê"), tr("Toque em um gênero para escolher o ícone"), modifier) {
        BooksPagesToggle(byPages, onToggle)
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) {
            Text(
                tr("Adicione gêneros aos livros que você lê para ver o ranking."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val max = items.maxOfOrNull { rankValue(it, byPages) } ?: 0
        val shown = if (expanded) items else items.take(TOP)
        shown.forEach { g ->
            RankRow(
                leading = { GenreIconBadge(g.name, icons, 36.dp) },
                name = g.name,
                value = rankValue(g, byPages),
                max = max,
                valueText = rankText(g, byPages),
                color = nameColor(g.name),
                onClick = { picking = g.name },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (items.size > TOP) {
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) tr("Mostrar menos") else tr("Ver todos ({0})", items.size)) }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onManage) {
                Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("Gerenciar gêneros"))
            }
        }
    }
    picking?.let { g ->
        GenreIconPickerDialog(
            genre = g,
            current = icons[g],
            onPick = { onIcon(g, it); picking = null },
            onDismiss = { picking = null },
        )
    }
}

/** "Autores que você mais lê", com fotos opcionais. */
@Composable
internal fun AuthorRankingCard(
    items: List<RankItem>,
    byPages: Boolean,
    onToggle: (Boolean) -> Unit,
    photos: Map<String, String>,
    onPhoto: (String, Uri) -> Unit,
    onRemovePhoto: (String) -> Unit,
    modifier: Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RankItem?>(null) }
    var target by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val a = target
        if (uri != null && a != null) onPhoto(a, uri)
        target = null
    }
    RankCard(tr("Autores que você mais lê"), tr("Toque em um autor para adicionar uma foto"), modifier) {
        BooksPagesToggle(byPages, onToggle)
        Spacer(Modifier.height(10.dp))

        // Pódio com os três primeiros
        val podium = items.take(3)
        if (podium.size >= 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                val order = if (podium.size == 3) listOf(1, 0, 2) else listOf(1, 0)
                order.forEach { i ->
                    val a = podium[i]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(100.dp),
                    ) {
                        BadgedBox(badge = {
                            Badge(containerColor = when (i) { 0 -> io.github.pernambucopirate.folio.ui.theme.Accent.gold; else -> MaterialTheme.colorScheme.secondary }) {
                                Text("${i + 1}º")
                            }
                        }) {
                            Surface(onClick = { editing = a }, shape = androidx.compose.foundation.shape.CircleShape) {
                                AuthorAvatar(a.name, photos[a.key], size = if (i == 0) 76.dp else 60.dp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            a.name, style = MaterialTheme.typography.labelLarge, maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Text(rankText(a, byPages), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        val max = items.maxOfOrNull { rankValue(it, byPages) } ?: 0
        val shown = if (expanded) items else items.take(TOP)
        shown.forEach { a ->
            RankRow(
                leading = { AuthorAvatar(a.name, photos[a.key], 36.dp) },
                name = a.name,
                value = rankValue(a, byPages),
                max = max,
                valueText = rankText(a, byPages),
                color = MaterialTheme.colorScheme.primary,
                onClick = { editing = a },
            )
        }
        if (items.size > TOP) {
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) tr("Mostrar menos") else tr("Ver todos ({0})", items.size)) }
        }
    }
    editing?.let { a ->
        val has = photos[a.key] != null
        AlertDialog(
            onDismissRequest = { editing = null },
            icon = { AuthorAvatar(a.name, photos[a.key], 72.dp) },
            title = { Text(a.name) },
            text = {
                Text(
                    tr("{0} · {1} lidas.\n", Fmt.books(a.books), Fmt.pages(a.pages)) +
                        tr("Escolha uma foto da galeria para deixar o gráfico mais bonito."),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    target = a.name
                    editing = null
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(if (has) tr("Trocar foto") else tr("Escolher foto")) }
            },
            dismissButton = {
                if (has) TextButton(onClick = { onRemovePhoto(a.name); editing = null }) { Text(tr("Remover foto")) }
                else TextButton(onClick = { editing = null }) { Text(tr("Cancelar")) }
            },
        )
    }
}

/** Tela para criar, renomear, juntar, apagar e escolher ícones de gêneros. */
@Composable
fun GenresScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    val counts = remember(data.books) { data.books.flatMap { it.allGenres }.groupingBy { it }.eachCount() }
    val all = remember(data, counts) {
        (counts.keys + data.customGenres).distinctBy { it.lowercase() }
            .sortedWith(compareByDescending<String> { counts[it] ?: 0 }.thenBy { it })
    }
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Gêneros")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(text = { Text(tr("Novo gênero")) }, icon = { Icon(Icons.Filled.Add, null) }, onClick = { adding = true })
        },
    ) { padding ->
        if (all.isEmpty()) {
            Box(Modifier.padding(padding)) {
                EmptyState(
                    icon = Icons.Filled.Category,
                    title = tr("Nenhum gênero ainda"),
                    message = tr("Crie gêneros personalizados ou adicione gêneros aos seus livros."),
                )
            }
        } else LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    tr("Toque no ícone para trocá-lo. Renomear um gênero com o nome de outro junta os dois."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(all, key = { it }) { g ->
                var menu by remember { mutableStateOf(false) }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(onClick = { picking = g }, shape = androidx.compose.foundation.shape.CircleShape) {
                            GenreIconBadge(g, data.genreIcons, 40.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g, style = MaterialTheme.typography.titleSmall)
                            val n = counts[g] ?: 0
                            Text(
                                (if (n == 0) tr("Nenhum livro") else Fmt.books(n)) +
                                    if (data.customGenres.any { it.equals(g, true) }) tr(" · personalizado") else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Opções")) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text(tr("Trocar ícone")) }, leadingIcon = { Icon(Icons.Filled.Palette, null) }, onClick = { menu = false; picking = g })
                                DropdownMenuItem(text = { Text(tr("Renomear")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; renaming = g })
                                DropdownMenuItem(text = { Text(tr("Apagar")) }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menu = false; deleting = g })
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        TextInputDialog(
            title = tr("Novo gênero"),
            label = tr("Nome do gênero"),
            initial = "",
            onConfirm = { vm.addCustomGenre(it); adding = false },
            onDismiss = { adding = false },
        )
    }
    renaming?.let { g ->
        TextInputDialog(
            title = tr("Renomear gênero"),
            label = tr("Novo nome"),
            initial = g,
            onConfirm = { vm.renameGenre(g, it); renaming = null },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { g ->
        ConfirmDialog(
            title = tr("Apagar “{0}”?", g),
            message = tr("O gênero será removido de todos os livros. Os livros continuam na estante."),
            confirmLabel = tr("Apagar"),
            onConfirm = { vm.deleteGenre(g); deleting = null },
            onDismiss = { deleting = null },
        )
    }
    picking?.let { g ->
        GenreIconPickerDialog(
            genre = g,
            current = data.genreIcons[g],
            onPick = { vm.setGenreIcon(g, it); picking = null },
            onDismiss = { picking = null },
        )
    }
}
