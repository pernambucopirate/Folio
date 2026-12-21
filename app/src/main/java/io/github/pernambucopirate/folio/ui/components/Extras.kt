@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.media.Media
import kotlinx.coroutines.delay
import kotlin.random.Random

// ---------------- Sorteio da próxima leitura ----------------

@Composable
fun RandomPickDialog(
    books: List<Book>,
    onDismiss: () -> Unit,
    onStart: (Book) -> Unit,
    onOpen: (Book) -> Unit,
) {
    val genres = remember(books) { books.flatMap { it.allGenres }.distinct().sorted() }
    var genre by remember { mutableStateOf<String?>(null) }
    val pool = remember(books, genre) { books.filter { genre == null || genre in it.allGenres } }
    var index by remember { mutableIntStateOf(0) }
    var spinning by remember { mutableStateOf(true) }
    var round by remember { mutableIntStateOf(0) }

    LaunchedEffect(round, pool) {
        if (pool.isEmpty()) return@LaunchedEffect
        spinning = true
        val target = Random.nextInt(pool.size)
        val steps = 18 + Random.nextInt(8)
        for (i in 0 until steps) {
            index = if (i == steps - 1) target else Random.nextInt(pool.size)
            delay(40L + (i * i * 1.4).toLong())
        }
        spinning = false
    }
    val pick = pool.getOrNull(index)
    val bounce by animateFloatAsState(if (spinning) 0.92f else 1f, label = "bounce")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (spinning) tr("Sorteando…") else tr("Sua próxima leitura é…")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (genres.size > 1) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(selected = genre == null, onClick = { genre = null; round++ }, label = { Text(tr("Todos")) })
                        genres.forEach { g -> FilterChip(selected = genre == g, onClick = { genre = g; round++ }, label = { Text(g) }) }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (pick == null) {
                    Text(tr("Nenhum livro na lista \"Quero ler\"."), textAlign = TextAlign.Center)
                } else {
                    BookCover(
                        pick,
                        Modifier
                            .width(140.dp)
                            .graphicsLayer { scaleX = bounce; scaleY = bounce; rotationZ = if (spinning) (index % 3 - 1) * 2f else 0f },
                        corner = 10.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(pick.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, maxLines = 3)
                    if (pick.author.isNotBlank()) Text(pick.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!spinning && pick.totalPages > 0) {
                        Text(Fmt.pages(pick.totalPages), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { pick?.let(onStart); onDismiss() }, enabled = !spinning && pick != null) { Text(tr("Começar a ler")) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { round++ }, enabled = !spinning && pool.size > 1) { Text(tr("De novo")) }
                TextButton(onClick = { pick?.let(onOpen); onDismiss() }, enabled = !spinning && pick != null) { Text(tr("Ver")) }
            }
        },
    )
}

// ---------------- Trechos ----------------

@Composable
fun QuoteEditorDialog(
    book: Book,
    initial: Quote?,
    onDismiss: () -> Unit,
    onSave: (Quote) -> Unit,
    recognize: (Uri, (String) -> Unit, (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(initial?.text.orEmpty()) }
    var pageText by remember { mutableStateOf((initial?.page ?: book.currentPage.takeIf { it > 0 })?.toString().orEmpty()) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var reading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    fun ocr(uri: Uri) {
        reading = true
        error = null
        recognize(uri, { result ->
            reading = false
            if (result.isBlank()) error = tr("Não encontrei texto na foto.")
            else text = if (text.isBlank()) result else text.trimEnd() + "\n" + result
        }, { msg ->
            reading = false
            error = msg
        })
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) ocr(uri)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) ocr(uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("Novo trecho") else tr("Editar trecho")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            runCatching {
                                val uri = Media.newCameraUri(context)
                                cameraUri = uri
                                takePicture.launch(uri)
                            }.onFailure { error = tr("Não foi possível abrir a câmera.") }
                        },
                        enabled = !reading,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Fotografar"))
                    }
                    OutlinedButton(
                        onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !reading,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Galeria"))
                    }
                }
                Text(
                    tr("Fotografe a página e o texto é lido automaticamente. Depois apague o que não quiser guardar."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                if (reading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr("Trecho")) },
                    minLines = 4,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pageText,
                    onValueChange = { pageText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text(tr("Página")) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(tr("Comentário (opcional)")) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Quote(
                            id = initial?.id ?: LibraryOps.newId(),
                            bookId = book.id,
                            text = text,
                            page = pageText.toIntOrNull(),
                            note = note,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            favorite = initial?.favorite ?: false,
                        )
                    )
                    onDismiss()
                },
                enabled = text.isNotBlank() && !reading,
            ) { Text(tr("Salvar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
fun QuoteCard(
    quote: Quote,
    book: Book?,
    modifier: Modifier = Modifier,
    showBook: Boolean = true,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenBook: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp, end = 4.dp)) {
            Row {
                Icon(Icons.Filled.FormatQuote, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    quote.text,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Serif,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
            }
            if (quote.note.isNotBlank()) {
                Text(
                    quote.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 30.dp, top = 6.dp, end = 8.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 30.dp)) {
                val credit = buildString {
                    if (showBook && book != null) append(book.title)
                    quote.page?.let { if (isNotEmpty()) append(" · "); append("p. ").append(it) }
                }
                Text(
                    credit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (onOpenBook != null) Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onOpenBook) else Modifier),
                )
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (quote.favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        tr("Favorito"),
                        tint = if (quote.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, tr("Opções")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(tr("Compartilhar como imagem")) },
                            leadingIcon = { Icon(Icons.Filled.Image, null) },
                            onClick = {
                                menu = false
                                runCatching { Media.shareImage(context, Media.quoteCard(quote, book?.title.orEmpty(), book?.author.orEmpty()), "trecho") }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Compartilhar texto")) },
                            leadingIcon = { Icon(Icons.Filled.Share, null) },
                            onClick = {
                                menu = false
                                val credit = listOfNotNull(book?.title, book?.author?.takeIf { it.isNotBlank() }).joinToString(", ")
                                runCatching { Media.shareText(context, "“${quote.text}”\n— $credit" + (quote.page?.let { ", p. $it" } ?: "")) }
                            },
                        )
                        DropdownMenuItem(text = { Text(tr("Editar")) }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text(tr("Excluir")) }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
        }
    }
}

// ---------------- KOReader ----------------

@Composable
fun KoSyncDialog(
    settings: AppSettings,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: (server: String, user: String, password: String, create: Boolean) -> Unit,
) {
    var server by remember { mutableStateOf(settings.kosyncUrl) }
    var user by remember { mutableStateOf(settings.kosyncUser) }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Sync, null) },
        title = { Text(tr("KOReader Sync")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("Use a mesma conta configurada no KOReader do Kindle (Sincronização de progresso). ") +
                        tr("O servidor oficial já vem preenchido; se tiver um servidor próprio, troque o endereço."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = server, onValueChange = { server = it }, label = { Text(tr("Servidor")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(tr("Usuário")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(tr("Senha")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = { onConnect(server, user, password, true) },
                    enabled = !busy && user.isNotBlank() && password.isNotBlank(),
                ) { Text(tr("Ainda não tenho conta: criar")) }
            }
        },
        confirmButton = {
            Button(onClick = { onConnect(server, user, password, false) }, enabled = !busy && user.isNotBlank() && password.isNotBlank()) {
                Text(tr("Entrar"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar")) } },
    )
}

/** Selo pequeno e redondo com ícone (usado para congelamentos). */
@Composable
fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = content, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = content)
    }
}

@Composable
fun SftpDialog(
    settings: AppSettings,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (host: String, port: Int, user: String, password: String, path: String) -> Unit,
) {
    var host by remember { mutableStateOf(settings.sftpHost) }
    var port by remember { mutableStateOf(settings.sftpPort.toString()) }
    var user by remember { mutableStateOf(settings.sftpUser) }
    var password by remember { mutableStateOf(settings.sftpPassword) }
    var path by remember { mutableStateOf(settings.sftpPath) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Wifi, null) },
        title = { Text(tr("Kindle via SFTP")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("No Kindle, abra o KOReader › Ferramentas › Servidor SSH e ligue-o. O endereço IP aparece lá. ") +
                        tr("Kindle e celular precisam estar no mesmo Wi-Fi."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host, onValueChange = { host = it.trim() },
                        label = { Text(tr("IP do Kindle")) }, placeholder = { Text("192.168.0.50") },
                        singleLine = true, modifier = Modifier.weight(2f),
                    )
                    OutlinedTextField(
                        value = port, onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text(tr("Porta")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(tr("Usuário")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text(tr("Senha")) },
                    supportingText = { Text(tr("Deixe vazio se ativou \"login sem senha\" no KOReader")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text(tr("Pasta dos livros")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(host, port.toIntOrNull() ?: 2222, user, password, path) },
                enabled = !busy && host.isNotBlank(),
            ) { Text(tr("Testar e salvar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar")) } },
    )
}

@Composable
fun NextcloudDialog(
    settings: AppSettings,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (url: String, user: String, password: String, folder: String) -> Unit,
) {
    var url by remember { mutableStateOf(settings.ncUrl) }
    var user by remember { mutableStateOf(settings.ncUser) }
    var password by remember { mutableStateOf(settings.ncPassword) }
    var folder by remember { mutableStateOf(settings.ncFolder) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Cloud, null) },
        title = { Text(tr("Nextcloud")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("Crie uma senha de app no Nextcloud (Configurações pessoais › Segurança › Criar nova senha de app) e use-a aqui."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = url, onValueChange = { url = it.trim() },
                    label = { Text(tr("Endereço do servidor")) }, placeholder = { Text("https://nuvem.seudominio.com") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(tr("Usuário")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text(tr("Senha de app")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text(tr("Pasta no Nextcloud")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(url, user, password, folder) }, enabled = !busy && url.isNotBlank() && user.isNotBlank() && password.isNotBlank()) {
                Text(tr("Conectar"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar")) } },
    )
}
