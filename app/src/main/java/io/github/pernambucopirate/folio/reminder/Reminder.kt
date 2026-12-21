package io.github.pernambucopirate.folio.reminder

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
import io.github.pernambucopirate.folio.data.AppSettings
import io.github.pernambucopirate.folio.data.Motivation
import io.github.pernambucopirate.folio.data.StatsEngine
import java.time.ZonedDateTime

object ReminderScheduler {
    const val CHANNEL_ID = "lembrete_leitura"
    private const val REQUEST_CODE = 1001
    private const val NOTIFICATION_ID = 2001

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return // antes do Android 8 não existem canais
        val channel = NotificationChannel(CHANNEL_ID, tr("Lembrete de leitura"), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = tr("Lembrete diário para manter sua sequência de leitura")
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(context: Context, settings: AppSettings) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)
        am.cancel(pi)
        if (!settings.reminderEnabled) return
        val now = ZonedDateTime.now()
        var next = now.withHour(settings.reminderHour).withMinute(settings.reminderMinute).withSecond(0).withNano(0)
        if (!next.isAfter(now.plusSeconds(30))) next = next.plusDays(1)
        // Alarme inexato: não exige permissão especial e economiza bateria.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pi)
    }

    @SuppressLint("MissingPermission")
    fun showNow(context: Context, force: Boolean = false) {
        val app = context.applicationContext as FolioApp
        val data = app.repository.data.value
        val (title, text) = Motivation.reminder(StatsEngine(data))
            ?: if (force) tr("Meta de hoje cumprida! 🎉") to tr("Volte amanhã para manter sua sequência de leitura.") else return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as FolioApp
        val settings = app.repository.data.value.settings
        ReminderScheduler.schedule(context, settings) // agenda o próximo dia
        if (settings.reminderEnabled) ReminderScheduler.showNow(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as FolioApp
        ReminderScheduler.schedule(context, app.repository.data.value.settings)
    }
}
