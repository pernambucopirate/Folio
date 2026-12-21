package io.github.pernambucopirate.folio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Copia a capa escolhida na galeria para dentro do app (reduzida para ~1000 px). */
object CoverStore {

    fun import(context: Context, uri: Uri): String? = try {
        val dir = File(context.filesDir, "capas").apply { mkdirs() }
        val out = File(dir, UUID.randomUUID().toString() + ".jpg")
        val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = minOf(1f, 1000f / maxOf(w, h).coerceAtLeast(1))
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
        if (bitmap == null) null else {
            FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            out.absolutePath
        }
    } catch (e: Exception) {
        null
    }

    fun deleteIfLocal(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        if (path.startsWith(context.filesDir.absolutePath)) runCatching { File(path).delete() }
    }
}
