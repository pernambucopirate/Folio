package io.github.pernambucopirate.folio.focus

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import io.github.pernambucopirate.folio.data.Focus
import io.github.pernambucopirate.folio.data.FocusMode
import io.github.pernambucopirate.folio.data.LibraryData

/**
 * Liga/desliga Economia de bateria (foco pesado) e Não perturbe (cronômetro livre e foco leve)
 * durante a sessão. Só desfaz o que o próprio Folio ligou.
 */
object SystemModes {
    private const val PREFS = "foco_sistema"
    private const val KEY_SAVER = "economia_ligada_pelo_app"
    private const val KEY_DND = "nao_perturbe_ligado_pelo_app"

    fun canToggleSaver(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    fun canToggleDnd(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)?.isNotificationPolicyAccessGranted == true

    fun openDndAccess(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openBatterySaver(context: Context) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun setSaver(context: Context, on: Boolean): Boolean = runCatching {
        Settings.Global.putInt(context.contentResolver, "low_power", if (on) 1 else 0)
    }.getOrDefault(false)

    fun sync(context: Context, d: LibraryData) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val a = d.activeSession
        val now = System.currentTimeMillis()
        val s = d.settings
        val running = a != null && !a.broken && !Focus.timeUp(a, now)

        // Economia de bateria: só no foco pesado
        val wantSaver = s.focusBatterySaver && running && a?.focus == FocusMode.HEAVY
        val saverByUs = prefs.getBoolean(KEY_SAVER, false)
        if (wantSaver && !saverByUs && canToggleSaver(context)) {
            val already = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
            if (!already && setSaver(context, true)) prefs.edit().putBoolean(KEY_SAVER, true).apply()
        } else if (!wantSaver && saverByUs) {
            setSaver(context, false)
            prefs.edit().putBoolean(KEY_SAVER, false).apply()
        }

        // Não perturbe: cronômetro livre e foco leve
        val wantDnd = s.focusDnd && running && a?.focus != FocusMode.HEAVY
        val dndByUs = prefs.getBoolean(KEY_DND, false)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (wantDnd && !dndByUs && canToggleDnd(context)) {
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
                    .onSuccess { prefs.edit().putBoolean(KEY_DND, true).apply() }
            }
        } else if (!wantDnd && dndByUs) {
            runCatching { if (canToggleDnd(context)) nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
            prefs.edit().putBoolean(KEY_DND, false).apply()
        }
    }
}
