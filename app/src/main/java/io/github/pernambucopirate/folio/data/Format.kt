package io.github.pernambucopirate.folio.data

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import io.github.pernambucopirate.folio.i18n.I18n
import io.github.pernambucopirate.folio.i18n.tr
import io.github.pernambucopirate.folio.i18n.trn

/** Formatação no idioma escolhido (números, datas e unidades). */
object Fmt {
    /** Locale atual da interface (antes era fixo em pt-BR; o nome foi mantido). */
    val ptBR: Locale get() = I18n.locale

    private fun pattern(p: String): DateTimeFormatter =
        DateTimeFormatter.ofPattern(p, I18n.locale).withDecimalStyle(java.time.format.DecimalStyle.of(I18n.locale))
    private val dayMonthFmt get() = pattern(tr("d 'de' MMM"))
    private val fullFmt get() = pattern(tr("d 'de' MMM 'de' yyyy"))
    private val headerFmt get() = pattern(tr("EEEE, d 'de' MMMM"))

    fun localDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun dayMonth(d: LocalDate): String = dayMonthFmt.format(d).replace(".", "")
    fun date(d: LocalDate): String = fullFmt.format(d).replace(".", "")
    fun date(millis: Long): String = date(localDate(millis))
    fun header(d: LocalDate): String = headerFmt.format(d).replaceFirstChar { it.uppercase(ptBR) }

    fun weekdayShort(d: DayOfWeek): String = d.getDisplayName(TextStyle.SHORT, ptBR).replace(".", "")
    fun weekdayInitial(d: DayOfWeek): String = weekdayShort(d).take(1).uppercase(ptBR)
    fun weekdayLong(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, ptBR)
    fun monthShort(m: Month): String = m.getDisplayName(TextStyle.SHORT, ptBR).replace(".", "")
    fun monthLong(m: Month): String = m.getDisplayName(TextStyle.FULL, ptBR)

    fun number(n: Int): String = NumberFormat.getIntegerInstance(ptBR).format(n)
    fun number(n: Long): String = NumberFormat.getIntegerInstance(ptBR).format(n)
    fun decimal(x: Double, digits: Int = 1): String = String.format(ptBR, "%.${digits}f", x)

    /** 47 -> "47%", 47.25 -> "47,3%" (abaixo de 100 nunca arredonda para 100). */
    fun percent(x: Double): String {
        val v = if (x < 100.0) x.coerceIn(0.0, 99.9) else 100.0
        val rounded = Math.round(v * 10.0) / 10.0
        val num = if (rounded % 1.0 == 0.0) number(rounded.toInt()) else decimal(rounded, 1)
        return tr("{0}%", num)
    }

    fun minutes(m: Int): String = when {
        m < 60 -> tr("{0} min", number(m))
        m % 60 == 0 -> tr("{0} h", number(m / 60))
        else -> tr("{0} h {1} min", number(m / 60), number(m % 60))
    }

    fun pages(n: Int): String = trn("{n} página", "{n} páginas", n)
    fun days(n: Int): String = trn("{n} dia", "{n} dias", n)
    fun books(n: Int): String = trn("{n} livro", "{n} livros", n)

    fun stopwatch(ms: Long): String {
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
    }
}
