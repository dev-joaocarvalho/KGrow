package com.kgrow.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Desenhos dos widgets em bitmap, para ter gradientes e formas que o RemoteViews não oferece. */
internal object WidgetArt {

    const val WATER = 0xFF3BA7FF.toInt()
    const val WATER_DEEP = 0xFF1D6FE8.toInt()

    private fun bmp(w: Int, h: Int) = Bitmap.createBitmap(max(1, w), max(1, h), Bitmap.Config.ARGB_8888)

    fun withAlpha(color: Int, alpha: Float) = Color.argb((alpha * 255).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    /** Fundo arredondado com brilho da cor de destaque num canto e contorno sutil. */
    fun background(w: Int, h: Int, radius: Float, accent: Int, dark: Boolean, glow: Int = accent): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            if (dark) 0xFF16181D.toInt() else 0xFFFFFFFF.toInt(),
            if (dark) 0xFF0A0B0E.toInt() else 0xFFF1F3F6.toInt(),
            Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(rect, radius, radius, p)
        val save = c.save()
        val clip = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        c.clipPath(clip)
        val r = max(w, h) * 0.85f
        p.shader = RadialGradient(w.toFloat(), 0f, r, withAlpha(glow, if (dark) 0.09f else 0.07f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(rect, p)
        c.restoreToCount(save)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.5f, min(w, h) / 160f)
        p.shader = LinearGradient(
            0f, 0f, w.toFloat(), h.toFloat(),
            if (dark) withAlpha(Color.WHITE, 0.16f) else withAlpha(Color.BLACK, 0.08f),
            if (dark) withAlpha(Color.WHITE, 0.04f) else withAlpha(Color.BLACK, 0.03f),
            Shader.TileMode.CLAMP,
        )
        val inset = p.strokeWidth / 2
        c.drawRoundRect(RectF(inset, inset, w - inset, h - inset), radius - inset, radius - inset, p)
        return b
    }

    /** Bolha com onda de água subindo conforme o progresso. */
    fun waterBubble(size: Int, progress: Float, dark: Boolean): Bitmap {
        val b = bmp(size, size)
        val c = Canvas(b)
        val s = size.toFloat()
        val stroke = s * 0.035f
        val r = s / 2 - stroke
        val cx = s / 2
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = withAlpha(WATER, if (dark) 0.10f else 0.08f)
        c.drawCircle(cx, cx, r, p)

        val save = c.save()
        c.clipPath(Path().apply { addCircle(cx, cx, r, Path.Direction.CW) })
        val prog = progress.coerceIn(0f, 1f)
        val level = cx + r - prog * 2 * r
        val amp = if (prog in 0.02f..0.98f) s * 0.035f else 0f
        fun wave(phase: Float, ampScale: Float): Path = Path().apply {
            moveTo(0f, s)
            lineTo(0f, level)
            var x = 0f
            while (x <= s) {
                lineTo(x, level + amp * ampScale * sin((x / s) * 2 * PI.toFloat() * 1.2f + phase))
                x += s / 48
            }
            lineTo(s, s)
            close()
        }
        if (prog > 0f) {
            p.color = withAlpha(WATER, 0.35f)
            c.drawPath(wave(2.2f, 0.8f), p)
            // Com degradê a transparência do pincel também conta: volta a ficar opaco
            p.color = Color.BLACK
            p.shader = LinearGradient(0f, level, 0f, s, WATER, WATER_DEEP, Shader.TileMode.CLAMP)
            c.drawPath(wave(0f, 1f), p)
            p.shader = null
        }
        c.restoreToCount(save)

        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke
        p.color = withAlpha(WATER, if (prog >= 1f) 1f else 0.4f)
        c.drawCircle(cx, cx, r, p)
        return b
    }

    /** Barra simples, arredondada, que enche da esquerda para a direita. */
    fun bar(w: Int, h: Int, fraction: Float, color: Int, track: Int): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val r = h / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = track
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, p)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) { p.color = color; c.drawRoundRect(RectF(0f, 0f, max(w * f, h.toFloat()), h.toFloat()), r, r, p) }
        return b
    }

    /** Anel fino de uma cor só. */
    fun thinRing(size: Int, progress: Float, color: Int, track: Int): Bitmap {
        val b = bmp(size, size)
        val c = Canvas(b)
        val sw = size * 0.065f
        val rect = RectF(sw, sw, size - sw, size - sw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
        p.color = track
        c.drawArc(rect, 0f, 360f, false, p)
        val f = progress.coerceIn(0f, 1f)
        if (f > 0f) { p.color = color; c.drawArc(rect, -90f, max(f * 360f, 1f), false, p) }
        return b
    }

    /** Uma coluna por semana, uma linha por dia; nulo é dia que ainda não chegou. */
    fun heat(w: Int, h: Int, weeks: Int, levels: List<Float?>, accent: Int, track: Int): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val cell = min(w / weeks.toFloat(), h / 7f)
        // As colunas ocupam a largura toda; a célula continua quadrada
        val stepX = (w - cell) / (weeks - 1).coerceAtLeast(1)
        val side = cell * 0.82f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        levels.forEachIndexed { i, v ->
            v ?: return@forEachIndexed
            val x = (i / 7) * stepX + (cell - side) / 2
            val y = (i % 7) * h / 7f + (cell - side) / 2
            p.color = if (v > 0f) withAlpha(accent, v) else track
            c.drawRoundRect(RectF(x, y, x + side, y + side), side * 0.28f, side * 0.28f, p)
        }
        return b
    }

    enum class Day { DONE, TODAY, PAST, FUTURE }

    /** Sete círculos com a letra do dia: cheio é treinado, contornado é hoje. */
    fun week(w: Int, h: Int, days: List<Day>, letters: List<String>, accent: Int, onAccent: Int, text: Int, sub: Int, track: Int): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val d = min(w / 7.9f, h.toFloat())
        val step = (w - d) / 6
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(2f, d * 0.07f); color = accent }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = d * 0.42f; typeface = Typeface.DEFAULT_BOLD }
        val base = h / 2f - (label.ascent() + label.descent()) / 2
        days.forEachIndexed { i, day ->
            val x = d / 2 + i * step
            fill.color = when (day) { Day.DONE -> accent; Day.TODAY -> Color.TRANSPARENT; Day.PAST -> track; Day.FUTURE -> withAlpha(track, Color.alpha(track) / 255f * 0.5f) }
            c.drawCircle(x, h / 2f, d / 2, fill)
            if (day == Day.TODAY) c.drawCircle(x, h / 2f, (d - line.strokeWidth) / 2, line)
            label.color = when (day) { Day.DONE -> onAccent; Day.TODAY -> text; else -> sub }
            c.drawText(letters[i], x, base, label)
        }
        return b
    }

    /** Barra de volume com a faixa ideal marcada. */
    fun volumeBar(w: Int, h: Int, fraction: Float, idealStart: Float, idealEnd: Float, color: Int, track: Int, ideal: Int): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val r = h / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = track
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, p)
        p.color = ideal
        c.drawRoundRect(RectF(w * idealStart, 0f, w * idealEnd, h.toFloat()), r, r, p)
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            p.color = color
            c.drawRoundRect(RectF(0f, 0f, max(w * f, h.toFloat()), h.toFloat()), r, r, p)
        }
        return b
    }
}
