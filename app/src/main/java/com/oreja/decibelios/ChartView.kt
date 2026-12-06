package com.oreja.decibelios

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Gráfico de barras: altura = nivel medio del periodo, raya blanca = máximo. */
class ChartView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var data: List<Bucket> = emptyList()
    private var mode = Mode.HOURS
    private var cfg: Cfg = Settings.DEFAULT

    private val d = resources.displayMetrics.density
    private val sd = resources.displayMetrics.scaledDensity

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint().apply {
        color = Color.rgb(55, 55, 55)
        strokeWidth = 1f * d
    }
    private val yellowLine = Paint().apply {
        color = Color.argb(130, 255, 214, 0)
        strokeWidth = 1.5f * d
    }
    private val redLine = Paint().apply {
        color = Color.argb(130, 255, 23, 68)
        strokeWidth = 1.5f * d
    }
    private val maxPaint = Paint().apply {
        color = Color.WHITE
        strokeWidth = 3f * d
    }
    private val yLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(170, 170, 170)
        textSize = 14f * sd
        textAlign = Paint.Align.RIGHT
    }
    private val xLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(170, 170, 170)
        textSize = 14f * sd
        textAlign = Paint.Align.CENTER
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13f * sd
        textAlign = Paint.Align.CENTER
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(140, 140, 140)
        textSize = 22f * sd
        textAlign = Paint.Align.CENTER
    }

    private val fmtHour = SimpleDateFormat("HH'h'", Locale.getDefault())
    private val fmtDay = SimpleDateFormat("d/M", Locale.getDefault())

    fun setData(buckets: List<Bucket>, mode: Mode, cfg: Cfg) {
        this.data = buckets
        this.mode = mode
        this.cfg = cfg
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val count = data.size
        if (count == 0) return

        val left = 48f * d
        val right = 12f * d
        val top = 26f * d
        val bottom = 34f * d
        val plotW = width - left - right
        val plotH = height - top - bottom
        if (plotW <= 0f || plotH <= 0f) return

        val peak = data.maxOf { it.max ?: 0.0 }
        val yMax = if (peak > 100.0) 130.0 else 100.0

        fun yOf(v: Double): Float =
            (top + plotH * (1.0 - v.coerceIn(0.0, yMax) / yMax)).toFloat()

        // Rejilla horizontal y etiquetas de dB
        var v = 0
        while (v <= yMax) {
            val y = yOf(v.toDouble())
            canvas.drawLine(left, y, left + plotW, y, gridPaint)
            canvas.drawText("$v", left - 6f * d, y + 5f * d, yLabelPaint)
            v += 20
        }
        // Líneas de los umbrales amarillo y rojo
        canvas.drawLine(
            left, yOf(cfg.yellowFromDb.toDouble()),
            left + plotW, yOf(cfg.yellowFromDb.toDouble()), yellowLine
        )
        canvas.drawLine(
            left, yOf(cfg.redFromDb.toDouble()),
            left + plotW, yOf(cfg.redFromDb.toDouble()), redLine
        )

        val slot = plotW / count
        val barW = slot * 0.7f
        val labelEvery = max(
            1,
            ceil((xLabelPaint.measureText("00/00") + 8f * d) / slot.toDouble()).toInt()
        )
        val showValues = slot >= valuePaint.measureText("100") + 4f * d
        val fmt = if (mode == Mode.HOURS) fmtHour else fmtDay
        var any = false

        for (i in 0 until count) {
            val b = data[i]
            val x = left + i * slot + (slot - barW) / 2f
            val leq = b.leq
            if (leq != null) {
                any = true
                val yTop = yOf(leq)
                barPaint.color = cfg.colorFor(leq)
                canvas.drawRect(x, yTop, x + barW, top + plotH, barPaint)
                val mx = b.max
                if (mx != null && mx - leq >= 1.0) {
                    val ym = yOf(mx)
                    canvas.drawLine(x, ym, x + barW, ym, maxPaint)
                }
                if (showValues) {
                    canvas.drawText(
                        "${leq.roundToInt()}", x + barW / 2f, yTop - 5f * d, valuePaint
                    )
                }
            }
            if ((count - 1 - i) % labelEvery == 0) {
                canvas.drawText(
                    fmt.format(Date(b.startMs)),
                    left + i * slot + slot / 2f,
                    height - 10f * d,
                    xLabelPaint
                )
            }
        }

        if (!any) {
            canvas.drawText("Sin datos todavía", left + plotW / 2f, top + plotH / 2f, emptyPaint)
        }
    }
}
