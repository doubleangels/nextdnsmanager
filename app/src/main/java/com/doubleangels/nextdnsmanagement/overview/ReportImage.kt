package com.doubleangels.nextdnsmanagement.overview

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.core.alerts.Change
import com.doubleangels.nextdnsmanagement.core.alerts.StatusTotals
import com.doubleangels.nextdnsmanagement.core.analytics.Breakdown
import com.doubleangels.nextdnsmanagement.core.analytics.Overview
import java.io.File
import java.text.NumberFormat
import kotlin.math.abs

/** The colours of the report, taken from the app's theme when it is shared. */
data class ReportColors(val background: Int, val content: Int, val muted: Int, val accent: Int, val blocked: Int, val card: Int)

/**
 * A picture of the Overview to share: total queries, the blocked share, the trend and
 * the top block reasons. It holds no domain, device, IP or profile name, so sharing it
 * says nothing about who browsed what.
 */
object ReportImage {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    fun render(context: Context, overview: Overview, rangeLabel: String, colors: ReportColors): Bitmap {
        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)
        val res = context.resources
        val numbers = NumberFormat.getIntegerInstance()
        val percent = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
        val totals = StatusTotals.of(overview[Breakdown.Status].valueOrNull.orEmpty())
        // The app's own faces, so the image matches the Dashboard. System sans if one fails to load.
        val bold = runCatching { res.getFont(R.font.google_sans_flex_bold) }.getOrDefault(Typeface.create(Typeface.DEFAULT, 800, false))
        val medium = runCatching { res.getFont(R.font.google_sans_flex_medium) }.getOrDefault(Typeface.create(Typeface.DEFAULT, 500, false))
        fun paint(color: Int, size: Float, face: Typeface = medium) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = face
        }

        canvas.drawColor(colors.background)
        val pad = 80f
        var y = 150f
        canvas.drawText(res.getString(R.string.report_title), pad, y, paint(colors.content, 64f, bold))
        y += 60f
        canvas.drawText(rangeLabel, pad, y, paint(colors.muted, 38f))

        // Total queries, then the blocked count in red.
        y += 170f
        canvas.drawText(numbers.format(totals.total), pad, y, paint(colors.content, 150f, bold))
        y += 60f
        canvas.drawText(res.getString(R.string.overview_total_queries), pad, y, paint(colors.muted, 38f))
        overview.previousTotals?.let { previous ->
            Change(totals.total, previous.values.sum()).ratio?.let { ratio ->
                val arrow = if (ratio >= 0) "▲" else "▼"
                val text = "$arrow ${percent.format(abs(ratio))}  " + res.getString(R.string.report_vs_previous)
                canvas.drawText(text, pad + 420f, y, paint(colors.muted, 34f))
            }
        }

        y += 110f
        val share = totals.blockedShare ?: 0.0
        canvas.drawText(res.getString(R.string.report_blocked, numbers.format(totals.blocked), percent.format(share)), pad, y, paint(colors.blocked, 52f, bold))
        y += 40f
        val track = RectF(pad, y, WIDTH - pad, y + 28f)
        canvas.drawRoundRect(track, 14f, 14f, paint(colors.card, 0f))
        canvas.drawRoundRect(RectF(pad, y, pad + (WIDTH - 2 * pad) * share.toFloat().coerceIn(0f, 1f), y + 28f), 14f, 14f, paint(colors.blocked, 0f))

        // The trend of all queries over the range.
        y += 90f
        val chart = RectF(pad, y, WIDTH - pad, y + 300f)
        canvas.drawRoundRect(chart, 40f, 40f, paint(colors.card, 0f))
        overview.series.valueOrNull?.let { series ->
            val points = series.times.indices.map { i -> series.rows.sumOf { it.queries.getOrElse(i) { 0L } } }
            val max = points.maxOrNull()?.takeIf { it > 0 } ?: return@let
            if (points.size < 2) return@let
            val inner = RectF(chart.left + 40f, chart.top + 40f, chart.right - 40f, chart.bottom - 40f)
            val step = inner.width() / (points.size - 1)
            val line = Path()
            points.forEachIndexed { i, v ->
                val px = inner.left + i * step
                val py = inner.bottom - inner.height() * v / max
                if (i == 0) line.moveTo(px, py) else line.lineTo(px, py)
            }
            val area = Path(line).apply {
                lineTo(inner.right, inner.bottom)
                lineTo(inner.left, inner.bottom)
                close()
            }
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, inner.top, 0f, inner.bottom, withAlpha(colors.accent, 0x66), withAlpha(colors.accent, 0x05), Shader.TileMode.CLAMP)
            }
            canvas.drawPath(area, fill)
            canvas.drawPath(line, paint(colors.accent, 0f).apply {
                style = Paint.Style.STROKE
                strokeWidth = 8f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            })
        }

        // Why queries were blocked: list names, nothing about the queries themselves.
        y = chart.bottom + 90f
        val reasons = overview[Breakdown.Reasons].valueOrNull.orEmpty().sortedByDescending { it.queries }.take(3)
        if (reasons.isNotEmpty()) {
            canvas.drawText(res.getString(R.string.overview_block_reasons), pad, y, paint(colors.content, 42f, bold))
            reasons.forEach { row ->
                y += 64f
                canvas.drawText(row.label ?: row.key, pad, y, paint(colors.content, 36f))
                val count = numbers.format(row.queries)
                val countPaint = paint(colors.blocked, 36f, bold)
                canvas.drawText(count, WIDTH - pad - countPaint.measureText(count), y, countPaint)
            }
        }

        canvas.drawText(res.getString(R.string.report_footer), pad, HEIGHT - 70f, paint(colors.muted, 30f))
        return bitmap
    }

    /** Writes the picture to the app's cache and opens the share sheet. Each share replaces the last picture. */
    fun share(context: Context, bitmap: Bitmap) {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "nextdns-report.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.reports", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, context.getString(R.string.report_share)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)
}
