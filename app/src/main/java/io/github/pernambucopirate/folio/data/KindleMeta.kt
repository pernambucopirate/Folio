package io.github.pernambucopirate.folio.data

/** Progresso de um livro lido no KOReader (de `livro.sdr/metadata.<ext>.lua`). */
data class KindleBook(
    val fileName: String,
    val title: String,
    val authors: String,
    val percent: Double,
    val status: String,
    val pages: Int,
    val modifiedMs: Long,
)

/** Leitura dos metadados do KOReader (sem rede). */
object KindleMeta {
    private val reStatus = Regex("""\["status"\]\s*=\s*"(\w+)"""")
    private val rePercent = Regex("""\["percent_finished"\]\s*=\s*([0-9.eE+-]+)""")
    private val rePages = Regex("""\["doc_pages"\]\s*=\s*(\d+)""")

    private fun luaString(key: String, text: String): String =
        Regex("""\["$key"\]\s*=\s*"((?:[^"\\]|\\.)*)"""").find(text)?.groupValues?.get(1)
            ?.replace("\\\"", "\"")?.replace("\\n", " ")?.replace("\\\\", "\\")?.trim().orEmpty()

    /** Interpreta o arquivo de metadados do KOReader. */
    fun parseMetadata(sdrName: String, metaName: String, text: String, modifiedMs: Long): KindleBook? {
        val ext = metaName.removePrefix("metadata.").removeSuffix(".lua")
        if (ext.isBlank() || ext == metaName) return null
        val base = sdrName.removeSuffix(".sdr")
        val pct = rePercent.find(text)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val status = reStatus.find(text)?.groupValues?.get(1).orEmpty()
        return KindleBook(
            fileName = "$base.$ext",
            title = luaString("title", text).ifBlank { base },
            authors = luaString("authors", text),
            percent = if (status == "complete") 100.0 else (pct * 100.0).coerceIn(0.0, 100.0),
            status = status,
            pages = rePages.find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0,
            modifiedMs = modifiedMs,
        )
    }

}

/** Aplica o que veio do Kindle: atualiza livros ligados, liga por título e (opcional) importa novos. */
object KindleMerge {
    data class Result(val data: LibraryData, val updated: Int, val linked: Int, val added: Int, val unmatched: Int)

    private fun norm(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase().replace(Regex("[^a-z0-9]"), "")

    fun merge(d: LibraryData, kindle: List<KindleBook>, importNew: Boolean, now: Long): Result {
        var data = d
        var updated = 0
        var linked = 0
        var added = 0
        var unmatched = 0
        for (k in kindle) {
            var book = data.books.firstOrNull { it.koreaderFile.equals(k.fileName, ignoreCase = true) }
            if (book == null) {
                val nk = norm(k.title)
                book = data.books.firstOrNull { nk.isNotEmpty() && norm(it.title) == nk && it.koreaderFile.isBlank() }
                if (book != null) {
                    val id = book.id
                    data = data.copy(books = data.books.map { if (it.id == id) it.copy(koreaderFile = k.fileName) else it })
                    linked++
                }
            }
            if (book == null) {
                if (importNew && k.pages > 0 && k.percent > 0.0) {
                    val nb = Book(
                        id = LibraryOps.newId(), title = k.title, author = k.authors, totalPages = k.pages,
                        format = BookFormat.EBOOK, addedAt = now, status = ReadingStatus.READING, startedAt = k.modifiedMs,
                        trackByPercent = true, koreaderFile = k.fileName,
                    )
                    data = LibraryOps.upsertBook(data, nb)
                    data = LibraryOps.applyRemotePercent(data, nb.id, k.percent, k.modifiedMs, now)
                    added++
                } else unmatched++
                continue
            }
            val before = data.book(book.id)
            data = LibraryOps.applyRemotePercent(data, book.id, k.percent, k.modifiedMs, now)
            val after = data.book(book.id)
            if (before?.progress != after?.progress || before?.status != after?.status) updated++
        }
        return Result(data, updated, linked, added, unmatched)
    }
}
