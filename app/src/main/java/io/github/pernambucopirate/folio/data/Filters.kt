package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

/** Faixas de número de páginas usadas no filtro da estante. */
enum class PageRange(val label: String, val min: Int, val max: Int) {
    SHORT(tr("Até 150"), 0, 150),
    MEDIUM("151–300", 151, 300),
    LONG("301–500", 301, 500),
    BIG("501–800", 501, 800),
    HUGE(tr("Mais de 800"), 801, Int.MAX_VALUE);

    fun contains(pages: Int) = pages in min..max
}

/** Filtros avançados da estante. Dentro de uma categoria vale "OU"; entre categorias, "E". */
data class LibraryFilters(
    val genres: Set<String> = emptySet(),
    val authors: Set<String> = emptySet(),     // normalizados (normalizeAuthor)
    val centuries: Set<Int> = emptySet(),
    val pageRanges: Set<PageRange> = emptySet(),
    val formats: Set<BookFormat> = emptySet(),
    val minRating: Int = 0,
    val withReview: Boolean = false,
    val withQuotes: Boolean = false,
    val rereads: Boolean = false,
    val noGenre: Boolean = false,
) {
    val activeCount: Int
        get() = genres.size + authors.size + centuries.size + pageRanges.size + formats.size +
            (if (minRating > 0) 1 else 0) + listOf(withReview, withQuotes, rereads, noGenre).count { it }

    val isEmpty: Boolean get() = activeCount == 0

    fun matches(b: Book, quoteBooks: Set<String> = emptySet()): Boolean {
        if (genres.isNotEmpty() && b.allGenres.none { it in genres }) return false
        if (noGenre && b.allGenres.isNotEmpty()) return false
        if (authors.isNotEmpty() && b.authorList.none { normalizeAuthor(it) in authors }) return false
        if (centuries.isNotEmpty() && b.century !in centuries) return false
        if (pageRanges.isNotEmpty() && pageRanges.none { it.contains(b.totalPages) }) return false
        if (formats.isNotEmpty() && b.format !in formats) return false
        if (minRating > 0 && b.rating < minRating) return false
        if (withReview && b.review.isBlank()) return false
        if (withQuotes && b.id !in quoteBooks) return false
        if (rereads && b.finishDates.size < 2) return false
        return true
    }
}

/** Opções disponíveis no filtro, montadas a partir da estante. */
data class FilterOptions(
    val genres: List<Pair<String, Int>>,                // gênero -> nº de livros
    val authors: List<Triple<String, String, Int>>,     // chave, nome exibido, nº de livros
    val centuries: List<Pair<Int, Int>>,                // século -> nº de livros
)

/** Resumo exibido no topo das abas "Lendo", "Lidos" e "Quero ler". */
data class ShelfSummary(val books: Int, val totalPages: Int, val readPages: Int) {
    val percent: Double get() = if (totalPages <= 0) 0.0 else readPages * 100.0 / totalPages
    val progress: Float get() = (percent / 100.0).toFloat().coerceIn(0f, 1f)
}

object LibraryFiltering {

    fun options(books: List<Book>): FilterOptions {
        val genres = books.flatMap { it.allGenres }.groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key to it.value }
        val authorNames = mutableMapOf<String, String>()
        val authorCounts = mutableMapOf<String, Int>()
        books.forEach { b ->
            b.authorList.forEach { a ->
                val k = normalizeAuthor(a)
                if (k !in authorNames) authorNames[k] = a
                authorCounts[k] = (authorCounts[k] ?: 0) + 1
            }
        }
        val authors = authorCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { authorNames[it.key] })
            .map { Triple(it.key, authorNames[it.key] ?: it.key, it.value) }
        val centuries = books.mapNotNull { it.century }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.key }.map { it.key to it.value }
        return FilterOptions(genres, authors, centuries)
    }

    /** Texto de busca: título, autor, gênero, editora ou ISBN. */
    fun matchesQuery(b: Book, foldedQuery: String, fold: (String) -> String): Boolean {
        if (foldedQuery.isEmpty()) return true
        return fold(b.title).contains(foldedQuery) || fold(b.author).contains(foldedQuery) ||
            b.allGenres.any { fold(it).contains(foldedQuery) } || fold(b.publisher).contains(foldedQuery) ||
            b.isbn.contains(foldedQuery)
    }

    fun summary(books: List<Book>): ShelfSummary =
        ShelfSummary(
            books = books.size,
            totalPages = books.sumOf { it.totalPages.coerceAtLeast(0) },
            readPages = books.sumOf { it.pagesRead },
        )

    fun centuryLabel(c: Int): String = tr("Século {0}", romanCentury(c))
}
