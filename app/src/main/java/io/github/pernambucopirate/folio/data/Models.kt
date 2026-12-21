package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import kotlinx.serialization.Serializable
import kotlin.math.floor

@Serializable
enum class ReadingStatus { WANT_TO_READ, READING, READ, ABANDONED }

val ReadingStatus.label: String
    get() = when (this) {
        ReadingStatus.WANT_TO_READ -> tr("Quero ler")
        ReadingStatus.READING -> tr("Lendo")
        ReadingStatus.READ -> tr("Lido")
        ReadingStatus.ABANDONED -> tr("Abandonei")
    }

@Serializable
enum class BookFormat { PHYSICAL, EBOOK, AUDIOBOOK }

val BookFormat.label: String
    get() = when (this) {
        BookFormat.PHYSICAL -> tr("Físico")
        BookFormat.EBOOK -> tr("E-book")
        BookFormat.AUDIOBOOK -> tr("Audiolivro")
    }

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** NONE = cronômetro livre; LIGHT = pausa e lembra ao sair; HEAVY = bloqueia outros apps. */
@Serializable
enum class FocusMode { NONE, LIGHT, HEAVY }

val FocusMode.label: String
    get() = when (this) {
        FocusMode.NONE -> tr("Cronômetro livre")
        FocusMode.LIGHT -> tr("Foco leve")
        FocusMode.HEAVY -> tr("Foco pesado")
    }

@Serializable
enum class EmergencyExit { PHRASE, WAIT, NONE }

val EmergencyExit.label: String
    get() = when (this) {
        EmergencyExit.PHRASE -> tr("Digitar uma frase")
        EmergencyExit.WAIT -> tr("Esperar 60 segundos")
        EmergencyExit.NONE -> tr("Sem saída")
    }

/** Som ambiente gerado pelo app durante a sessão. */
@Serializable
enum class AmbientSound { NONE, RAIN, FIRE, BROWN, PINK }

val AmbientSound.label: String
    get() = when (this) {
        AmbientSound.NONE -> tr("Sem som")
        AmbientSound.RAIN -> tr("Chuva")
        AmbientSound.FIRE -> tr("Lareira")
        AmbientSound.BROWN -> tr("Ruído marrom")
        AmbientSound.PINK -> tr("Ruído rosa")
    }

/** Trecho/citação salvo de um livro. */
@Serializable
data class Quote(
    val id: String,
    val bookId: String,
    val text: String,
    val page: Int? = null,
    val note: String = "",
    val createdAt: Long,
    val favorite: Boolean = false,
)

@Serializable
data class Book(
    val id: String,
    val title: String,
    val author: String = "",
    val totalPages: Int,
    val currentPage: Int = 0,
    val status: ReadingStatus = ReadingStatus.WANT_TO_READ,
    /** Legado (v1): um único gênero. Na v2 vale `genres`; ver [allGenres]. */
    val genre: String = "",
    /** Vários gêneros por livro (v2). */
    val genres: List<String> = emptyList(),
    val coverUrl: String? = null,
    val format: BookFormat = BookFormat.PHYSICAL,
    val rating: Int = 0,
    val favorite: Boolean = false,
    val review: String = "",
    val publisher: String = "",
    /** Ano de publicação ORIGINAL da obra (usado nos filtros, séculos e conquistas). */
    val year: String = "",
    /** Ano de publicação desta edição (v3). */
    val editionYear: String = "",
    val isbn: String = "",
    val addedAt: Long,
    /** Início da leitura atual (reinicia em releituras). */
    val startedAt: Long? = null,
    /** O usuário escolheu "Sem data de início": o app não preenche a data sozinho. */
    val startUnknown: Boolean = false,
    /** "Sem data de término" (v3.0.1): a conclusão existe, mas sem dia; não entra nas estatísticas por dia. */
    val finishUnknown: Boolean = false,
    /** Cada vez que o livro foi concluído (permite releituras). */
    val finishDates: List<Long> = emptyList(),
    /** Atualizar este livro pela porcentagem (Kindle/e-readers) em vez da página. */
    val trackByPercent: Boolean = false,
    /** Última porcentagem informada (ex.: a do Kindle). A página atual passa a ser aproximada. */
    val exactPercent: Double? = null,
    /** Nome do arquivo no KOReader (ex.: "Duna.epub") para sincronizar o progresso. */
    val koreaderFile: String = "",
    /** Momento da última leitura registrada no KOReader que já foi aplicada (ms). */
    val koreaderSyncedAt: Long = 0L,
    /** Filmes, séries, jogos etc. ligados ao livro (v3). */
    val relatedMedia: List<RelatedMedia> = emptyList(),
    /** Plano de leitura ativo (v3). */
    val plan: ReadingPlan? = null,
) {
    /** Progresso de 0f a 1f: a % informada ou, sem ela, páginas lidas ÷ total. */
    val progress: Float
        get() = exactPercent?.let { (it / 100.0).toFloat().coerceIn(0f, 1f) }
            ?: if (totalPages <= 0) 0f else (currentPage.toFloat() / totalPages).coerceIn(0f, 1f)

    /** Porcentagem inteira (arredondada para baixo: só mostra 100% quando terminou). */
    val percent: Int
        get() = exactPercent?.let { floor(it).toInt().coerceIn(0, 100) }
            ?: if (totalPages <= 0) 0 else (currentPage.coerceIn(0, totalPages) * 100 / totalPages)

    /** A página atual foi estimada a partir de uma porcentagem? */
    val pageIsApprox: Boolean get() = exactPercent != null

    /** "47%" ou "47,3%" quando veio do Kindle. */
    val percentText: String get() = exactPercent?.let { Fmt.percent(it) } ?: "$percent%"

    /** "p. 120 de 256" ou "~p. 120 de 256" quando aproximada. */
    val pageText: String get() = (if (pageIsApprox) "~p. " else "p. ") + tr("{0} de {1}", currentPage, totalPages)

    val pagesLeft: Int get() = (totalPages - currentPage).coerceAtLeast(0)
    val finishedAt: Long? get() = if (finishUnknown) null else finishDates.maxOrNull()

    /** Conclusões com data real (as sem data de término ficam de fora das estatísticas por dia). */
    val datedFinishes: List<Long> get() = if (finishUnknown) emptyList() else finishDates
    val timesRead: Int get() = finishDates.size
}

@Serializable
data class ReadingSession(
    val id: String,
    val bookId: String,
    val epochDay: Long,
    val timestamp: Long,
    val fromPage: Int,
    val toPage: Int,
    val minutes: Int = 0,
    val focus: FocusMode = FocusMode.NONE,
    /** Sessão de foco que chegou ao fim do tempo sem saída de emergência. */
    val focusCompleted: Boolean = false,
    /** Saídas do app (leve) ou tentativas bloqueadas (pesado). */
    val distractions: Int = 0,
) {
    val pages: Int get() = (toPage - fromPage).coerceAtLeast(0)
}

/** Sessão cronometrada em andamento (sobrevive ao fechamento do app). */
@Serializable
data class ActiveSession(
    val bookId: String,
    val startPage: Int,
    val startedAt: Long,
    val accumulatedMs: Long,
    /** null = pausada. */
    val runningSince: Long?,
    val focus: FocusMode = FocusMode.NONE,
    /** Duração escolhida para o foco (0 = sem meta). */
    val targetMs: Long = 0L,
    /** Modo leve: quando saiu do app (o tempo fica pausado até voltar). */
    val leftAt: Long? = null,
    val awayMs: Long = 0L,
    val distractions: Int = 0,
    /** Usou a saída de emergência: o bloqueio para e a sessão vira cronômetro livre. */
    val broken: Boolean = false,
) {
    val paused: Boolean get() = runningSince == null
    fun elapsedMs(now: Long): Long = accumulatedMs + (runningSince?.let { (now - it).coerceAtLeast(0) } ?: 0L)
    fun awayNow(now: Long): Long = awayMs + (leftAt?.let { (now - it).coerceAtLeast(0) } ?: 0L)
}

@Serializable
data class AppSettings(
    val userName: String = "",
    val dailyPageGoal: Int = 20,
    val yearlyBookGoal: Int = 12,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    // Modo foco
    val focusMode: FocusMode = FocusMode.LIGHT,
    val focusMinutes: Int = 30,
    val emergencyExit: EmergencyExit = EmergencyExit.PHRASE,
    val allowedApps: List<String> = emptyList(),
    val pinScreen: Boolean = false,
    /** Liga a Economia de bateria durante o foco pesado (precisa de WRITE_SECURE_SETTINGS via ADB). */
    val focusBatterySaver: Boolean = true,
    /** Liga o Não perturbe no cronômetro livre e no foco leve. */
    val focusDnd: Boolean = true,
    // Som ambiente
    val ambientSound: AmbientSound = AmbientSound.NONE,
    val ambientVolume: Float = 0.6f,
    // KOReader Sync
    val kosyncUrl: String = "https://sync.koreader.rocks",
    val kosyncUser: String = "",
    /** md5 da senha (é o que o KOReader envia ao servidor). */
    val kosyncKey: String = "",
    val kosyncAuto: Boolean = true,
    val kosyncLastAt: Long = 0L,
    // Tema
    val pureBlack: Boolean = false,
    // Kindle via SFTP (servidor SSH do KOReader)
    val sftpHost: String = "",
    val sftpPort: Int = 2222,
    val sftpUser: String = "root",
    val sftpPassword: String = "",
    val sftpPath: String = "/mnt/us/documents",
    val sftpAuto: Boolean = false,
    val sftpImportNew: Boolean = false,
    val sftpLastAt: Long = 0L,
    // Backup no Nextcloud (WebDAV)
    val ncUrl: String = "",
    val ncUser: String = "",
    val ncPassword: String = "",
    val ncFolder: String = "Folio",
    val ncAuto: Boolean = true,
    val ncKeep: Int = 10,
    val ncLastBackupAt: Long = 0L,
)

@Serializable
data class LibraryData(
    val version: Int = 1,
    val books: List<Book> = emptyList(),
    val sessions: List<ReadingSession> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val activeSession: ActiveSession? = null,
    /** id da conquista -> momento do desbloqueio */
    val achievements: Map<String, Long> = emptyMap(),
    val quotes: List<Quote> = emptyList(),
    /** Gêneros criados pelo usuário (aparecem mesmo sem livros). */
    val customGenres: List<String> = emptyList(),
    /** Gênero (normalizado) -> chave do ícone escolhido. */
    val genreIcons: Map<String, String> = emptyMap(),
    /** Autor (normalizado) -> foto (URL ou caminho local). */
    val authorPhotos: Map<String, String> = emptyMap(),
    // Congelamento de sequência
    val streakFreezes: Int = 0,
    /** Dias (epochDay) em que um congelamento salvou a sequência. */
    val frozenDays: List<Long> = emptyList(),
    /** Dias com a meta batida contando para o próximo congelamento (0..6). */
    val freezeGoalDays: Int = 0,
    /** Último dia já analisado para ganhar/gastar congelamentos. */
    val freezeCheckedDay: Long = 0L,
    /** Planos de leitura já encerrados (livro concluído com plano ativo). */
    val planResults: List<PlanResult> = emptyList(),
) {
    fun book(id: String): Book? = books.firstOrNull { it.id == id }
}

/** O que o usuário informou no diálogo de progresso. */
data class ProgressInput(
    val page: Int,
    val minutes: Int,
    /** Preenchida quando o progresso veio em porcentagem. */
    val exactPercent: Double?,
    val byPercent: Boolean,
    /** false = páginas já lidas antes (não entram nas estatísticas de hoje). */
    val countToday: Boolean = true,
)

/** Rascunho usado na tela de cadastro (vindo da busca online ou manual). */
data class BookDraft(
    val title: String = "",
    val author: String = "",
    val totalPages: Int = 0,
    val coverUrl: String? = null,
    val genre: String = "",
    val publisher: String = "",
    /** Ano original da obra. */
    val year: String = "",
    val isbn: String = "",
    val editionYear: String = "",
)

sealed interface Celebration {
    data class AchievementUnlocked(val id: String) : Celebration
    data class BookFinished(val bookId: String) : Celebration
    data class StreakSaved(val days: Int, val streak: Int) : Celebration
}

// ---------- Mídias relacionadas (v3) ----------
@Serializable
enum class MediaType { MOVIE, SERIES, MINISERIES, ANIME, ANIMATION, GAME, PLAY, AUDIO, COMIC, OTHER }

val MediaType.label: String
    get() = when (this) {
        MediaType.MOVIE -> tr("Filme")
        MediaType.SERIES -> tr("Série")
        MediaType.MINISERIES -> tr("Minissérie")
        MediaType.ANIME -> tr("Anime")
        MediaType.ANIMATION -> tr("Animação")
        MediaType.GAME -> tr("Jogo")
        MediaType.PLAY -> tr("Teatro/Musical")
        MediaType.AUDIO -> tr("Podcast/Rádio")
        MediaType.COMIC -> tr("HQ/Mangá")
        MediaType.OTHER -> tr("Outro")
    }

/** Verbo para "já assisti / joguei / li / ouvi". */
val MediaType.doneLabel: String
    get() = when (this) {
        MediaType.GAME -> tr("Já joguei")
        MediaType.AUDIO -> tr("Já ouvi")
        MediaType.COMIC -> tr("Já li")
        else -> tr("Já assisti")
    }

@Serializable
enum class MediaRelation { ADAPTATION, INSPIRED, SEQUEL, DOCUMENTARY, OTHER }

val MediaRelation.label: String
    get() = when (this) {
        MediaRelation.ADAPTATION -> tr("Adaptação")
        MediaRelation.INSPIRED -> tr("Inspirado no livro")
        MediaRelation.SEQUEL -> tr("Continuação/derivado")
        MediaRelation.DOCUMENTARY -> tr("Documentário/making of")
        MediaRelation.OTHER -> tr("Relacionado")
    }

@Serializable
data class RelatedMedia(
    val id: String,
    val type: MediaType = MediaType.MOVIE,
    val relation: MediaRelation = MediaRelation.ADAPTATION,
    val title: String,
    val year: String = "",
    /** Diretor, criador, estúdio ou desenvolvedora. */
    val creator: String = "",
    /** Onde assistir/jogar (streaming, plataforma). */
    val whereToWatch: String = "",
    /** Duração, nº de temporadas/episódios, etc. */
    val details: String = "",
    val coverUrl: String? = null,
    val link: String = "",
    /** Curiosidades e anotações livres. */
    val notes: String = "",
    val done: Boolean = false,
    val rating: Int = 0,
    val addedAt: Long = 0L,
)

// ---------- Planos de leitura (v3) ----------
@Serializable
enum class PlanType { PAGES_PER_DAY, FINISH_BY }

@Serializable
data class ReadingPlan(
    val type: PlanType,
    /** Meta diária (PAGES_PER_DAY). */
    val pagesPerDay: Int = 0,
    /** Prazo (FINISH_BY) ou término previsto na criação (PAGES_PER_DAY), em epochDay. */
    val targetDay: Long,
    val startDay: Long,
    /** Página em que o livro estava no início do plano. */
    val startPage: Int,
    /** Dias de folga (DayOfWeek.value: 1 = segunda … 7 = domingo). */
    val restDays: List<Int> = emptyList(),
    val createdAt: Long,
)

@Serializable
data class PlanResult(
    val bookId: String,
    val type: PlanType,
    val startDay: Long,
    val targetDay: Long,
    val finishedDay: Long,
    val onTime: Boolean,
    /** Dias de folga em relação ao prazo (negativo = atraso). */
    val daysEarly: Int,
    val keptDays: Int,
    val totalDays: Int,
    val bestStreak: Int,
    val finishedAt: Long,
)

/** Ano da edição como número. */
val Book.editionYearInt: Int? get() = editionYear.filter { it.isDigit() }.take(4).toIntOrNull()?.takeIf { it in 1..2999 }

/** Gêneros do livro: a lista nova ou, em livros antigos, o texto separado por vírgula/barra. */
val Book.allGenres: List<String>
    get() = (if (genres.isNotEmpty()) genres else genre.split(',', ';', '/'))
        .map { StatsEngine.normalizeGenre(it) }.filter { it.isNotBlank() }.distinct()

/** Autores do livro (separa "A, B", "A & B" e "A; B"). */
val Book.authorList: List<String>
    get() = author.split(',', ';', '&').map { it.trim() }.filter { it.isNotBlank() }

/** Ano de publicação como número (null se não informado). */
val Book.yearInt: Int? get() = year.filter { it.isDigit() }.take(4).toIntOrNull()?.takeIf { it in 1..2999 }

/** Século da publicação (ex.: 1899 -> 19). */
val Book.century: Int? get() = yearInt?.let { (it - 1) / 100 + 1 }

/** Páginas efetivamente lidas deste livro (lido = todas; em leitura/abandonado = até onde parou). */
val Book.pagesRead: Int
    get() = when {
        finishDates.isNotEmpty() || status == ReadingStatus.READ -> totalPages
        else -> currentPage.coerceIn(0, totalPages.coerceAtLeast(0))
    }

fun normalizeAuthor(a: String): String = a.trim().lowercase(java.util.Locale.ROOT).replace(Regex("\\s+"), " ")

fun romanCentury(c: Int): String {
    val pairs = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var n = c
    val sb = StringBuilder()
    if (n >= 20) { sb.append("XX"); n -= 20 }
    for ((v, r) in pairs) while (n >= v) { sb.append(r); n -= v }
    return sb.toString()
}
