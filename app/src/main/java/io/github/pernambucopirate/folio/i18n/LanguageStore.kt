package io.github.pernambucopirate.folio.i18n

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Guarda o idioma escolhido (SharedPreferences, lido também pelo processo do bloqueio),
 * carrega as traduções de assets/i18n e aplica o locale ao Context (datas, RTL, recursos).
 */
object LanguageStore {
    private const val PREFS = "folio_locale"
    private const val KEY = "language"

    @Volatile private var installedSetting: AppLanguage? = null

    fun setting(context: Context): AppLanguage =
        AppLanguage.fromCode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, AppLanguage.SYSTEM.code))

    fun systemLocale(): Locale {
        val cfg = Resources.getSystem().configuration
        return if (Build.VERSION.SDK_INT >= 24) cfg.locales[0] else @Suppress("DEPRECATION") cfg.locale
    }

    /** Carrega o idioma salvo. Chamar no Application.onCreate, antes de qualquer outra coisa. */
    fun apply(context: Context) {
        val setting = setting(context)
        val effective = AppLanguage.resolve(setting, systemLocale())
        I18n.install(effective, readAsset(context, effective), readAsset(context, AppLanguage.EN))
        installedSetting = setting
    }

    /** Recarrega se outro processo mudou o idioma (usado pelo serviço de bloqueio). */
    fun refreshIfChanged(context: Context) {
        if (setting(context) != installedSetting) apply(context)
    }

    private fun readAsset(context: Context, lang: AppLanguage): String? {
        if (lang == AppLanguage.PT || lang == AppLanguage.SYSTEM) return null
        return runCatching {
            context.assets.open("i18n/${lang.code}.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    /** Context com o locale do app: direção RTL, formatos de data e recursos traduzidos. */
    fun wrap(base: Context): Context {
        val locale = I18n.locale
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** Salva o idioma e reinicia o app para que toda a interface seja recriada no novo idioma. */
    fun change(activity: Activity, lang: AppLanguage) {
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang.code).commit()
        val launch = activity.packageManager.getLaunchIntentForPackage(activity.packageName) ?: return
        val restart = Intent.makeRestartActivityTask(launch.component)
        activity.startActivity(restart)
        activity.finishAffinity()
        // Encerra o processo: tabelas e textos fixos são carregados de novo no idioma escolhido.
        exitProcess(0)
    }
}
