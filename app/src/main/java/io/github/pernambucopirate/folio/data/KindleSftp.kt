package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Properties

/**
 * Lê o progresso direto do Kindle pelo servidor SSH do KOReader (Ferramentas › Servidor SSH,
 * porta 2222, usuário root). Não depende de internet nem do KOReader Sync.
 */
object KindleSftp {

    class SftpException(message: String) : IOException(message)

    private fun connect(host: String, port: Int, user: String, password: String): Pair<Session, ChannelSftp> {
        val session = JSch().getSession(user.ifBlank { "root" }, host.trim(), port)
        session.setPassword(password)
        session.setConfig(Properties().apply {
            put("StrictHostKeyChecking", "no")
            put("PreferredAuthentications", "password,keyboard-interactive,publickey")
        })
        try {
            session.connect(6_000)
        } catch (e: Throwable) {
            val msg = e.message.orEmpty()
            throw SftpException(
                when {
                    "Auth" in msg || "auth" in msg -> tr("Usuário ou senha recusados pelo Kindle.")
                    "timeout" in msg.lowercase() || "refused" in msg.lowercase() || "route" in msg.lowercase() ->
                        tr("Não encontrei o Kindle em {0}:{1}. Ele está no mesmo Wi-Fi e com o servidor SSH do KOReader ligado?", host, port)
                    else -> tr("Falha ao conectar no Kindle: {0}", msg)
                }
            )
        }
        val channel = session.openChannel("sftp") as ChannelSftp
        channel.connect(6_000)
        return session to channel
    }

    /** Só testa a conexão; devolve quantos livros com progresso foram encontrados. */
    suspend fun test(host: String, port: Int, user: String, password: String, root: String): Int =
        readAll(host, port, user, password, root).size

    /** Varre a pasta de livros (e a pasta docsettings do KOReader) atrás dos metadados. */
    suspend fun readAll(host: String, port: Int, user: String, password: String, root: String): List<KindleBook> =
        withContext(Dispatchers.IO) {
            val (session, sftp) = connect(host, port, user, password)
            try {
                val found = mutableMapOf<String, KindleBook>()
                val roots = listOf(root.trim().ifBlank { "/mnt/us/documents" }.trimEnd('/'), "/mnt/us/koreader/docsettings")
                for (r in roots.distinct()) scan(sftp, r, 0, found)
                found.values.sortedByDescending { it.modifiedMs }
            } finally {
                runCatching { sftp.disconnect() }
                runCatching { session.disconnect() }
            }
        }

    private fun scan(sftp: ChannelSftp, dir: String, depth: Int, out: MutableMap<String, KindleBook>) {
        if (depth > 5) return
        val entries = try {
            sftp.ls(dir)
        } catch (e: Throwable) {
            return
        }
        for (any in entries) {
            val entry = any as? ChannelSftp.LsEntry ?: continue
            val name = entry.filename
            if (name == "." || name == ".." || !entry.attrs.isDir) continue
            val path = "$dir/$name"
            if (name.endsWith(".sdr")) {
                val metas = runCatching { sftp.ls(path) }.getOrNull() ?: continue
                for (m in metas) {
                    val me = m as? ChannelSftp.LsEntry ?: continue
                    val mName = me.filename
                    if (!mName.startsWith("metadata.") || !mName.endsWith(".lua") || mName.endsWith(".old")) continue
                    val text = runCatching { sftp.get("$path/$mName").use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull() ?: continue
                    val book = KindleMeta.parseMetadata(name, mName, text, me.attrs.mTime * 1000L) ?: continue
                    val prev = out[book.fileName.lowercase()]
                    if (prev == null || prev.modifiedMs < book.modifiedMs) out[book.fileName.lowercase()] = book
                }
            } else if (!name.startsWith(".")) {
                scan(sftp, path, depth + 1, out)
            }
        }
    }
}
