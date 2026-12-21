package io.github.pernambucopirate.folio.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Importa a estante exportada do Goodreads (Minha estante › Importar/exportar) ou do StoryGraph. */
object BookImport {

    data class Parsed(val books: List<Book>, val source: String)

    /** CSV padrão (RFC 4180): aspas, vírgulas e quebras de linha dentro de campos. */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val s = text.removePrefix("﻿")
        while (i < s.length) {
            val c = s[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < s.length && s[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> { row.add(field.toString()); field.setLength(0) }
                '\r' -> {}
                '\n' -> {
                    row.add(field.toString()); field.setLength(0)
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            if (row.any { it.isNotBlank() }) rows.add(row)
        }
        return rows
    }

    private val dateFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("yyyy/M/d"),
    )

    private fun parseDate(raw: String, zone: ZoneId): Long? {
        val t = raw.trim().take(10)
        if (t.isEmpty()) return null
        for (f in dateFormats) {
            val d = runCatching { LocalDate.parse(t, f) }.getOrNull() ?: continue
            return d.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        }
        return null
    }

    private fun cleanIsbn(raw: String): String = raw.filter { it.isDigit() || it == 'X' || it == 'x' }.uppercase()

    private fun cleanReview(raw: String): String =
        raw.replace(Regex("(?i)<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "").trim()

    private fun formatOf(raw: String): BookFormat {
        val b = raw.lowercase()
        return when {
            "audio" in b || "audible" in b -> BookFormat.AUDIOBOOK
            "kindle" in b || "ebook" in b || "e-book" in b || "digital" in b -> BookFormat.EBOOK
            else -> BookFormat.PHYSICAL
        }
    }

    fun parse(text: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Parsed {
        val rows = parseCsv(text)
        if (rows.size < 2) return Parsed(emptyList(), "")
        val header = rows.first().map { it.trim().lowercase() }
        fun col(vararg names: String): Int = names.firstNotNullOfOrNull { n -> header.indexOf(n.lowercase()).takeIf { it >= 0 } } ?: -1
        val storyGraph = "read status" in header
        val iTitle = col("Title")
        if (iTitle < 0) return Parsed(emptyList(), "")
        val iAuthor = col("Author", "Authors")
        val iIsbn13 = col("ISBN13")
        val iIsbn = col("ISBN", "ISBN/UID")
        val iRating = col("My Rating", "Star Rating")
        val iPublisher = col("Publisher")
        val iBinding = col("Binding", "Format")
        val iPages = col("Number of Pages")
        val iYear = col("Original Publication Year", "Year Published")
        val iEditionYear = col("Year Published")
        val iRead = col("Date Read", "Last Date Read")
        val iAdded = col("Date Added")
        val iShelf = col("Exclusive Shelf", "Read Status")
        val iReview = col("My Review", "Review")

        val books = rows.drop(1).mapNotNull { r ->
            fun get(i: Int) = if (i in r.indices) r[i].trim() else ""
            val title = get(iTitle)
            if (title.isEmpty()) return@mapNotNull null
            val added = parseDate(get(iAdded), zone) ?: now
            val readAt = parseDate(get(iRead), zone)
            val pages = get(iPages).toIntOrNull()?.coerceIn(0, 30000) ?: 0
            val rating = get(iRating).replace(',', '.').toDoubleOrNull()?.let { Math.round(it).toInt() }?.coerceIn(0, 5) ?: 0
            val shelf = get(iShelf).lowercase()
            val status = when {
                shelf == "read" -> ReadingStatus.READ
                shelf == "currently-reading" -> ReadingStatus.READING
                "not-finish" in shelf || "dnf" in shelf || "abandon" in shelf -> ReadingStatus.ABANDONED
                else -> ReadingStatus.WANT_TO_READ
            }
            val year = get(iYear).filter { it.isDigit() }.take(4)
            val editionYear = get(iEditionYear).filter { it.isDigit() }.take(4)
            val isbn = cleanIsbn(get(iIsbn13)).ifEmpty { cleanIsbn(get(iIsbn)) }.takeIf { it.length >= 10 }.orEmpty()
            Book(
                id = LibraryOps.newId(),
                title = title,
                author = get(iAuthor),
                totalPages = pages,
                currentPage = if (status == ReadingStatus.READ) pages else 0,
                status = status,
                format = formatOf(get(iBinding)),
                rating = rating,
                review = cleanReview(get(iReview)),
                publisher = get(iPublisher),
                year = if (year == "0") "" else year,
                editionYear = if (editionYear == "0") "" else editionYear,
                isbn = isbn,
                addedAt = added,
                startedAt = if (status == ReadingStatus.READING) added else null,
                finishDates = if (status == ReadingStatus.READ) listOf(readAt ?: added) else emptyList(),
            )
        }
        return Parsed(books, if (storyGraph) "StoryGraph" else "Goodreads")
    }
}
