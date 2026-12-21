package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

enum class AchIcon { BOOK, PAGES, FIRE, BOLT, TARGET, TIMER, HEAVY, PALETTE, PEOPLE, STAR, EDIT, SHELF, REPEAT, SPEED, MOON, SUN, TROPHY, CALENDAR, FOCUS, LOCK, SNOW, QUOTE, HISTORY, HEART, EXPLORE, MEDAL, CATEGORY, FEATHER, MOVIE, PLAN }

/** tier: 1 = bronze, 2 = prata, 3 = ouro, 4 = diamante */
data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val icon: AchIcon,
    val tier: Int,
    val target: Int,
    val metric: (AchContext) -> Int,
)

data class AchContext(
    val finishes: Int,
    val totalPages: Int,
    val longestStreak: Int,
    val bestDayPages: Int,
    val longestSessionMinutes: Int,
    val maxFinishedPages: Int,
    val rated: Int,
    val reviews: Int,
    val yearGoalReached: Int,
    val goalDays: Int,
    val timedMinutes: Int,
    val distinctGenres: Int,
    val distinctAuthors: Int,
    val libraryCount: Int,
    val rereads: Int,
    val fastWithin7: Int,
    val nightSessions: Int,
    val morningSessions: Int,
    val focusSessions: Int,
    val perfectFocus: Int,
    val focusMinutes: Int,
    val heavySessions: Int,
    val frozenUsed: Int,
    val quotes: Int,
    // v2.0 — autores, gêneros e outros
    val topAuthorBooks: Int = 0,
    val authorsWith3: Int = 0,
    val topGenreBooks: Int = 0,
    val topGenrePages: Int = 0,
    val genresWith3: Int = 0,
    val multiGenreBooks: Int = 0,
    val customGenres: Int = 0,
    val genreIcons: Int = 0,
    val authorPhotos: Int = 0,
    val classics: Int = 0,
    val centuries: Int = 0,
    val freshReads: Int = 0,
    val shortReads: Int = 0,
    val formats: Int = 0,
    val favorites: Int = 0,
    val fiveStars: Int = 0,
    val activeMonthsInYear: Int = 0,
    val booksInOneYear: Int = 0,
    // v3.0 — planos, mídias e edições
    val plansCreated: Int = 0,
    val activePlans: Int = 0,
    val plansOnTime: Int = 0,
    val plansEarly: Int = 0,
    val perfectPlans: Int = 0,
    val planBestStreak: Int = 0,
    val mediaCount: Int = 0,
    val mediaTypes: Int = 0,
    val mediaDone: Int = 0,
    val booksWithMedia: Int = 0,
    val editionGap: Int = 0,
)

data class AchievementState(val def: AchievementDef, val current: Int, val unlockedAt: Long?) {
    val unlocked: Boolean get() = unlockedAt != null
    val progress: Float get() = if (unlocked) 1f else (current.toFloat() / def.target).coerceIn(0f, 1f)
}

object Achievements {

    val all: List<AchievementDef> = listOf(
        // Livros concluídos
        AchievementDef("livro_1", tr("Primeiro capítulo"), tr("Conclua seu primeiro livro"), AchIcon.BOOK, 1, 1) { it.finishes },
        AchievementDef("livro_5", tr("Embalado"), tr("Conclua 5 livros"), AchIcon.BOOK, 1, 5) { it.finishes },
        AchievementDef("livro_10", tr("Leitor dedicado"), tr("Conclua 10 livros"), AchIcon.BOOK, 2, 10) { it.finishes },
        AchievementDef("livro_25", tr("Maratonista literário"), tr("Conclua 25 livros"), AchIcon.BOOK, 2, 25) { it.finishes },
        AchievementDef("livro_50", tr("Meio centenário"), tr("Conclua 50 livros"), AchIcon.BOOK, 3, 50) { it.finishes },
        AchievementDef("livro_100", tr("Centenário"), tr("Conclua 100 livros"), AchIcon.TROPHY, 4, 100) { it.finishes },
        // Páginas
        AchievementDef("pag_100", tr("Primeiras cem"), tr("Leia 100 páginas"), AchIcon.PAGES, 1, 100) { it.totalPages },
        AchievementDef("pag_1000", tr("Mil páginas"), tr("Leia 1.000 páginas"), AchIcon.PAGES, 1, 1000) { it.totalPages },
        AchievementDef("pag_5000", tr("Cinco mil"), tr("Leia 5.000 páginas"), AchIcon.PAGES, 2, 5000) { it.totalPages },
        AchievementDef("pag_10000", tr("Dez mil páginas"), tr("Leia 10.000 páginas"), AchIcon.PAGES, 3, 10000) { it.totalPages },
        AchievementDef("pag_25000", tr("Oceano de páginas"), tr("Leia 25.000 páginas"), AchIcon.PAGES, 4, 25000) { it.totalPages },
        // Sequência
        AchievementDef("seq_3", tr("Pegando o ritmo"), tr("Leia 3 dias seguidos"), AchIcon.FIRE, 1, 3) { it.longestStreak },
        AchievementDef("seq_7", tr("Semana perfeita"), tr("Leia 7 dias seguidos"), AchIcon.FIRE, 1, 7) { it.longestStreak },
        AchievementDef("seq_30", tr("Hábito formado"), tr("Leia 30 dias seguidos"), AchIcon.FIRE, 2, 30) { it.longestStreak },
        AchievementDef("seq_100", tr("Imparável"), tr("Leia 100 dias seguidos"), AchIcon.FIRE, 3, 100) { it.longestStreak },
        AchievementDef("seq_365", tr("Um ano de páginas"), tr("Leia 365 dias seguidos"), AchIcon.FIRE, 4, 365) { it.longestStreak },
        // Dia
        AchievementDef("dia_50", tr("Tarde produtiva"), tr("Leia 50 páginas em um dia"), AchIcon.BOLT, 1, 50) { it.bestDayPages },
        AchievementDef("dia_100", tr("Dia de maratona"), tr("Leia 100 páginas em um dia"), AchIcon.BOLT, 2, 100) { it.bestDayPages },
        AchievementDef("dia_250", tr("Devorador"), tr("Leia 250 páginas em um dia"), AchIcon.BOLT, 3, 250) { it.bestDayPages },
        // Metas
        AchievementDef("meta_dia_7", tr("Meta cumprida"), tr("Bata a meta diária em 7 dias"), AchIcon.TARGET, 1, 7) { it.goalDays },
        AchievementDef("meta_dia_30", tr("Disciplina"), tr("Bata a meta diária em 30 dias"), AchIcon.TARGET, 2, 30) { it.goalDays },
        AchievementDef("meta_dia_100", tr("Constância"), tr("Bata a meta diária em 100 dias"), AchIcon.TARGET, 3, 100) { it.goalDays },
        AchievementDef("meta_ano", tr("Desafio anual"), tr("Bata sua meta anual de livros"), AchIcon.CALENDAR, 3, 1) { it.yearGoalReached },
        // Tempo
        AchievementDef("sessao_60", tr("Imersão"), tr("Faça uma sessão cronometrada de 1 hora"), AchIcon.TIMER, 1, 60) { it.longestSessionMinutes },
        AchievementDef("tempo_10h", tr("Dez horas"), tr("Acumule 10 horas cronometradas"), AchIcon.TIMER, 2, 600) { it.timedMinutes },
        AchievementDef("tempo_50h", tr("Cinquenta horas"), tr("Acumule 50 horas cronometradas"), AchIcon.TIMER, 3, 3000) { it.timedMinutes },
        // Livros grandes
        AchievementDef("tijolo_500", tr("Tijolinho"), tr("Conclua um livro com 500+ páginas"), AchIcon.HEAVY, 2, 500) { it.maxFinishedPages },
        AchievementDef("tijolo_1000", tr("Tijolão"), tr("Conclua um livro com 1.000+ páginas"), AchIcon.HEAVY, 3, 1000) { it.maxFinishedPages },
        // Variedade e hábitos
        AchievementDef("genero_5", tr("Eclético"), tr("Leia livros de 5 gêneros diferentes"), AchIcon.PALETTE, 2, 5) { it.distinctGenres },
        AchievementDef("autores_10", tr("Muitas vozes"), tr("Leia 10 autores diferentes"), AchIcon.PEOPLE, 2, 10) { it.distinctAuthors },
        AchievementDef("critico_10", tr("Crítico"), tr("Avalie 10 livros"), AchIcon.STAR, 1, 10) { it.rated },
        AchievementDef("resenha_5", tr("Resenhista"), tr("Escreva anotações ou resenhas em 5 livros"), AchIcon.EDIT, 1, 5) { it.reviews },
        AchievementDef("estante_20", tr("Colecionador"), tr("Tenha 20 livros na estante"), AchIcon.SHELF, 1, 20) { it.libraryCount },
        AchievementDef("estante_100", tr("Biblioteca particular"), tr("Tenha 100 livros na estante"), AchIcon.SHELF, 3, 100) { it.libraryCount },
        AchievementDef("releitura", tr("Déjà vu"), tr("Releia um livro até o fim"), AchIcon.REPEAT, 2, 1) { it.rereads },
        AchievementDef("veloz_7", tr("Velocista"), tr("Conclua um livro em até 7 dias"), AchIcon.SPEED, 2, 1) { it.fastWithin7 },
        AchievementDef("coruja", tr("Coruja"), tr("Registre leitura depois das 23h"), AchIcon.MOON, 1, 1) { it.nightSessions },
        AchievementDef("madrugador", tr("Madrugador"), tr("Registre leitura antes das 7h"), AchIcon.SUN, 1, 1) { it.morningSessions },
        // Modo foco
        AchievementDef("foco_1", tr("Foco total"), tr("Conclua uma sessão de foco sem sair do app"), AchIcon.FOCUS, 1, 1) { it.perfectFocus },
        AchievementDef("foco_10", tr("Mente de monge"), tr("Conclua 10 sessões de foco"), AchIcon.FOCUS, 2, 10) { it.focusSessions },
        AchievementDef("foco_50", tr("Concentração absoluta"), tr("Conclua 50 sessões de foco"), AchIcon.FOCUS, 3, 50) { it.focusSessions },
        AchievementDef("foco_tempo_600", tr("Imersão profunda"), tr("Acumule 10 horas em modo foco"), AchIcon.TIMER, 3, 600) { it.focusMinutes },
        AchievementDef("pesado_1", tr("Sem saída"), tr("Conclua uma sessão no foco pesado"), AchIcon.LOCK, 2, 1) { it.heavySessions },
        AchievementDef("gelo_1", tr("Salvo pelo gelo"), tr("Use um congelamento para manter a sequência"), AchIcon.SNOW, 1, 1) { it.frozenUsed },
        AchievementDef("trecho_1", tr("Marca-texto"), tr("Salve seu primeiro trecho favorito"), AchIcon.QUOTE, 1, 1) { it.quotes },
        AchievementDef("trecho_25", tr("Caderno de citações"), tr("Salve 25 trechos"), AchIcon.QUOTE, 2, 25) { it.quotes },
        AchievementDef("pesado_10", tr("Fortaleza"), tr("Conclua 10 sessões no foco pesado"), AchIcon.LOCK, 3, 10) { it.heavySessions },

        // v2.0 — Autores
        AchievementDef("autores_25", tr("Coro de vozes"), tr("Leia 25 autores diferentes"), AchIcon.PEOPLE, 3, 25) { it.distinctAuthors },
        AchievementDef("autores_50", tr("Salão literário"), tr("Leia 50 autores diferentes"), AchIcon.PEOPLE, 4, 50) { it.distinctAuthors },
        AchievementDef("fiel_3", tr("Leitor fiel"), tr("Conclua 3 livros do mesmo autor"), AchIcon.HEART, 1, 3) { it.topAuthorBooks },
        AchievementDef("fiel_5", tr("Fã de carteirinha"), tr("Conclua 5 livros do mesmo autor"), AchIcon.HEART, 2, 5) { it.topAuthorBooks },
        AchievementDef("fiel_10", tr("Obra completa"), tr("Conclua 10 livros do mesmo autor"), AchIcon.HEART, 3, 10) { it.topAuthorBooks },
        AchievementDef("autores_fav_3", tr("Clube dos favoritos"), tr("Tenha 3 autores com 3 ou mais livros lidos"), AchIcon.MEDAL, 3, 3) { it.authorsWith3 },
        AchievementDef("foto_autor", tr("Galeria de autores"), tr("Adicione a foto de 5 autores"), AchIcon.PEOPLE, 1, 5) { it.authorPhotos },

        // v2.0 — Gêneros
        AchievementDef("genero_3", tr("Curioso"), tr("Leia livros de 3 gêneros diferentes"), AchIcon.PALETTE, 1, 3) { it.distinctGenres },
        AchievementDef("genero_10", tr("Enciclopédia ambulante"), tr("Leia livros de 10 gêneros diferentes"), AchIcon.PALETTE, 3, 10) { it.distinctGenres },
        AchievementDef("genero_20", tr("Biblioteca de Alexandria"), tr("Leia livros de 20 gêneros diferentes"), AchIcon.PALETTE, 4, 20) { it.distinctGenres },
        AchievementDef("especialista_5", tr("Especialista"), tr("Conclua 5 livros do mesmo gênero"), AchIcon.CATEGORY, 1, 5) { it.topGenreBooks },
        AchievementDef("especialista_15", tr("Mestre do gênero"), tr("Conclua 15 livros do mesmo gênero"), AchIcon.CATEGORY, 3, 15) { it.topGenreBooks },
        AchievementDef("genero_paginas", tr("Mergulho profundo"), tr("Leia 3.000 páginas de um mesmo gênero"), AchIcon.CATEGORY, 2, 3000) { it.topGenrePages },
        AchievementDef("genero_trio", tr("Três paixões"), tr("Tenha 3 gêneros com 3 ou mais livros lidos"), AchIcon.PALETTE, 2, 3) { it.genresWith3 },
        AchievementDef("hibrido", tr("Mistura de gêneros"), tr("Conclua 5 livros com 3 ou mais gêneros"), AchIcon.CATEGORY, 2, 5) { it.multiGenreBooks },
        AchievementDef("genero_criado", tr("Curador"), tr("Crie um gênero personalizado"), AchIcon.EDIT, 1, 1) { it.customGenres },
        AchievementDef("genero_icone", tr("Decorador"), tr("Escolha ícones para 5 gêneros"), AchIcon.PALETTE, 1, 5) { it.genreIcons },

        // v2.0 — Outras
        AchievementDef("classico", tr("Clássico é clássico"), tr("Conclua um livro publicado antes de 1900"), AchIcon.HISTORY, 1, 1) { it.classics },
        AchievementDef("classico_10", tr("Guardião dos clássicos"), tr("Conclua 10 livros publicados antes de 1900"), AchIcon.HISTORY, 3, 10) { it.classics },
        AchievementDef("seculos_4", tr("Viajante do tempo"), tr("Conclua livros publicados em 4 séculos diferentes"), AchIcon.EXPLORE, 2, 4) { it.centuries },
        AchievementDef("lancamento", tr("Recém-saído do forno"), tr("Conclua um livro no mesmo ano em que foi publicado"), AchIcon.BOLT, 1, 1) { it.freshReads },
        AchievementDef("curtos_5", tr("Contos e novelas"), tr("Conclua 5 livros com menos de 150 páginas"), AchIcon.FEATHER, 1, 5) { it.shortReads },
        AchievementDef("formatos_3", tr("Leitor multiformato"), tr("Conclua livros físicos, e-books e audiolivros"), AchIcon.SHELF, 2, 3) { it.formats },
        AchievementDef("favoritos_10", tr("Estante do coração"), tr("Marque 10 livros como favoritos"), AchIcon.HEART, 1, 10) { it.favorites },
        AchievementDef("cinco_estrelas_5", tr("Obras-primas"), tr("Dê 5 estrelas a 5 livros"), AchIcon.STAR, 2, 5) { it.fiveStars },
        AchievementDef("ano_todo", tr("O ano inteiro"), tr("Leia em todos os 12 meses de um mesmo ano"), AchIcon.CALENDAR, 3, 12) { it.activeMonthsInYear },
        AchievementDef("ano_24", tr("Dois por mês"), tr("Conclua 24 livros em um mesmo ano"), AchIcon.TROPHY, 3, 24) { it.booksInOneYear },

        // v3.0 — Planos de leitura
        AchievementDef("plano_1", tr("Planejador"), tr("Crie seu primeiro plano de leitura"), AchIcon.PLAN, 1, 1) { it.plansCreated },
        AchievementDef("plano_ok_1", tr("Missão cumprida"), tr("Termine um livro dentro do prazo do plano"), AchIcon.PLAN, 1, 1) { it.plansOnTime },
        AchievementDef("plano_ok_5", tr("Estrategista"), tr("Termine 5 livros dentro do prazo do plano"), AchIcon.PLAN, 2, 5) { it.plansOnTime },
        AchievementDef("plano_ok_15", tr("Mestre do cronograma"), tr("Termine 15 livros dentro do prazo do plano"), AchIcon.PLAN, 3, 15) { it.plansOnTime },
        AchievementDef("plano_adiantado", tr("Adiantado"), tr("Termine um plano 3 ou mais dias antes do prazo"), AchIcon.SPEED, 2, 1) { it.plansEarly },
        AchievementDef("plano_perfeito", tr("Pontualidade britânica"), tr("Cumpra a meta em todos os dias de um plano (mín. 5 dias)"), AchIcon.MEDAL, 3, 1) { it.perfectPlans },
        AchievementDef("plano_seq_7", tr("Disciplina"), tr("Bata a meta de um plano 7 dias de leitura seguidos"), AchIcon.FIRE, 2, 7) { it.planBestStreak },
        AchievementDef("plano_seq_30", tr("Inabalável"), tr("Bata a meta de um plano 30 dias de leitura seguidos"), AchIcon.FIRE, 3, 30) { it.planBestStreak },
        AchievementDef("plano_3", tr("Malabarista"), tr("Tenha 3 planos de leitura ativos ao mesmo tempo"), AchIcon.PLAN, 2, 3) { it.activePlans },

        // v3.0 — Mídias relacionadas
        AchievementDef("midia_1", tr("Do livro para a tela"), tr("Adicione uma mídia relacionada a um livro"), AchIcon.MOVIE, 1, 1) { it.mediaCount },
        AchievementDef("midia_10", tr("Universo expandido"), tr("Adicione 10 mídias relacionadas"), AchIcon.MOVIE, 2, 10) { it.mediaCount },
        AchievementDef("midia_tipos_3", tr("Transmídia"), tr("Adicione mídias de 3 tipos diferentes (filme, série, jogo…)"), AchIcon.MOVIE, 2, 3) { it.mediaTypes },
        AchievementDef("midia_feita_5", tr("O livro é melhor?"), tr("Marque 5 mídias relacionadas como vistas ou jogadas"), AchIcon.MOVIE, 2, 5) { it.mediaDone },
        AchievementDef("midia_livros_10", tr("Cinéfilo literário"), tr("Tenha mídias relacionadas em 10 livros"), AchIcon.MOVIE, 3, 10) { it.booksWithMedia },

        // v3.0 — Edições
        AchievementDef("edicao_100", tr("Clássico renovado"), tr("Tenha uma edição publicada 100 anos ou mais depois do original"), AchIcon.HISTORY, 1, 100) { it.editionGap },
    )

    private val byId = all.associateBy { it.id }
    fun def(id: String): AchievementDef? = byId[id]

    fun context(engine: StatsEngine): AchContext {
        val d = engine.data
        val finished = d.books.filter { it.finishDates.isNotEmpty() }
        val goalBooks = d.settings.yearlyBookGoal.coerceAtLeast(1)
        val finishesByYear = d.books.flatMap { b -> b.datedFinishes.map { Fmt.localDate(it).year } }
            .groupingBy { it }.eachCount()
        val hours = d.sessions.map { engine.hourOf(it.timestamp) }
        val authorCounts = finished.flatMap { b -> b.authorList.map { normalizeAuthor(it) } }.groupingBy { it }.eachCount()
        val genreCounts = finished.flatMap { it.allGenres }.groupingBy { it }.eachCount()
        val genrePages = mutableMapOf<String, Int>()
        finished.forEach { b -> b.allGenres.forEach { g -> genrePages[g] = (genrePages[g] ?: 0) + b.totalPages * b.finishDates.size } }
        return AchContext(
            finishes = engine.totalFinishes,
            totalPages = engine.totalPages,
            longestStreak = engine.longestStreak,
            bestDayPages = engine.pagesByDay.values.maxOrNull() ?: 0,
            longestSessionMinutes = d.sessions.maxOfOrNull { it.minutes } ?: 0,
            maxFinishedPages = finished.maxOfOrNull { it.totalPages } ?: 0,
            rated = d.books.count { it.rating > 0 },
            reviews = d.books.count { it.review.isNotBlank() },
            yearGoalReached = if (finishesByYear.values.any { it >= goalBooks }) 1 else 0,
            goalDays = engine.daysGoalMet,
            timedMinutes = engine.totalMinutes,
            distinctGenres = finished.flatMap { it.allGenres }.toSet().size,
            distinctAuthors = finished.flatMap { b -> b.authorList.map { normalizeAuthor(it) } }.toSet().size,
            libraryCount = d.books.size,
            rereads = d.books.count { it.finishDates.size >= 2 },
            fastWithin7 = engine.fastestDays?.let { if (it <= 7) 1 else 0 } ?: 0,
            nightSessions = hours.count { it >= 23 || it < 4 },
            morningSessions = hours.count { it in 4..6 },
            focusSessions = engine.focusSessions,
            perfectFocus = engine.perfectFocus,
            focusMinutes = engine.focusMinutes,
            heavySessions = engine.heavySessions,
            frozenUsed = d.frozenDays.size,
            quotes = d.quotes.size,
            topAuthorBooks = authorCounts.values.maxOrNull() ?: 0,
            authorsWith3 = authorCounts.values.count { it >= 3 },
            topGenreBooks = genreCounts.values.maxOrNull() ?: 0,
            topGenrePages = genrePages.values.maxOrNull() ?: 0,
            genresWith3 = genreCounts.values.count { it >= 3 },
            multiGenreBooks = finished.count { it.allGenres.size >= 3 },
            customGenres = d.customGenres.size,
            genreIcons = d.genreIcons.size,
            authorPhotos = d.authorPhotos.size,
            classics = finished.count { (it.yearInt ?: 9999) < 1900 },
            centuries = finished.mapNotNull { it.century }.toSet().size,
            freshReads = finished.count { b -> val y = b.editionYearInt ?: b.yearInt; y != null && b.datedFinishes.any { Fmt.localDate(it).year == y } },
            shortReads = finished.count { it.totalPages in 1..149 },
            formats = finished.map { it.format }.toSet().size,
            favorites = d.books.count { it.favorite },
            fiveStars = d.books.count { it.rating >= 5 },
            activeMonthsInYear = engine.activeDays.map { java.time.LocalDate.ofEpochDay(it) }.groupBy { it.year }.values.maxOfOrNull { days -> days.map { it.monthValue }.toSet().size } ?: 0,
            booksInOneYear = finishesByYear.values.maxOrNull() ?: 0,
            plansCreated = d.planResults.size + d.books.count { it.plan != null },
            activePlans = d.books.count { it.plan != null && it.status != ReadingStatus.READ },
            plansOnTime = d.planResults.count { it.onTime },
            plansEarly = d.planResults.count { it.daysEarly >= 3 },
            perfectPlans = d.planResults.count { it.totalDays >= 5 && it.keptDays >= it.totalDays },
            planBestStreak = maxOf(
                d.planResults.maxOfOrNull { it.bestStreak } ?: 0,
                d.books.mapNotNull { Plans.status(it, d.sessions, engine.todayDay)?.bestStreak }.maxOrNull() ?: 0,
            ),
            mediaCount = d.books.sumOf { it.relatedMedia.size },
            mediaTypes = d.books.flatMap { b -> b.relatedMedia.map { it.type } }.toSet().size,
            mediaDone = d.books.sumOf { b -> b.relatedMedia.count { it.done } },
            booksWithMedia = d.books.count { it.relatedMedia.isNotEmpty() },
            editionGap = d.books.maxOfOrNull { b -> val o = b.yearInt; val e = b.editionYearInt; if (o != null && e != null) e - o else 0 } ?: 0,
        )
    }

    /** Conquistas cujo critério está cumprido agora. */
    fun earned(engine: StatsEngine): Set<String> {
        val ctx = context(engine)
        return all.filter { it.metric(ctx) >= it.target }.map { it.id }.toSet()
    }

    fun states(engine: StatsEngine): List<AchievementState> {
        val ctx = context(engine)
        val unlocked = engine.data.achievements
        return all.map { def -> AchievementState(def, def.metric(ctx).coerceAtMost(def.target), unlocked[def.id]) }
    }
}
