package com.doubleangels.nextdnsmanagement.widget

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.doubleangels.nextdnsmanagement.R

/**
 * The widget layouts as a launcher would show them. A ListView has no adapter here,
 * so the rows are inflated into a plain column in its place, styled as ProfileWidget does.
 */
@Composable
private fun Widgets() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AndroidView(modifier = Modifier.size(width = 280.dp, height = 320.dp), factory = { context ->
            val inflater = LayoutInflater.from(context)
            val root = inflater.inflate(R.layout.widget_profiles, null) as LinearLayout
            val list = root.findViewById<View>(R.id.widget_list)
            val index = root.indexOfChild(list)
            root.removeView(list)
            val rows = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            listOf("Home" to true, "Kids" to false, "Work laptop" to false).forEach { (name, inUse) ->
                val row = inflater.inflate(R.layout.widget_profile_row, rows, false)
                row.findViewById<TextView>(R.id.widget_row_name).text = name
                if (inUse) {
                    row.setBackgroundResource(R.drawable.widget_row_in_use)
                    row.findViewById<TextView>(R.id.widget_row_name).setTextColor(context.getColor(R.color.widget_on_accent))
                    row.findViewById<View>(R.id.widget_row_status).visibility = View.VISIBLE
                    row.findViewById<ImageView>(R.id.widget_row_icon).apply {
                        setBackgroundResource(R.drawable.widget_row_badge_in_use)
                        imageTintList = ColorStateList.valueOf(context.getColor(R.color.widget_on_strong))
                    }
                    row.findViewById<ImageView>(R.id.widget_row_action).apply {
                        setImageResource(R.drawable.ic_widget_check)
                        imageTintList = ColorStateList.valueOf(context.getColor(R.color.widget_on_accent))
                    }
                }
                rows.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (6 * context.resources.displayMetrics.density).toInt() })
            }
            root.addView(rows, index, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            root
        })
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AndroidView(modifier = Modifier.size(width = 200.dp, height = 72.dp), factory = { context ->
                LayoutInflater.from(context).inflate(R.layout.widget_profiles_compact, null).apply {
                    findViewById<TextView>(R.id.widget_compact_name).text = "Home"
                    findViewById<TextView>(R.id.widget_compact_status).setText(R.string.widget_compact_in_use)
                }
            })
            AndroidView(modifier = Modifier.size(72.dp), factory = { context ->
                LayoutInflater.from(context).inflate(R.layout.widget_private_dns, null)
            })
        }
        AndroidView(modifier = Modifier.size(width = 180.dp, height = 190.dp), factory = { context ->
            LayoutInflater.from(context).inflate(R.layout.widget_stats, null).apply {
                findViewById<TextView>(R.id.widget_stats_title).text = "Home · " + context.getString(R.string.widget_stats_title)
                findViewById<TextView>(R.id.widget_stats_badge).apply { visibility = android.view.View.VISIBLE; setText(R.string.overview_protected) }
                findViewById<TextView>(R.id.widget_stats_total).text = "31,450"
                findViewById<TextView>(R.id.widget_stats_blocked).text = context.getString(R.string.widget_stats_blocked, "5,904", "18.8%")
                findViewById<android.widget.ProgressBar>(R.id.widget_stats_bar).progress = 188
                findViewById<TextView>(R.id.widget_stats_updated).text = context.getString(R.string.widget_stats_updated, "9:41 AM")
            }
        })
    }
}

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFF8E9AAF, widthDp = 320, heightDp = 700)
@Composable
internal fun WidgetsLight() = Widgets()

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFF2B3040, widthDp = 320, heightDp = 700, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun WidgetsDark() = Widgets()
