package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class SearchResult(
    val title: String,
    val author: String,
    val pages: Int,
    val coverUrl: String?,
    val publisher: String,
    val year: String,
    val isbn: String,
    val genre: String,
    /** Ano da primeira publicação (Open Library); vazio quando a fonte não informa. */
    val originalYear: String = "",
) {
    /** `year` é o ano da edição encontrada; `originalYear` o da obra. */
    fun toDraft() = BookDraft(
        title = title, author = author, totalPages = pages, coverUrl = coverUrl, genre = genre,
        publisher = publisher, year = originalYear, isbn = isbn, editionYear = year,
    )
    val displayYear: String get() = year.ifBlank { originalYear }
}

/** Busca no Google Livros e, se falhar ou vier vazio, na Open Library. */
object BookSearch {

    suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val google = try { google(q) } catch (e: Exception) { emptyList() }
        if (google.isNotEmpty()) google else openLibrary(q)
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "Folio/1.0 (Android)")
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun isbnOf(q: String): String? {
        val digits = q.replace("-", "").replace(" ", "")
        return if (digits.matches(Regex("\\d{9}[\\dXx]|\\d{13}"))) digits else null
    }

    private fun google(q: String): List<SearchResult> {
        val term = isbnOf(q)?.let { "isbn:$it" } ?: q
        val url = "https://www.googleapis.com/books/v1/volumes?q=${enc(term)}&maxResults=20&printType=books"
        val items = JSONObject(httpGet(url)).optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<SearchResult>()
        for (i in 0 until items.length()) {
            val info = items.optJSONObject(i)?.optJSONObject("volumeInfo") ?: continue
            val title = info.optString("title").trim()
            if (title.isEmpty()) continue
            val authorsArr = info.optJSONArray("authors")
            val authors = if (authorsArr == null) "" else (0 until authorsArr.length()).joinToString(", ") { authorsArr.optString(it) }
            val images = info.optJSONObject("imageLinks")
            val rawCover = images?.optString("thumbnail")?.takeIf { it.isNotBlank() }
                ?: images?.optString("smallThumbnail")?.takeIf { it.isNotBlank() }
            val cover = rawCover?.replace("http://", "https://")?.replace("&edge=curl", "")
            var isbn = ""
            val ids = info.optJSONArray("industryIdentifiers")
            if (ids != null) {
                for (j in 0 until ids.length()) {
                    val id = ids.optJSONObject(j) ?: continue
                    if (id.optString("type") == "ISBN_13") { isbn = id.optString("identifier"); break }
                    if (id.optString("type") == "ISBN_10" && isbn.isEmpty()) isbn = id.optString("identifier")
                }
            }
            val category = info.optJSONArray("categories")?.optString(0).orEmpty()
            out += SearchResult(
                title = title,
                author = authors,
                pages = info.optInt("pageCount", 0),
                coverUrl = cover,
                publisher = info.optString("publisher").trim(),
                year = info.optString("publishedDate").take(4),
                isbn = isbn,
                genre = translateCategory(category),
            )
        }
        return out
    }

    private fun openLibrary(q: String): List<SearchResult> {
        val isbn = isbnOf(q)
        val param = if (isbn != null) "isbn=${enc(isbn)}" else "q=${enc(q)}"
        val url = "https://openlibrary.org/search.json?$param&limit=20" +
            "&fields=title,author_name,number_of_pages_median,cover_i,first_publish_year,isbn,publisher,subject"
        val docs = JSONObject(httpGet(url)).optJSONArray("docs") ?: return emptyList()
        val out = mutableListOf<SearchResult>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val title = doc.optString("title").trim()
            if (title.isEmpty()) continue
            val authorsArr = doc.optJSONArray("author_name")
            val authors = if (authorsArr == null) "" else (0 until minOf(3, authorsArr.length())).joinToString(", ") { authorsArr.optString(it) }
            val coverId = doc.optLong("cover_i", 0L)
            val firstYear = doc.optInt("first_publish_year", 0)
            out += SearchResult(
                title = title,
                author = authors,
                pages = doc.optInt("number_of_pages_median", 0),
                coverUrl = if (coverId > 0) "https://covers.openlibrary.org/b/id/$coverId-M.jpg" else null,
                publisher = doc.optJSONArray("publisher")?.optString(0).orEmpty(),
                year = "",
                originalYear = if (firstYear > 0) firstYear.toString() else "",
                isbn = doc.optJSONArray("isbn")?.optString(0).orEmpty(),
                genre = translateCategory(doc.optJSONArray("subject")?.optString(0).orEmpty()),
            )
        }
        return out
    }

    private val categories = mapOf(
        "fiction" to tr("Ficção"),
        "juvenile fiction" to tr("Infantojuvenil"),
        "juvenile nonfiction" to tr("Infantojuvenil"),
        "young adult fiction" to tr("Jovem adulto"),
        "biography & autobiography" to tr("Biografia"),
        "history" to tr("História"),
        "self-help" to tr("Autoajuda"),
        "business & economics" to tr("Negócios"),
        "comics & graphic novels" to tr("Quadrinhos"),
        "science" to tr("Ciência"),
        "philosophy" to tr("Filosofia"),
        "psychology" to tr("Psicologia"),
        "religion" to tr("Religião"),
        "poetry" to tr("Poesia"),
        "computers" to tr("Tecnologia"),
        "literary criticism" to tr("Crítica literária"),
        "literary collections" to tr("Coletânea"),
        "cooking" to tr("Culinária"),
        "health & fitness" to tr("Saúde"),
        "drama" to tr("Drama"),
        "education" to tr("Educação"),
        "political science" to tr("Política"),
        "social science" to tr("Ciências sociais"),
        "art" to tr("Arte"),
        "music" to tr("Música"),
        "travel" to tr("Viagem"),
        "true crime" to tr("Crime real"),
        "humor" to tr("Humor"),
        "mathematics" to tr("Matemática"),
        "medical" to tr("Medicina"),
        "law" to tr("Direito"),
        "family & relationships" to tr("Relacionamentos"),
        "body, mind & spirit" to tr("Espiritualidade"),
        "language arts & disciplines" to tr("Linguagem"),
        "fantasy" to tr("Fantasia"),
        "science fiction" to tr("Ficção científica"),
        "romance" to tr("Romance"),
        "horror" to tr("Terror"),
        "mystery" to tr("Mistério"),
        "thriller" to tr("Suspense"),
    )

    private fun translateCategory(raw: String): String {
        val key = raw.trim().lowercase()
        if (key.isEmpty()) return ""
        return categories[key] ?: raw.trim().replaceFirstChar { it.uppercase() }
    }
}
