package com.sidro.consola

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View

private fun con(c: Int, alfa: Int) = (c and 0xFFFFFF) or (alfa shl 24)

/** Marco de la pantalla: línea fina a la izquierda y esquinas, estilo "HUD" */
class MarcoHud(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    init { isClickable = false; isFocusable = false }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val a = Estilo.acento
        p.strokeWidth = 1.3f * d
        p.color = con(a, 0x80)
        relleno.color = con(a, 0xE0)
        val x = 8 * d
        val izq = Path().apply {
            moveTo(x + 52 * d, 6 * d); lineTo(x + 10 * d, 6 * d); lineTo(x, 16 * d)
            lineTo(x, h - 16 * d); lineTo(x + 10 * d, h - 6 * d); lineTo(x + 52 * d, h - 6 * d)
        }
        cv.drawPath(izq, p)
        val der = Path().apply {
            moveTo(w - x - 52 * d, 6 * d); lineTo(w - x - 10 * d, 6 * d); lineTo(w - x, 16 * d); lineTo(w - x, h * 0.16f)
            moveTo(w - x, h - h * 0.12f); lineTo(w - x, h - 16 * d); lineTo(w - x - 10 * d, h - 6 * d); lineTo(w - x - 52 * d, h - 6 * d)
        }
        cv.drawPath(der, p)
        // marca de la mitad izquierda
        val y = h * 0.52f
        p.color = con(a, 0xB0)
        cv.drawLine(x, y, x + 16 * d, y, p)
        cv.drawCircle(x + 20 * d, y, 2.2f * d, relleno)
        p.color = con(a, 0x40)
        for (i in -4..4) if (i != 0) cv.drawLine(x, y + i * 12 * d, x + (if (i % 2 == 0) 8 else 5) * d, y + i * 12 * d, p)
    }
}

/** Línea fina que acompaña a los títulos de cada fila, con detalles al final */
class LineaHud(c: Context, private val circuito: Boolean = false) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    init { isClickable = false; isFocusable = false }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val m = height / 2f
        p.strokeWidth = 1.1f * d
        p.color = con(Estilo.acento, 0x70)
        relleno.color = con(Estilo.acento, 0xE0)
        if (circuito) {
            val r = Path().apply {
                moveTo(0f, m - 4 * d); lineTo(w * 0.62f, m - 4 * d); lineTo(w * 0.62f + 8 * d, m + 4 * d); lineTo(w - 6 * d, m + 4 * d)
            }
            cv.drawPath(r, p)
            cv.drawCircle(w - 3 * d, m + 4 * d, 2.4f * d, relleno)
        } else {
            cv.drawLine(0f, m, w - 84 * d, m, p)
            p.color = con(Estilo.acento, 0x55)
            cv.drawLine(w - 76 * d, m, w - 58 * d, m, p)
            cv.drawLine(w - 52 * d, m, w - 46 * d, m, p)
            cv.drawLine(w - 40 * d, m, w - 34 * d, m, p)
            cv.drawRect(w - 24 * d, m - 4 * d, w - 16 * d, m + 4 * d, p)
            cv.drawLine(w - 10 * d, m - 4 * d, w - 2 * d, m - 4 * d, p)
            cv.drawLine(w - 10 * d, m + 4 * d, w - 2 * d, m + 4 * d, p)
        }
    }
}

/** Plataforma luminosa bajo la portada grande */
class PedestalHud(c: Context) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val g = Paint(Paint.ANTI_ALIAS_FLAG)

    init { isClickable = false; isFocusable = false }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2; val cy = h - 11 * d
        val rx = w * 0.5f - 2 * d; val ry = 9 * d
        val a = Estilo.acento
        // resplandor
        g.shader = RadialGradient(cx, cy, rx, intArrayOf(con(a, 0xA0), con(a, 0x38), con(a, 0x00)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        cv.save(); cv.scale(1f, ry / rx, cx, cy); cv.drawCircle(cx, cy, rx, g); cv.restore()
        p.strokeWidth = 1.5f * d
        p.color = con(a, 0xE0)
        cv.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
        p.color = con(a, 0x90)
        cv.drawOval(RectF(cx - rx * 0.7f, cy - ry * 0.68f, cx + rx * 0.7f, cy + ry * 0.68f), p)
        p.color = con(a, 0x55)
        cv.drawOval(RectF(cx - rx * 0.96f, cy - ry + 4 * d, cx + rx * 0.96f, cy + ry + 4 * d), p)
    }
}
