package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.ceil

enum class StatsPeriod(val label: String) {
    WEEK(tr("7 dias")), MONTH(tr("Mês")), YEAR(tr("Ano")), ALL(tr("Geral"))
}

data class ChartBar(val label: String, val value: Int, val detail: String, val isCurrent: Boolean, val isFuture: Boolean = false)

data class HeatCell(val date: LocalDate, val pages: Int, val minutes: Int, val level: Int, val future: Boolean, val frozen: Boolean = false)

data class RankItem(val key: String, val name: String, val books: Int, val pages: Int)

data class DayMark(val date: LocalDate, val active: Boolean, val frozen: Boolean)

data class PeriodSummary(
    val pages: Int,
    val minutes: Int,
    val sessions: Int,
    val activeDays: Int,
    val booksFinished: Int,
    val days: Int,
    val avgPagesPerDay: Double,
    val bestDay: Pair<LocalDate, Int>?,
)

data class YearChallenge(val year: Int, val goal: Int, val done: Int, val expected: Double, val daysLeft: Int) {
    val progress: Float get() = if (goal <= 0) 0f else (done.toFloat() / goal).coerceIn(0f, 1f)
    val ahead: Double get() = done - expected
    val remaining: Int get() = (goal - done).coerceAtLeast(0)
}

data class BookEstimate(
    val pagesPerDay: Double,
    val daysLeft: Int?,
    val finishDate: LocalDate?,
    val hoursLeft: Double?,
    val pagesPerDayForWeek: Int,
)

data class Records(
    val longestBook: Book?,
    val fastestBook: Pair<Book, Int>?,
    val bestDay: Pair<LocalDate, Int>?,
    val longestStreak: Int,
    val longestSessionMinutes: Int,
)

data class Insights(
    val favoriteWeekday: DayOfWeek?,
    val favoriteTimeOfDay: String?,
    val pagesPerHour: Double?,
    val avgDaysPerBook: Double?,
)

data class LevelInfo(val level: Int, val title: String, val xp: Int, val levelStartXp: Int, val nextLevelXp: Int?) {
    val progress: Float
        get() = if (nextLevelXp == null) 1f
        else ((xp - levelStartXp).toFloat() / (nextLevelXp - levelStartXp)).coerceIn(0f, 1f)
}

/** Calcula todas as estatísticas a partir dos dados. Barato para bibliotecas pessoais. */
class StatsEngine(
    val data: LibraryData,
    val today: LocalDate = LocalDate.now(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    val todayDay: Long = today.toEpochDay()
    val goal: Int = data.settings.dailyPageGoal.coerceAtLeast(1)

    val pagesByDay: Map<Long, Int> = data.sessions.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.pages } }
    val minutesByDay: Map<Long, Int> = data.sessions.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.minutes } }
    val activeDays: Set<Long> = buildSet {
        pagesByDay.forEach { (d, p) -> if (p > 0) add(d) }
        minutesByDay.forEach { (d, m) -> if (m > 0) add(d) }
    }

    val todayPages: Int = pagesByDay[todayDay] ?: 0
    val todayMinutes: Int = minutesByDay[todayDay] ?: 0
    val readToday: Boolean = todayDay in activeDays
    val totalPages: Int = data.sessions.sumOf { it.pages }
    val totalMinutes: Int = data.sessions.sumOf { it.minutes }
    val totalFinishes: Int = data.books.sumOf { it.finishDates.size }
    val daysGoalMet: Int = pagesByDay.count { it.value >= goal }

    // ---------- Modo foco ----------
    val focusDone: List<ReadingSession> = data.sessions.filter { it.focus != FocusMode.NONE && it.focusCompleted }
    val focusSessions: Int = focusDone.size
    val focusMinutes: Int = focusDone.sumOf { it.minutes }
    val heavySessions: Int = focusDone.count { it.focus == FocusMode.HEAVY }
    val heavyMinutes: Int = focusDone.filter { it.focus == FocusMode.HEAVY }.sumOf { it.minutes }
    val perfectFocus: Int = focusDone.count { it.distractions == 0 }

    /** Dias salvos por congelamento contam para manter a sequência. */
    val frozenDays: Set<Long> = data.frozenDays.toSet()
    private val streakDays: Set<Long> = activeDays + frozenDays

    val currentStreak: Int = run {
        var day = if (todayDay in streakDays) todayDay else todayDay - 1
        var c = 0
        while (day in streakDays) { c++; day-- }
        c
    }

    val longestStreak: Int = run {
        var best = 0
        var run = 0
        var prev: Long? = null
        for (d in streakDays.sorted()) {
            run = if (prev != null && d == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = d
        }
        best
    }

    fun dayOf(millis: Long): Long = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun pagesInRange(start: Long, end: Long): Int = pagesByDay.entries.sumOf { if (it.key in start..end) it.value else 0 }
    fun minutesInRange(start: Long, end: Long): Int = minutesByDay.entries.sumOf { if (it.key in start..end) it.value else 0 }

    fun finishesInRange(start: LocalDate, end: LocalDate): Int {
        val r = start.toEpochDay()..end.toEpochDay()
        return data.books.sumOf { b -> b.datedFinishes.count { dayOf(it) in r } }
    }

    fun firstActivityDate(): LocalDate {
        val candidates = mutableListOf<Long>()
        data.sessions.minOfOrNull { it.epochDay }?.let { candidates += it }
        data.books.forEach { b -> b.datedFinishes.forEach { candidates += dayOf(it) } }
        return candidates.minOrNull()?.let { LocalDate.ofEpochDay(minOf(it, todayDay)) } ?: today
    }

    fun range(period: StatsPeriod): Pair<LocalDate, LocalDate> = when (period) {
        StatsPeriod.WEEK -> today.minusDays(6) to today
        StatsPeriod.MONTH -> today.withDayOfMonth(1) to today
        StatsPeriod.YEAR -> today.withDayOfYear(1) to today
        StatsPeriod.ALL -> firstActivityDate() to today
    }

    fun summary(period: StatsPeriod): PeriodSummary {
        val (start, end) = range(period)
        val s = start.toEpochDay()
        val e = end.toEpochDay()
        val pages = pagesInRange(s, e)
        val days = (e - s + 1).toInt().coerceAtLeast(1)
        val best = pagesByDay.entries.filter { it.key in s..e && it.value > 0 }.maxByOrNull { it.value }
        return PeriodSummary(
            pages = pages,
            minutes = minutesInRange(s, e),
            sessions = data.sessions.count { it.epochDay in s..e },
            activeDays = activeDays.count { it in s..e },
            booksFinished = finishesInRange(start, end),
            days = days,
            avgPagesPerDay = pages.toDouble() / days,
            bestDay = best?.let { LocalDate.ofEpochDay(it.key) to it.value },
        )
    }

    fun chart(period: StatsPeriod): List<ChartBar> = when (period) {
        StatsPeriod.WEEK -> (6 downTo 0).map { i ->
            val d = today.minusDays(i.toLong())
            val p = pagesByDay[d.toEpochDay()] ?: 0
            ChartBar(
                label = Fmt.weekdayShort(d.dayOfWeek),
                value = p,
                detail = "${Fmt.weekdayLong(d.dayOfWeek)}, ${Fmt.dayMonth(d)} · ${Fmt.pages(p)}",
                isCurrent = i == 0,
            )
        }
        StatsPeriod.MONTH -> {
            val ym = YearMonth.from(today)
            (1..ym.lengthOfMonth()).map { day ->
                val d = ym.atDay(day)
                val p = pagesByDay[d.toEpochDay()] ?: 0
                ChartBar(
                    label = if (day == 1 || day % 5 == 0) "$day" else "",
                    value = p,
                    detail = "${Fmt.dayMonth(d)} · ${Fmt.pages(p)}",
                    isCurrent = d == today,
                    isFuture = d.isAfter(today),
                )
            }
        }
        StatsPeriod.YEAR -> (1..12).map { m ->
            val ym = YearMonth.of(today.year, m)
            monthBar(ym, isFuture = ym.isAfter(YearMonth.from(today)))
        }
        StatsPeriod.ALL -> (11 downTo 0).map { i ->
            monthBar(YearMonth.from(today).minusMonths(i.toLong()), isFuture = false)
        }
    }

    private fun monthBar(ym: YearMonth, isFuture: Boolean): ChartBar {
        val p = pagesInRange(ym.atDay(1).toEpochDay(), ym.atEndOfMonth().toEpochDay())
        return ChartBar(
            label = Fmt.monthShort(ym.month).take(3),
            value = p,
            detail = tr("{0} de {1} · {2}", Fmt.monthLong(ym.month), ym.year, Fmt.pages(p)),
            isCurrent = ym == YearMonth.from(today),
            isFuture = isFuture,
        )
    }

    /** Calendário estilo "mapa de calor": colunas = semanas (domingo no topo). */
    fun heatmap(weeks: Int = 18): List<HeatCell> {
        val startOfThisWeek = today.minusDays((today.dayOfWeek.value % 7).toLong())
        val start = startOfThisWeek.minusWeeks((weeks - 1).toLong())
        return (0 until weeks * 7).map { i ->
            val d = start.plusDays(i.toLong())
            val day = d.toEpochDay()
            val p = pagesByDay[day] ?: 0
            val m = minutesByDay[day] ?: 0
            HeatCell(d, p, m, heatLevel(p, m), d.isAfter(today), frozen = day in frozenDays)
        }
    }

    private fun heatLevel(p: Int, m: Int): Int = when {
        p <= 0 && m <= 0 -> 0
        p < goal / 2.0 -> 1
        p < goal -> 2
        p < goal * 2 -> 3
        else -> 4
    }

    /** Últimos 7 dias (para a faixa de "semana" da tela inicial). */
    fun lastSevenDays(): List<DayMark> =
        (6 downTo 0).map { i -> today.minusDays(i.toLong()).let { DayMark(it, it.toEpochDay() in activeDays, it.toEpochDay() in frozenDays) } }

    fun yearChallenge(): YearChallenge {
        val year = today.year
        val done = finishesInRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))
        val goalBooks = data.settings.yearlyBookGoal.coerceAtLeast(1)
        val expected = goalBooks * today.dayOfYear.toDouble() / today.lengthOfYear()
        return YearChallenge(year, goalBooks, done, expected, today.lengthOfYear() - today.dayOfYear)
    }

    /** Velocidade média em páginas por hora (só sessões cronometradas). */
    val pagesPerHour: Double? = run {
        val timed = data.sessions.filter { it.minutes > 0 }
        val mins = timed.sumOf { it.minutes }
        val pgs = timed.sumOf { it.pages }
        if (mins >= 20 && pgs > 0) pgs * 60.0 / mins else null
    }

    fun estimate(book: Book): BookEstimate? {
        if (book.status != ReadingStatus.READING || book.totalPages <= 0) return null
        val remaining = book.pagesLeft
        if (remaining <= 0) return null
        val windowStart = todayDay - 13
        val startDay = book.startedAt?.let { dayOf(it) } ?: windowStart
        val from = maxOf(windowStart, startDay).coerceAtMost(todayDay)
        val bookPages = data.sessions.filter { it.bookId == book.id && it.epochDay in from..todayDay }.sumOf { it.pages }
        val span = (todayDay - from + 1).coerceAtLeast(1)
        var pace = bookPages.toDouble() / span
        if (pace <= 0.0) pace = pagesInRange(windowStart, todayDay) / 14.0
        val hours = pagesPerHour?.let { remaining / it }
        val perWeek = ceil(remaining / 7.0).toInt()
        if (pace <= 0.0) return BookEstimate(0.0, null, null, hours, perWeek)
        val daysLeft = ceil(remaining / pace).toInt().coerceAtLeast(1)
        return BookEstimate(pace, daysLeft, today.plusDays(daysLeft.toLong()), hours, perWeek)
    }

    fun bookMinutes(bookId: String): Int = data.sessions.filter { it.bookId == bookId }.sumOf { it.minutes }

    private fun fastestRead(): Pair<Book, Int>? = data.books
        .filter { b -> b.finishedAt != null && b.startedAt != null && data.sessions.any { it.bookId == b.id } }
        .map { b -> b to (dayOf(b.finishedAt!!) - dayOf(b.startedAt!!) + 1).toInt().coerceAtLeast(1) }
        .minByOrNull { it.second }

    fun records(): Records = Records(
        longestBook = data.books.filter { it.finishDates.isNotEmpty() }.maxByOrNull { it.totalPages },
        fastestBook = fastestRead(),
        bestDay = pagesByDay.entries.filter { it.value > 0 }.maxByOrNull { it.value }?.let { LocalDate.ofEpochDay(it.key) to it.value },
        longestStreak = longestStreak,
        longestSessionMinutes = data.sessions.maxOfOrNull { it.minutes } ?: 0,
    )

    val fastestDays: Int? get() = fastestRead()?.second

    fun insights(): Insights {
        val byWeekday = pagesByDay.entries.groupBy { LocalDate.ofEpochDay(it.key).dayOfWeek }
            .mapValues { (_, l) -> l.sumOf { it.value } }
        val favDay = byWeekday.filter { it.value > 0 }.maxByOrNull { it.value }?.key

        val byPeriod = data.sessions.groupBy { periodOfDay(hourOf(it.timestamp)) }
            .mapValues { (_, l) -> l.sumOf { it.pages + it.minutes } }
        val favPeriod = byPeriod.filter { it.value > 0 }.maxByOrNull { it.value }?.key

        val finished = data.books.filter { b -> b.finishedAt != null && b.startedAt != null && data.sessions.any { it.bookId == b.id } }
        val avgDays = if (finished.isEmpty()) null else finished.map { (dayOf(it.finishedAt!!) - dayOf(it.startedAt!!) + 1).coerceAtLeast(1) }.average()
        return Insights(favDay, favPeriod, pagesPerHour, avgDays)
    }

    fun hourOf(millis: Long): Int = Instant.ofEpochMilli(millis).atZone(zone).hour

    private fun periodOfDay(hour: Int): String = when (hour) {
        in 5..11 -> tr("de manhã")
        in 12..17 -> tr("à tarde")
        in 18..23 -> tr("à noite")
        else -> tr("de madrugada")
    }

    /** Gêneros dos livros lidos/em leitura. */
    /** Livros que contam para rankings: lidos, em leitura ou já concluídos alguma vez. */
    private val rankedBooks: List<Book> = data.books.filter {
        it.status == ReadingStatus.READ || it.status == ReadingStatus.READING || it.finishDates.isNotEmpty()
    }

    /** Ranking de gêneros por número de livros ou de páginas lidas. */
    fun genreRanking(byPages: Boolean): List<RankItem> {
        val map = mutableMapOf<String, RankItem>()
        for (b in rankedBooks) for (g in b.allGenres) {
            val cur = map[g] ?: RankItem(g, g, 0, 0)
            map[g] = cur.copy(books = cur.books + 1, pages = cur.pages + b.pagesRead)
        }
        return map.values.sortedWith(compareByDescending<RankItem> { if (byPages) it.pages else it.books }.thenBy { it.name })
    }

    /** Ranking de autores (um livro com dois autores conta para os dois). */
    fun authorRanking(byPages: Boolean): List<RankItem> {
        val map = mutableMapOf<String, RankItem>()
        for (b in rankedBooks) for (a in b.authorList) {
            val key = normalizeAuthor(a)
            val cur = map[key] ?: RankItem(key, a, 0, 0)
            map[key] = cur.copy(books = cur.books + 1, pages = cur.pages + b.pagesRead)
        }
        return map.values.sortedWith(compareByDescending<RankItem> { if (byPages) it.pages else it.books }.thenBy { it.name })
    }

    fun genres(): List<Pair<String, Int>> {
        val counts = rankedBooks
            .flatMap { b -> b.allGenres }
            .groupBy { it }
            .mapValues { it.value.size }
            .entries.sortedByDescending { it.value }
            .map { it.key to it.value }
        if (counts.size <= 6) return counts
        return counts.take(5) + (tr("Outros") to counts.drop(5).sumOf { it.second })
    }

    fun ratingDistribution(): IntArray {
        val dist = IntArray(5)
        data.books.filter { it.rating in 1..5 }.forEach { dist[it.rating - 1]++ }
        return dist
    }

    val averageRating: Double? = data.books.filter { it.rating in 1..5 }.map { it.rating }.takeIf { it.isNotEmpty() }?.average()

    fun level(): LevelInfo {
        // Minutos de foco dão XP; no pesado valem em dobro.
        val xp = totalPages + totalFinishes * 100 + activeDays.size * 5 + focusMinutes + heavyMinutes
        var idx = 0
        for (i in LEVELS.indices) if (xp >= LEVELS[i].first) idx = i
        val next = LEVELS.getOrNull(idx + 1)?.first
        return LevelInfo(idx + 1, LEVELS[idx].second, xp, LEVELS[idx].first, next)
    }

    companion object {
        val LEVELS = listOf(
            0 to tr("Leitor curioso"),
            150 to tr("Folheador"),
            400 to tr("Explorador de páginas"),
            800 to tr("Caçador de histórias"),
            1500 to tr("Devorador de capítulos"),
            2500 to tr("Rato de biblioteca"),
            4000 to tr("Traça literária"),
            6000 to tr("Bibliófilo"),
            9000 to tr("Guardião das estantes"),
            13000 to tr("Sábio das letras"),
            18000 to tr("Lenda literária"),
            25000 to tr("Imortal das letras"),
        )

        fun normalizeGenre(g: String): String =
            g.trim().lowercase(java.util.Locale.ROOT).replaceFirstChar { it.uppercase(java.util.Locale.ROOT) }
    }
}
