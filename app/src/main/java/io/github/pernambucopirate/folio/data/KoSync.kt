package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Cliente do KOReader Sync (o mesmo servidor que o KOReader usa para "Sincronização de progresso").
 * O KOReader identifica o livro pelo md5 do NOME do arquivo quando o método de correspondência
 * é "nome do arquivo" — é isso que o Folio usa para achar o progresso.
 */
object KoSync {

    data class Remote(val percent: Double, val timestampMs: Long, val device: String)

    class SyncException(message: String) : IOException(message)

    fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    /** Documento do KOReader para um nome de arquivo (sem pastas). */
    fun documentFor(fileName: String): String = md5(fileName.trim().substringAfterLast('/'))

    private fun base(url: String) = url.trim().trimEnd('/').ifEmpty { "https://sync.koreader.rocks" }
        .let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }

    private fun request(method: String, url: String, user: String?, key: String?, body: String? = null): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/vnd.koreader.v1+json")
            conn.setRequestProperty("User-Agent", "Folio/1.0")
            if (user != null && key != null) {
                conn.setRequestProperty("x-auth-user", user)
                conn.setRequestProperty("x-auth-key", key)
            }
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    private fun message(code: Int, text: String): String {
        val serverMsg = runCatching { JSONObject(text).optString("message") }.getOrNull().orEmpty()
        return when (code) {
            401 -> tr("Usuário ou senha incorretos.")
            402 -> tr("Esse usuário já existe. Use \"Entrar\".")
            else -> if (serverMsg.isNotBlank()) tr("O servidor respondeu {0}: {1}", code, serverMsg) else tr("O servidor respondeu {0}.", code)
        }
    }

    suspend fun login(server: String, user: String, key: String) = withContext(Dispatchers.IO) {
        val (code, text) = request("GET", "${base(server)}/users/auth", user, key)
        if (code !in 200..299) throw SyncException(message(code, text))
    }

    suspend fun register(server: String, user: String, key: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("username", user).put("password", key).toString()
        val (code, text) = request("POST", "${base(server)}/users/create", null, null, body)
        if (code !in 200..299) throw SyncException(message(code, text))
    }

    /** Progresso salvo pelo KOReader para o arquivo (null se nunca sincronizou). */
    suspend fun progress(server: String, user: String, key: String, fileName: String): Remote? = withContext(Dispatchers.IO) {
        val (code, text) = request("GET", "${base(server)}/syncs/progress/${documentFor(fileName)}", user, key)
        if (code == 404) return@withContext null
        if (code !in 200..299) throw SyncException(message(code, text))
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return@withContext null
        if (!json.has("percentage")) return@withContext null
        val pct = json.optDouble("percentage", -1.0)
        if (pct < 0) return@withContext null
        val ts = json.optLong("timestamp", 0L)
        Remote(
            percent = (pct * 100.0).coerceIn(0.0, 100.0),
            timestampMs = if (ts > 0) ts * 1000L else System.currentTimeMillis(),
            device = json.optString("device"),
        )
    }
}
