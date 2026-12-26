package com.doubleangels.nextdnsmanagement.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.widget.RemoteViews
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.MainActivity
import com.doubleangels.nextdnsmanagement.NextDnsApplication
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.alerts.Alerts
import java.text.NumberFormat

/**
 * Queries in the last 24 hours and the blocked share. The background check reads
 * the numbers every 15 minutes while a widget is placed, and the widget shows the
 * last ones it read, with their time.
 */
class StatsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val graph = (context.applicationContext as NextDnsApplication).graph
        val views = views(context, graph)
        ownWidgetIds(context, manager, StatsWidget::class.java, ids).forEach { manager.updateAppWidget(it, views) }
    }

    override fun onEnabled(context: Context) {
        val graph = (context.applicationContext as NextDnsApplication).graph
        Alerts.sync(context, graph)
        Alerts.runOnce(context)
    }

    override fun onDisabled(context: Context) {
        Alerts.sync(context, (context.applicationContext as NextDnsApplication).graph)
    }

    companion object {
        fun installed(context: Context): Boolean =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, StatsWidget::class.java)).isNotEmpty()

        fun updateAll(context: Context, graph: AppGraph) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StatsWidget::class.java))
            if (ids.isEmpty()) return
            val views = views(context, graph)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        fun views(context: Context, graph: AppGraph): RemoteViews {
            val prefs = graph.preferences
            val views = RemoteViews(context.packageName, R.layout.widget_stats)
            val total = prefs.statsTotal
            val blocked = prefs.statsBlocked
            val format = NumberFormat.getIntegerInstance()
            val percent = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
            if (total < 0) {
                views.setTextViewText(R.id.widget_stats_total, "–")
                views.setTextViewText(R.id.widget_stats_blocked, context.getString(R.string.widget_stats_empty))
                views.setProgressBar(R.id.widget_stats_bar, 1000, 0, false)
                views.setTextViewText(R.id.widget_stats_updated, "")
            } else {
                val share = if (total > 0) blocked.toDouble() / total else 0.0
                views.setTextViewText(R.id.widget_stats_total, format.format(total))
                views.setTextViewText(R.id.widget_stats_blocked, context.getString(R.string.widget_stats_blocked, format.format(blocked), percent.format(share)))
                views.setProgressBar(R.id.widget_stats_bar, 1000, (share * 1000).toInt(), false)
                val updated = DateUtils.formatDateTime(context, prefs.statsUpdatedAt, DateUtils.FORMAT_SHOW_TIME)
                views.setTextViewText(R.id.widget_stats_updated, context.getString(R.string.widget_stats_updated, updated))
            }
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 3, open, PendingIntent.FLAG_IMMUTABLE))
            return views
        }
    }
}
