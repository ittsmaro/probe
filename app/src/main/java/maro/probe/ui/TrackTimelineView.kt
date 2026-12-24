package maro.probe.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import maro.probe.R
import maro.probe.data.Timecode
import maro.probe.data.TrackBar

/** The track timeline: timecodes across the top, one bar per stream sized against the file. */
class TrackTimelineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var bars: List<TrackBar> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var totalSec: Double = 0.0
        set(value) {
            field = value
            invalidate()
        }

    var fps: Double? = null
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private fun dp(value: Float) = value * density

    private val textColor = context.getColor(R.color.text)
    private val mutedColor = context.getColor(R.color.text_muted)
    private val hairlineColor = context.getColor(R.color.hairline)
    private val mono: Typeface = Typeface.MONOSPACE
    private val plex: Typeface = resources.getFont(R.font.plex_medium)

    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(9f)
        color = mutedColor
        typeface = mono
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(11f)
        color = textColor
        typeface = plex
    }
    private val endPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dp(9f)
        color = mutedColor
        typeface = mono
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = hairlineColor
        strokeWidth = dp(1f)
    }
    private val videoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        style = Paint.Style.FILL
    }
    private val audioPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedColor
        style = Paint.Style.FILL
    }

    /** A short clock label: the full timecode is too wide for four ticks on a phone. */
    private fun axisLabel(seconds: Double): String {
        val last = totalSec.toInt()
        val whole = Math.round(seconds).toInt().coerceAtMost(last)
        return String.format(java.util.Locale.US, "%d:%02d", whole / 60, whole % 60)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = dp(30f) + dp(16f) + bars.size * dp(34f) + dp(6f) + paddingTop + paddingBottom
        setMeasuredDimension(width, resolveSize(height.toInt(), heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (totalSec <= 0.0) return
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        val startX = paddingLeft.toFloat()
        val endX = width - paddingRight.toFloat()
        val span = endX - startX

        fun xAt(seconds: Double): Float {
            val fraction = (seconds / totalSec).coerceIn(0.0, 1.0)
            return if (rtl) endX - (span * fraction).toFloat() else startX + (span * fraction).toFloat()
        }

        val axisY = paddingTop + dp(30f)

        val steps = 4
        for (i in 0..steps) {
            val seconds = totalSec * i / steps
            val x = xAt(seconds)
            canvas.drawLine(x, axisY - dp(6f), x, axisY + dp(2f), linePaint)
            tickPaint.textAlign = when {
                i == 0 && !rtl -> Paint.Align.LEFT
                i == steps && !rtl -> Paint.Align.RIGHT
                i == 0 && rtl -> Paint.Align.RIGHT
                i == steps && rtl -> Paint.Align.LEFT
                else -> Paint.Align.CENTER
            }
            canvas.drawText(axisLabel(seconds), x, paddingTop + dp(9f), tickPaint)
        }
        canvas.drawLine(startX, axisY, endX, axisY, linePaint)

        val barHeight = dp(6f)
        bars.forEachIndexed { index, bar ->
            val rowTop = axisY + dp(12f) + index * dp(34f)
            val labelY = rowTop + dp(9f)
            labelPaint.textAlign = if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT
            endPaint.textAlign = if (rtl) Paint.Align.LEFT else Paint.Align.RIGHT
            val labelX = if (rtl) endX else startX
            val endLabelX = if (rtl) startX else endX
            canvas.drawText(bar.label + " · " + bar.codec, labelX, labelY, labelPaint)
            canvas.drawText(Timecode.of(bar.endSec, fps) ?: "", endLabelX, labelY, endPaint)

            val barTop = labelY + dp(6f)
            val barEnd = xAt(bar.endSec)
            val origin = if (rtl) endX else startX
            val left = minOf(origin, barEnd)
            val right = maxOf(origin, barEnd)
            val rect = RectF(left, barTop, right, barTop + barHeight)
            val radius = barHeight / 2f
            if (bar.isVideo) {
                canvas.drawRoundRect(rect, radius, radius, videoPaint)
            } else {
                canvas.drawRoundRect(rect, radius, radius, audioPaint)
            }
        }
    }
}
