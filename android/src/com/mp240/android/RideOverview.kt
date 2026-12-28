// SPDX-License-Identifier: GPL-3.0-only
package com.mp240.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import com.mp240.exercise.Range
import com.mp240.exercise.RideSummary
import java.util.Locale

/**
 * The ride's numbers, shown full screen when the video ends: time, distance and calories, then the
 * average, lowest and highest speed, cadence and resistance. A tap (or OK, see [PlayerActivity])
 * closes it. Sized from the view's height, like [RideHud].
 */
@SuppressLint("ViewConstructor")
class RideOverview(context: Context, typeface: Typeface, private val ride: RideSummary) : View(context) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface }
    private val miles = Locale.getDefault().country in MILES_COUNTRIES

    init {
        setBackgroundColor(BACKGROUND)
        isClickable = true // and so keeps taps from the player underneath
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val u = height / 100f
        val cx = width / 2f

        draw(canvas, "RIDE OVERVIEW", cx, 16f * u, 7f * u, Color.WHITE)

        val totals = listOf(
            "TIME" to clock(ride.movingMs),
            (if (miles) "DISTANCE MI" else "DISTANCE KM") to
                format("%.2f", ride.distanceMeters / if (miles) METERS_PER_MILE else 1000.0),
            "CALORIES KCAL" to format("%.0f", ride.calories),
        )
        totals.forEachIndexed { i, (label, value) ->
            val x = cx + (i - 1) * 46f * u
            draw(canvas, value, x, 32f * u, 9f * u, Color.WHITE)
            draw(canvas, label, x, 37.5f * u, 3.2f * u, TERTIARY)
        }

        val columns = listOf(cx + 12f * u, cx + 36f * u, cx + 60f * u)
        listOf("AVG", "MIN", "MAX").forEachIndexed { i, s -> draw(canvas, s, columns[i], 51f * u, 3.6f * u, SECONDARY) }
        val perSecond = if (miles) 3600 / METERS_PER_MILE else 3.6
        row(canvas, if (miles) "SPEED MPH" else "SPEED KM/H", ride.speedMps, perSecond, "%.1f", columns, 60f * u, u)
        row(canvas, "CADENCE RPM", ride.rpm, 1.0, "%.0f", columns, 68f * u, u)
        row(canvas, "RESISTANCE", ride.resistance, 1.0, "%.0f", columns, 76f * u, u)

        draw(canvas, "PRESS OK OR TAP TO CONTINUE", cx, 90f * u, 3.4f * u, TERTIARY)
    }

    private fun row(canvas: Canvas, label: String, r: Range, scale: Double, pattern: String, columns: List<Float>, y: Float, u: Float) {
        text.textAlign = Paint.Align.LEFT
        text.textSize = 4.6f * u
        text.color = SECONDARY
        canvas.drawText(label, width / 2f - 68f * u, y, text)
        listOf(r.avg, r.min, r.max).forEachIndexed { i, v ->
            draw(canvas, format(pattern, v * scale), columns[i], y, 5.2f * u, if (i == 0) ACCENT else Color.WHITE)
        }
    }

    private fun draw(canvas: Canvas, s: String, centerX: Float, y: Float, size: Float, colour: Int) {
        text.textAlign = Paint.Align.CENTER
        text.textSize = size
        text.color = colour
        canvas.drawText(s, centerX, y, text)
    }

    /** Plain digits whatever the locale: the VCR font has no others. */
    private fun format(pattern: String, v: Double) = String.format(Locale.US, pattern, v)

    private fun clock(ms: Long): String {
        val sec = ms / 1000
        return if (sec >= 3600) String.format(Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60)
        else String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)
    }

    private companion object {
        const val METERS_PER_MILE = 1609.344
        val MILES_COUNTRIES = setOf("US", "GB", "LR", "MM")

        // The "Video 1" scheme, as RideHud's.
        val BACKGROUND = Color.parseColor("#0A0094")
        val SECONDARY = Color.parseColor("#C2BFE4")
        val TERTIARY = Color.parseColor("#8480C9")
        val ACCENT = Color.parseColor("#AECFFF")
    }
}
