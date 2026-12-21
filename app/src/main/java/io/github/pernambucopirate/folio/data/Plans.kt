package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Um dia do plano: quanto foi lido e quanto era a meta. */
data class PlanDay(val day: Long, val read: Int, val target: Int, val rest: Boolean) {
    val met: Boolean get() = !rest && target > 0 && read >= target
}

/** Situação calculada de um plano de leitura. */
data class PlanStatus(
    val plan: ReadingPlan,
    val today: Long,
    val todayTarget: Int,
    val todayRead: Int,
    val pagesLeft: Int,
    /** Ritmo planejado (fixo, definido na criação). */
    val plannedPerDay: Int,
    /** Quanto precisa por dia, de hoje em diante, para cumprir o prazo. */
    val neededPerDay: Int,
    /** Página em que deveria estar ao fim de hoje. */
    val expectedPage: Int,
    /** Positivo = adiantado; negativo = atrasado (páginas). */
    val diff: Int,
    /** Término previsto (ritmo do plano em "páginas por dia"; ritmo real em "terminar até"). */
    val projectedFinishDay: Long?,
    val targetDay: Long,
    /** Dias de leitura restantes até o prazo, contando hoje. */
    val readingDaysLeft: Int,
    val history: List<PlanDay>,
    val keptDays: Int,
    val totalDays: Int,
    val streak: Int,
    val bestStreak: Int,
    val isRestToday: Boolean,
    val finished: Boolean,
) {
    val todayDone: Boolean get() = finished || todayTarget <= 0 || todayRead >= todayTarget
    val todayRemaining: Int get() = (todayTarget - todayRead).coerceAtLeast(0)
    val overdue: Boolean get() = !finished && today > targetDay
    val todayProgress: Float get() = if (todayTarget <= 0) 1f else (todayRead.toFloat() / todayTarget).coerceIn(0f, 1f)
}

/** Prévia mostrada no editor antes de salvar. */
data class PlanPreview(val perDay: Int, val finishDay: Long, val readingDays: Int)

object Plans {

    fun isReadingDay(day: Long, rest: List<Int>): Boolean {
        if (rest.size >= 7) return true
        return LocalDate.ofEpochDay(day).dayOfWeek.value !in rest
    }

    /** Dias de leitura entre a e b (inclusive). */
    fun readingDaysBetween(a: Long, b: Long, rest: List<Int>): Int {
        if (b < a) return 0
        if (rest.isEmpty() || rest.size >= 7) return (b - a + 1).toInt()
        var n = 0
        var d = a
        while (d <= b) { if (isReadingDay(d, rest)) n++; d++ }
        return n
    }

    /** Dia em que cai o n-ésimo dia de leitura, começando em `from` (que conta se for dia de leitura). */
    fun addReadingDays(from: Long, n: Int, rest: List<Int>): Long {
        if (n <= 0) return from
        var count = 0
        var d = from
        while (true) {
            if (isReadingDay(d, rest)) { count++; if (count >= n) return d }
            d++
            if (d - from > 20_000) return d
        }
    }

    private fun ceilDiv(a: Int, b: Int): Int = if (b <= 0) a else ceil(a.toDouble() / b).toInt()

    fun previewPagesPerDay(pagesLeft: Int, perDay: Int, today: Long, rest: List<Int>): PlanPreview {
        val days = ceilDiv(pagesLeft.coerceAtLeast(0), perDay.coerceAtLeast(1)).coerceAtLeast(1)
        return PlanPreview(perDay, addReadingDays(firstReadingDay(today, rest), days, rest), days)
    }

    fun previewFinishBy(pagesLeft: Int, today: Long, targetDay: Long, rest: List<Int>): PlanPreview {
        val days = readingDaysBetween(today, targetDay, rest).coerceAtLeast(1)
        return PlanPreview(ceilDiv(pagesLeft.coerceAtLeast(0), days), targetDay, days)
    }

    private fun firstReadingDay(day: Long, rest: List<Int>): Long {
        var d = day
        while (!isReadingDay(d, rest)) d++
        return d
    }

    /** Cria o plano a partir de hoje; o que já foi lido hoje conta para o plano. */
    fun create(
        book: Book,
        sessions: List<ReadingSession>,
        type: PlanType,
        pagesPerDay: Int,
        targetDay: Long,
        rest: List<Int>,
        today: Long,
        now: Long,
    ): ReadingPlan {
        val readToday = sessions.filter { it.bookId == book.id && it.epochDay == today }.sumOf { it.pages }
        val startPage = (book.currentPage - readToday).coerceIn(0, book.totalPages)
        val left = book.totalPages - startPage
        val cleanRest = rest.distinct().filter { it in 1..7 }.let { if (it.size >= 7) emptyList() else it }
        val target = when (type) {
            PlanType.PAGES_PER_DAY -> previewPagesPerDay(left, pagesPerDay, today, cleanRest).finishDay
            PlanType.FINISH_BY -> maxOf(targetDay, today)
        }
        return ReadingPlan(
            type = type,
            pagesPerDay = if (type == PlanType.PAGES_PER_DAY) pagesPerDay.coerceAtLeast(1) else 0,
            targetDay = target,
            startDay = today,
            startPage = startPage,
            restDays = cleanRest,
            createdAt = now,
        )
    }

    fun plannedPerDay(plan: ReadingPlan, totalPages: Int): Int = when (plan.type) {
        PlanType.PAGES_PER_DAY -> plan.pagesPerDay.coerceAtLeast(1)
        PlanType.FINISH_BY -> ceilDiv(
            (totalPages - plan.startPage).coerceAtLeast(0),
            readingDaysBetween(plan.startDay, plan.targetDay, plan.restDays).coerceAtLeast(1),
        ).coerceAtLeast(1)
    }

    fun status(book: Book, sessions: List<ReadingSession>, today: Long): PlanStatus? {
        val plan = book.plan ?: return null
        val rest = plan.restDays
        val total = book.totalPages.coerceAtLeast(0)
        val readByDay = sessions.filter { it.bookId == book.id && it.epochDay >= plan.startDay }
            .groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.pages } }
        val todayRead = readByDay[today] ?: 0
        val pagesLeft = (total - book.currentPage).coerceAtLeast(0)
        val finished = pagesLeft == 0 || book.status == ReadingStatus.READ
        val leftAtStartOfToday = (pagesLeft + todayRead).coerceAtMost((total - plan.startPage).coerceAtLeast(0))
        val planned = plannedPerDay(plan, total)
        val restToday = !isReadingDay(today, rest)
        val daysLeft = readingDaysBetween(today, plan.targetDay, rest)

        val needed = when (plan.type) {
            PlanType.PAGES_PER_DAY -> planned
            PlanType.FINISH_BY -> if (daysLeft > 0) ceilDiv(leftAtStartOfToday, daysLeft) else leftAtStartOfToday
        }
        val todayTarget = if (finished || restToday) 0 else minOf(needed, leftAtStartOfToday)

        val elapsedReadingDays = readingDaysBetween(plan.startDay, today, rest)
        val span = (total - plan.startPage).coerceAtLeast(0)
        val expected = when (plan.type) {
            PlanType.PAGES_PER_DAY -> plan.startPage + planned * elapsedReadingDays
            PlanType.FINISH_BY -> {
                val all = readingDaysBetween(plan.startDay, plan.targetDay, rest).coerceAtLeast(1)
                plan.startPage + (span * (elapsedReadingDays.toDouble() / all)).roundToInt()
            }
        }.coerceIn(plan.startPage, total)
        val diff = if (finished) 0 else book.currentPage - expected

        val projected: Long? = when {
            finished -> book.finishedAt?.let { Fmt.localDate(it).toEpochDay() } ?: today
            plan.type == PlanType.PAGES_PER_DAY -> {
                val base = if (todayRead >= todayTarget) today + 1 else today
                val left = if (todayRead >= todayTarget) pagesLeft else leftAtStartOfToday
                addReadingDays(firstReadingDay(base, rest), ceilDiv(left, planned).coerceAtLeast(1), rest)
            }
            else -> {
                // Ritmo real desde o início do plano
                val readSoFar = (book.currentPage - plan.startPage).coerceAtLeast(0)
                val pastDays = readingDaysBetween(plan.startDay, today, rest).coerceAtLeast(1)
                if (readSoFar <= 0) null else {
                    val pace = readSoFar.toDouble() / pastDays
                    addReadingDays(firstReadingDay(today + 1, rest), ceil(pagesLeft / pace).toInt().coerceAtLeast(1), rest)
                }
            }
        }

        // Histórico dia a dia (meta = ritmo planejado, limitada ao que faltava no dia)
        var cumulative = plan.startPage
        val days = mutableListOf<PlanDay>()
        var d = plan.startDay
        while (d <= today) {
            val read = readByDay[d] ?: 0
            val leftAtStart = (total - cumulative).coerceAtLeast(0)
            val rest0 = !isReadingDay(d, rest)
            val target = when {
                d == today -> todayTarget
                rest0 || leftAtStart == 0 -> 0
                else -> minOf(planned, leftAtStart)
            }
            days += PlanDay(d, read, target, rest0 || (target == 0 && d != today))
            cumulative += read
            d++
        }
        val todayMet = !restToday && todayTarget > 0 && todayRead >= todayTarget
        val past = days.filter { it.day < today && !it.rest }
        val kept = past.count { it.met } + if (todayMet) 1 else 0
        val totalDays = past.size + if (todayMet) 1 else 0

        var streak = 0
        for (pd in days.asReversed()) {
            if (pd.rest) continue
            if (pd.day == today && !pd.met) continue
            if (pd.met) streak++ else break
        }
        var best = 0
        var run = 0
        for (pd in days) {
            if (pd.rest) continue
            if (pd.met) { run++; best = maxOf(best, run) } else if (pd.day != today) run = 0
        }

        return PlanStatus(
            plan = plan, today = today, todayTarget = todayTarget, todayRead = todayRead, pagesLeft = pagesLeft,
            plannedPerDay = planned, neededPerDay = needed, expectedPage = expected, diff = diff,
            projectedFinishDay = projected, targetDay = plan.targetDay, readingDaysLeft = daysLeft,
            history = days.takeLast(14), keptDays = kept, totalDays = totalDays, streak = streak, bestStreak = best,
            isRestToday = restToday, finished = finished,
        )
    }

    /** Fecha o plano quando o livro é concluído e devolve o resultado. */
    fun close(book: Book, sessions: List<ReadingSession>, finishedDay: Long, now: Long): PlanResult? {
        val plan = book.plan ?: return null
        val st = status(book.copy(status = ReadingStatus.READ, currentPage = book.totalPages), sessions, finishedDay)
        return PlanResult(
            bookId = book.id,
            type = plan.type,
            startDay = plan.startDay,
            targetDay = plan.targetDay,
            finishedDay = finishedDay,
            onTime = finishedDay <= plan.targetDay,
            daysEarly = (plan.targetDay - finishedDay).toInt(),
            keptDays = st?.keptDays ?: 0,
            totalDays = st?.totalDays ?: 0,
            bestStreak = st?.bestStreak ?: 0,
            finishedAt = now,
        )
    }

    fun restLabel(rest: List<Int>): String =
        if (rest.isEmpty()) tr("todos os dias")
        else tr("folga ") + rest.sorted().joinToString(", ") { Fmt.weekdayShort(DayOfWeek.of(it)) }
}
