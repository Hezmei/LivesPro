package com.livepro.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

/** Personaje gatito que reemplaza tu cara. mood: 0 feliz, 1 sorpresa, 2 risa, 3 triste, 4 enojo */
class AvatarView(ctx: Context) : View(ctx) {

    var mood = 0
        set(v) {
            field = v
            invalidate()
        }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private val dark = 0xFF3E2723.toInt()

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2400
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            t = it.animatedFraction
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim.start()
    }

    override fun onDetachedFromWindow() {
        anim.cancel()
        super.onDetachedFromWindow()
    }

    private fun stroke(w: Float) {
        p.style = Paint.Style.STROKE
        p.strokeWidth = w
        p.strokeCap = Paint.Cap.ROUND
        p.color = dark
    }

    private fun fill(c: Int) {
        p.style = Paint.Style.FILL
        p.color = c
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2
        val cy = h / 2
        val r = w * 0.38f
        c.translate(0f, (sin(t * 2 * PI) * h * 0.025).toFloat())

        // orejas y cabeza
        fill(0xFFFFB74D.toInt())
        val orejas = Path().apply {
            moveTo(cx - r, cy - r * 0.3f)
            lineTo(cx - r * 0.9f, cy - r * 1.15f)
            lineTo(cx - r * 0.25f, cy - r * 0.85f)
            close()
            moveTo(cx + r, cy - r * 0.3f)
            lineTo(cx + r * 0.9f, cy - r * 1.15f)
            lineTo(cx + r * 0.25f, cy - r * 0.85f)
            close()
        }
        c.drawPath(orejas, p)
        c.drawCircle(cx, cy, r, p)

        // ojos
        val ex = r * 0.42f
        val ey = cy - r * 0.15f
        val parpadeo = t in 0.90f..0.95f
        for (s in listOf(-1f, 1f)) {
            val x = cx + s * ex
            if (parpadeo || mood == 2) {
                stroke(r * 0.07f)
                c.drawArc(RectF(x - r * 0.17f, ey - r * 0.08f, x + r * 0.17f, ey + r * 0.28f), 200f, 140f, false, p)
            } else {
                val er = if (mood == 1) r * 0.2f else r * 0.14f
                fill(Color.WHITE)
                c.drawCircle(x, ey, er * 1.3f, p)
                fill(dark)
                c.drawCircle(x, ey, er, p)
            }
            if (mood == 4) {
                stroke(r * 0.07f)
                c.drawLine(x + s * r * 0.2f, ey - r * 0.38f, x - s * r * 0.2f, ey - r * 0.2f, p)
            }
            if (mood == 3) {
                fill(0xFF81D4FA.toInt())
                c.drawCircle(x, ey + r * 0.32f, r * 0.05f, p)
            }
        }

        // nariz y boca
        fill(0xFFE57373.toInt())
        c.drawCircle(cx, cy + r * 0.08f, r * 0.06f, p)
        val my = cy + r * 0.3f
        when (mood) {
            0 -> {
                stroke(r * 0.07f)
                c.drawArc(RectF(cx - r * 0.3f, my - r * 0.2f, cx + r * 0.3f, my + r * 0.2f), 20f, 140f, false, p)
            }
            1 -> {
                fill(dark)
                c.drawOval(RectF(cx - r * 0.12f, my - r * 0.05f, cx + r * 0.12f, my + r * 0.3f), p)
            }
            2 -> {
                fill(dark)
                c.drawArc(RectF(cx - r * 0.35f, my - r * 0.25f, cx + r * 0.35f, my + r * 0.3f), 0f, 180f, true, p)
            }
            3 -> {
                stroke(r * 0.07f)
                c.drawArc(RectF(cx - r * 0.25f, my, cx + r * 0.25f, my + r * 0.35f), 200f, 140f, false, p)
            }
            else -> {
                stroke(r * 0.07f)
                c.drawLine(cx - r * 0.25f, my + r * 0.1f, cx + r * 0.25f, my + r * 0.1f, p)
            }
        }
    }
}
