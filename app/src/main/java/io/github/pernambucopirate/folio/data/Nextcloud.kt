package io.github.pernambucopirate.folio.data

import io.github.pernambucopirate.folio.i18n.tr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Nomes usados pela versão antiga do app (antes de se chamar Folio), aceitos na restauração. */
const val LEGACY_PREFIX = "folheia-"
const val LEGACY_JSON = "folheia.json"


data class RemoteBackup(val name: String, val size: Long, val modified: String)

/**
 * Backup no Nextcloud pelo WebDAV (remote.php/dav/files/USUÁRIO/...).
 * Use uma "senha de app" criada em Nextcloud › Configurações pessoais › Segurança.
 */
object Nextcloud {

    class NcException(message: String) : IOException(message)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    fun normalizeServer(url: String): String = url.trim().trimEnd('/')
        .let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        .removeSuffix("/index.php")

    private fun folderUrl(server: String, user: String, folder: String): String {
        val parts = folder.trim('/').split('/').filter { it.isNotBlank() }.joinToString("/") { enc(it) }
        return "${normalizeServer(server)}/remote.php/dav/files/${enc(user.trim())}/" + if (parts.isEmpty()) "" else "$parts/"
    }

    private fun call(method: String, url: String, user: String, pass: String, body: ByteArray? = null, contentType: String = "application/octet-stream", depth: String? = null): Pair<Int, ByteArray> {
        val rb = when {
            body != null -> body.toRequestBody(contentType.toMediaType())
            method == "PROPFIND" -> PROPFIND_BODY.toByteArray().toRequestBody("application/xml; charset=utf-8".toMediaType())
            else -> null
        }
        val req = Request.Builder().url(url)
            .header("Authorization", Credentials.basic(user.trim(), pass))
            .header("OCS-APIRequest", "true")
            .apply { if (depth != null) header("Depth", depth) }
            .method(method, rb)
            .build()
        try {
            client.newCall(req).execute().use { resp -> return resp.code to (resp.body?.bytes() ?: ByteArray(0)) }
        } catch (e: IOException) {
            throw NcException(tr("Não consegui falar com o Nextcloud: {0}", e.message ?: tr("sem conexão")))
        }
    }

    private fun check(code: Int, what: String) {
        when {
            code in 200..299 -> return
            code == 401 -> throw NcException(tr("Usuário ou senha de app incorretos."))
            code == 404 -> throw NcException(tr("Caminho não encontrado no Nextcloud ({0}). Confira o endereço e o usuário.", what))
            code == 507 -> throw NcException(tr("Sem espaço no Nextcloud."))
            else -> throw NcException(tr("O Nextcloud respondeu {0} ao {1}.", code, what))
        }
    }

    /** Cria a pasta (e as intermediárias) se não existir. */
    private fun ensureFolder(server: String, user: String, pass: String, folder: String) {
        val segments = folder.trim('/').split('/').filter { it.isNotBlank() }
        for (i in segments.indices) {
            val url = folderUrl(server, user, segments.take(i + 1).joinToString("/"))
            val (code, _) = call("MKCOL", url, user, pass)
            // 201 criada, 405 já existe
            if (code != 201 && code != 405) check(code, tr("criar a pasta"))
        }
    }

    suspend fun testConnection(server: String, user: String, pass: String, folder: String) = withContext(Dispatchers.IO) {
        val (code, _) = call("PROPFIND", folderUrl(server, user, ""), user, pass, depth = "0")
        check(code, tr("testar a conexão"))
        ensureFolder(server, user, pass, folder)
    }

    suspend fun upload(server: String, user: String, pass: String, folder: String, name: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        ensureFolder(server, user, pass, folder)
        val (code, _) = call("PUT", folderUrl(server, user, folder) + enc(name), user, pass, bytes, "application/zip")
        check(code, tr("enviar o backup"))
    }

    suspend fun list(server: String, user: String, pass: String, folder: String): List<RemoteBackup> = withContext(Dispatchers.IO) {
        val (code, body) = call("PROPFIND", folderUrl(server, user, folder), user, pass, depth = "1")
        if (code == 404) return@withContext emptyList()
        check(code, tr("listar os backups"))
        parsePropfind(String(body, Charsets.UTF_8))
            .filter { (it.name.startsWith("folio-") || it.name.startsWith(LEGACY_PREFIX)) && it.name.endsWith(".zip") }
            .sortedByDescending { it.name }
    }

    suspend fun download(server: String, user: String, pass: String, folder: String, name: String): ByteArray = withContext(Dispatchers.IO) {
        val (code, body) = call("GET", folderUrl(server, user, folder) + enc(name), user, pass)
        check(code, tr("baixar o backup"))
        body
    }

    suspend fun delete(server: String, user: String, pass: String, folder: String, name: String) = withContext(Dispatchers.IO) {
        call("DELETE", folderUrl(server, user, folder) + enc(name), user, pass)
    }

    /** Extrai nome, tamanho e data da resposta PROPFIND (sem depender de parser XML). */
    fun parsePropfind(xml: String): List<RemoteBackup> {
        val out = mutableListOf<RemoteBackup>()
        val responses = Regex("<(?:\\w+:)?response>(.*?)</(?:\\w+:)?response>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
        for (r in responses) {
            val block = r.groupValues[1]
            val href = Regex("<(?:\\w+:)?href>(.*?)</(?:\\w+:)?href>").find(block)?.groupValues?.get(1) ?: continue
            if (href.endsWith("/")) continue
            val name = URLDecoder.decode(href.substringAfterLast('/'), "UTF-8")
            val size = Regex("<(?:\\w+:)?getcontentlength>(\\d+)</").find(block)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val modified = Regex("<(?:\\w+:)?getlastmodified>(.*?)</").find(block)?.groupValues?.get(1).orEmpty()
            out += RemoteBackup(name, size, modified)
        }
        return out
    }

    private const val PROPFIND_BODY = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop><d:getlastmodified/><d:getcontentlength/><d:resourcetype/></d:prop></d:propfind>"""

    // ---------- Pacote do backup ----------

    /** Zip com folio.json e as capas escolhidas da galeria. */
    fun pack(json: String, coversDir: File): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zip ->
            zip.putNextEntry(ZipEntry("folio.json"))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            coversDir.listFiles()?.filter { it.isFile }?.forEach { f ->
                zip.putNextEntry(ZipEntry("capas/${f.name}"))
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    /** Devolve o JSON e grava as capas na pasta indicada. */
    fun unpack(bytes: ByteArray, coversDir: File): String {
        var json: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                val name = e.name
                when {
                    name == "folio.json" || name == LEGACY_JSON -> json = zip.readBytes().toString(Charsets.UTF_8)
                    name.startsWith("capas/") && !e.isDirectory -> {
                        val fileName = name.substringAfterLast('/')
                        if (fileName.isNotBlank() && !fileName.contains("..")) {
                            coversDir.mkdirs()
                            File(coversDir, fileName).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
                e = zip.nextEntry
            }
        }
        return json ?: throw NcException(tr("Esse arquivo não é um backup do Folio."))
    }
}
