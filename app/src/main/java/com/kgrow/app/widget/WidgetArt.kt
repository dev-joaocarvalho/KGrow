package com.kgrow.app.widget

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Desenhos dos widgets em bitmap, para ter gradientes e formas que o RemoteViews não oferece. */
internal object WidgetArt {

    const val WATER_LIGHT = 0xFF7DD3FC.toInt()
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
        p.shader = RadialGradient(w.toFloat(), 0f, r, withAlpha(glow, if (dark) 0.30f else 0.20f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(rect, p)
        p.shader = RadialGradient(0f, h.toFloat(), r * 0.7f, withAlpha(glow, if (dark) 0.10f else 0.06f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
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
            p.shader = null
            p.color = withAlpha(WATER_LIGHT, 0.35f)
            c.drawPath(wave(2.2f, 0.8f), p)
            p.shader = LinearGradient(0f, level, 0f, s, WATER_LIGHT, WATER_DEEP, Shader.TileMode.CLAMP)
            c.drawPath(wave(0f, 1f), p)
            p.shader = null
            p.color = withAlpha(Color.WHITE, 0.45f)
            c.drawCircle(cx - r * 0.35f, level + (cx + r - level) * 0.45f, s * 0.025f, p)
            c.drawCircle(cx + r * 0.2f, level + (cx + r - level) * 0.7f, s * 0.016f, p)
        }
        c.restoreToCount(save)

        p.shader = SweepGradient(cx, cx, intArrayOf(WATER_LIGHT, WATER, WATER_DEEP, WATER_LIGHT), null)
        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke
        p.alpha = if (prog >= 1f) 255 else 150
        c.drawCircle(cx, cx, r, p)
        return b
    }

    /** Anel de progresso com gradiente e ponto brilhante na ponta. */
    fun ring(size: Int, progress: Float, accent: Int, track: Int): Bitmap {
        val b = bmp(size, size)
        val c = Canvas(b)
        val s = size.toFloat()
        val sw = s * 0.11f
        val rect = RectF(sw, sw, s - sw, s - sw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
        p.color = track
        c.drawArc(rect, 0f, 360f, false, p)
        val prog = progress.coerceIn(0f, 1f)
        if (prog > 0f) {
            val sweep = SweepGradient(s / 2, s / 2, intArrayOf(withAlpha(accent, 0.45f), accent, accent), floatArrayOf(0f, max(prog, 0.01f), 1f))
            sweep.setLocalMatrix(Matrix().apply { setRotate(-90f, s / 2, s / 2) })
            p.shader = sweep
            c.drawArc(rect, -90f, max(prog * 360f, 1f), false, p)
            val a = Math.toRadians((-90 + prog * 360).toDouble())
            val ex = (s / 2 + (rect.width() / 2) * cos(a)).toFloat()
            val ey = (s / 2 + (rect.height() / 2) * sin(a)).toFloat()
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accent, 0.8f)
                maskFilter = BlurMaskFilter(sw * 0.9f, BlurMaskFilter.Blur.NORMAL)
            }
            c.drawCircle(ex, ey, sw * 0.55f, glow)
            c.drawCircle(ex, ey, sw * 0.32f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        }
        return b
    }

    enum class Day { DONE, TODAY, PAST, FUTURE }

    /** Sete pílulas, uma por dia da semana. */
    fun week(w: Int, h: Int, days: List<Day>, accent: Int, track: Int): Bitmap {
        val b = bmp(w, h)
        val c = Canvas(b)
        val gap = w * 0.035f
        val pw = (w - gap * 6) / 7
        val r = min(pw, h.toFloat()) / 2
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        days.forEachIndexed { i, d ->
            val left = i * (pw + gap)
            val rect = RectF(left, 0f, left + pw, h.toFloat())
            when (d) {
                Day.DONE -> {
                    p.style = Paint.Style.FILL
                    p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), accent, withAlpha(accent, 0.65f), Shader.TileMode.CLAMP)
                    c.drawRoundRect(rect, r, r, p)
                    p.shader = null
                }
                Day.TODAY -> {
                    p.shader = null
                    p.style = Paint.Style.FILL
                    p.color = withAlpha(accent, 0.14f)
                    c.drawRoundRect(rect, r, r, p)
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = max(2f, pw * 0.08f)
                    p.color = accent
                    val i2 = p.strokeWidth / 2
                    c.drawRoundRect(RectF(rect.left + i2, rect.top + i2, rect.right - i2, rect.bottom - i2), r, r, p)
                }
                Day.PAST, Day.FUTURE -> {
                    p.shader = null
                    p.style = Paint.Style.FILL
                    p.color = if (d == Day.PAST) track else withAlpha(track, Color.alpha(track) / 255f * 0.55f)
                    c.drawRoundRect(rect, r, r, p)
                }
            }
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
            val right = max(w * f, h.toFloat())
            p.shader = LinearGradient(0f, 0f, right, 0f, withAlpha(color, 0.7f), color, Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(0f, 0f, right, h.toFloat()), r, r, p)
        }
        return b
    }
}
