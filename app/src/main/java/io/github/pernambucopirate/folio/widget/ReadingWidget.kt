package io.github.pernambucopirate.folio.widget

import io.github.pernambucopirate.folio.i18n.tr

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import io.github.pernambucopirate.folio.FolioApp
import io.github.pernambucopirate.folio.MainActivity
import io.github.pernambucopirate.folio.R
import io.github.pernambucopirate.folio.data.LibraryData
import io.github.pernambucopirate.folio.data.LibraryOps
import io.github.pernambucopirate.folio.data.StatsEngine

/** Widget da tela inicial: sequência, meta do dia e livro atual com botões de +páginas. */
class ReadingWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        runCatching { WidgetUpdater.update(context) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_ADD) return
        val bookId = intent.getStringExtra(EXTRA_BOOK) ?: return
        val amount = intent.getIntExtra(EXTRA_AMOUNT, 5)
        val app = context.applicationContext as? FolioApp ?: return
        runCatching {
            app.repository.mutate { LibraryOps.quickAdd(it, bookId, amount, System.currentTimeMillis()) }
            WidgetUpdater.update(context)
        }
    }

    companion object {
        const val ACTION_ADD = "io.github.pernambucopirate.folio.WIDGET_ADICIONAR"
        const val EXTRA_BOOK = "livro"
        const val EXTRA_AMOUNT = "quantidade"
    }
}

object WidgetUpdater {
    private var lastKey: String? = null

    fun update(context: Context, data: LibraryData? = null, force: Boolean = true) {
        val app = context.applicationContext as? FolioApp ?: return
        val d = data ?: app.repository.data.value
        val mgr = AppWidgetManager.getInstance(context) ?: return
        val ids = mgr.getAppWidgetIds(ComponentName(context, ReadingWidget::class.java))
        if (ids == null || ids.isEmpty()) return
        val views = build(context, d)
        val key = views.second
        if (!force && key == lastKey) return
        lastKey = key
        mgr.updateAppWidget(ids, views.first)
    }

    private fun build(context: Context, d: LibraryData): Pair<RemoteViews, String> {
        val e = StatsEngine(d)
        val v = RemoteViews(context.packageName, R.layout.widget_reading)
        val open = PendingIntent.getActivity(
            context, 30,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        v.setOnClickPendingIntent(R.id.widget_root, open)
        v.setTextViewText(R.id.widget_streak, "🔥 ${e.currentStreak}")
        v.setTextViewText(R.id.widget_freezes, "❄ ${d.streakFreezes}")
        v.setViewVisibility(R.id.widget_freezes, if (d.streakFreezes > 0) View.VISIBLE else View.GONE)
        v.setTextViewText(R.id.widget_today, tr("{0}/{1} pág. hoje", e.todayPages, e.goal))
        v.setProgressBar(R.id.widget_goal_bar, 100, (e.todayPages * 100 / e.goal).coerceIn(0, 100), false)

        val book = LibraryOps.currentBook(d)
        if (book == null || book.totalPages <= 0) {
            v.setTextViewText(R.id.widget_title, if (d.books.isEmpty()) tr("Adicione um livro no Folio") else tr("Nenhuma leitura em andamento"))
            v.setViewVisibility(R.id.widget_book_row, View.GONE)
            v.setViewVisibility(R.id.widget_book_bar, View.GONE)
            return v to "none|${e.currentStreak}|${d.streakFreezes}|${e.todayPages}|${e.goal}|${d.books.size}"
        }
        v.setViewVisibility(R.id.widget_book_row, View.VISIBLE)
        v.setViewVisibility(R.id.widget_book_bar, View.VISIBLE)
        v.setTextViewText(R.id.widget_title, book.title)
        v.setTextViewText(R.id.widget_percent, book.percentText)
        v.setTextViewText(R.id.widget_pages, book.pageText)
        v.setProgressBar(R.id.widget_book_bar, 1000, (book.progress * 1000).toInt(), false)

        val small = if (book.trackByPercent) 1 else 5
        val big = if (book.trackByPercent) 5 else 10
        val unit = if (book.trackByPercent) "%" else ""
        v.setTextViewText(R.id.widget_btn_small, "+$small$unit")
        v.setTextViewText(R.id.widget_btn_big, "+$big$unit")
        v.setOnClickPendingIntent(R.id.widget_btn_small, addIntent(context, book.id, small, 31))
        v.setOnClickPendingIntent(R.id.widget_btn_big, addIntent(context, book.id, big, 32))
        return v to "${book.id}|${book.percentText}|${book.pageText}|${book.title}|${e.currentStreak}|${d.streakFreezes}|${e.todayPages}|${e.goal}"
    }

    private fun addIntent(context: Context, bookId: String, amount: Int, req: Int): PendingIntent = PendingIntent.getBroadcast(
        context, req,
        Intent(context, ReadingWidget::class.java)
            .setAction(ReadingWidget.ACTION_ADD)
            .putExtra(ReadingWidget.EXTRA_BOOK, bookId)
            .putExtra(ReadingWidget.EXTRA_AMOUNT, amount),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
