@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.components

import io.github.pernambucopirate.folio.i18n.tr
import io.github.pernambucopirate.folio.i18n.trn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.pernambucopirate.folio.data.StatsEngine
import kotlin.math.abs

/** Gêneros sugeridos sempre disponíveis no editor. */
val COMMON_GENRES = listOf(
    tr("Romance"), tr("Ficção"), tr("Fantasia"), tr("Ficção científica"), tr("Suspense"), tr("Mistério"), tr("Terror"),
    tr("Biografia"), tr("História"), tr("Autoajuda"), tr("Negócios"), tr("Filosofia"), tr("Poesia"), tr("Quadrinhos"),
    tr("Infantojuvenil"), tr("Clássico"), tr("Não ficção"), tr("Religião"), tr("Ciência"), tr("Psicologia"),
)

/** Ícones que o usuário pode escolher para um gênero (chave salva no JSON → ícone). */
val GENRE_ICONS: List<Pair<String, ImageVector>> = listOf(
    "livro" to Icons.Filled.AutoStories,
    "coracao" to Icons.Filled.Favorite,
    "magia" to Icons.Filled.AutoFixHigh,
    "ciencia" to Icons.Filled.Science,
    "mente" to Icons.Filled.Psychology,
    "mundo" to Icons.Filled.Public,
    "historia" to Icons.Filled.HistoryEdu,
    "classico" to Icons.Filled.AccountBalance,
    "lei" to Icons.Filled.Gavel,
    "teatro" to Icons.Filled.TheaterComedy,
    "cinema" to Icons.Filled.Theaters,
    "musica" to Icons.Filled.MusicNote,
    "misterio" to Icons.Filled.Search,
    "crime" to Icons.Filled.Fingerprint,
    "terror" to Icons.Filled.SentimentVeryDissatisfied,
    "noite" to Icons.Filled.NightsStay,
    "acao" to Icons.Filled.Bolt,
    "fogo" to Icons.Filled.Whatshot,
    "viagem" to Icons.Filled.Flight,
    "aventura" to Icons.Filled.Explore,
    "natureza" to Icons.Filled.Park,
    "flor" to Icons.Filled.LocalFlorist,
    "animais" to Icons.Filled.Pets,
    "montanha" to Icons.Filled.Terrain,
    "pessoa" to Icons.Filled.Face,
    "pessoas" to Icons.Filled.People,
    "infantil" to Icons.Filled.ChildCare,
    "escola" to Icons.Filled.School,
    "negocios" to Icons.Filled.Business,
    "dinheiro" to Icons.Filled.AttachMoney,
    "ideia" to Icons.Filled.Lightbulb,
    "bemestar" to Icons.Filled.Spa,
    "meditacao" to Icons.Filled.SelfImprovement,
    "tecnologia" to Icons.Filled.Computer,
    "idiomas" to Icons.Filled.Language,
    "saude" to Icons.Filled.LocalHospital,
    "esporte" to Icons.Filled.SportsSoccer,
    "culinaria" to Icons.Filled.Restaurant,
    "cafe" to Icons.Filled.LocalCafe,
    "arte" to Icons.Filled.Brush,
    "humor" to Icons.Filled.SentimentVerySatisfied,
    "guerra" to Icons.Filled.MilitaryTech,
    "seguranca" to Icons.Filled.Security,
    "casa" to Icons.Filled.Home,
    "trofeu" to Icons.Filled.EmojiEvents,
    "estrela" to Icons.Filled.Star,
)

private val iconByKey = GENRE_ICONS.toMap()

/** Sugestão automática de ícone pelo nome do gênero (usada quando o usuário não escolheu). */
/** Nomes de gênero (em português, traduzidos na hora) → ícone, para casar gêneros em qualquer idioma. */
private val translatedGenreIcons = listOf(
    "Fantasia" to "magia", "Romance" to "coracao", "Ficção científica" to "ciencia", "Terror" to "terror",
    "Suspense" to "noite", "Mistério" to "misterio", "História" to "historia", "Biografia" to "pessoa",
    "Clássico" to "classico", "Filosofia" to "ideia", "Psicologia" to "mente", "Autoajuda" to "meditacao",
    "Negócios" to "negocios", "Religião" to "estrela", "Poesia" to "arte", "Quadrinhos" to "humor",
    "Infantojuvenil" to "infantil", "Jovem adulto" to "infantil", "Ciência" to "ciencia", "Política" to "mundo",
    "Tecnologia" to "tecnologia", "Culinária" to "culinaria", "Saúde" to "saude", "Viagem" to "viagem",
    "Arte" to "arte", "Música" to "musica", "Humor" to "humor", "Crime real" to "crime", "Drama" to "teatro",
    "Educação" to "escola", "Direito" to "lei", "Medicina" to "saude", "Matemática" to "ideia",
    "Espiritualidade" to "meditacao", "Relacionamentos" to "pessoas", "Não ficção" to "ideia",
)

fun defaultGenreIconKey(genre: String): String {
    translatedGenreIcons.firstOrNull { (pt, _) -> tr(pt).equals(genre.trim(), ignoreCase = true) }?.let { return it.second }
    val g = genre.lowercase()
    val rules = listOf(
        listOf("ficção científica", "sci-fi", "science fiction", "hard sci", "espacial", "distopia") to "ciencia",
        listOf("fantasia", "fantasy", "magia") to "magia",
        listOf("romance", "romântic", "romantic", "amor") to "coracao",
        listOf("terror", "horror") to "terror",
        listOf("suspense", "thriller") to "noite",
        listOf("mistério", "misterio", "mystery", "detetive", "policial") to "misterio",
        listOf("crime", "true crime") to "crime",
        listOf("história", "historia", "histórico", "historical", "history") to "historia",
        listOf("biografia", "memória", "memoir", "biography") to "pessoa",
        listOf("clássico", "classico", "classic") to "classico",
        listOf("filosofia", "philosophy") to "ideia",
        listOf("psicologia", "psychology") to "mente",
        listOf("autoajuda", "self-help", "desenvolvimento") to "meditacao",
        listOf("negócio", "negocio", "business", "economia", "finança") to "negocios",
        listOf("religi", "espiritual", "papa", "pope", "igreja") to "estrela",
        listOf("poesia", "poetry", "poema") to "arte",
        listOf("quadrinho", "hq", "mangá", "manga", "comic") to "humor",
        listOf("infant", "juvenil", "young adult", "ya") to "infantil",
        listOf("ciência", "ciencia", "science") to "ciencia",
        listOf("aventura", "adventure") to "aventura",
        listOf("guerra", "war", "militar") to "guerra",
        listOf("política", "politica", "politics", "sociologia") to "mundo",
        listOf("tecnologia", "programação", "computa") to "tecnologia",
        listOf("culinária", "culinaria", "gastronomia", "receita") to "culinaria",
        listOf("saúde", "saude", "medicina") to "saude",
        listOf("viagem", "travel") to "viagem",
        listOf("arte", "design", "fotografia") to "arte",
        listOf("música", "musica") to "musica",
        listOf("humor", "comédia", "comedia") to "humor",
        listOf("natureza", "ecologia") to "natureza",
    )
    return rules.firstOrNull { (keys, _) -> keys.any { it in g } }?.second ?: "livro"
}

fun genreIcon(genre: String, chosen: Map<String, String>): ImageVector =
    iconByKey[chosen[StatsEngine.normalizeGenre(genre)] ?: defaultGenreIconKey(genre)] ?: Icons.Filled.AutoStories

/** Cor estável por nome (para avatares sem foto e ícones de gênero). */
fun nameColor(name: String): Color {
    val palette = listOf(
        Color(0xFF6D8BFF), Color(0xFFE07A5F), Color(0xFF3FA796), Color(0xFFC77DFF),
        Color(0xFFF2A541), Color(0xFF4EA8DE), Color(0xFFE5677D), Color(0xFF8AB17D),
    )
    return palette[abs(name.lowercase().hashCode()) % palette.size]
}

/** Ícone redondo do gênero. */
@Composable
fun GenreIconBadge(genre: String, icons: Map<String, String>, size: Dp = 32.dp) {
    val c = nameColor(genre)
    Box(
        Modifier.size(size).clip(CircleShape).background(c.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(genreIcon(genre, icons), null, tint = c, modifier = Modifier.size(size * 0.58f))
    }
}

/** Foto do autor ou, sem foto, as iniciais num círculo colorido. */
@Composable
fun AuthorAvatar(name: String, photo: String?, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val c = nameColor(name)
    Box(modifier.size(size).clip(CircleShape).background(c.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
        val initials = name.split(' ', '.').filter { it.isNotBlank() }
            .let { p -> (p.firstOrNull()?.take(1).orEmpty() + if (p.size > 1) p.last().take(1) else "") }
            .uppercase()
        Text(initials, color = c, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.36f).sp)
        val model = coverModel(photo)
        if (model != null) {
            AsyncImage(model = model, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Seletor de vários gêneros: chips selecionáveis + campo para criar gênero personalizado.
 * [onCreate] é chamado quando o usuário cria um gênero novo (para salvá-lo na lista personalizada).
 */
@Composable
fun GenreSelector(
    selected: List<String>,
    suggestions: List<String>,
    icons: Map<String, String>,
    onChange: (List<String>) -> Unit,
    onCreate: (String) -> Unit,
) {
    var newGenre by remember { mutableStateOf("") }
    val all = remember(selected, suggestions) { (selected + suggestions).distinctBy { it.lowercase() } }
    fun add() {
        val g = StatsEngine.normalizeGenre(newGenre)
        if (g.isBlank()) return
        if (selected.none { it.equals(g, true) }) onChange(selected + g)
        if (all.none { it.equals(g, true) }) onCreate(g)
        newGenre = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Gêneros"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (selected.isNotEmpty()) {
                Text(
                    trn("{n} selecionado", "{n} selecionados", selected.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            all.forEach { g ->
                val on = selected.any { it.equals(g, true) }
                FilterChip(
                    selected = on,
                    onClick = { onChange(if (on) selected.filterNot { it.equals(g, true) } else selected + g) },
                    label = { Text(g) },
                    leadingIcon = { Icon(genreIcon(g, icons), null, Modifier.size(16.dp)) },
                )
            }
        }
        OutlinedTextField(
            value = newGenre, onValueChange = { newGenre = it },
            label = { Text(tr("Criar gênero personalizado")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = {
                IconButton(onClick = { add() }, enabled = newGenre.isNotBlank()) { Icon(Icons.Filled.Add, tr("Adicionar")) }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Grade de ícones para escolher o ícone de um gênero. */
@Composable
fun GenreIconPickerDialog(genre: String, current: String?, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Ícone de “{0}”", genre)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GENRE_ICONS.forEach { (key, icon) ->
                        val sel = key == (current ?: defaultGenreIconKey(genre))
                        val c = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onPick(key) },
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, key, tint = c) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Fechar")) } },
        dismissButton = { if (current != null) TextButton(onClick = { onPick(null) }) { Text(tr("Automático")) } },
    )
}

/** Linha de ranking com ícone/avatar, nome, barra e valor. */
@Composable
fun RankRow(
    leading: @Composable () -> Unit,
    name: String,
    value: Int,
    max: Int,
    valueText: String,
    color: Color,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            val frac = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0.04f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(CircleShape).background(color))
            }
        }
    }
}
