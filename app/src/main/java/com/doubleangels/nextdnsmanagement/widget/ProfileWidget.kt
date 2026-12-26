package com.doubleangels.nextdnsmanagement.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.MainActivity
import com.doubleangels.nextdnsmanagement.NextDnsApplication
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.vault.VaultResult
import com.doubleangels.nextdnsmanagement.core.widget.WidgetRow
import com.doubleangels.nextdnsmanagement.core.widget.WidgetRows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the profile widget shows. */
sealed interface WidgetContent {
    data class Rows(val rows: List<WidgetRow>) : WidgetContent

    /** Signed out, or the profiles were never loaded. */
    data object Empty : WidgetContent

    /** The vault cannot be read now, usually because the device is locked. */
    data object Unavailable : WidgetContent
}

/**
 * The profile widget (#626). It lists the active account's profiles and marks
 * the one Private DNS uses. A tap copies that profile's DNS-over-TLS hostname
 * and opens network settings, since the app never changes Private DNS (D13).
 */
class ProfileWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, requested: IntArray) {
        val ids = ownWidgetIds(context, manager, ProfileWidget::class.java, requested)
        if (ids.isEmpty()) return
        val graph = (context.applicationContext as NextDnsApplication).graph
        val pending = goAsync()
        graph.scope.launch {
            try {
                update(context, graph, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_COPY: String = "com.doubleangels.nextdnsmanagement.widget.COPY"
        const val ACTION_OPEN: String = "com.doubleangels.nextdnsmanagement.widget.OPEN"
        const val EXTRA_ACCOUNT: String = "account"
        const val EXTRA_PROFILE: String = "profile"

        private val COMPACT = SizeF(110f, 40f)
        private val LIST = SizeF(180f, 110f)

        /** Redraws every profile widget. Cheap when none is placed. */
        suspend fun updateAll(context: Context, graph: AppGraph) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ProfileWidget::class.java))
            if (ids.isNotEmpty()) update(context, graph, manager, ids)
        }

        private suspend fun update(context: Context, graph: AppGraph, manager: AppWidgetManager, ids: IntArray) {
            val content = withContext(Dispatchers.IO) { read(graph) }
            val views = views(context, content)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        /** Reads only the profile index, never an API key. */
        fun read(graph: AppGraph): WidgetContent {
            val view = when (val result = graph.vault.readIndex()) {
                is VaultResult.Failed -> return WidgetContent.Unavailable
                is VaultResult.Ok -> result.value
            }
            val rows = WidgetRows.build(
                view = view,
                account = graph.preferences.activeAccount(),
                privateDnsHostname = graph.privateDns.current().serverName,
                showNamesWhenLocked = graph.preferences.widgetShowsNames,
            )
            return if (rows.isEmpty()) WidgetContent.Empty else WidgetContent.Rows(rows)
        }

        fun views(context: Context, content: WidgetContent): RemoteViews =
            RemoteViews(mapOf(COMPACT to compact(context, content), LIST to list(context, content)))

        private fun list(context: Context, content: WidgetContent): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_profiles)
            val rows = (content as? WidgetContent.Rows)?.rows.orEmpty()
            views.setOnClickPendingIntent(R.id.widget_title, openApp(context, rows))
            if (rows.isEmpty()) {
                views.setViewVisibility(R.id.widget_list, View.GONE)
                views.setViewVisibility(R.id.widget_hint, View.GONE)
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setTextViewText(R.id.widget_empty, context.getString(content.message()))
                views.setOnClickPendingIntent(R.id.widget_empty, openApp(context, rows))
                return views
            }
            val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
            rows.forEachIndexed { i, row -> items.addItem(i.toLong(), row(context, row)) }
            views.setRemoteAdapter(R.id.widget_list, items.build())
            views.setPendingIntentTemplate(R.id.widget_list, copyTemplate(context))
            return views
        }

        private fun row(context: Context, row: WidgetRow): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_profile_row)
            val label = row.label(context)
            views.setTextViewText(R.id.widget_row_name, label)
            if (row.inUse) {
                views.setInt(R.id.widget_row, "setBackgroundResource", R.drawable.widget_row_in_use)
                views.setTextColor(R.id.widget_row_name, context.getColor(R.color.widget_on_accent))
                views.setViewVisibility(R.id.widget_row_status, View.VISIBLE)
                // The profile in use gets the strong badge and a check in place of the copy icon.
                views.setInt(R.id.widget_row_icon, "setBackgroundResource", R.drawable.widget_row_badge_in_use)
                views.setColorStateList(R.id.widget_row_icon, "setImageTintList", R.color.widget_on_strong)
                views.setImageViewResource(R.id.widget_row_action, R.drawable.ic_widget_check)
                views.setColorStateList(R.id.widget_row_action, "setImageTintList", R.color.widget_on_accent)
            }
            val action = context.getString(R.string.widget_copy_action, label)
            views.setContentDescription(R.id.widget_row, if (row.inUse) context.getString(R.string.widget_in_use_description, action) else action)
            views.setOnClickFillInIntent(R.id.widget_row, Intent().putTarget(row))
            return views
        }

        private fun compact(context: Context, content: WidgetContent): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_profiles_compact)
            val rows = (content as? WidgetContent.Rows)?.rows.orEmpty()
            val row = rows.firstOrNull { it.inUse } ?: rows.firstOrNull()
            if (row == null) {
                views.setTextViewText(R.id.widget_compact_name, context.getString(R.string.widget_profiles_title))
                views.setTextViewText(R.id.widget_compact_status, context.getString(content.message()))
                views.setOnClickPendingIntent(android.R.id.background, openApp(context, rows))
                return views
            }
            views.setTextViewText(R.id.widget_compact_name, row.label(context))
            views.setTextViewText(R.id.widget_compact_status, context.getString(if (row.inUse) R.string.widget_compact_in_use else R.string.widget_compact_copy))
            views.setOnClickPendingIntent(android.R.id.background, copy(context, row))
            return views
        }

        private fun WidgetContent.message(): Int = when (this) {
            WidgetContent.Unavailable -> R.string.widget_unavailable
            else -> R.string.widget_empty
        }

        private fun WidgetRow.label(context: Context): String = name ?: context.getString(R.string.widget_profile_number, number)

        private fun Intent.putTarget(row: WidgetRow): Intent =
            putExtra(EXTRA_ACCOUNT, row.account.value).putExtra(EXTRA_PROFILE, row.profile.value)

        /** Rows fill in their account and profile, so the template must be mutable. Its target is explicit. */
        private fun copyTemplate(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_TEMPLATE,
            Intent(context, WidgetActionActivity::class.java).setAction(ACTION_COPY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )

        private fun copy(context: Context, row: WidgetRow): PendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_COMPACT,
            Intent(context, WidgetActionActivity::class.java).setAction(ACTION_COPY).putTarget(row),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Opens the app on the profile in use, if any. App lock still comes first. */
        private fun openApp(context: Context, rows: List<WidgetRow>): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).setAction(ACTION_OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val row = rows.firstOrNull { it.inUse } ?: rows.firstOrNull()
            row?.let { intent.putTarget(it) }
            return PendingIntent.getActivity(context, REQUEST_OPEN, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private const val REQUEST_TEMPLATE = 1
        private const val REQUEST_COMPACT = 2
        private const val REQUEST_OPEN = 3
    }
}
