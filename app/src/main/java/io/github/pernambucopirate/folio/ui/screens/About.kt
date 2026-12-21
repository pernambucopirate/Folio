@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import io.github.pernambucopirate.folio.BuildConfig
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.i18n.AppLanguage
import io.github.pernambucopirate.folio.i18n.I18n
import io.github.pernambucopirate.folio.i18n.LanguageStore
import io.github.pernambucopirate.folio.i18n.tr

/** Endereços do projeto. Se o repositório mudar de lugar, troque só aqui. */
object AppLinks {
    const val REPOSITORY = "https://github.com/pernambucopirate/Folio"
    const val ISSUES = "$REPOSITORY/issues"
    const val LICENSE = "$REPOSITORY/blob/main/LICENSE"
    const val TRANSLATIONS = "$REPOSITORY/blob/main/CONTRIBUTING.md#translations"
    const val KOFI = "https://ko-fi.com/pernambucopirate"
    const val PIX_KEY = "7794a7c2-b1c8-4f7a-af95-3ae05116a46c"
}

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

internal fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { Toast.makeText(context, url, Toast.LENGTH_LONG).show() }
}

private fun languageLabel(lang: AppLanguage): String =
    if (lang == AppLanguage.SYSTEM) tr("Padrão do sistema") else lang.nativeName

/** Linha "Idioma" com o diálogo de escolha. Trocar o idioma reinicia o app. */
@Composable
internal fun LanguageRow() {
    val context = LocalContext.current
    val current = remember { LanguageStore.setting(context) }
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(tr("Idioma do app")) },
        supportingContent = {
            Text(
                if (current == AppLanguage.SYSTEM) "${languageLabel(current)} · ${I18n.language.nativeName}"
                else languageLabel(current)
            )
        },
        leadingContent = { Icon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.selectable(selected = false, onClick = { open = true }, role = Role.Button),
    )
    if (open) {
        var choice by remember { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { open = false },
            icon = { Icon(Icons.Filled.Language, null) },
            title = { Text(tr("Idioma do app")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(selected = choice == lang, onClick = { choice = lang }, role = Role.RadioButton)
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = choice == lang, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(languageLabel(lang), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("O app será reiniciado para aplicar o novo idioma."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = choice != current,
                    onClick = {
                        open = false
                        context.findActivity()?.let { LanguageStore.change(it, choice) }
                    },
                ) { Text(tr("Aplicar")) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Cancelar")) } },
        )
    }
}

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        modifier = Modifier.selectable(selected = false, onClick = onClick, role = Role.Button),
    )
}

/** Versão, licença, código-fonte, problemas e traduções. */
@Composable
internal fun AboutSection(data: LibraryData) {
    val context = LocalContext.current
    ListItem(
        headlineContent = { Text(tr("Folio {0}", BuildConfig.VERSION_NAME)) },
        supportingContent = { Text(tr("{0} livros · {1} registros de leitura", data.books.size, data.sessions.size)) },
        leadingContent = { Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary) },
    )
    LinkRow(Icons.Filled.Code, tr("Código-fonte"), tr("Projeto de código aberto no GitHub")) { openUrl(context, AppLinks.REPOSITORY) }
    LinkRow(Icons.Filled.Gavel, tr("Licença"), tr("GNU GPL v3 — livre para usar, estudar, modificar e compartilhar")) { openUrl(context, AppLinks.LICENSE) }
    LinkRow(Icons.Filled.BugReport, tr("Relatar um problema ou sugerir uma ideia"), tr("Abre a página de issues do projeto")) { openUrl(context, AppLinks.ISSUES) }
    LinkRow(Icons.Filled.Translate, tr("Ajude a traduzir"), tr("Corrija ou adicione traduções do app")) { openUrl(context, AppLinks.TRANSLATIONS) }
}

/** Seção de doação: mensagem do autor, Ko-fi, Pix e repositório. */
@Composable
internal fun DonationCard() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Card(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cs.secondaryContainer.copy(alpha = 0.6f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Favorite, null, tint = cs.primary)
                Spacer(Modifier.width(10.dp))
                Text(tr("Apoie o Folio"), style = MaterialTheme.typography.titleMedium)
            }
            Text(
                tr("Eu criei este projeto para mim e, após usá-lo, decidi compartilhá-lo com os outros. Obrigado por usá-lo."),
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
            )
            Text(
                tr("O Folio é gratuito, sem anúncios e sem rastreamento. Se ele ajuda você a ler mais, considere apoiar o desenvolvimento."),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Button(onClick = { openUrl(context, AppLinks.KOFI) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.LocalCafe, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Pague um café no Ko-fi"))
            }
            Surface(shape = MaterialTheme.shapes.medium, color = cs.surface, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(tr("Chave Pix (aleatória)"), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    SelectionContainer {
                        Text(AppLinks.PIX_KEY, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Pix", AppLinks.PIX_KEY))
                        Toast.makeText(context, tr("Chave Pix copiada!"), Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Copiar chave Pix"))
                    }
                }
            }
            OutlinedButton(onClick = { openUrl(context, AppLinks.REPOSITORY) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Star, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("Repositório no GitHub (deixe uma estrela!)"))
            }
        }
    }
}
