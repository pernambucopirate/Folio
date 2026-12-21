package io.github.pernambucopirate.folio.media

import io.github.pernambucopirate.folio.i18n.tr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import io.github.pernambucopirate.folio.data.Fmt
import io.github.pernambucopirate.folio.data.Quote
import io.github.pernambucopirate.folio.data.YearReview
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.FileOutputStream

/** Câmera (ISBN e OCR) e imagens para compartilhar. */
object Media {

    private fun authority(context: Context) = "${context.packageName}.fileprovider"

    // ---------- Código de barras (ISBN) ----------
    /** Abre o leitor do Google Play Services (não precisa de permissão de câmera). */
    fun scanIsbn(context: Context, onResult: (String?) -> Unit, onError: (String) -> Unit) {
        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                .build()
            GmsBarcodeScanning.getClient(context, options).startScan()
                .addOnSuccessListener { barcode -> onResult(barcode.rawValue?.filter { it.isDigit() || it == 'X' }) }
                .addOnCanceledListener { onResult(null) }
                .addOnFailureListener { onError(tr("Não foi possível abrir o leitor. Verifique se o Google Play Services está atualizado.")) }
        } catch (e: Exception) {
            onError(tr("Leitor de código de barras indisponível neste aparelho."))
        }
    }

    // ---------- OCR ----------
    /** Arquivo temporário para a foto da página (câmera do sistema grava aqui). */
    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "pagina_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, authority(context), f)
    }

    fun recognizeText(context: Context, uri: Uri, onResult: (String) -> Unit, onError: (String) -> Unit) {
        try {
            val image = InputImage.fromFilePath(context, uri)
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                .addOnSuccessListener { text -> onResult(cleanOcr(text.text)) }
                .addOnFailureListener { onError(tr("Não consegui ler o texto. Tente uma foto mais nítida e reta.")) }
        } catch (e: Exception) {
            onError(tr("Não consegui abrir a imagem."))
        }
    }

    /** Junta as linhas quebradas da página num parágrafo e desfaz hifenização. */
    fun cleanOcr(raw: String): String = raw
        .replace(Regex("-\\n(?=\\p{Ll})"), "")
        .replace(Regex("(?<![.!?:;\"”])\\n(?!\\n)"), " ")
        .replace(Regex("[ \\t]+"), " ")
        .trim()

    // ---------- Compartilhar ----------
    fun shareText(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, tr("Compartilhar")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareImage(context: Context, bitmap: Bitmap, name: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "$name.png")
        FileOutputStream(f).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, authority(context), f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, tr("Compartilhar")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false, serif: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun drawBlock(canvas: Canvas, text: String, p: TextPaint, x: Float, y: Float, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, width).setAlignment(align).setLineSpacing(0f, 1.1f).build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun background(canvas: Canvas, w: Int, h: Int) {
        val bg = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.parseColor("#1F6F6B"), Color.parseColor("#5C1A2C"), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
    }

    /** Cartão 1080×1920 com o resumo do ano. */
    fun yearCard(r: YearReview, userName: String): Bitmap {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        background(c, w, h)
        val white = Color.WHITE
        val soft = Color.argb(210, 255, 255, 255)
        val gold = Color.parseColor("#F0B46A")
        val pad = 90f
        val width = (w - pad * 2).toInt()
        var y = 150f
        y = drawBlock(c, "📖 Folio", paint(44f, soft, bold = true), pad, y, width)
        y += 30f
        y = drawBlock(c, (if (userName.isNotBlank()) "$userName, " else "") + tr("seu ano de leitura"), paint(52f, white, serif = true), pad, y, width)
        y = drawBlock(c, "${r.year}", paint(150f, gold, bold = true, serif = true), pad, y, width)
        y += 50f

        val stats = listOf(
            Fmt.number(r.finished.size) to if (r.finished.size == 1) tr("livro lido") else tr("livros lidos"),
            Fmt.number(r.pages) to tr("páginas registradas"),
            (if (r.minutes > 0) Fmt.minutes(r.minutes) else "${r.activeDays}") to (if (r.minutes > 0) tr("de leitura cronometrada") else tr("dias com leitura")),
            Fmt.days(r.longestStreak) to tr("de sequência máxima"),
        )
        val box = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 255, 255, 255) }
        val colW = (w - pad * 2 - 30f) / 2f
        stats.forEachIndexed { i, (value, label) ->
            val col = i % 2
            val row = i / 2
            val left = pad + col * (colW + 30f)
            val top = y + row * 250f
            c.drawRoundRect(RectF(left, top, left + colW, top + 220f), 40f, 40f, box)
            drawBlock(c, value, paint(72f, white, bold = true), left, top + 35f, colW.toInt())
            drawBlock(c, label, paint(34f, soft), left, top + 135f, colW.toInt())
        }
        y += 520f

        r.bestMonth?.let { (m, p) ->
            y = drawBlock(c, tr("Mês campeão: {0} ({1})", Fmt.monthLong(m), Fmt.pages(p)), paint(40f, white), pad, y, width)
            y += 20f
        }
        r.topGenres.firstOrNull()?.let { (g, n) ->
            y = drawBlock(c, tr("Gênero favorito: {0} ({1})", g, n), paint(40f, white), pad, y, width)
            y += 20f
        }
        r.topRated.firstOrNull()?.let { b ->
            y = drawBlock(c, tr("Destaque do ano: \"{0}\" {1}", b.title, "★".repeat(b.rating)), paint(40f, white), pad, y, width)
            y += 20f
        }
        r.favoriteQuote?.let { q ->
            y += 30f
            val text = q.text.take(220).let { if (q.text.length > 220) "$it…" else it }
            drawBlock(c, "“$text”", paint(40f, gold, serif = true), pad, y, width)
        }
        drawBlock(c, tr("Meta do ano: {0} de {1}", r.finished.size, r.goal), paint(34f, soft), pad, h - 160f, width)
        return bmp
    }

    /** Cartão quadrado com um trecho. */
    fun quoteCard(q: Quote, title: String, author: String): Bitmap {
        val s = 1080
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        background(c, s, s)
        val pad = 100f
        val width = (s - pad * 2).toInt()
        val text = q.text.take(420).let { if (q.text.length > 420) "$it…" else it }
        val size = when {
            text.length < 120 -> 60f
            text.length < 240 -> 48f
            else -> 40f
        }
        drawBlock(c, "“", paint(200f, Color.parseColor("#F0B46A"), serif = true), pad, 40f, width, Layout.Alignment.ALIGN_NORMAL)
        val end = drawBlock(c, text, paint(size, Color.WHITE, serif = true), pad, 260f, width, Layout.Alignment.ALIGN_NORMAL)
        val credit = buildString {
            append("— ").append(title)
            if (author.isNotBlank()) append(", ").append(author)
            q.page?.let { append(" · p. ").append(it) }
        }
        drawBlock(c, credit, paint(36f, Color.argb(220, 255, 255, 255)), pad, maxOf(end + 50f, s - 220f).coerceAtMost(s - 150f), width, Layout.Alignment.ALIGN_NORMAL)
        drawBlock(c, "📖 Folio", paint(30f, Color.argb(160, 255, 255, 255), bold = true), pad, s - 90f, width, Layout.Alignment.ALIGN_OPPOSITE)
        return bmp
    }
}
