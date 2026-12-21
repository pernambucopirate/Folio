package io.github.pernambucopirate.folio.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}

/**
 * Guarda tudo em um único JSON no armazenamento interno do app.
 * As mudanças aparecem na hora (StateFlow) e são gravadas em segundo plano.
 */
class LibraryRepository(private val file: File) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<LibraryData> = _data.asStateFlow()

    private val _celebrations = MutableStateFlow<List<Celebration>>(emptyList())
    val celebrations: StateFlow<List<Celebration>> = _celebrations.asStateFlow()

    private fun load(): LibraryData {
        if (!file.exists()) return LibraryData()
        return try {
            AppJson.decodeFromString(LibraryData.serializer(), file.readText())
        } catch (e: Exception) {
            // Nunca perder dados: guarda uma cópia do arquivo ilegível antes de seguir.
            runCatching { file.copyTo(File(file.parentFile, "folio_unreadable_${System.currentTimeMillis()}.json"), overwrite = true) }
            LibraryData()
        }
    }

    fun mutate(celebrate: Boolean = true, block: (LibraryData) -> LibraryData) {
        var before = _data.value
        var after = before
        _data.update { current ->
            before = current
            after = block(current)
            after
        }
        if (after === before) return

        val newCelebrations = mutableListOf<Celebration>()
        if (celebrate) {
            after.books.forEach { b ->
                val old = before.book(b.id)
                if (old != null && b.finishDates.size > old.finishDates.size) {
                    newCelebrations += Celebration.BookFinished(b.id)
                }
            }
        }

        val earned = Achievements.earned(StatsEngine(after))
        val fresh = earned.filter { it !in after.achievements }
        if (fresh.isNotEmpty()) {
            val now = System.currentTimeMillis()
            _data.update { d -> d.copy(achievements = d.achievements + fresh.associateWith { now }) }
            if (celebrate) newCelebrations += fresh.map { Celebration.AchievementUnlocked(it) }
        }
        if (newCelebrations.isNotEmpty()) _celebrations.update { it + newCelebrations }
        save()
    }

    fun pushCelebration(c: Celebration) {
        _celebrations.update { it + c }
    }

    fun consumeCelebration(c: Celebration) {
        _celebrations.update { list -> list.filterNot { it == c } }
    }

    fun exportJson(): String = AppJson.encodeToString(LibraryData.serializer(), _data.value)

    /** Substitui tudo pelos dados do backup. Lança exceção se o arquivo for inválido. */
    fun importJson(text: String, keepConnections: Boolean = false) {
        val imported = AppJson.decodeFromString(LibraryData.serializer(), text)
        mutate(celebrate = false) { current ->
            if (!keepConnections) imported else {
                val c = current.settings
                imported.copy(
                    settings = imported.settings.copy(
                        ncUrl = c.ncUrl, ncUser = c.ncUser, ncPassword = c.ncPassword, ncFolder = c.ncFolder,
                        ncAuto = c.ncAuto, ncKeep = c.ncKeep, ncLastBackupAt = c.ncLastBackupAt,
                    )
                )
            }
        }
    }

    private fun save() {
        scope.launch {
            saveMutex.withLock {
                val text = AppJson.encodeToString(LibraryData.serializer(), _data.value)
                val tmp = File(file.parentFile, file.name + ".tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(file)) {
                    file.writeText(text)
                    tmp.delete()
                }
            }
        }
    }
}
