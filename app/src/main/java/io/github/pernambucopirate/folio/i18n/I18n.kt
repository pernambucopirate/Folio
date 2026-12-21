package io.github.pernambucopirate.folio.i18n

import java.util.Locale

/**
 * Idiomas da interface. O texto-fonte do app é o português do Brasil: cada tradução
 * (assets/i18n/<code>.json) mapeia a frase em português para a frase no idioma.
 */
enum class AppLanguage(val code: String, val nativeName: String, val tag: String, val rtl: Boolean = false) {
    SYSTEM("system", "", ""),
    PT("pt", "Português (Brasil)", "pt-BR"),
    EN("en", "English", "en"),
    ES("es", "Español", "es"),
    ZH("zh", "中文（简体）", "zh-CN"),
    HI("hi", "हिन्दी", "hi"),
    FR("fr", "Français", "fr"),
    AR("ar", "العربية", "ar", rtl = true),
    BN("bn", "বাংলা", "bn"),
    RU("ru", "Русский", "ru"),
    UR("ur", "اردو", "ur", rtl = true);

    val locale: Locale get() = if (this == SYSTEM) Locale.getDefault() else Locale.forLanguageTag(tag)

    companion object {
        val selectable: List<AppLanguage> get() = entries.filter { it != SYSTEM }

        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: SYSTEM

        /** Converte a escolha do usuário (ou "system") no idioma efetivo. Sem suporte → inglês. */
        fun resolve(setting: AppLanguage, system: Locale = Locale.getDefault()): AppLanguage {
            if (setting != SYSTEM) return setting
            val lang = system.language.lowercase()
            return selectable.firstOrNull { it.code == lang } ?: EN
        }
    }
}

/** Uma entrada de tradução: texto simples ou formas de plural (one, few, many, other…). */
sealed interface Entry {
    data class Text(val value: String) : Entry
    data class Plural(val forms: Map<String, String>) : Entry
}

object I18n {
    @Volatile var language: AppLanguage = AppLanguage.PT
        private set
    @Volatile private var table: Map<String, Entry> = emptyMap()
    @Volatile private var fallback: Map<String, Entry> = emptyMap()

    val locale: Locale get() = language.locale
    val isRtl: Boolean get() = language.rtl

    /** Instala o idioma [lang] com sua tabela e a tabela reserva (inglês). */
    fun install(lang: AppLanguage, tableJson: String?, fallbackJson: String?) {
        language = if (lang == AppLanguage.SYSTEM) AppLanguage.PT else lang
        table = if (language == AppLanguage.PT) emptyMap() else tableJson?.let { parse(it) } ?: emptyMap()
        fallback = if (language == AppLanguage.PT || language == AppLanguage.EN) emptyMap()
            else fallbackJson?.let { parse(it) } ?: emptyMap()
    }

    internal fun lookup(key: String): Entry? = table[key] ?: fallback[key]

    /** Categoria de plural (regras do CLDR, simplificadas para inteiros). */
    fun pluralCategory(n: Long, lang: AppLanguage = language): String {
        val abs = if (n < 0) -n else n
        val m10 = abs % 10
        val m100 = abs % 100
        return when (lang) {
            AppLanguage.ZH -> "other"
            AppLanguage.FR, AppLanguage.HI, AppLanguage.BN -> if (abs == 0L || abs == 1L) "one" else "other"
            AppLanguage.RU -> when {
                m10 == 1L && m100 != 11L -> "one"
                m10 in 2..4 && m100 !in 12..14 -> "few"
                else -> "many"
            }
            AppLanguage.AR -> when {
                abs == 0L -> "zero"
                abs == 1L -> "one"
                abs == 2L -> "two"
                m100 in 3..10 -> "few"
                m100 in 11..99 -> "many"
                else -> "other"
            }
            else -> if (abs == 1L) "one" else "other"
        }
    }

    fun parse(json: String): Map<String, Entry> {
        val root = MiniJson(json).parseObject()
        val out = HashMap<String, Entry>(root.size * 2)
        for ((k, v) in root) {
            when (v) {
                is String -> if (v.isNotEmpty()) out[k] = Entry.Text(v)
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    val forms = (v as Map<String, Any?>).mapNotNull { (fk, fv) -> (fv as? String)?.takeIf { it.isNotEmpty() }?.let { fk to it } }.toMap()
                    if (forms.isNotEmpty()) out[k] = Entry.Plural(forms)
                }
            }
        }
        return out
    }

    internal fun fill(template: String, args: Array<out Any?>, count: String? = null): String {
        if (args.isEmpty() && count == null) return template
        val sb = StringBuilder(template.length + 16)
        var i = 0
        while (i < template.length) {
            val c = template[i]
            if (c == '{') {
                val end = template.indexOf('}', i + 1)
                if (end > i) {
                    val name = template.substring(i + 1, end)
                    val idx = name.toIntOrNull()
                    when {
                        idx != null && idx in args.indices -> { sb.append(args[idx].toString()); i = end + 1; continue }
                        name == "n" && count != null -> { sb.append(count); i = end + 1; continue }
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }
}

/** Traduz [key] (frase em português) e substitui {0}, {1}… pelos argumentos. */
fun tr(key: String, vararg args: Any?): String {
    val e = I18n.lookup(key)
    val t = when (e) {
        is Entry.Text -> e.value
        is Entry.Plural -> e.forms["other"] ?: e.forms.values.first()
        null -> key
    }
    return I18n.fill(t, args)
}

/**
 * Plural: [one] e [other] são as formas em português (a chave é [one]).
 * {n} vira o número formatado; {0}, {1}… são os demais argumentos.
 */
fun trn(one: String, other: String, n: Number, vararg args: Any?): String {
    val count = n.toLong()
    val formatted = java.text.NumberFormat.getIntegerInstance(I18n.locale).format(count)
    val e = I18n.lookup(one)
    val t = when (e) {
        is Entry.Plural -> {
            val cat = I18n.pluralCategory(count)
            e.forms[cat] ?: e.forms["other"] ?: e.forms["many"] ?: e.forms.values.first()
        }
        is Entry.Text -> e.value
        null -> if (count == 1L) one else other
    }
    return I18n.fill(t, args, formatted)
}

/** Marca uma frase para tradução sem traduzir agora (tabelas fixas traduzidas na hora de exibir). */
@Suppress("NOTHING_TO_INLINE")
inline fun tk(key: String): String = key

/** Leitor JSON mínimo (objetos, strings, números, booleanos, null), sem dependências. */
internal class MiniJson(private val s: String) {
    private var i = 0

    fun parseObject(): Map<String, Any?> {
        skipWs()
        val v = value()
        @Suppress("UNCHECKED_CAST")
        return v as? Map<String, Any?> ?: emptyMap()
    }

    private fun skipWs() { while (i < s.length && s[i].isWhitespace()) i++ }

    private fun value(): Any? {
        skipWs()
        if (i >= s.length) return null
        return when (s[i]) {
            '{' -> obj()
            '[' -> arr()
            '"' -> str()
            't' -> { i += 4; true }
            'f' -> { i += 5; false }
            'n' -> { i += 4; null }
            else -> num()
        }
    }

    private fun obj(): Map<String, Any?> {
        val m = LinkedHashMap<String, Any?>()
        i++ // {
        skipWs()
        if (i < s.length && s[i] == '}') { i++; return m }
        while (i < s.length) {
            skipWs()
            val k = str()
            skipWs()
            i++ // :
            m[k] = value()
            skipWs()
            if (i < s.length && s[i] == ',') { i++; continue }
            if (i < s.length && s[i] == '}') { i++; break }
        }
        return m
    }

    private fun arr(): List<Any?> {
        val l = ArrayList<Any?>()
        i++
        skipWs()
        if (i < s.length && s[i] == ']') { i++; return l }
        while (i < s.length) {
            l += value()
            skipWs()
            if (i < s.length && s[i] == ',') { i++; continue }
            if (i < s.length && s[i] == ']') { i++; break }
        }
        return l
    }

    private fun num(): Any {
        val start = i
        while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
        return s.substring(start, i).toDoubleOrNull() ?: 0.0
    }

    private fun str(): String {
        val sb = StringBuilder()
        i++ // "
        while (i < s.length) {
            val c = s[i++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    val e = s[i++]
                    when (e) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                        'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                        'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> sb.append(e)
                    }
                }
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }
}
