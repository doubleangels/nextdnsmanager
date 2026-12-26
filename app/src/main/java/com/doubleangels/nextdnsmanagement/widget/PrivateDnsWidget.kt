package com.doubleangels.nextdnsmanagement.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.doubleangels.nextdnsmanagement.R

/** A one-tap "Open Private DNS settings" widget. It reads nothing, so it never needs an update. */
class PrivateDnsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_private_dns)
        val intent = Intent(context, WidgetActionActivity::class.java).setAction(WidgetActionActivity.ACTION_SETTINGS)
        views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        ownWidgetIds(context, manager, PrivateDnsWidget::class.java, ids).forEach { manager.updateAppWidget(it, views) }
    }
}
