@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.media.Media
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.BookCover
import io.github.pernambucopirate.folio.ui.components.ConfettiOverlay
import io.github.pernambucopirate.folio.ui.theme.Accent

private val gradients = listOf(
    listOf(Color(0xFF1F6F6B), Color(0xFF0E3F3D)),
    listOf(Color(0xFFA35F16), Color(0xFF5E3409)),
    listOf(Color(0xFFA63D57), Color(0xFF5C1A2C)),
    listOf(Color(0xFF3B5BA5), Color(0xFF1C2E5C)),
    listOf(Color(0xFF6B4FA0), Color(0xFF35265A)),
    listOf(Color(0xFF4F7A3A), Color(0xFF27411B)),
)

private data class WrappedPage(val content: @Composable ColumnScope.() -> Unit)

@Composable
fun WrappedScreen(data: LibraryData, nav: Nav, year: Int) {
    val context = LocalContext.current
    val r = remember(data, year) { YearReviews.compute(data, year) }
    val pages = remember(r) { buildPages(r, data) }
    val pager = rememberPagerState(pageCount = { pages.size })

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { index ->
            val g = gradients[index % gradients.size]
            Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(g))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 72.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                pages[index].content(this)
            }
            if (index == pages.lastIndex && r.hasData) ConfettiOverlay()
            }
        }

        // Indicador de páginas + ações
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(pages.size) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (i <= pager.currentPage) 0.95f else 0.3f))
                    )
                }
            }
            IconButton(onClick = {
                runCatching { Media.shareImage(context, Media.yearCard(r, data.settings.userName), "retrospectiva_$year") }
            }) { Icon(Icons.Filled.Share, tr("Compartilhar"), tint = Color.White) }
            IconButton(onClick = { nav.back() }) { Icon(Icons.Filled.Close, tr("Fechar"), tint = Color.White) }
        }
    }
}

@Composable
private fun Big(text: String, size: Int = 72) =
    Text(text, color = Color.White, fontSize = size.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, lineHeight = (size * 1.05).sp)

@Composable
private fun Line(text: String, alpha: Float = 0.9f, size: Int = 20) =
    Text(text, color = Color.White.copy(alpha = alpha), fontSize = size.sp, textAlign = TextAlign.Center, lineHeight = (size * 1.35).sp)

@Composable
private fun Gap(h: Int = 16) = Spacer(Modifier.height(h.dp))

private fun buildPages(r: YearReview, data: LibraryData): List<WrappedPage> {
    val list = mutableListOf<WrappedPage>()
    list += WrappedPage {
        Line(tr("Sua retrospectiva de leitura"), size = 22)
        Gap()
        Big("${r.year}", 96)
        Gap(24)
        if (r.hasData) {
            Line(tr("Deslize para ver como foi seu ano entre páginas →"), alpha = 0.75f, size = 16)
        } else {
            Line(tr("Ainda não há leituras registradas neste ano. Volte aqui depois de terminar alguns livros!"), size = 18)
        }
    }
    if (!r.hasData) return list

    list += WrappedPage {
        Line(tr("Você terminou"))
        Gap(8)
        Big(Fmt.number(r.finished.size), 120)
        Line(if (r.finished.size == 1) tr("livro") else tr("livros"), size = 26)
        Gap(20)
        val pct = if (r.goal > 0) r.finished.size * 100 / r.goal else 0
        Line(if (r.finished.size >= r.goal) tr("Meta de {0} batida! 🏆", r.goal) else tr("{0}% da meta de {1} livros", pct, r.goal))
        Gap(24)
        Row {
            r.finished.take(6).forEachIndexed { i, b ->
                BookCover(b, Modifier.width(64.dp).offset(x = (-18 * i).dp), corner = 6.dp)
            }
        }
    }
    list += WrappedPage {
        Line(tr("Foram"))
        Big(Fmt.number(r.pages), 96)
        Line(tr("páginas registradas"), size = 24)
        Gap(24)
        if (r.minutes > 0) Line(tr("{0} de leitura cronometrada", Fmt.minutes(r.minutes)))
        Line(tr("em {0} com leitura", Fmt.days(r.activeDays)))
        r.bestDay?.let { (d, p) ->
            Gap(16)
            Line(tr("Seu melhor dia: {0}, com {1} 🔥", Fmt.dayMonth(d), Fmt.pages(p)), alpha = 0.8f, size = 17)
        }
    }
    r.bestMonth?.let { (m, p) ->
        list += WrappedPage {
            Line(tr("Seu mês campeão foi"))
            Gap(8)
            Big(Fmt.monthLong(m).replaceFirstChar { it.uppercase() }, 56)
            Line(Fmt.pages(p), size = 24)
            Gap(28)
            val max = (r.monthly.maxOrNull() ?: 1).coerceAtLeast(1)
            Row(Modifier.height(140.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                r.monthly.forEachIndexed { i, v ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height((110f * v / max).coerceAtLeast(2f).dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (i == m.value - 1) Accent.gold else Color.White.copy(alpha = 0.45f))
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(Fmt.monthShort(java.time.Month.of(i + 1)).take(1).uppercase(), color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                    }
                }
            }
        }
    }
    if (r.topGenres.isNotEmpty() || r.topAuthor != null) {
        list += WrappedPage {
            r.topGenres.firstOrNull()?.let { (g, n) ->
                Line(tr("Seu gênero do ano"))
                Big(g, 52)
                Line("${Fmt.books(n)}", size = 20)
                r.topGenres.drop(1).takeIf { it.isNotEmpty() }?.let { rest ->
                    Gap(8)
                    Line(tr("Depois: ") + rest.joinToString(" · ") { it.first }, alpha = 0.75f, size = 16)
                }
                Gap(32)
            }
            r.topAuthor?.let { (a, n) ->
                Line(tr("Autor(a) mais lido(a)"))
                Big(a, 38)
                Line(Fmt.books(n), size = 18)
            }
        }
    }
    if (r.longestBook != null || r.fastest != null || r.longestStreak > 0) {
        list += WrappedPage {
            Line(tr("Recordes do ano"), size = 24)
            Gap(24)
            r.longestBook?.let { b ->
                Line(tr("📚 O mais longo"), alpha = 0.75f, size = 16)
                Line("${b.title} · ${Fmt.pages(b.totalPages)}", size = 20)
                Gap()
            }
            r.fastest?.let { (b, d) ->
                Line(tr("⚡ O mais rápido"), alpha = 0.75f, size = 16)
                Line(tr("{0} · em {1}", b.title, Fmt.days(d)), size = 20)
                Gap()
            }
            if (r.longestStreak > 0) {
                Line(tr("🔥 Maior sequência"), alpha = 0.75f, size = 16)
                Big(Fmt.days(r.longestStreak), 48)
            }
            if (r.focusMinutes > 0) {
                Gap()
                Line(tr("🎯 {0} em modo foco", Fmt.minutes(r.focusMinutes)), size = 18)
            }
        }
    }
    if (r.topRated.isNotEmpty()) {
        list += WrappedPage {
            Line(tr("Seus favoritos do ano"), size = 24)
            Gap(20)
            r.topRated.take(3).forEach { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BookCover(b, Modifier.width(52.dp), corner = 6.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(b.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text("★".repeat(b.rating), color = Accent.gold, fontSize = 16.sp)
                    }
                }
            }
            r.avgRating?.let {
                Gap()
                Line(tr("Nota média: {0} ★", Fmt.decimal(it, 1)), alpha = 0.8f, size = 16)
            }
        }
    }
    r.favoriteQuote?.let { q ->
        list += WrappedPage {
            Line(tr("Um trecho que ficou com você"), size = 20)
            Gap(24)
            Text("“${q.text.take(320)}${if (q.text.length > 320) "…" else ""}”", color = Color.White, fontSize = 22.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, lineHeight = 30.sp)
            Gap()
            Line("— ${data.book(q.bookId)?.title.orEmpty()}", alpha = 0.8f, size = 16)
            if (r.quotes > 1) {
                Gap()
                Line(tr("{0} trechos salvos no ano", r.quotes), alpha = 0.7f, size = 15)
            }
        }
    }
    list += WrappedPage {
        Big(tr("Que ano!"), 56)
        Gap()
        Line("${Fmt.books(r.finished.size)} · ${Fmt.pages(r.pages)}" + if (r.achievements > 0) tr(" · {0} conquistas", r.achievements) else "")
        Gap(28)
        Line(tr("Toque em compartilhar (no alto) para mandar sua retrospectiva."), alpha = 0.75f, size = 16)
    }
    return list
}
