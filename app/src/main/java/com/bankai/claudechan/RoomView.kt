package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import kotlin.random.Random

/** 앱 화면의 방. 창밖 풍경이 지금 시간과 날씨를 따라간다. */
@SuppressLint("ViewConstructor")
class RoomView(ctx: Context) : View(ctx) {
    /** 발이 닿는 높이(px)와 서 있는 가로 위치 */
    var feet = 0f
    var stand = .36f
    var topInset = 0
    private var hour = 12
    private var sky: Weather? = null

    private class Look(w0: String, w1: String, s0: String, s1: String, f0: String, f1: String, fr: String, h0: String, h1: String, val glow: Float) {
        val wall0 = Color.parseColor(w0); val wall1 = Color.parseColor(w1); val sky0 = Color.parseColor(s0); val sky1 = Color.parseColor(s1); val floor0 = Color.parseColor(f0); val floor1 = Color.parseColor(f1)
        val frame = Color.parseColor(fr); val hill0 = Color.parseColor(h0); val hill1 = Color.parseColor(h1)
    }
    private val dawn = Look("#FBF0E6", "#F6E0D0", "#F4B79A", "#FDEBCF", "#E4C5AB", "#D6B08F", "#FFFDF9", "#C9B9A6", "#A9A58D", .22f)
    private val day = Look("#FCF5EC", "#F7E8DA", "#A9D3E6", "#F7F0DE", "#E8CFB7", "#DBB999", "#FFFDF9", "#B9CDB0", "#93B395", .30f)
    private val dusk = Look("#FAE5D5", "#F2CAB0", "#E97C52", "#FBD293", "#D9AB88", "#C4906E", "#FFF6EC", "#B98873", "#94685E", .30f)
    private val night = Look("#4A3F4E", "#705759", "#1B2140", "#55497A", "#6E524D", "#573F3C", "#CDB9AE", "#39355A", "#2A2848", 0f)
    // 제미짱의 방: 벽과 바닥이 차가운 색. 창밖은 같은 하늘
    private val dawnC = Look("#EEF0FA", "#DCE0F3", "#C9A6C8", "#F7DFD6", "#C3CAE3", "#A9B3D3", "#FCFDFF", "#B4B4CB", "#8F95B4", .22f)
    private val dayC = Look("#F2F5FD", "#DFE7F9", "#9CC9F0", "#EEF4FB", "#C6D2EC", "#AEBDE0", "#FFFFFF", "#A9C3CF", "#83A6BA", .34f)
    private val duskC = Look("#E6E3F6", "#C9C6EA", "#B77BB4", "#F8C9B0", "#ABB0D8", "#8F95C4", "#F8F7FF", "#8D7FA8", "#6D648F", .28f)
    private val nightC = Look("#2B3150", "#414A73", "#10163A", "#3B4483", "#3F476C", "#2F3656", "#B4BEDD", "#262C55", "#1B2045", 0f)
    private val look get() = if (Who.now == Who.GEM) when (hour) { in 5..7 -> dawnC; in 8..16 -> dayC; 17, 18 -> duskC; else -> nightC } else when (hour) { in 5..7 -> dawn; in 8..16 -> day; 17, 18 -> dusk; else -> night }
    val dark get() = look === night || look === nightC

    private val pt = Paint(Paint.ANTI_ALIAS_FLAG); private val path = Path(); private val clip = Path(); private val r = RectF()

    fun update(st: Status) { if (hour != st.hour || sky !== st.weather) { hour = st.hour; sky = st.weather; invalidate() } }

    private fun solid(color: Int, a: Float = 1f): Paint { pt.shader = null; pt.style = Paint.Style.FILL; pt.color = color; pt.alpha = (a * 255).toInt(); return pt }
    private fun down(y0: Float, y1: Float, a: Int, b: Int): Paint { pt.style = Paint.Style.FILL; pt.color = Color.BLACK; pt.shader = LinearGradient(0f, y0, 0f, y1, a, b, Shader.TileMode.CLAMP); return pt }
    private fun mix(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val k = look; val foot = if (feet > 0) feet else h * .82f; val floor = foot - dp(46)
        c.drawRect(0f, 0f, w, floor, down(0f, floor, k.wall0, k.wall1))

        // 창문
        val left = w * .115f; val right = w * .885f; val top = topInset + dp(66).toFloat(); val bottom = floor - dp(92); val rad = (right - left) * .5f
        r.set(left, top, right, bottom); clip.rewind(); clip.addRoundRect(r, floatArrayOf(rad, rad, rad, rad, dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat()), Path.Direction.CW)
        c.save(); c.clipPath(clip); outside(c, k, left, top, right, bottom); c.restore()
        pt.shader = null; pt.style = Paint.Style.STROKE; pt.color = k.frame; pt.strokeWidth = dp(4).toFloat()
        val mid = (left + right) / 2; val y1 = top + (bottom - top) * .40f; val y2 = top + (bottom - top) * .72f
        c.drawLine(mid, top, mid, bottom, pt); c.drawLine(left, y1, right, y1, pt); c.drawLine(left, y2, right, y2, pt)
        pt.color = mix(k.frame, k.wall1, .55f); pt.strokeWidth = dp(13).toFloat(); c.drawPath(clip, pt); pt.color = k.frame; pt.strokeWidth = dp(9).toFloat(); c.drawPath(clip, pt)
        r.set(left - dp(18), bottom - dp(2), right + dp(18), bottom + dp(12)); c.drawRoundRect(r, dp(5).toFloat(), dp(5).toFloat(), solid(k.frame))
        r.set(left - dp(10), bottom + dp(12), right + dp(10), bottom + dp(17)); c.drawRect(r, solid(mix(k.wall1, k.floor1, .45f), .7f))

        // 바닥과 걸레받이
        c.drawRect(0f, floor, w, h, down(floor, h, k.floor0, k.floor1)); c.drawRect(0f, floor - dp(9), w, floor, solid(k.frame, .92f)); c.drawRect(0f, floor, w, floor + dp(2), solid(k.floor1, .9f))
        pt.shader = null; pt.style = Paint.Style.STROKE; pt.color = k.floor1; pt.strokeWidth = dp(1.2f).toFloat(); pt.alpha = 120
        for (i in -4..12) { val x = w * (.5f + (i - 4) * .16f); c.drawLine(w * .5f + (x - w * .5f) * .82f, floor + dp(2), w * .5f + (x - w * .5f) * 1.75f, h, pt) }

        // 창에서 들어온 빛
        if (k.glow > 0 && sky?.wet != true) {
            path.rewind(); path.moveTo(w * .30f, floor + dp(2)); path.lineTo(w * .74f, floor + dp(2)); path.lineTo(w * .60f, h); path.lineTo(w * -.02f, h); path.close(); c.drawPath(path, solid(Color.WHITE, k.glow * .55f))
        }
        // 깔개
        val x = w * stand; val rw = w * .36f; val rh = rw * .22f
        r.set(x - rw, foot - rh, x + rw, foot + rh); c.drawOval(r, solid(mix(C.accent, k.floor1, if (dark) .55f else .38f)))
        pt.style = Paint.Style.STROKE; pt.color = mix(k.frame, C.accent, .25f); pt.strokeWidth = dp(2).toFloat(); pt.alpha = 200; r.inset(rw * .09f, rh * .13f); c.drawOval(r, pt)
        if (dark) { pt.style = Paint.Style.FILL; pt.color = Color.BLACK; pt.shader = RadialGradient(x, h * .42f, h * .46f, (if (Who.now == Who.GEM) 0x4D8FB4FF else 0x4DFFC58A), (if (Who.now == Who.GEM) 0x008FB4FF else 0x00FFC58A), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, pt); pt.shader = null }
    }

    private fun outside(c: Canvas, k: Look, l: Float, t: Float, rr: Float, b: Float) {
        val w = rr - l; val h = b - t; val s = sky; val grey = when { s == null -> 0f; s.wet || s.snow -> .62f; s.code == 3 || s.code in 45..48 -> .45f; else -> 0f }; val fog = if (dark) Color.parseColor("#3A3D55") else Color.parseColor("#C9CED1")
        c.drawRect(l, t, rr, b, down(t, b, mix(k.sky0, fog, grey), mix(k.sky1, fog, grey * .8f)))
        val rnd = Random(7)
        if (dark) {
            if (grey < .4f) repeat(34) { c.drawCircle(l + rnd.nextFloat() * w, t + rnd.nextFloat() * h * .62f, dp(.6f + rnd.nextFloat() * .9f).toFloat().coerceAtLeast(1.2f), solid(Color.WHITE, .35f + rnd.nextFloat() * .55f)) }
            val mx = l + w * .74f; val my = t + h * .27f; val mr = w * .062f; val a = if (grey > .4f) .35f else 1f
            path.rewind(); path.addCircle(mx, my, mr, Path.Direction.CW); val cut = Path().apply { addCircle(mx + mr * .48f, my - mr * .26f, mr * .92f, Path.Direction.CW) }; path.op(cut, Path.Op.DIFFERENCE); c.drawPath(path, solid(Color.parseColor("#FCEBC4"), a))
        } else if (grey < .5f) {
            val sx = l + w * .76f; val sy = t + h * (if (k === day || k === dayC) .22f else .50f); val sr = w * .075f; pt.style = Paint.Style.FILL; pt.color = Color.BLACK
            pt.shader = RadialGradient(sx, sy, sr * 3.4f, 0x88FFF3D0.toInt(), 0x00FFF3D0, Shader.TileMode.CLAMP); c.drawCircle(sx, sy, sr * 3.4f, pt); c.drawCircle(sx, sy, sr, solid(Color.parseColor(if (k === day || k === dayC) "#FFF6DC" else "#FFE2A8"), if (grey > 0) .6f else 1f))
        }
        val ca = if (dark) .14f else if (grey > 0) .60f else .74f
        cloud(c, l + w * .15f, t + h * .34f, w * .20f, ca); cloud(c, l + w * .84f, t + h * .47f, w * .24f, ca * .9f); if (grey > 0) { cloud(c, l + w * .55f, t + h * .26f, w * .30f, ca); cloud(c, l + w * .34f, t + h * .52f, w * .26f, ca * .8f) }
        path.rewind(); path.moveTo(l, b); path.lineTo(l, b - h * .13f); path.cubicTo(l + w * .22f, b - h * .25f, l + w * .42f, b - h * .10f, l + w * .62f, b - h * .17f); path.cubicTo(l + w * .78f, b - h * .23f, l + w * .90f, b - h * .16f, rr, b - h * .20f); path.lineTo(rr, b); path.close(); c.drawPath(path, solid(mix(k.hill0, fog, grey * .5f)))
        path.rewind(); path.moveTo(l, b); path.lineTo(l, b - h * .05f); path.cubicTo(l + w * .25f, b - h * .13f, l + w * .45f, b - h * .03f, l + w * .70f, b - h * .09f); path.cubicTo(l + w * .85f, b - h * .12f, l + w * .95f, b - h * .07f, rr, b - h * .08f); path.lineTo(rr, b); path.close(); c.drawPath(path, solid(mix(k.hill1, if (s?.snow == true) Color.WHITE else fog, if (s?.snow == true) .75f else grey * .4f)))
        if (s?.snow == true) repeat(60) { c.drawCircle(l + rnd.nextFloat() * w, t + rnd.nextFloat() * h, dp(1.2f + rnd.nextFloat() * 1.8f).toFloat(), solid(Color.WHITE, .55f + rnd.nextFloat() * .4f)) }
        else if (s?.wet == true) { pt.shader = null; pt.style = Paint.Style.STROKE; pt.strokeCap = Paint.Cap.ROUND; pt.strokeWidth = dp(1.3f).toFloat(); pt.color = Color.WHITE; repeat(70) { pt.alpha = 70 + rnd.nextInt(90); val x = l + rnd.nextFloat() * w * 1.1f; val y = t + rnd.nextFloat() * h; val n = dp(9 + rnd.nextInt(12)); c.drawLine(x, y, x - n * .22f, y + n, pt) } }
    }

    private fun cloud(c: Canvas, x: Float, y: Float, w: Float, a: Float) {
        path.rewind(); val h = w * .26f; path.addRoundRect(RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2), h / 2, h / 2, Path.Direction.CW)
        val p = Path(); p.addCircle(x - w * .13f, y - h * .42f, w * .17f, Path.Direction.CW); path.op(p, Path.Op.UNION); p.rewind(); p.addCircle(x + w * .13f, y - h * .28f, w * .13f, Path.Direction.CW); path.op(p, Path.Op.UNION); c.drawPath(path, solid(Color.WHITE, a))
    }
}
