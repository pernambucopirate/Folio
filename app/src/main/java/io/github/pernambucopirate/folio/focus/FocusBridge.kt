package io.github.pernambucopirate.folio.focus

import android.content.Context
import io.github.pernambucopirate.folio.data.FocusMode
import io.github.pernambucopirate.folio.data.LibraryData
import java.io.File
import java.util.Properties

/** O que o bloqueador precisa saber (lido pelo processo separado do serviço de acessibilidade). */
data class BlockState(
    val blockUntil: Long,
    val sessionId: Long,
    val title: String,
    val allowed: Set<String>,
) {
    fun blocking(now: Long): Boolean = blockUntil > now
}

/**
 * Ponte entre o app e o bloqueador por arquivos pequenos.
 * O serviço de acessibilidade roda em outro processo: se o app travar, o bloqueio
 * (e a permissão de acessibilidade) não caem junto.
 */
object FocusBridge {
    private const val STATE_FILE = "foco_estado.properties"
    private const val BLOCKED_FILE = "foco_bloqueios.properties"

    private var lastWritten: BlockState? = null

    /** Fim do bloqueio pesado (0 = sem bloqueio). No pesado não há pausa, então o fim é fixo. */
    fun blockEnd(d: LibraryData): Long {
        val a = d.activeSession ?: return 0L
        if (a.focus != FocusMode.HEAVY || a.broken || a.targetMs <= 0) return 0L
        val running = a.runningSince ?: return 0L
        return running + (a.targetMs - a.accumulatedMs)
    }

    fun write(context: Context, d: LibraryData) {
        val a = d.activeSession
        val state = BlockState(
            blockUntil = blockEnd(d),
            sessionId = a?.startedAt ?: 0L,
            title = a?.let { d.book(it.bookId)?.title }.orEmpty(),
            allowed = d.settings.allowedApps.toSet(),
        )
        if (state == lastWritten) return
        val p = Properties().apply {
            setProperty("blockUntil", state.blockUntil.toString())
            setProperty("sessionId", state.sessionId.toString())
            setProperty("title", state.title)
            setProperty("allowed", state.allowed.joinToString(","))
        }
        if (writeAtomic(File(context.filesDir, STATE_FILE), p)) lastWritten = state
    }

    fun read(context: Context): BlockState {
        val p = readProps(File(context.filesDir, STATE_FILE))
        return BlockState(
            blockUntil = p.getProperty("blockUntil")?.toLongOrNull() ?: 0L,
            sessionId = p.getProperty("sessionId")?.toLongOrNull() ?: 0L,
            title = p.getProperty("title").orEmpty(),
            allowed = p.getProperty("allowed").orEmpty().split(',').filter { it.isNotBlank() }.toSet(),
        )
    }

    fun stateLastModified(context: Context): Long = File(context.filesDir, STATE_FILE).lastModified()

    /** Quantas vezes outro app foi bloqueado nesta sessão. */
    fun readBlocked(context: Context, sessionId: Long): Int {
        val p = readProps(File(context.filesDir, BLOCKED_FILE))
        return if (p.getProperty("sessionId")?.toLongOrNull() == sessionId) p.getProperty("count")?.toIntOrNull() ?: 0 else 0
    }

    fun incrementBlocked(context: Context, sessionId: Long) {
        val count = readBlocked(context, sessionId) + 1
        val p = Properties().apply {
            setProperty("sessionId", sessionId.toString())
            setProperty("count", count.toString())
        }
        writeAtomic(File(context.filesDir, BLOCKED_FILE), p)
    }

    private fun readProps(f: File): Properties = Properties().apply {
        runCatching { if (f.exists()) f.inputStream().use { load(it) } }
    }

    private fun writeAtomic(f: File, p: Properties): Boolean = runCatching {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.outputStream().use { p.store(it, null) }
        if (!tmp.renameTo(f)) {
            f.outputStream().use { p.store(it, null) }
            tmp.delete()
        }
    }.isSuccess
}
