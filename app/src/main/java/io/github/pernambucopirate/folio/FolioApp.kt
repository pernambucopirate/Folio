package io.github.pernambucopirate.folio

import android.app.ActivityManager
import android.app.Application
import android.os.Build
import android.os.Process
import io.github.pernambucopirate.folio.data.LibraryRepository
import io.github.pernambucopirate.folio.i18n.LanguageStore
import io.github.pernambucopirate.folio.focus.FocusNotifier
import io.github.pernambucopirate.folio.reminder.ReminderScheduler
import io.github.pernambucopirate.folio.widget.WidgetUpdater
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import java.io.File

class FolioApp : Application() {

    lateinit var repository: LibraryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        // Idioma primeiro: tudo o que vem depois (inclusive o processo do bloqueio) usa as traduções.
        LanguageStore.apply(this)
        // O serviço de bloqueio roda no processo ":bloqueio" e não usa nada disto.
        if (isBlockerProcess()) return

        repository = LibraryRepository(File(filesDir, "folio.json"))
        ReminderScheduler.createChannel(this)
        FocusNotifier.createChannels(this)
        ReminderScheduler.schedule(this, repository.data.value.settings)

        // Mantém bloqueador, notificação e alarmes do foco sempre em dia com os dados.
        MainScope().launch {
            repository.data.collect { d ->
                runCatching { FocusNotifier.sync(this@FolioApp, d) }
                runCatching { WidgetUpdater.update(this@FolioApp, d, force = false) }
            }
        }
    }

    private fun isBlockerProcess(): Boolean {
        val name = if (Build.VERSION.SDK_INT >= 28) {
            getProcessName()
        } else {
            val pid = Process.myPid()
            runCatching {
                getSystemService(ActivityManager::class.java)?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
            }.getOrNull()
        }
        return name?.endsWith(":bloqueio") == true
    }
}
