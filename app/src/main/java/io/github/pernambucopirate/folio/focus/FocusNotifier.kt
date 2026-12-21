package io.github.pernambucopirate.folio.focus

import io.github.pernambucopirate.folio.i18n.tr

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.pernambucopirate.folio.FolioApp
import io.github.pernambucopirate.folio.MainActivity
import io.github.pernambucopirate.folio.R
import io.github.pernambucopirate.folio.data.ActiveSession
import io.github.pernambucopirate.folio.data.Focus
import io.github.pernambucopirate.folio.data.FocusMode
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.data.label

/**
 * Notificações do modo foco sem serviço em primeiro plano (que derrubava o app em alguns
 * Androids): contagem regressiva fixa, lembretes do modo leve e aviso de fim por alarme.
 */
object FocusNotifier {
    const val ONGOING_CHANNEL = "foco_sessao"
    const val ALERT_CHANNEL = "foco_alertas"
    private const val ONGOING_ID = 3001
    private const val NUDGE_ID = 3002
    private const val DONE_ID = 3003
    private const val REQ_DONE = 4001
    private const val REQ_NUDGE = 4002
    const val ACTION_DONE = "io.github.pernambucopirate.folio.FOCO_FIM"
    const val ACTION_NUDGE = "io.github.pernambucopirate.folio.FOCO_LEMBRETE"

    private var lastKey: String? = null
    private var nudgedForLeftAt: Long? = null

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return // antes do Android 8 não existem canais
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(ONGOING_CHANNEL, tr("Sessão de foco"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("Contagem regressiva da sessão de leitura")
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(ALERT_CHANNEL, tr("Alertas do modo foco"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = tr("Lembretes para voltar ao livro e aviso de fim da sessão")
            }
        )
    }

    /** Chamado a cada mudança dos dados: mantém arquivo do bloqueador, notificação e alarmes em dia. */
    fun sync(context: Context, d: LibraryData) {
        runCatching { FocusBridge.write(context, d) }
        runCatching { SystemModes.sync(context, d) }
        val a = d.activeSession
        val now = System.currentTimeMillis()
        if (a == null || a.focus == FocusMode.NONE) {
            if (lastKey != null) {
                lastKey = null
                nudgedForLeftAt = null
                cancelAlarm(context, ACTION_DONE, REQ_DONE)
                cancelAlarm(context, ACTION_NUDGE, REQ_NUDGE)
                NotificationManagerCompat.from(context).cancel(ONGOING_ID)
                NotificationManagerCompat.from(context).cancel(NUDGE_ID)
            }
            return
        }
        val key = "${a.startedAt}|${a.runningSince}|${a.accumulatedMs}|${a.broken}|${a.leftAt}|${Focus.timeUp(a, now)}|${d.book(a.bookId)?.title}"
        if (key == lastKey) return
        lastKey = key

        postOngoing(context, d, a, now)

        // Aviso de fim
        if (!a.broken && !a.paused && !Focus.timeUp(a, now)) {
            scheduleAlarm(context, ACTION_DONE, REQ_DONE, now + Focus.remainingMs(a, now))
        } else {
            cancelAlarm(context, ACTION_DONE, REQ_DONE)
        }

        // Lembretes do modo leve
        val leftAt = a.leftAt
        if (a.focus == FocusMode.LIGHT && leftAt != null && !a.broken) {
            if (nudgedForLeftAt != leftAt) {
                nudgedForLeftAt = leftAt
                postNudge(context, d, a, now)
                scheduleAlarm(context, ACTION_NUDGE, REQ_NUDGE, now + 60_000L)
            }
        } else {
            nudgedForLeftAt = null
            cancelAlarm(context, ACTION_NUDGE, REQ_NUDGE)
            NotificationManagerCompat.from(context).cancel(NUDGE_ID)
        }
    }

    fun onAlarm(context: Context, action: String?) {
        val app = context.applicationContext as? FolioApp ?: return
        val d = app.repository.data.value
        val a = d.activeSession ?: return
        val now = System.currentTimeMillis()
        when (action) {
            ACTION_DONE -> {
                if (a.focus != FocusMode.NONE && !a.broken && Focus.timeUp(a, now)) {
                    NotificationManagerCompat.from(context).cancel(NUDGE_ID)
                    val title = d.book(a.bookId)?.title ?: tr("seu livro")
                    notifySafe(context, DONE_ID, alert(context, tr("Sessão de foco concluída! 🎉"), tr("Registre em que página de \"{0}\" você parou.", title)))
                    lastKey = null
                    sync(context, d)
                } else if (a.focus != FocusMode.NONE && !a.broken && !a.paused) {
                    // Disparou cedo: agenda de novo para o fim certo.
                    scheduleAlarm(context, ACTION_DONE, REQ_DONE, now + Focus.remainingMs(a, now))
                }
            }
            ACTION_NUDGE -> {
                val leftAt = a.leftAt ?: return
                if (a.focus != FocusMode.LIGHT || a.broken) return
                postNudge(context, d, a, now)
                val away = now - leftAt
                scheduleAlarm(context, ACTION_NUDGE, REQ_NUDGE, now + if (away < 10 * 60_000L) 60_000L else 3 * 60_000L)
            }
        }
    }

    private fun postOngoing(context: Context, d: LibraryData, a: ActiveSession, now: Long) {
        val title = d.book(a.bookId)?.title ?: tr("Leitura")
        val b = NotificationCompat.Builder(context, ONGOING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${a.focus.label} · $title")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openApp(context))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        when {
            a.broken -> b.setContentText(tr("Foco interrompido — cronômetro livre"))
            Focus.timeUp(a, now) -> b.setContentText(tr("Tempo concluído! Toque para registrar a página."))
            a.paused -> b.setContentText(if (a.leftAt != null) tr("Pausado — volte para o app para continuar") else tr("Pausado"))
                .setShowWhen(false)
            else -> b.setContentText(if (a.focus == FocusMode.HEAVY) tr("Outros apps bloqueados até o fim") else tr("Leitura em andamento"))
                .setWhen(now + Focus.remainingMs(a, now))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
        }
        notifySafe(context, ONGOING_ID, b)
    }

    private fun postNudge(context: Context, d: LibraryData, a: ActiveSession, now: Long) {
        val title = d.book(a.bookId)?.title ?: tr("seu livro")
        val awayMin = a.leftAt?.let { (now - it) / 60_000L } ?: 0L
        val text = if (awayMin < 1) tr("O tempo está pausado. Faltam {0} min de \"{1}\".", Focus.remainingMs(a, now) / 60_000L + 1, title)
        else tr("Você saiu há {0} min. O tempo continua pausado até você voltar.", awayMin)
        notifySafe(context, NUDGE_ID, alert(context, tr("Volte para o livro! 📖"), text))
    }

    private fun alert(context: Context, title: String, text: String) = NotificationCompat.Builder(context, ALERT_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(openApp(context))
        .setAutoCancel(true)

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 10,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    private fun notifySafe(context: Context, id: Int, builder: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        runCatching { NotificationManagerCompat.from(context).notify(id, builder.build()) }
    }

    private fun alarmIntent(context: Context, action: String, req: Int): PendingIntent = PendingIntent.getBroadcast(
        context, req,
        Intent(context, FocusAlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    private fun scheduleAlarm(context: Context, action: String, req: Int, at: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(context, action, req)
        runCatching {
            val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }.onFailure {
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
        }
    }

    private fun cancelAlarm(context: Context, action: String, req: Int) {
        runCatching { context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context, action, req)) }
    }
}

class FocusAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatching { FocusNotifier.onAlarm(context, intent.action) }
    }
}
