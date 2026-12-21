package io.github.pernambucopirate.folio.data

/**
 * Congelamento de sequência: a cada 7 dias com a meta diária batida você ganha 1 (máx. 3).
 * Se faltar leitura em um ou mais dias seguidos e houver congelamentos suficientes para
 * cobrir todo o buraco, eles são usados automaticamente e a sequência continua.
 */
object StreakOps {
    const val MAX_FREEZES = 3
    const val DAYS_PER_FREEZE = 7

    data class Result(val data: LibraryData, val savedDays: Int)

    fun activeDays(d: LibraryData): Set<Long> = buildSet {
        d.sessions.groupBy { it.epochDay }.forEach { (day, l) ->
            if (l.sumOf { it.pages } > 0 || l.sumOf { it.minutes } > 0) add(day)
        }
    }

    /** Analisa os dias fechados (até ontem) desde a última vez. */
    fun reconcile(d: LibraryData, today: Long): Result {
        val yesterday = today - 1
        // Primeira vez: começa a contar a partir de agora, sem mexer no passado.
        if (d.freezeCheckedDay <= 0L) return Result(d.copy(freezeCheckedDay = yesterday), 0)
        if (d.freezeCheckedDay >= yesterday) return Result(d, 0)

        val active = activeDays(d)
        val goal = d.settings.dailyPageGoal.coerceAtLeast(1)
        val pagesByDay = d.sessions.groupBy { it.epochDay }.mapValues { (_, l) -> l.sumOf { it.pages } }
        val frozen = d.frozenDays.toMutableSet()
        var freezes = d.streakFreezes
        var goalDays = d.freezeGoalDays
        var saved = 0

        fun alive(day: Long) = day in active || day in frozen

        var day = d.freezeCheckedDay + 1
        while (day <= yesterday) {
            if (alive(day)) {
                if ((pagesByDay[day] ?: 0) >= goal) {
                    goalDays++
                    if (goalDays >= DAYS_PER_FREEZE) {
                        goalDays -= DAYS_PER_FREEZE
                        freezes = minOf(MAX_FREEZES, freezes + 1)
                    }
                }
                day++
                continue
            }
            // Buraco de dias sem leitura: [day..end]
            var end = day
            while (end + 1 <= yesterday && !alive(end + 1)) end++
            val gap = (end - day + 1).toInt()
            val streakBefore = alive(day - 1)
            if (streakBefore && gap <= freezes) {
                for (x in day..end) frozen += x
                freezes -= gap
                saved += gap
            }
            day = end + 1
        }
        val result = d.copy(
            streakFreezes = freezes,
            frozenDays = frozen.sorted().takeLast(400),
            freezeGoalDays = goalDays,
            freezeCheckedDay = yesterday,
        )
        return Result(result, saved)
    }
}
