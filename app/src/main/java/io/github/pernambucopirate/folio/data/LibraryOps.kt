package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.I18n
import io.github.pernambucopirate.folio.i18n.tr

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Operações puras sobre os dados (fáceis de testar, sem Android). */
object LibraryOps {

    fun newId(): String = UUID.randomUUID().toString()

    /** Página aproximada para uma porcentagem. Abaixo de 100% nunca dá a última página. */
    fun pageForPercent(percent: Double, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        val p = percent.coerceIn(0.0, 100.0)
        if (p >= 100.0) return totalPages
        return (p * totalPages / 100.0).roundToInt().coerceIn(0, totalPages - 1)
    }

    fun setTrackByPercent(d: LibraryData, bookId: String, value: Boolean): LibraryData {
        val b = d.book(bookId) ?: return d
        if (b.trackByPercent == value) return d
        return mapBook(d, bookId) { it.copy(trackByPercent = value) }
    }

    fun epochDayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun upsertBook(d: LibraryData, book: Book): LibraryData {
        val fixed = book.copy(currentPage = book.currentPage.coerceIn(0, book.totalPages.coerceAtLeast(0)))
        val exists = d.books.any { it.id == fixed.id }
        val books = if (exists) d.books.map { if (it.id == fixed.id) fixed else it } else d.books + fixed
        return d.copy(books = books)
    }

    fun deleteBook(d: LibraryData, bookId: String): LibraryData = d.copy(
        books = d.books.filterNot { it.id == bookId },
        sessions = d.sessions.filterNot { it.bookId == bookId },
        quotes = d.quotes.filterNot { it.bookId == bookId },
        activeSession = d.activeSession?.takeIf { it.bookId != bookId },
    )

    // ---------- Trechos ----------
    fun upsertQuote(d: LibraryData, q: Quote): LibraryData {
        val clean = q.copy(text = q.text.trim(), note = q.note.trim())
        if (clean.text.isEmpty()) return d
        return if (d.quotes.any { it.id == clean.id }) d.copy(quotes = d.quotes.map { if (it.id == clean.id) clean else it })
        else d.copy(quotes = d.quotes + clean)
    }

    fun deleteQuote(d: LibraryData, id: String): LibraryData = d.copy(quotes = d.quotes.filterNot { it.id == id })

    fun toggleQuoteFavorite(d: LibraryData, id: String): LibraryData =
        d.copy(quotes = d.quotes.map { if (it.id == id) it.copy(favorite = !it.favorite) else it })

    // ---------- KOReader ----------
    /**
     * Aplica a porcentagem lida no KOReader (0–100). Só avança: nunca volta o progresso.
     * A leitura entra nas estatísticas no dia em que aconteceu no Kindle.
     */
    fun applyRemotePercent(d: LibraryData, bookId: String, percent: Double, remoteAt: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): LibraryData {
        val book = d.book(bookId) ?: return d
        if (book.totalPages <= 0 || remoteAt <= book.koreaderSyncedAt) return d
        val pct = percent.coerceIn(0.0, 100.0)
        val current = book.exactPercent ?: (book.currentPage * 100.0 / book.totalPages)
        val when_ = minOf(remoteAt, now)
        val updated = if (pct > current + 0.05 || (pct >= 99.95 && book.status != ReadingStatus.READ)) {
            val page = if (pct >= 99.95) book.totalPages else pageForPercent(pct, book.totalPages)
            val p = updateProgress(d, bookId, page, 0, when_, zone, exactPercent = if (pct >= 99.95) null else pct)
            setTrackByPercent(p, bookId, true)
        } else d
        return mapBook(updated, bookId) { it.copy(koreaderSyncedAt = remoteAt) }
    }

    // ---------- Gêneros e autores ----------
    fun addCustomGenre(d: LibraryData, name: String): LibraryData {
        val g = StatsEngine.normalizeGenre(name)
        if (g.isBlank() || d.customGenres.any { it.equals(g, true) }) return d
        return d.copy(customGenres = d.customGenres + g)
    }

    /** Renomeia (ou junta) um gênero em todos os livros. */
    fun renameGenre(d: LibraryData, from: String, to: String): LibraryData {
        val f = StatsEngine.normalizeGenre(from)
        val t = StatsEngine.normalizeGenre(to)
        if (f.isBlank() || t.isBlank() || f == t) return d
        val books = d.books.map { b ->
            val gs = b.allGenres
            if (f !in gs) b else {
                val n = gs.map { if (it == f) t else it }.distinct()
                b.copy(genres = n, genre = n.joinToString(", "))
            }
        }
        val icon = d.genreIcons[f]
        return d.copy(
            books = books,
            customGenres = if (d.customGenres.none { it.equals(f, true) }) d.customGenres
                else (d.customGenres.filterNot { it.equals(f, true) } + t).distinctBy { it.lowercase() },
            genreIcons = (d.genreIcons - f).let { if (icon != null && t !in it) it + (t to icon) else it },
        )
    }

    /** Apaga o gênero da lista personalizada e de todos os livros. */
    fun deleteGenre(d: LibraryData, name: String): LibraryData {
        val g = StatsEngine.normalizeGenre(name)
        val books = d.books.map { b ->
            val gs = b.allGenres
            if (g !in gs) b else (gs - g).let { n -> b.copy(genres = n, genre = n.joinToString(", ")) }
        }
        return d.copy(books = books, customGenres = d.customGenres.filterNot { it.equals(g, true) }, genreIcons = d.genreIcons - g)
    }

    fun setGenreIcon(d: LibraryData, genre: String, icon: String?): LibraryData {
        val g = StatsEngine.normalizeGenre(genre)
        return d.copy(genreIcons = if (icon == null) d.genreIcons - g else d.genreIcons + (g to icon))
    }

    fun setAuthorPhoto(d: LibraryData, author: String, photo: String?): LibraryData {
        val a = normalizeAuthor(author)
        return d.copy(authorPhotos = if (photo.isNullOrBlank()) d.authorPhotos - a else d.authorPhotos + (a to photo))
    }

    /** Botões do widget: soma páginas, ou pontos percentuais em livros acompanhados pela %. */
    fun quickAdd(d: LibraryData, bookId: String, amount: Int, now: Long, zone: ZoneId = ZoneId.systemDefault()): LibraryData {
        val b = d.book(bookId) ?: return d
        if (b.totalPages <= 0) return d
        return if (b.trackByPercent) {
            val pct = ((b.exactPercent ?: (b.currentPage * 100.0 / b.totalPages)) + amount).coerceAtMost(100.0)
            val page = if (pct >= 100.0) b.totalPages else pageForPercent(pct, b.totalPages)
            updateProgress(d, bookId, page, 0, now, zone, exactPercent = if (pct >= 100.0) null else pct)
        } else {
            updateProgress(d, bookId, (b.currentPage + amount).coerceAtMost(b.totalPages), 0, now, zone)
        }
    }

    /** Livro "atual": o em leitura com atividade mais recente. */
    fun currentBook(d: LibraryData): Book? {
        val last = d.sessions.groupBy { it.bookId }.mapValues { (_, l) -> l.maxOf { it.timestamp } }
        return d.books.filter { it.status == ReadingStatus.READING }
            .maxByOrNull { last[it.id] ?: it.startedAt ?: it.addedAt }
    }

    /** Junta livros importados (Goodreads) sem duplicar o que já está na estante. */
    fun importBooks(d: LibraryData, incoming: List<Book>): Pair<LibraryData, Int> {
        fun key(b: Book) = (b.title.trim().lowercase() + "|" + b.author.trim().lowercase())
        val keys = d.books.map { key(it) }.toMutableSet()
        val isbns = d.books.map { it.isbn.filter { c -> c.isLetterOrDigit() } }.filter { it.isNotEmpty() }.toMutableSet()
        val added = mutableListOf<Book>()
        for (b in incoming) {
            val isbn = b.isbn.filter { it.isLetterOrDigit() }
            if (key(b) in keys || (isbn.isNotEmpty() && isbn in isbns)) continue
            keys += key(b)
            if (isbn.isNotEmpty()) isbns += isbn
            added += b
        }
        return d.copy(books = d.books + added) to added.size
    }

    /**
     * Atualiza a página atual. Avanços geram registro de leitura (somam nas estatísticas);
     * correções para trás descontam dos registros mais recentes do livro.
     */
    fun updateProgress(
        d: LibraryData,
        bookId: String,
        newPage: Int,
        minutes: Int,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        focus: FocusMode = FocusMode.NONE,
        focusCompleted: Boolean = false,
        distractions: Int = 0,
        exactPercent: Double? = null,
        /** false = páginas já lidas antes (avança a página sem registrar leitura hoje). */
        countPages: Boolean = true,
    ): LibraryData {
        val book = d.book(bookId) ?: return d
        val target = newPage.coerceIn(0, book.totalPages)
        val today = epochDayOf(now, zone)
        var sessions = d.sessions
        fun session(from: Int, to: Int) = ReadingSession(
            newId(), bookId, today, now, from, to, minutes.coerceAtLeast(0), focus, focusCompleted, distractions,
        )

        when {
            target > book.currentPage && !countPages -> {
                if (minutes > 0) sessions = sessions + session(target, target)
            }
            target > book.currentPage -> {
                val last = sessions.lastOrNull { it.bookId == bookId }
                val canMerge = minutes == 0 && last != null && last.epochDay == today &&
                    last.minutes == 0 && last.toPage == book.currentPage
                sessions = if (canMerge) {
                    sessions.map { if (it.id == last!!.id) it.copy(toPage = target, timestamp = now) else it }
                } else {
                    sessions + session(book.currentPage, target)
                }
            }
            target < book.currentPage -> {
                sessions = shrinkSessions(sessions, bookId, book.currentPage - target)
                if (minutes > 0) sessions = sessions + session(target, target)
            }
            minutes > 0 -> {
                sessions = sessions + session(target, target)
            }
        }

        var status = book.status
        var startedAt = book.startedAt
        var finishDates = book.finishDates

        if (target > 0 && (status == ReadingStatus.WANT_TO_READ || status == ReadingStatus.ABANDONED)) {
            status = ReadingStatus.READING
            if (startedAt == null && !book.startUnknown) startedAt = now
        }
        if (book.totalPages > 0 && target >= book.totalPages && status != ReadingStatus.READ) {
            status = ReadingStatus.READ
            if (startedAt == null && !book.startUnknown) startedAt = now
            finishDates = finishDates + now
        } else if (status == ReadingStatus.READ && target < book.totalPages) {
            // Corrigiu um livro que estava concluído: desfaz a conclusão.
            status = ReadingStatus.READING
            finishDates = finishDates.dropLast(1)
        }

        val keptPercent = exactPercent?.takeIf { status != ReadingStatus.READ && target < book.totalPages }?.coerceIn(0.0, 99.9)
        var updated = book.copy(
            currentPage = target, status = status, startedAt = startedAt, finishDates = finishDates,
            exactPercent = keptPercent,
        )
        var results = d.planResults
        if (status == ReadingStatus.READ && book.status != ReadingStatus.READ && updated.plan != null) {
            Plans.close(updated, sessions, today, now)?.let { results = results + it }
            updated = updated.copy(plan = null)
        }
        return d.copy(books = d.books.map { if (it.id == bookId) updated else it }, sessions = sessions, planResults = results)
    }

    /** Sugere marcar "já tinha lido" na 1ª atualização de um livro sem data de início ou começado antes de hoje. */
    fun suggestBaseline(d: LibraryData, book: Book, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (d.sessions.any { it.bookId == book.id }) return false
        if (book.startUnknown) return true
        val s = book.startedAt ?: return false
        return epochDayOf(s, zone) < epochDayOf(now, zone)
    }

    /** Tira um registro das estatísticas sem mudar a página atual do livro. */
    fun discountSession(d: LibraryData, sessionId: String): LibraryData =
        d.copy(sessions = d.sessions.filterNot { it.id == sessionId })

    /** Define a data de início (null + unknown = "Sem data de início"). */
    fun setStartDate(d: LibraryData, bookId: String, startedAt: Long?, unknown: Boolean): LibraryData =
        mapBook(d, bookId) { it.copy(startedAt = if (unknown) null else startedAt, startUnknown = unknown) }

    // ---------- Planos de leitura ----------
    fun setPlan(d: LibraryData, bookId: String, plan: ReadingPlan?): LibraryData = mapBook(d, bookId) { it.copy(plan = plan) }

    // ---------- Mídias relacionadas ----------
    fun upsertMedia(d: LibraryData, bookId: String, m: RelatedMedia): LibraryData = mapBook(d, bookId) { b ->
        val clean = m.copy(title = m.title.trim(), notes = m.notes.trim(), link = m.link.trim())
        if (clean.title.isEmpty()) b
        else if (b.relatedMedia.any { it.id == clean.id }) b.copy(relatedMedia = b.relatedMedia.map { if (it.id == clean.id) clean else it })
        else b.copy(relatedMedia = b.relatedMedia + clean)
    }

    fun deleteMedia(d: LibraryData, bookId: String, mediaId: String): LibraryData =
        mapBook(d, bookId) { b -> b.copy(relatedMedia = b.relatedMedia.filterNot { it.id == mediaId }) }

    fun toggleMediaDone(d: LibraryData, bookId: String, mediaId: String): LibraryData =
        mapBook(d, bookId) { b -> b.copy(relatedMedia = b.relatedMedia.map { if (it.id == mediaId) it.copy(done = !it.done) else it }) }

    internal fun shrinkSessions(sessions: List<ReadingSession>, bookId: String, amount: Int): List<ReadingSession> {
        var remaining = amount
        val result = sessions.toMutableList()
        for (i in result.indices.reversed()) {
            if (remaining <= 0) break
            val s = result[i]
            if (s.bookId != bookId) continue
            val cut = minOf(remaining, s.pages)
            if (cut <= 0) continue
            remaining -= cut
            result[i] = s.copy(toPage = s.toPage - cut)
        }
        return result.filterNot { it.bookId == bookId && it.pages == 0 && it.minutes == 0 }
    }

    fun setStatus(d: LibraryData, bookId: String, status: ReadingStatus, now: Long): LibraryData {
        val book = d.book(bookId) ?: return d
        if (book.status == status) return d
        val updated = when (status) {
            ReadingStatus.READING -> when (book.status) {
                // "Reler": recomeça do zero mantendo o histórico de conclusões
                ReadingStatus.READ -> book.copy(status = status, currentPage = 0, startedAt = now, startUnknown = false, exactPercent = null, plan = null)
                else -> book.copy(status = status, startedAt = book.startedAt ?: if (book.startUnknown) null else now)
            }
            ReadingStatus.READ -> book.copy(
                status = status,
                currentPage = book.totalPages,
                exactPercent = null,
                startedAt = book.startedAt ?: if (book.startUnknown) null else now,
                finishDates = book.finishDates + now,
                plan = null,
            )
            ReadingStatus.WANT_TO_READ -> book.copy(
                status = status,
                currentPage = 0,
                exactPercent = null,
                startedAt = null,
                startUnknown = false,
                plan = null,
                finishDates = if (book.status == ReadingStatus.READ) book.finishDates.dropLast(1) else book.finishDates,
            )
            ReadingStatus.ABANDONED -> book.copy(
                status = status,
                plan = null,
                finishDates = if (book.status == ReadingStatus.READ) book.finishDates.dropLast(1) else book.finishDates,
            )
        }
        val active = if (status == ReadingStatus.READ || status == ReadingStatus.WANT_TO_READ) {
            d.activeSession?.takeIf { it.bookId != bookId }
        } else d.activeSession
        val today = epochDayOf(now)
        val closed = if (status == ReadingStatus.READ && book.plan != null) Plans.close(book, d.sessions, today, now) else null
        return d.copy(
            books = d.books.map { if (it.id == bookId) updated else it },
            activeSession = active,
            planResults = if (closed != null) d.planResults + closed else d.planResults,
        )
    }

    fun setRating(d: LibraryData, bookId: String, rating: Int) =
        mapBook(d, bookId) { it.copy(rating = rating.coerceIn(0, 5)) }

    fun toggleFavorite(d: LibraryData, bookId: String) =
        mapBook(d, bookId) { it.copy(favorite = !it.favorite) }

    fun setReview(d: LibraryData, bookId: String, review: String) =
        mapBook(d, bookId) { it.copy(review = review) }

    /** Remove um registro; se for o último do livro, volta a página para antes dele. */
    fun deleteSession(d: LibraryData, sessionId: String): LibraryData {
        val s = d.sessions.firstOrNull { it.id == sessionId } ?: return d
        val lastOfBook = d.sessions.lastOrNull { it.bookId == s.bookId }
        val book = d.book(s.bookId)
        var books = d.books
        if (book != null && lastOfBook?.id == s.id && book.currentPage == s.toPage && s.pages > 0) {
            books = books.map {
                if (it.id != book.id) it else {
                    if (it.status == ReadingStatus.READ) {
                        it.copy(currentPage = s.fromPage, status = ReadingStatus.READING, finishDates = it.finishDates.dropLast(1), exactPercent = null)
                    } else it.copy(currentPage = s.fromPage, exactPercent = null)
                }
            }
        }
        return d.copy(books = books, sessions = d.sessions.filterNot { it.id == sessionId })
    }

    // ---------- Sessão cronometrada ----------

    fun startTimer(
        d: LibraryData,
        bookId: String,
        now: Long,
        focus: FocusMode = FocusMode.NONE,
        targetMs: Long = 0L,
    ): LibraryData {
        val book = d.book(bookId) ?: return d
        var data = d
        if (book.status == ReadingStatus.WANT_TO_READ || book.status == ReadingStatus.ABANDONED) {
            data = setStatus(data, bookId, ReadingStatus.READING, now)
        }
        val current = data.book(bookId)?.currentPage ?: 0
        return data.copy(
            activeSession = ActiveSession(
                bookId, current, now, 0L, now,
                focus = focus,
                targetMs = if (focus == FocusMode.NONE) 0L else targetMs.coerceAtLeast(60_000L),
            )
        )
    }

    fun pauseTimer(d: LibraryData, now: Long): LibraryData {
        val a = d.activeSession ?: return d
        if (a.paused || !Focus.canPause(a)) return d
        return d.copy(activeSession = a.copy(accumulatedMs = a.elapsedMs(now), runningSince = null))
    }

    fun resumeTimer(d: LibraryData, now: Long): LibraryData {
        val a = d.activeSession ?: return d
        if (!a.paused) return d
        return d.copy(activeSession = a.copy(runningSince = now, leftAt = null, awayMs = a.awayNow(now)))
    }

    fun finishTimer(
        d: LibraryData,
        endPage: Int,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        exactPercent: Double? = null,
    ): LibraryData {
        val a = d.activeSession ?: return d
        val minutes = ceil(a.elapsedMs(now) / 60_000.0).toInt().coerceAtLeast(1)
        val completed = a.focus != FocusMode.NONE && !a.broken && Focus.timeUp(a, now)
        val updated = updateProgress(
            d, a.bookId, endPage, minutes, now, zone,
            focus = a.focus, focusCompleted = completed, distractions = a.distractions,
            exactPercent = exactPercent,
        )
        return updated.copy(activeSession = null)
    }

    /** Modo leve: o usuário saiu do app (tela ligada). Pausa o tempo e conta a saída. */
    fun appLeft(d: LibraryData, now: Long): LibraryData {
        val a = d.activeSession ?: return d
        if (a.focus != FocusMode.LIGHT || a.broken || a.leftAt != null || a.paused || Focus.timeUp(a, now)) return d
        return d.copy(
            activeSession = a.copy(
                accumulatedMs = a.elapsedMs(now), runningSince = null,
                leftAt = now, distractions = a.distractions + 1,
            )
        )
    }

    /** Voltou ao app: soma o tempo fora e retoma a contagem. */
    fun appReturned(d: LibraryData, now: Long): LibraryData {
        val a = d.activeSession ?: return d
        val left = a.leftAt ?: return d
        return d.copy(activeSession = a.copy(leftAt = null, awayMs = a.awayMs + (now - left).coerceAtLeast(0), runningSince = now))
    }

    /** Modo pesado: um app bloqueado tentou abrir. */
    fun registerBlocked(d: LibraryData): LibraryData {
        val a = d.activeSession ?: return d
        if (a.focus != FocusMode.HEAVY) return d
        return d.copy(activeSession = a.copy(distractions = a.distractions + 1))
    }

    /** Saída de emergência: libera o celular; a sessão continua como cronômetro livre. */
    fun emergencyExit(d: LibraryData, now: Long): LibraryData {
        val a = d.activeSession ?: return d
        if (a.focus == FocusMode.NONE) return d
        val resumed = if (a.paused) a.copy(runningSince = now, leftAt = null, awayMs = a.awayNow(now)) else a
        return d.copy(activeSession = resumed.copy(broken = true))
    }

    fun cancelTimer(d: LibraryData): LibraryData = d.copy(activeSession = null)

    private inline fun mapBook(d: LibraryData, bookId: String, f: (Book) -> Book): LibraryData =
        d.copy(books = d.books.map { if (it.id == bookId) f(it) else it })

    fun todayEpochDay(zone: ZoneId = ZoneId.systemDefault()): Long = LocalDate.now(zone).toEpochDay()
}

/** Regras do modo foco (puras). */
object Focus {
    fun timeUp(a: ActiveSession, now: Long): Boolean =
        a.focus != FocusMode.NONE && a.targetMs > 0 && a.elapsedMs(now) >= a.targetMs

    fun remainingMs(a: ActiveSession, now: Long): Long = (a.targetMs - a.elapsedMs(now)).coerceAtLeast(0L)

    /** O bloqueio pesado está valendo agora? */
    fun isBlocking(a: ActiveSession?, now: Long): Boolean =
        a != null && a.focus == FocusMode.HEAVY && !a.broken && !timeUp(a, now)

    /** No pesado não dá para pausar (seria uma brecha) até o tempo acabar ou usar a emergência. */
    fun canPause(a: ActiveSession): Boolean = a.focus != FocusMode.HEAVY || a.broken

    fun isFocus(a: ActiveSession?): Boolean = a != null && a.focus != FocusMode.NONE

    val EMERGENCY_PHRASE: String get() = tr("quero parar de ler agora")

    fun phraseMatches(input: String): Boolean =
        input.trim().lowercase(I18n.locale).replace(Regex("\\s+"), " ") == EMERGENCY_PHRASE.lowercase(I18n.locale)
}
