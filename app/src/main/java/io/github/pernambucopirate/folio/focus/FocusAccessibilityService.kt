package io.github.pernambucopirate.folio.focus

import io.github.pernambucopirate.folio.i18n.tr
import io.github.pernambucopirate.folio.i18n.I18n
import io.github.pernambucopirate.folio.i18n.LanguageStore

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.pernambucopirate.folio.MainActivity
import java.util.Locale

/**
 * Modo foco pesado. Roda em um processo próprio (":bloqueio") e só lê um arquivo de estado
 * escrito pelo app, então uma falha no app não desliga a acessibilidade.
 *
 * Quando um app não liberado aparece, cobre a tela com uma camada de bloqueio
 * (TYPE_ACCESSIBILITY_OVERLAY, que não depende de permissões extras) e tenta trazer o
 * Folio de volta. Não lê o conteúdo de nenhuma tela: usa só o nome do pacote dos eventos.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlay: View? = null
    private var timerText: TextView? = null
    private var titleText: TextView? = null

    private var state = BlockState(0L, 0L, "", emptySet())
    private var stateStamp = -1L
    private var stateCheckedAt = 0L

    private var alwaysAllowed: Set<String> = emptySet()
    private var inputMethods: Set<String> = emptySet()
    private var alwaysAllowedAt = 0L

    /** Último app em primeiro plano (ignorando barra de status, teclado e diálogos do sistema). */
    private var foreground: String? = null

    private val ticker = object : Runnable {
        override fun run() {
            safe {
                val now = System.currentTimeMillis()
                if (overlay != null) {
                    if (!currentState(force = true).blocking(now)) hideOverlay() else updateTimer(now)
                }
            }
            if (overlay != null) handler.postDelayed(this, 1000L)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            safe {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> hideOverlay()
                    Intent.ACTION_USER_PRESENT -> {
                        val fg = foreground
                        if (fg != null && isBlockedPackage(fg) && currentState(force = true).blocking(System.currentTimeMillis())) {
                            showOverlay()
                        }
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        safe {
            windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
            else registerReceiver(screenReceiver, filter)
        }
    }

    override fun onDestroy() {
        safe { unregisterReceiver(screenReceiver) }
        safe { hideOverlay() }
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        safe { handle(event ?: return@safe) }
    }

    private fun handle(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        val type = event.eventType
        val now = System.currentTimeMillis()
        val st = currentState(force = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)

        if (!st.blocking(now)) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && !isNeutral(pkg)) foreground = pkg
            hideOverlay()
            return
        }

        // Nosso próprio app: só conta quando é a tela principal (a camada de bloqueio também é "nossa").
        if (pkg == packageName) {
            if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.className?.toString() == MainActivity::class.java.name) {
                foreground = pkg
                hideOverlay()
            }
            return
        }

        if (isNeutral(pkg)) {
            // Barra de notificações, teclado, diálogos do sistema: mantém como está.
            if (isKeyguardLocked()) hideOverlay()
            return
        }

        val blocked = isBlockedPackage(pkg)
        when (type) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                foreground = pkg
                if (blocked) block(st) else hideOverlay()
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> {
                // Interação do usuário: esse app está na frente, mesmo que o sistema não tenha avisado a troca.
                foreground = pkg
                if (blocked) block(st)
            }
            else -> {
                if (blocked && pkg == foreground) block(st)
            }
        }
    }

    private fun block(st: BlockState) {
        if (overlay != null) return
        showOverlay()
        FocusBridge.incrementBlocked(this, st.sessionId)
        bringAppToFront()
    }

    // ---------- Regras ----------

    private fun currentState(force: Boolean): BlockState {
        val now = System.currentTimeMillis()
        if (force || now - stateCheckedAt > 500L) {
            stateCheckedAt = now
            val stamp = FocusBridge.stateLastModified(this)
            if (stamp != stateStamp) {
                stateStamp = stamp
                state = FocusBridge.read(this)
            }
        }
        return state
    }

    private fun refreshAllowed() {
        val now = System.currentTimeMillis()
        if (alwaysAllowed.isEmpty() || now - alwaysAllowedAt > 60_000L) {
            alwaysAllowed = FocusSystem.alwaysAllowed(this)
            inputMethods = FocusSystem.inputMethods(this)
            alwaysAllowedAt = now
        }
    }

    /** Pacotes que não indicam troca de app (sobreposições do sistema e teclados). */
    private fun isNeutral(pkg: String): Boolean {
        refreshAllowed()
        return pkg == "com.android.systemui" || pkg == "android" || pkg in inputMethods
    }

    private fun isBlockedPackage(pkg: String): Boolean {
        refreshAllowed()
        return pkg != packageName && !isNeutral(pkg) && pkg !in alwaysAllowed && pkg !in state.allowed
    }

    private fun isKeyguardLocked(): Boolean =
        (getSystemService(KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    // ---------- Ações ----------

    private fun bringAppToFront() {
        safe {
            startActivity(
                Intent(this, MainActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            )
        }
    }

    private fun openDialer() {
        safe { startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    // ---------- Camada de bloqueio ----------

    private fun showOverlay() {
        if (overlay != null) return
        val wm = windowManager ?: return
        runCatching { LanguageStore.refreshIfChanged(this) }
        val view = buildOverlay()
        view.layoutDirection = if (I18n.isRtl) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            wm.addView(view, lp)
            overlay = view
            updateTimer(System.currentTimeMillis())
            handler.removeCallbacks(ticker)
            handler.post(ticker)
        } catch (e: Exception) {
            overlay = null
        }
    }

    private fun hideOverlay() {
        val view = overlay ?: return
        overlay = null
        timerText = null
        titleText = null
        handler.removeCallbacks(ticker)
        safe { windowManager?.removeViewImmediate(view) }
    }

    private fun updateTimer(now: Long) {
        val left = (state.blockUntil - now).coerceAtLeast(0L) / 1000L
        val h = left / 3600
        val m = (left % 3600) / 60
        val s = left % 60
        timerText?.text = if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
        titleText?.text = if (state.title.isNotBlank()) tr("Hora de ler \"{0}\"", state.title) else tr("Hora de ler")
    }

    private fun buildOverlay(): View {
        val ctx = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault)
        val dp = resources.displayMetrics.density
        fun px(v: Int) = (v * dp).toInt()
        fun text(value: String, sizeSp: Float, color: Int, bold: Boolean = false) = TextView(ctx).apply {
            text = value
            textSize = sizeSp
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        fun pill(value: String, bg: Int, fg: Int, onClick: () -> Unit) = TextView(ctx).apply {
            text = value
            textSize = 17f
            setTextColor(fg)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(px(28), px(14), px(28), px(14))
            background = GradientDrawable().apply { cornerRadius = px(28).toFloat(); setColor(bg) }
            isClickable = true
            setOnClickListener { safe(onClick) }
        }

        val root = object : FrameLayout(ctx) {
            // Engole o botão Voltar enquanto o bloqueio estiver na tela.
            override fun dispatchKeyEvent(event: KeyEvent): Boolean =
                if (event.keyCode == KeyEvent.KEYCODE_BACK) true else super.dispatchKeyEvent(event)
        }.apply {
            setBackgroundColor(0xF7102624.toInt())
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
        }
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(px(32), px(32), px(32), px(32))
        }
        val gold = 0xFFF0B46A.toInt()
        val white = 0xFFFFFFFF.toInt()
        val soft = 0xCCFFFFFF.toInt()

        column.addView(text("📖", 64f, white))
        column.addView(text(tr("Modo foco pesado"), 26f, white, bold = true).apply { setPadding(0, px(12), 0, px(4)) })
        titleText = text(tr("Hora de ler"), 17f, soft).also { column.addView(it) }
        column.addView(text(tr("faltam"), 15f, soft).apply { setPadding(0, px(28), 0, 0) })
        timerText = text("--:--", 56f, gold, bold = true).also { column.addView(it) }
        column.addView(
            pill(tr("Voltar para o livro"), gold, 0xFF2E1600.toInt()) {
                hideOverlay()
                bringAppToFront()
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = px(36)
            },
        )
        column.addView(
            pill(tr("📞 Telefone"), 0x33FFFFFF, white) { hideOverlay(); openDialer() },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = px(14)
            },
        )
        column.addView(
            text(tr("Os outros apps voltam a funcionar quando o tempo acabar.\nLigações de emergência continuam liberadas."), 13f, soft)
                .apply { setPadding(0, px(28), 0, 0) },
        )
        root.addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        return root
    }

    private fun safe(block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            // O serviço nunca pode cair: uma falha aqui faria o Android desligar a acessibilidade.
        }
    }
}
