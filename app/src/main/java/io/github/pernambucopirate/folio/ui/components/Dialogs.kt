@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.data.Book
import io.github.pernambucopirate.folio.data.Fmt
import io.github.pernambucopirate.folio.data.LibraryOps
import io.github.pernambucopirate.folio.data.ProgressInput
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Relógio que atualiza sozinho (para cronômetros na tela). */
@Composable
fun rememberNow(intervalMs: Long = 1000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) {
        while (true) {
            delay(intervalMs)
            now = System.currentTimeMillis()
        }
    }
    return now
}

private fun pctField(x: Double): String = Fmt.percent(x).removeSuffix("%")

private fun parsePercent(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

/**
 * Atualização de progresso por página OU por porcentagem (Kindle e outros e-readers mostram %).
 * No modo porcentagem, a % fica guardada exatamente como você digitou e a página é estimada.
 */
@Composable
fun ProgressDialog(
    book: Book,
    onDismiss: () -> Unit,
    onSave: (ProgressInput) -> Unit,
    title: String = tr("Atualizar progresso"),
    confirmLabel: String = tr("Salvar"),
    elapsedMinutes: Int? = null,
    /** Já vem marcado "já tinha lido antes" (1ª atualização de livro começado antes de hoje). */
    suggestBaseline: Boolean = false,
) {
    val total = book.totalPages.coerceAtLeast(1)
    var countToday by remember { mutableStateOf(!suggestBaseline) }
    var byPercent by remember { mutableStateOf(book.trackByPercent) }
    var page by remember { mutableIntStateOf(book.currentPage.coerceIn(0, total)) }
    var pct by remember { mutableDoubleStateOf(book.exactPercent ?: (book.currentPage.coerceIn(0, total) * 100.0 / total)) }
    var pageText by remember { mutableStateOf(page.toString()) }
    var pctText by remember { mutableStateOf(pctField(pct)) }
    var minutesText by remember { mutableStateOf("") }

    fun setPage(p: Int, fromField: Boolean = false) {
        page = p.coerceIn(0, total)
        pct = page * 100.0 / total
        if (!fromField) pageText = page.toString()
        pctText = pctField(pct)
    }

    fun setPct(v: Double, fromField: Boolean = false) {
        pct = v.coerceIn(0.0, 100.0)
        page = LibraryOps.pageForPercent(pct, total)
        if (!fromField) pctText = pctField(pct)
        pageText = page.toString()
    }

    val minutes = elapsedMinutes ?: (minutesText.toIntOrNull() ?: 0)
    val delta = page - book.currentPage
    val newPercentText = if (byPercent) Fmt.percent(pct) else "${page * 100 / total}%"
    val changed = page != book.currentPage || (byPercent && book.exactPercent != pct)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(book.percentText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward, null,
                        modifier = Modifier.padding(horizontal = 8.dp).size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(newPercentText, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    if (delta != 0) {
                        Text(
                            if (delta > 0) tr("+{0} pág.", delta) else tr("{0} pág.", delta),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (delta > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(
                    if (byPercent) tr("≈ página {0} de {1}", page, total) else tr("página {0} de {1}", page, total),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                PillProgress((if (byPercent) pct / 100.0 else page.toDouble() / total).toFloat(), Modifier.fillMaxWidth(), height = 10.dp)
                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !byPercent, onClick = { byPercent = false }, label = { Text(tr("Página")) })
                    FilterChip(selected = byPercent, onClick = { byPercent = true }, label = { Text(tr("Porcentagem (Kindle)")) })
                }
                Spacer(Modifier.height(8.dp))
                if (!byPercent) {
                    OutlinedTextField(
                        value = pageText,
                        onValueChange = { v ->
                            val clean = v.filter { it.isDigit() }.take(6)
                            pageText = clean
                            clean.toIntOrNull()?.let { setPage(it, fromField = true) }
                        },
                        label = { Text(tr("Página atual")) },
                        suffix = { Text(tr("de {0}", total)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    OutlinedTextField(
                        value = pctText,
                        onValueChange = { v ->
                            val clean = v.filter { it.isDigit() || it == ',' || it == '.' }.take(5)
                            pctText = clean
                            parsePercent(clean)?.let { setPct(it, fromField = true) }
                        },
                        label = { Text(tr("Porcentagem que aparece no Kindle")) },
                        suffix = { Text("%") },
                        supportingText = { Text(tr("Página estimada pelo total de {0} páginas: {1}", total, page)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (byPercent) {
                        listOf(1, 2, 5, 10).forEach { n ->
                            AssistChip(onClick = { setPct(pct + n) }, label = { Text("+$n%") })
                        }
                    } else {
                        listOf(1, 5, 10, 25).forEach { n ->
                            AssistChip(onClick = { setPage(page + n) }, label = { Text("+$n") })
                        }
                    }
                }
                if (byPercent) {
                    Slider(
                        value = pct.toFloat(),
                        onValueChange = { setPct((it * 10).roundToInt() / 10.0) },
                        valueRange = 0f..100f,
                    )
                } else {
                    Slider(
                        value = page.toFloat(),
                        onValueChange = { setPage(it.roundToInt()) },
                        valueRange = 0f..total.toFloat(),
                    )
                }
                if (elapsedMinutes == null) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(tr("Tempo de leitura (opcional)")) },
                        suffix = { Text(tr("min")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(
                        tr("Tempo da sessão: {0}", Fmt.minutes(elapsedMinutes)) +
                            if (delta > 0 && elapsedMinutes > 0) tr(" · {0} pág./hora", Fmt.decimal(delta * 60.0 / elapsedMinutes, 0)) else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (delta > 0 && elapsedMinutes == null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        onClick = { countToday = !countToday },
                        shape = MaterialTheme.shapes.medium,
                        color = if (!countToday) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = !countToday, onCheckedChange = { countToday = !it })
                            Column(Modifier.weight(1f)) {
                                Text(tr("Já tinha lido estas páginas antes"), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    tr("Avança a página sem somar as {0} pág. nas estatísticas de hoje", delta),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (book.currentPage < total) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onSave(ProgressInput(total, minutes, null, byPercent, countToday)); onDismiss() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Celebration, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Terminei o livro!"))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val exact = if (byPercent && pct < 100.0) pct else null
                    onSave(ProgressInput(page, minutes, exact, byPercent, countToday || delta <= 0))
                    onDismiss()
                },
                enabled = changed || minutes > 0 || elapsedMinutes != null || byPercent != book.trackByPercent,
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

/** Diálogo de número com controle deslizante (metas). */
@Composable
fun NumberDialog(
    title: String,
    initial: Int,
    range: IntRange,
    step: Int,
    describe: (Int) -> String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var value by remember { mutableIntStateOf(initial.coerceIn(range.first, range.last)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(describe(value), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = value.toFloat(),
                    onValueChange = { v -> value = ((v / step).roundToInt() * step).coerceIn(range.first, range.last) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { value = (value - step).coerceAtLeast(range.first) }) { Text("−$step") }
                    OutlinedButton(onClick = { value = (value + step).coerceAtMost(range.last) }) { Text("+$step") }
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(value); onDismiss() }) { Text(tr("Salvar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    multiline: Boolean = false,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = !multiline,
                minLines = if (multiline) 5 else 1,
                maxLines = if (multiline) 12 else 1,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onConfirm(text.trim()); onDismiss() }) { Text(tr("Salvar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = { onConfirm(); onDismiss() },
                colors = if (destructive) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) else ButtonDefaults.buttonColors(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}
