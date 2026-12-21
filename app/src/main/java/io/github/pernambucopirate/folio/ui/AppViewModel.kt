@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.pernambucopirate.folio.FolioApp
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.focus.FocusBridge
import io.github.pernambucopirate.folio.focus.FocusSystem
import io.github.pernambucopirate.folio.focus.SoundService
import io.github.pernambucopirate.folio.media.Media
import io.github.pernambucopirate.folio.reminder.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FolioApp
    private val repo = app.repository

    val data: StateFlow<LibraryData> = repo.data
    val celebrations: StateFlow<List<Celebration>> = repo.celebrations

    // ---------- Busca online ----------
    var searchQuery by mutableStateOf("")
    var searchResults by mutableStateOf<List<SearchResult>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set
    var searched by mutableStateOf(false)
        private set
    private var searchJob: Job? = null

    /** Rascunho para a tela de cadastro (preenchido pela busca). */
    var draft by mutableStateOf<BookDraft?>(null)

    fun search() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            searching = true
            searchError = null
            try {
                searchResults = BookSearch.search(q)
                searched = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchResults = emptyList()
                searchError = tr("Não foi possível buscar agora. Verifique a internet ou cadastre manualmente.")
            } finally {
                searching = false
            }
        }
    }

    fun resetSearch() {
        searchJob?.cancel()
        searchQuery = ""
        searchResults = emptyList()
        searchError = null
        searched = false
        searching = false
    }

    private fun now() = System.currentTimeMillis()

    // ---------- Livros ----------
    fun saveBook(book: Book, previousCover: String?) {
        repo.mutate { LibraryOps.upsertBook(it, book) }
        if (previousCover != null && previousCover != book.coverUrl) CoverStore.deleteIfLocal(app, previousCover)
    }

    fun deleteBook(bookId: String) {
        val book = data.value.book(bookId)
        repo.mutate { LibraryOps.deleteBook(it, bookId) }
        CoverStore.deleteIfLocal(app, book?.coverUrl)
        book?.relatedMedia?.forEach { CoverStore.deleteIfLocal(app, it.coverUrl) }
    }

    fun updateProgress(bookId: String, page: Int, minutes: Int = 0) =
        repo.mutate { LibraryOps.updateProgress(it, bookId, page, minutes, now()) }

    fun setStatus(bookId: String, status: ReadingStatus) =
        repo.mutate { LibraryOps.setStatus(it, bookId, status, now()) }

    fun setRating(bookId: String, rating: Int) = repo.mutate { LibraryOps.setRating(it, bookId, rating) }
    fun toggleFavorite(bookId: String) = repo.mutate { LibraryOps.toggleFavorite(it, bookId) }
    fun setReview(bookId: String, review: String) = repo.mutate { LibraryOps.setReview(it, bookId, review) }
    fun deleteSession(sessionId: String) = repo.mutate { LibraryOps.deleteSession(it, sessionId) }

    // ---------- Cronômetro ----------
    fun startTimer(bookId: String) = repo.mutate { LibraryOps.startTimer(it, bookId, now()) }
    fun pauseTimer() = repo.mutate { LibraryOps.pauseTimer(it, now()) }
    fun resumeTimer() = repo.mutate { LibraryOps.resumeTimer(it, now()) }
    fun finishTimer(input: ProgressInput) {
        val a = data.value.activeSession
        val blocked = if (a?.focus == FocusMode.HEAVY) FocusBridge.readBlocked(app, a.startedAt) else 0
        finishTimerWithCount(input, blocked)
    }

    /** Quantos apps o bloqueador barrou nesta sessão (lido do processo do bloqueio). */
    fun blockedCount(sessionId: Long): Int = FocusBridge.readBlocked(app, sessionId)

    private fun finishTimerWithCount(input: ProgressInput, blocked: Int) = repo.mutate { start ->
        val d = start.activeSession?.let { s -> start.copy(activeSession = s.copy(distractions = maxOf(s.distractions, blocked))) } ?: start
        val bookId = d.activeSession?.bookId
        val done = LibraryOps.finishTimer(d, input.page, now(), exactPercent = input.exactPercent)
        if (bookId == null) done else LibraryOps.setTrackByPercent(done, bookId, input.byPercent)
    }

    /** Salva o que veio do diálogo de progresso (página ou % do Kindle). */
    fun saveProgress(bookId: String, input: ProgressInput) = repo.mutate { d ->
        val updated = LibraryOps.updateProgress(
            d, bookId, input.page, input.minutes, now(), exactPercent = input.exactPercent, countPages = input.countToday,
        )
        LibraryOps.setTrackByPercent(updated, bookId, input.byPercent)
    }
    fun cancelTimer() = repo.mutate { LibraryOps.cancelTimer(it) }

    // ---------- Modo foco ----------
    fun startFocus(bookId: String, mode: FocusMode, minutes: Int) {
        repo.mutate {
            val started = LibraryOps.startTimer(it, bookId, now(), mode, minutes * 60_000L)
            started.copy(settings = started.settings.copy(focusMode = mode, focusMinutes = minutes))
        }
        SoundService.sync(app, data.value)
    }

    // ---------- Som ambiente ----------
    fun setAmbient(sound: AmbientSound) {
        repo.mutate(celebrate = false) { it.copy(settings = it.settings.copy(ambientSound = sound)) }
        SoundService.sync(app, data.value)
    }

    fun setAmbientVolume(v: Float) {
        repo.mutate(celebrate = false) { it.copy(settings = it.settings.copy(ambientVolume = v.coerceIn(0f, 1f))) }
    }

    /** Ao abrir o app: retoma o som de uma sessão em andamento. */
    fun resumeSound() = SoundService.sync(app, data.value)

    // ---------- Congelamento de sequência ----------
    fun reconcileStreak() {
        var saved = 0
        repo.mutate(celebrate = false) { d ->
            val r = StreakOps.reconcile(d, LocalDate.now().toEpochDay())
            saved = r.savedDays
            r.data
        }
        if (saved > 0) repo.pushCelebration(Celebration.StreakSaved(saved, StatsEngine(data.value).currentStreak))
    }

    // ---------- Trechos ----------
    fun saveQuote(q: Quote) = repo.mutate { LibraryOps.upsertQuote(it, q) }
    fun deleteQuote(id: String) = repo.mutate { LibraryOps.deleteQuote(it, id) }
    fun toggleQuoteFavorite(id: String) = repo.mutate { LibraryOps.toggleQuoteFavorite(it, id) }

    fun recognizeText(uri: Uri, onResult: (String) -> Unit, onError: (String) -> Unit) =
        Media.recognizeText(app, uri, onResult, onError)

    // ---------- Goodreads / StoryGraph ----------
    fun importBookList(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            }
            if (text == null) {
                onDone(tr("Não foi possível ler o arquivo."))
                return@launch
            }
            val parsed = withContext(Dispatchers.Default) { runCatching { BookImport.parse(text, now()) }.getOrNull() }
            if (parsed == null || parsed.books.isEmpty()) {
                onDone(tr("Não encontrei livros nesse arquivo. Use o CSV exportado pelo Goodreads ou pelo StoryGraph."))
                return@launch
            }
            var added = 0
            repo.mutate(celebrate = false) { d ->
                val (merged, n) = LibraryOps.importBooks(d, parsed.books)
                added = n
                merged
            }
            val skipped = parsed.books.size - added
            onDone(tr("{0}: {1} livro(s) importado(s)", parsed.source, added) + if (skipped > 0) tr(" · {0} já estavam na estante", skipped) else "")
        }
    }

    // ---------- KOReader Sync ----------
    var kosyncBusy by mutableStateOf(false)
        private set

    fun kosyncConnect(server: String, user: String, password: String, create: Boolean, onDone: (Boolean, String) -> Unit) {
        val key = KoSync.md5(password)
        val url = server.trim().ifEmpty { "https://sync.koreader.rocks" }
        kosyncBusy = true
        viewModelScope.launch {
            try {
                if (create) KoSync.register(url, user.trim(), key)
                KoSync.login(url, user.trim(), key)
                updateSettings { it.copy(kosyncUrl = url, kosyncUser = user.trim(), kosyncKey = key) }
                onDone(true, if (create) tr("Conta criada e conectada!") else tr("Conectado ao KOReader Sync!"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone(false, e.message ?: tr("Não foi possível conectar. Verifique o endereço do servidor."))
            } finally {
                kosyncBusy = false
            }
        }
    }

    fun kosyncDisconnect() = updateSettings { it.copy(kosyncUser = "", kosyncKey = "") }

    fun syncKoreader(onDone: ((String) -> Unit)? = null) {
        val s = data.value.settings
        if (kosyncBusy) return
        if (s.kosyncUser.isBlank() || s.kosyncKey.isBlank()) {
            onDone?.invoke(tr("Entre na sua conta do KOReader Sync em Ajustes."))
            return
        }
        val linked = data.value.books.filter { it.koreaderFile.isNotBlank() && it.totalPages > 0 }
        if (linked.isEmpty()) {
            onDone?.invoke(tr("Nenhum livro ligado ao KOReader. Edite o livro e informe o nome do arquivo."))
            return
        }
        kosyncBusy = true
        viewModelScope.launch {
            var updated = 0
            var error: String? = null
            for (b in linked) {
                try {
                    val r = KoSync.progress(s.kosyncUrl, s.kosyncUser, s.kosyncKey, b.koreaderFile) ?: continue
                    val before = data.value.book(b.id)
                    repo.mutate { LibraryOps.applyRemotePercent(it, b.id, r.percent, r.timestampMs, now()) }
                    val after = data.value.book(b.id)
                    if (before?.progress != after?.progress || before?.status != after?.status) updated++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: tr("falha na conexão")
                    break
                }
            }
            repo.mutate(celebrate = false) { it.copy(settings = it.settings.copy(kosyncLastAt = now())) }
            kosyncBusy = false
            onDone?.invoke(
                error?.let { tr("KOReader: {0}", it) }
                    ?: if (updated > 0) tr("KOReader: {0} livro(s) atualizado(s)", updated) else tr("KOReader: tudo em dia")
            )
        }
    }

    // ---------- Nextcloud ----------
    var ncBusy by mutableStateOf(false)
        private set
    var ncBackups by mutableStateOf<List<RemoteBackup>?>(null)
        private set

    private val coversDir get() = java.io.File(app.filesDir, "capas")

    fun ncConnect(url: String, user: String, password: String, folder: String, onDone: (Boolean, String) -> Unit) {
        if (ncBusy) return
        ncBusy = true
        viewModelScope.launch {
            try {
                val server = Nextcloud.normalizeServer(url)
                val f = folder.trim().trim('/').ifBlank { "Folio" }
                Nextcloud.testConnection(server, user, password, f)
                updateSettings { it.copy(ncUrl = server, ncUser = user.trim(), ncPassword = password, ncFolder = f) }
                onDone(true, tr("Nextcloud conectado! Os backups vão para a pasta \"{0}\".", f))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone(false, e.message ?: tr("Não foi possível conectar ao Nextcloud."))
            } finally {
                ncBusy = false
            }
        }
    }

    fun ncDisconnect() = updateSettings { it.copy(ncUser = "", ncPassword = "") }

    fun ncBackupNow(onDone: ((String) -> Unit)? = null) {
        val s = data.value.settings
        if (s.ncUser.isBlank() || s.ncPassword.isBlank()) {
            onDone?.invoke(tr("Conecte sua conta do Nextcloud primeiro."))
            return
        }
        if (ncBusy) return
        ncBusy = true
        viewModelScope.launch {
            try {
                val json = repo.exportJson()
                val bytes = withContext(Dispatchers.IO) { Nextcloud.pack(json, coversDir) }
                val name = "folio-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")) + ".zip"
                Nextcloud.upload(s.ncUrl, s.ncUser, s.ncPassword, s.ncFolder, name, bytes)
                // Mantém só os mais recentes
                runCatching {
                    Nextcloud.list(s.ncUrl, s.ncUser, s.ncPassword, s.ncFolder).drop(s.ncKeep.coerceAtLeast(1))
                        .forEach { Nextcloud.delete(s.ncUrl, s.ncUser, s.ncPassword, s.ncFolder, it.name) }
                }
                repo.mutate(celebrate = false) { it.copy(settings = it.settings.copy(ncLastBackupAt = now())) }
                onDone?.invoke(tr("Backup enviado ao Nextcloud ({0} KB).", bytes.size / 1024))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone?.invoke(e.message ?: tr("Falha no backup."))
            } finally {
                ncBusy = false
            }
        }
    }

    fun ncLoadBackups(onError: (String) -> Unit) {
        val s = data.value.settings
        ncBackups = null
        viewModelScope.launch {
            try {
                ncBackups = Nextcloud.list(s.ncUrl, s.ncUser, s.ncPassword, s.ncFolder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ncBackups = emptyList()
                onError(e.message ?: tr("Não foi possível listar os backups."))
            }
        }
    }

    fun ncRestore(name: String, onDone: (String) -> Unit) {
        val s = data.value.settings
        if (ncBusy) return
        ncBusy = true
        viewModelScope.launch {
            try {
                val bytes = Nextcloud.download(s.ncUrl, s.ncUser, s.ncPassword, s.ncFolder, name)
                val json = withContext(Dispatchers.IO) { Nextcloud.unpack(bytes, coversDir) }
                repo.importJson(json, keepConnections = true)
                ReminderScheduler.schedule(app, data.value.settings)
                onDone(tr("Backup de {0} restaurado!", name.removePrefix("folio-").removePrefix(LEGACY_PREFIX).removeSuffix(".zip")))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone(e.message ?: tr("Não foi possível restaurar."))
            } finally {
                ncBusy = false
            }
        }
    }

    /** Backup automático diário ao abrir o app (silencioso). */
    fun ncAutoBackup() {
        val s = data.value.settings
        if (!s.ncAuto || s.ncUser.isBlank() || s.ncPassword.isBlank()) return
        if (now() - s.ncLastBackupAt < 24 * 60 * 60_000L) return
        ncBackupNow(null)
    }

    // ---------- Kindle via SFTP ----------
    var sftpBusy by mutableStateOf(false)
        private set

    fun sftpTestAndSave(host: String, port: Int, user: String, password: String, path: String, onDone: (Boolean, String) -> Unit) {
        if (sftpBusy) return
        sftpBusy = true
        viewModelScope.launch {
            try {
                val n = KindleSftp.test(host, port, user, password, path)
                updateSettings {
                    it.copy(sftpHost = host.trim(), sftpPort = port, sftpUser = user.trim().ifBlank { "root" }, sftpPassword = password, sftpPath = path.trim())
                }
                onDone(true, tr("Kindle conectado! {0} livro(s) com progresso encontrados.", n))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone(false, e.message ?: tr("Não foi possível conectar ao Kindle."))
            } finally {
                sftpBusy = false
            }
        }
    }

    fun sftpForget() = updateSettings { it.copy(sftpHost = "", sftpPassword = "") }

    fun syncKindleSftp(onDone: ((String) -> Unit)? = null) {
        val s = data.value.settings
        if (s.sftpHost.isBlank()) {
            onDone?.invoke(tr("Configure a conexão SFTP com o Kindle em Ajustes."))
            return
        }
        if (sftpBusy) return
        sftpBusy = true
        viewModelScope.launch {
            try {
                val list = KindleSftp.readAll(s.sftpHost, s.sftpPort, s.sftpUser, s.sftpPassword, s.sftpPath)
                var res: KindleMerge.Result? = null
                repo.mutate { d ->
                    val r = KindleMerge.merge(d, list, d.settings.sftpImportNew, now())
                    res = r
                    r.data.copy(settings = r.data.settings.copy(sftpLastAt = now()))
                }
                val r = res
                val parts = buildList {
                    if (r != null && r.updated > 0) add(tr("{0} atualizado(s)", r.updated))
                    if (r != null && r.linked > 0) add(tr("{0} ligado(s) pelo título", r.linked))
                    if (r != null && r.added > 0) add(tr("{0} adicionado(s) à estante", r.added))
                    if (r != null && r.unmatched > 0) add(tr("{0} do Kindle fora da estante", r.unmatched))
                }
                onDone?.invoke("Kindle: " + if (parts.isEmpty()) tr("tudo em dia") else parts.joinToString(" · "))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onDone?.invoke(e.message ?: tr("Não foi possível ler o Kindle."))
            } finally {
                sftpBusy = false
            }
        }
    }

    /** Ao abrir o app: tenta ler o Kindle pela rede (no máximo a cada 10 min, sem avisar se falhar). */
    fun autoSyncKindle() {
        val s = data.value.settings
        if (!s.sftpAuto || s.sftpHost.isBlank()) return
        if (now() - s.sftpLastAt < 10 * 60_000L) return
        syncKindleSftp(null)
    }

    /** Sincroniza sozinho ao abrir o app (no máximo a cada 10 min). */
    fun autoSyncKoreader() {
        val s = data.value.settings
        if (!s.kosyncAuto || s.kosyncKey.isBlank()) return
        if (now() - s.kosyncLastAt < 10 * 60_000L) return
        if (data.value.books.none { it.koreaderFile.isNotBlank() }) return
        syncKoreader(null)
    }

    fun onAppLeft() = repo.mutate(celebrate = false) { LibraryOps.appLeft(it, now()) }
    fun onAppReturned() = repo.mutate(celebrate = false) { LibraryOps.appReturned(it, now()) }
    fun emergencyExit() = repo.mutate(celebrate = false) { LibraryOps.emergencyExit(it, now()) }

    fun toggleAllowedApp(pkg: String) = updateSettings { s ->
        s.copy(allowedApps = if (pkg in s.allowedApps) s.allowedApps - pkg else s.allowedApps + pkg)
    }

    suspend fun loadLaunchableApps() = withContext(Dispatchers.IO) { FocusSystem.launchableApps(app) }

    // ---------- Ajustes ----------
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        repo.mutate { it.copy(settings = transform(it.settings)) }
        ReminderScheduler.schedule(app, data.value.settings)
    }

    fun testReminder() = ReminderScheduler.showNow(app, force = true)

    fun consume(c: Celebration) = repo.consumeCelebration(c)

    suspend fun importCover(uri: Uri): String? = withContext(Dispatchers.IO) { CoverStore.import(app, uri) }

    // ---------- Início, planos e mídias (v3.0) ----------
    fun setStartDate(bookId: String, startedAt: Long?, unknown: Boolean) =
        repo.mutate { LibraryOps.setStartDate(it, bookId, startedAt, unknown) }
    fun discountSession(sessionId: String) = repo.mutate { LibraryOps.discountSession(it, sessionId) }
    fun suggestBaseline(book: Book): Boolean = LibraryOps.suggestBaseline(data.value, book, now())

    fun createPlan(bookId: String, type: PlanType, pagesPerDay: Int, targetDay: Long, rest: List<Int>) = repo.mutate { d ->
        val b = d.book(bookId) ?: return@mutate d
        val today = LibraryOps.epochDayOf(now())
        LibraryOps.setPlan(d, bookId, Plans.create(b, d.sessions, type, pagesPerDay, targetDay, rest, today, now()))
    }
    fun removePlan(bookId: String) = repo.mutate { LibraryOps.setPlan(it, bookId, null) }

    fun saveMedia(bookId: String, m: RelatedMedia, previousCover: String?) {
        repo.mutate { LibraryOps.upsertMedia(it, bookId, m) }
        if (previousCover != null && previousCover != m.coverUrl) CoverStore.deleteIfLocal(app, previousCover)
    }
    fun deleteMedia(bookId: String, m: RelatedMedia) {
        repo.mutate { LibraryOps.deleteMedia(it, bookId, m.id) }
        CoverStore.deleteIfLocal(app, m.coverUrl)
    }
    fun toggleMediaDone(bookId: String, mediaId: String) = repo.mutate { LibraryOps.toggleMediaDone(it, bookId, mediaId) }

    // ---------- Gêneros e autores (v2.0) ----------
    fun addCustomGenre(name: String) = repo.mutate { LibraryOps.addCustomGenre(it, name) }
    fun renameGenre(from: String, to: String) = repo.mutate { LibraryOps.renameGenre(it, from, to) }
    fun deleteGenre(name: String) = repo.mutate { LibraryOps.deleteGenre(it, name) }
    fun setGenreIcon(genre: String, icon: String?) = repo.mutate { LibraryOps.setGenreIcon(it, genre, icon) }

    fun setAuthorPhoto(author: String, uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { CoverStore.import(app, uri) } ?: return@launch
            val old = data.value.authorPhotos[normalizeAuthor(author)]
            repo.mutate { LibraryOps.setAuthorPhoto(it, author, path) }
            CoverStore.deleteIfLocal(app, old)
        }
    }

    fun removeAuthorPhoto(author: String) {
        val old = data.value.authorPhotos[normalizeAuthor(author)]
        repo.mutate { LibraryOps.setAuthorPhoto(it, author, null) }
        CoverStore.deleteIfLocal(app, old)
    }

    // ---------- Backup ----------
    fun exportBackup(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val json = repo.exportJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: throw IOException(tr("sem acesso"))
                }.isSuccess
            }
            onDone(if (ok) tr("Backup salvo com sucesso!") else tr("Não foi possível salvar o backup."))
        }
    }

    fun importBackup(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            }
            if (text == null) {
                onDone(tr("Não foi possível ler o arquivo."))
                return@launch
            }
            val ok = runCatching { repo.importJson(text) }.isSuccess
            if (ok) ReminderScheduler.schedule(app, data.value.settings)
            onDone(if (ok) tr("Backup restaurado!") else tr("Esse arquivo não é um backup válido do Folio."))
        }
    }
}
