package io.github.pernambucopirate.folio.focus

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.core.graphics.drawable.toBitmap

data class LaunchableApp(val packageName: String, val label: String, val icon: Bitmap?)

/** Pontes com o sistema Android usadas pelo modo foco. */
object FocusSystem {

    // ---------- Acessibilidade ----------
    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val me = ComponentName(context, FocusAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    fun openAccessibilitySettings(context: Context) = safeStart(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun openAppDetails(context: Context) = safeStart(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )

    // ---------- Bateria ----------
    fun isIgnoringBattery(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    @SuppressLint("BatteryLife")
    fun requestIgnoreBattery(context: Context) {
        val ok = safeStart(
            context,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
        )
        if (!ok) safeStart(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun isScreenOn(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isInteractive != false

    // ---------- Fixar tela ----------
    fun startPinning(activity: Activity) {
        runCatching { activity.startLockTask() }
    }

    fun stopPinning(context: Context) {
        val activity = context as? Activity ?: return
        val am = context.getSystemService(ActivityManager::class.java) ?: return
        if (am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) runCatching { activity.stopLockTask() }
    }

    // ---------- Apps liberados ----------
    /** Pacotes que nunca são bloqueados: o próprio app, sistema, teclados, telefone e emergência. */
    fun alwaysAllowed(context: Context): Set<String> {
        val set = mutableSetOf(
            context.packageName,
            "android",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.incallui",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.inputmethod.latin",
        )
        runCatching {
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { set += it }
        }
        set += inputMethods(context)
        return set
    }

    /** Teclados instalados (sempre liberados para digitar). */
    fun inputMethods(context: Context): Set<String> {
        val set = mutableSetOf<String>()
        runCatching {
            context.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.forEach { set += it.packageName }
        }
        runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.let { ComponentName.unflattenFromString(it)?.packageName }?.let { set += it }
        }
        return set
    }

    @Suppress("DEPRECATION")
    fun launchableApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .asSequence()
            .map { it.activityInfo }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .map { info ->
                val icon = runCatching { info.loadIcon(pm).toBitmap(96, 96) }.getOrNull()
                LaunchableApp(info.packageName, info.loadLabel(pm).toString(), icon)
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun safeStart(context: Context, intent: Intent): Boolean = runCatching {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess
}
