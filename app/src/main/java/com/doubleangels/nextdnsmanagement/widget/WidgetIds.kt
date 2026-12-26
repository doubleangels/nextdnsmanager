package com.doubleangels.nextdnsmanagement.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * The widget receivers must be exported for the system to reach them, so any app
 * can send them an update with made-up IDs. Only IDs the system holds for
 * [provider] are updated (section 7.2).
 */
internal fun ownWidgetIds(context: Context, manager: AppWidgetManager, provider: Class<*>, requested: IntArray): IntArray {
    val own = manager.getAppWidgetIds(ComponentName(context, provider)).toSet()
    return requested.filter { it in own }.toIntArray()
}
