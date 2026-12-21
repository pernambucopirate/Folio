package io.github.pernambucopirate.folio.data

import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

/** Retrospectiva do ano (estilo "Wrapped"). */
data class YearReview(
    val year: Int,
    val finished: List<Book>,
    val pages: Int,
    val minutes: Int,
    val activeDays: Int,
    val monthly: List<Int>,
    val bestMonth: Pair<Month, Int>?,
    val bestDay: Pair<LocalDate, Int>?,
    val topGenres: List<Pair<String, Int>>,
    val topAuthor: Pair<String, Int>?,
    val longestBook: Book?,
    val fastest: Pair<Book, Int>?,
    val longestStreak: Int,
    val topRated: List<Book>,
    val avgRating: Double?,
    val quotes: Int,
    val favoriteQuote: Quote?,
    val achievements: Int,
    val focusMinutes: Int,
    val goal: Int,
) {
    val hasData: Boolean get() = pages > 0 || finished.isNotEmpty()
    val finishedPages: Int get() = finished.sumOf { it.totalPages }
}

object YearReviews {

    private fun localDate(ms: Long, zone: ZoneId) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun yearsWithData(d: LibraryData, zone: ZoneId = ZoneId.systemDefault()): List<Int> {
        val years = mutableSetOf(LocalDate.now(zone).year)
        d.sessions.forEach { years += LocalDate.ofEpochDay(it.epochDay).year }
        d.books.forEach { b -> b.datedFinishes.forEach { years += localDate(it, zone).year } }
        return years.sortedDescending()
    }

    fun compute(d: LibraryData, year: Int, zone: ZoneId = ZoneId.systemDefault()): YearReview {
        val start = LocalDate.of(year, 1, 1).toEpochDay()
        val end = LocalDate.of(year, 12, 31).toEpochDay()
        val sessions = d.sessions.filter { it.epochDay in start..end }
        val pagesByDay = sessions.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.pages } }
        val active = sessions.groupBy { it.epochDay }.filter { (_, l) -> l.sumOf { it.pages } > 0 || l.sumOf { it.minutes } > 0 }.keys
        val monthly = (1..12).map { m -> pagesByDay.entries.sumOf { (day, p) -> if (LocalDate.ofEpochDay(day).monthValue == m) p else 0 } }
        val bestMonthIdx = monthly.indices.maxByOrNull { monthly[it] }?.takeIf { monthly[it] > 0 }

        // Livros concluídos no ano (uma entrada por conclusão, em ordem)
        val finished = d.books.flatMap { b -> b.datedFinishes.filter { localDate(it, zone).year == year }.map { b to it } }
            .sortedBy { it.second }.map { it.first }
        val finishedUnique = finished.distinctBy { it.id }

        val genres = finishedUnique.flatMap { it.allGenres }.groupBy { it }
            .mapValues { it.value.size }.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value }
        val author = finishedUnique.filter { it.author.isNotBlank() }.groupBy { it.author.trim() }
            .mapValues { it.value.size }.entries.maxByOrNull { it.value }?.let { it.key to it.value }

        val fastest = finishedUnique.mapNotNull { b ->
            val s = b.startedAt ?: return@mapNotNull null
            val f = b.datedFinishes.lastOrNull { localDate(it, zone).year == year } ?: return@mapNotNull null
            if (d.sessions.none { it.bookId == b.id }) return@mapNotNull null
            b to (localDate(f, zone).toEpochDay() - localDate(s, zone).toEpochDay() + 1).toInt().coerceAtLeast(1)
        }.minByOrNull { it.second }

        var longest = 0
        var run = 0
        var prev: Long? = null
        val streakDays = (active + d.frozenDays.filter { it in start..end }).sorted()
        for (day in streakDays) {
            run = if (prev != null && day == prev + 1) run + 1 else 1
            if (run > longest) longest = run
            prev = day
        }

        val quotes = d.quotes.filter { localDate(it.createdAt, zone).year == year }
        val rated = finishedUnique.filter { it.rating > 0 }
        return YearReview(
            year = year,
            finished = finishedUnique,
            pages = pagesByDay.values.sum(),
            minutes = sessions.sumOf { it.minutes },
            activeDays = active.size,
            monthly = monthly,
            bestMonth = bestMonthIdx?.let { Month.of(it + 1) to monthly[it] },
            bestDay = pagesByDay.entries.filter { it.value > 0 }.maxByOrNull { it.value }?.let { LocalDate.ofEpochDay(it.key) to it.value },
            topGenres = genres,
            topAuthor = author,
            longestBook = finishedUnique.maxByOrNull { it.totalPages },
            fastest = fastest,
            longestStreak = longest,
            topRated = rated.sortedByDescending { it.rating }.take(5),
            avgRating = rated.map { it.rating }.takeIf { it.isNotEmpty() }?.average(),
            quotes = quotes.size,
            favoriteQuote = quotes.firstOrNull { it.favorite } ?: quotes.maxByOrNull { it.text.length.coerceAtMost(240) },
            achievements = d.achievements.values.count { localDate(it, zone).year == year },
            focusMinutes = sessions.filter { it.focus != FocusMode.NONE && it.focusCompleted }.sumOf { it.minutes },
            goal = d.settings.yearlyBookGoal,
        )
    }
}
