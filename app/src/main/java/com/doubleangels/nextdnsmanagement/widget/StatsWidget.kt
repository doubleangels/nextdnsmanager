package com.doubleangels.nextdnsmanagement.widget

import com.doubleangels.nextdnsmanagement.tile.LogsTile
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import android.view.View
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
        // The profile name and protection badge read the profile index, so off the main thread.
        val pending = goAsync()
        graph.scope.launch(Dispatchers.IO) {
            try {
                val views = views(context, graph)
                ownWidgetIds(context, manager, StatsWidget::class.java, ids).forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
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
            // Protection status (spec 8): the selected profile's name, when names may show, and
            // whether this device's Private DNS uses it.
            val account = prefs.activeAccount()
            val selected = account?.let(prefs::selectedProfile)
            val row = (ProfileWidget.read(graph) as? WidgetContent.Rows)?.rows?.firstOrNull { it.account == account && it.profile == selected }
            val period = context.getString(R.string.widget_stats_title)
            views.setTextViewText(R.id.widget_stats_title, row?.name?.let { "$it · $period" } ?: period)
            if (row == null) {
                views.setViewVisibility(R.id.widget_stats_badge, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_stats_badge, View.VISIBLE)
                views.setTextViewText(R.id.widget_stats_badge, context.getString(if (row.inUse) R.string.overview_protected else R.string.overview_not_protected))
                views.setTextColor(R.id.widget_stats_badge, context.getColor(if (row.inUse) R.color.widget_allowed else R.color.widget_text_secondary))
            }
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 3, open, PendingIntent.FLAG_IMMUTABLE))
            val logs = Intent(context, MainActivity::class.java).setAction(LogsTile.ACTION_OPEN_LOGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(R.id.widget_stats_logs, PendingIntent.getActivity(context, 4, logs, PendingIntent.FLAG_IMMUTABLE))
            return views
        }
    }
}
