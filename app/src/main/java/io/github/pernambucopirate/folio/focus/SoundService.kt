package io.github.pernambucopirate.folio.focus

import io.github.pernambucopirate.folio.i18n.tr

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import io.github.pernambucopirate.folio.FolioApp
import io.github.pernambucopirate.folio.MainActivity
import io.github.pernambucopirate.folio.R
import io.github.pernambucopirate.folio.data.AmbientSound
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.data.label
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Toca o som ambiente durante a sessão, inclusive com a tela apagada (lendo um livro físico).
 * É iniciado com startService enquanto o app está aberto e tenta virar serviço de mídia;
 * se o Android recusar, segue tocando como serviço comum — nunca derruba o app.
 */
class SoundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private val player = AmbientPlayer()
    private var focusRequest: Any? = null // AudioFocusRequest (API 26+)
    private var lostFocus = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            (application as? FolioApp)?.repository?.mutate(celebrate = false) {
                it.copy(settings = it.settings.copy(ambientSound = AmbientSound.NONE))
            }
            shutdown()
            return START_NOT_STICKY
        }
        val app = application as? FolioApp ?: run { shutdown(); return START_NOT_STICKY }
        runCatching {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(app.repository.data.value), type)
        }
        if (job == null) {
            job = scope.launch {
                app.repository.data.collect { d -> runCatching { apply(d) } }
            }
        } else {
            lostFocus = false
            runCatching { apply(app.repository.data.value) }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun apply(d: LibraryData) {
        val a = d.activeSession
        val sound = d.settings.ambientSound
        if (a == null || sound == AmbientSound.NONE) {
            shutdown()
            return
        }
        val shouldPlay = !a.paused && !lostFocus
        if (shouldPlay) {
            if (!player.isPlaying || player.sound != sound) {
                if (requestFocus()) player.play(sound, d.settings.ambientVolume)
            } else {
                player.setVolume(d.settings.ambientVolume)
            }
        } else if (player.isPlaying) {
            player.stop()
        }
        runCatching {
            val nm = NotificationManagerCompat.from(this)
            if (nm.areNotificationsEnabled()) nm.notify(NOTIFICATION_ID, buildNotification(d))
        }
    }

    private val legacyFocusListener = AudioManager.OnAudioFocusChangeListener { change -> onFocusChange(change) }

    private fun onFocusChange(change: Int) {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            lostFocus = change == AudioManager.AUDIOFOCUS_LOSS
            player.stop()
        } else if (change == AudioManager.AUDIOFOCUS_GAIN) {
            lostFocus = false
            (application as? FolioApp)?.let { runCatching { apply(it.repository.data.value) } }
        }
    }

    private fun requestFocus(): Boolean {
        val am = getSystemService(AudioManager::class.java) ?: return true
        if (Build.VERSION.SDK_INT < 26) {
            @Suppress("DEPRECATION")
            return runCatching {
                am.requestAudioFocus(legacyFocusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) != AudioManager.AUDIOFOCUS_REQUEST_FAILED
            }.getOrDefault(true)
        }
        val req = (focusRequest as? AudioFocusRequest) ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setOnAudioFocusChangeListener { change -> onFocusChange(change) }
            .build()
            .also { focusRequest = it }
        return runCatching { am.requestAudioFocus(req) != AudioManager.AUDIOFOCUS_REQUEST_FAILED }.getOrDefault(true)
    }

    private fun buildNotification(d: LibraryData) = NotificationCompat.Builder(this, FocusNotifier.ONGOING_CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(tr("Som ambiente: {0}", d.settings.ambientSound.label))
        .setContentText(d.activeSession?.let { a -> d.book(a.bookId)?.title } ?: tr("Sessão de leitura"))
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 20, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .addAction(
            0, tr("Parar som"),
            PendingIntent.getService(
                this, 21, Intent(this, SoundService::class.java).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .build()

    private fun shutdown() {
        player.stop()
        runCatching {
            val am = getSystemService(AudioManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) (focusRequest as? AudioFocusRequest)?.let { am?.abandonAudioFocusRequest(it) }
            else @Suppress("DEPRECATION") am?.abandonAudioFocus(legacyFocusListener)
        }
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onDestroy() {
        player.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 3010
        const val ACTION_STOP = "io.github.pernambucopirate.folio.SOM_PARAR"

        /** Liga ou desliga o som conforme a sessão e a escolha do usuário. Chame com o app aberto. */
        fun sync(context: Context, d: LibraryData) {
            val wanted = d.activeSession != null && d.settings.ambientSound != AmbientSound.NONE
            runCatching {
                if (wanted) context.startService(Intent(context, SoundService::class.java))
                else context.stopService(Intent(context, SoundService::class.java))
            }
        }
    }
}
