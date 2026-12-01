package com.example.buddy

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.sin

/**
 * Мультяшный персонаж: русые волосы до щёк, чёлка, узкое бледное лицо, тёмная одежда.
 * Анимации: покой (дышит, моргает), "думает" (глаза вверх + точки), "говорит" (рот двигается).
 * Фон прозрачный.
 */
class CharacterView(context: Context) : View(context) {

    enum class State { IDLE, THINKING, TALKING }

    @Volatile
    var state = State.IDLE

    private val t0 = SystemClock.uptimeMillis()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    private val hair = 0xFF8A6A5C.toInt()
    private val hairDark = 0xFF6F5247.toInt()
    private val skin = 0xFFE9D0C6.toInt()
    private val shirt = 0xFF37474F.toInt()
    private val ink = 0xFF2A2222.toInt()

    private fun fill(color: Int) {
        p.style = Paint.Style.FILL
        p.color = color
    }

    override fun onDraw(c: Canvas) {
        val t = SystemClock.uptimeMillis() - t0
        val w = width.toFloat()
        val h = height.toFloat()
        val bob = sin(t / 350.0).toFloat() * h * 0.02f

        c.save()
        c.translate(0f, bob + h * 0.04f)

        // одежда и шея
        fill(shirt)
        r.set(w * 0.2f, h * 0.78f, w * 0.8f, h * 1.08f)
        c.drawRoundRect(r, w * 0.1f, w * 0.1f, p)
        fill(skin)
        r.set(w * 0.42f, h * 0.7f, w * 0.58f, h * 0.84f)
        c.drawRect(r, p)

        // волосы сзади (до щёк)
        fill(hairDark)
        r.set(w * 0.15f, h * 0.08f, w * 0.85f, h * 0.72f)
        c.drawRoundRect(r, w * 0.28f, w * 0.28f, p)

        // узкое лицо
        fill(skin)
        r.set(w * 0.26f, h * 0.2f, w * 0.74f, h * 0.8f)
        c.drawRoundRect(r, w * 0.2f, w * 0.2f, p)

        // боковые пряди
        fill(hair)
        r.set(w * 0.2f, h * 0.18f, w * 0.31f, h * 0.68f)
        c.drawRoundRect(r, w * 0.06f, w * 0.06f, p)
        r.set(w * 0.69f, h * 0.18f, w * 0.8f, h * 0.68f)
        c.drawRoundRect(r, w * 0.06f, w * 0.06f, p)

        // чёлка на лоб
        fill(hair)
        r.set(w * 0.2f, h * 0.1f, w * 0.8f, h * 0.36f)
        c.drawRoundRect(r, w * 0.16f, w * 0.16f, p)

        // глаза
        val blink = t % 3300 > 3150
        val ey = h * 0.5f
        val er = w * 0.045f
        val look = if (state == State.THINKING) -er * 0.7f else 0f
        for (cx in floatArrayOf(w * 0.4f, w * 0.6f)) {
            if (blink) {
                p.style = Paint.Style.STROKE
                p.color = ink
                p.strokeWidth = w * 0.018f
                p.strokeCap = Paint.Cap.ROUND
                c.drawLine(cx - er, ey, cx + er, ey, p)
            } else {
                fill(ink)
                r.set(cx - er, ey - er * 1.3f + look, cx + er, ey + er * 1.3f + look)
                c.drawOval(r, p)
                fill(0xFFFFFFFF.toInt())
                c.drawCircle(cx - er * 0.3f, ey - er * 0.5f + look, er * 0.35f, p)
            }
        }

        // нос
        p.style = Paint.Style.STROKE
        p.color = 0x55A07C70
        p.strokeWidth = w * 0.015f
        p.strokeCap = Paint.Cap.ROUND
        c.drawLine(w * 0.5f, h * 0.55f, w * 0.49f, h * 0.6f, p)

        // рот
        val mx = w * 0.5f
        val my = h * 0.68f
        when (state) {
            State.TALKING -> {
                val open = abs(sin(t / 110.0)).toFloat()
                fill(0xFF7A2F2F.toInt())
                r.set(mx - w * 0.045f, my - h * 0.01f, mx + w * 0.045f, my + h * (0.015f + 0.05f * open))
                c.drawOval(r, p)
            }
            State.THINKING -> {
                fill(ink)
                c.drawCircle(mx, my + h * 0.01f, w * 0.02f, p)
            }
            State.IDLE -> {
                p.style = Paint.Style.STROKE
                p.color = ink
                p.strokeWidth = w * 0.018f
                p.strokeCap = Paint.Cap.ROUND
                c.drawLine(mx - w * 0.04f, my, mx + w * 0.04f, my, p)
            }
        }

        // "..." над головой, когда думает
        if (state == State.THINKING) {
            for (i in 0..2) {
                val phase = ((t / 300 + i) % 3).toInt()
                fill(if (phase == 0) 0xFF444444.toInt() else 0x55444444)
                c.drawCircle(w * 0.62f + i * w * 0.1f, h * 0.03f, w * 0.03f, p)
            }
        }

        c.restore()
        postInvalidateOnAnimation()
    }
}
