package com.bankai.claudechan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** 뽀뽀할 때 터지는 하트와 "쪽!" 글자 */
class FxView(ctx: Context) : View(ctx) {
    private class Bit(val x: Float, val y: Float, val vx: Float, val vy: Float, val size: Float, val rot: Float, val spin: Float, val color: Int, val late: Float)
    private val bits = ArrayList<Bit>(); private var t0 = 0L; private var cx = 0f; private var cy = 0f; private var word = ""
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG); private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val heart = Path().apply { moveTo(0f, .92f); cubicTo(-.28f, .62f, -1f, .22f, -1f, -.32f); cubicTo(-1f, -.78f, -.68f, -.92f, -.48f, -.92f); cubicTo(-.22f, -.92f, -.06f, -.76f, 0f, -.56f); cubicTo(.06f, -.76f, .22f, -.92f, .48f, -.92f); cubicTo(.68f, -.92f, 1f, -.78f, 1f, -.32f); cubicTo(1f, .22f, .28f, .62f, 0f, .92f); close() }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-black", Typeface.BOLD) }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; isClickable = false }

    /** 입술이 닿은 자리에서 하트가 퍼짐 */
    fun kiss(x: Float, y: Float, text: String = "쪽!") {
        cx = x; cy = y; word = text; t0 = SystemClock.uptimeMillis(); bits.clear(); val u = dp(1).toFloat(); val r = Random(t0)
        repeat(17) { i -> val a = (-PI / 2 + (r.nextFloat() - .5f) * PI * 1.55).toFloat(); val v = u * (150 + r.nextInt(230)); bits.add(Bit(x, y, cos(a) * v, sin(a) * v, u * (7 + r.nextInt(15)), (r.nextFloat() - .5f) * 50, (r.nextFloat() - .5f) * 120, COLORS[i % COLORS.size], r.nextFloat() * .16f)) }
        invalidate()
    }
    fun stop() { bits.clear(); t0 = 0; invalidate() }

    override fun onDraw(c: Canvas) {
        if (t0 == 0L) return
        val t = (SystemClock.uptimeMillis() - t0) / 1000f; if (t > LIFE) { bits.clear(); t0 = 0; return }
        for (b in bits) {
            val s = t - b.late; if (s <= 0) continue; val drag = (1 - exp(-3.2f * s)) / 3.2f; val x = b.x + b.vx * drag + sin(s * 5 + b.rot) * dp(5); val y = b.y + b.vy * drag - dp(26) * s * s
            val z = b.size * (1.12f - .12f * cos((s * 9).coerceAtMost(PI.toFloat()))) * (s / .12f).coerceAtMost(1f); val a = ((LIFE - .15f - s) / .55f).coerceIn(0f, 1f)
            c.save(); c.translate(x, y); c.rotate(b.rot + b.spin * s * .3f); c.scale(z, z); pt.color = b.color; pt.alpha = (255 * a).toInt(); c.drawPath(heart, pt); edge.color = Color.WHITE; edge.alpha = (210 * a).toInt(); edge.strokeWidth = .16f; c.drawPath(heart, edge); c.restore()
        }
        if (word.isNotEmpty()) { // 톡 튀어나오는 글자
            val k = if (t < .20f) 1.25f * (t / .20f).pow(.5f) else 1f + .25f * exp(-(t - .20f) * 14f) * cos((t - .20f) * 22f); val a = ((1.05f - t) / .25f).coerceIn(0f, 1f); big.textSize = dp(50) * k.coerceAtLeast(.01f)
            c.save(); c.rotate(-9f, cx, cy); val x = cx + dp(74); val y = cy - dp(62) - dp(20) * t
            big.style = Paint.Style.STROKE; big.strokeJoin = Paint.Join.ROUND; big.strokeWidth = dp(9).toFloat(); big.color = Color.WHITE; big.alpha = (255 * a).toInt(); c.drawText(word, x, y, big)
            big.style = Paint.Style.FILL; big.color = COLORS[0]; big.alpha = (255 * a).toInt(); c.drawText(word, x, y, big); c.restore()
        }
        postInvalidateOnAnimation()
    }

    companion object {
        private const val LIFE = 1.7f
        private val COLORS = intArrayOf(Color.parseColor("#E8557A"), Color.parseColor("#F58AA5"), Color.parseColor("#E9764F"), Color.parseColor("#F7B3B9"))
    }
}
