package com.bankai.claudechan

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View

/** 화면 구석의 눈동자 단추. 눈을 뜨고 있으면 누를 때 숨고, 감고 있으면 누를 때 다시 나온다. 눈 색은 나와 있는 사람을 따라감 */
class PeekView(c: Context) : View(c) {
    /** 숨어 있는 중. 눈꺼풀이 스르르 감기고 떠진다 */
    var hiding = false
        set(v) {
            if (field == v) return
            field = v; contentDescription = name(); lid?.cancel()
            if (isLaidOut && isShown) lid = ValueAnimator.ofFloat(shut, if (v) 1f else 0f).apply { duration = 210; addUpdateListener { shut = it.animatedValue as Float; invalidate() }; start() } else { shut = if (v) 1f else 0f; invalidate() }
        }
    private var shut = 0f; private var lid: ValueAnimator? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val almond = Path(); private val top = Path(); private val low = Path()
    private val iris = Paint(Paint.ANTI_ALIAS_FLAG)

    init { contentDescription = name(); isClickable = true; setLayerType(LAYER_TYPE_SOFTWARE, null) }   // CPU 로 그려야 눈꺼풀 선이 어느 폰에서나 매끈함
    private fun name() = "${Who.now.label} " + if (hiding) "다시 나오게 하기" else "잠깐 숨기기"
    private val dyes = mapOf(Who.CLAUDE to listOf("#6E3517", "#C9742B", "#F6B24A", "#2B1811"), Who.GEM to listOf("#1B2A6B", "#3F62D8", "#8FC0FF", "#0E1533")).mapValues { e -> e.value.map(Color::parseColor).toIntArray() }
    /** 사람이 바뀌었을 때 */
    fun dye() { contentDescription = name(); val r = dp(18).toFloat(); iris.shader = LinearGradient(0f, -.44f * r, 0f, .38f * r, dyes.getValue(Who.now).copyOf(3), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP); invalidate() }

    fun press(on: Boolean) { val s = if (on) .9f else 1f; animate().scaleX(s).scaleY(s).setDuration(90).start() }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(SIZE), dp(SIZE))
    override fun onSizeChanged(w: Int, h: Int, a: Int, b: Int) = dye()

    override fun onDraw(c: Canvas) {
        val r = dp(18).toFloat()
        fun mix(a: Float, b: Float) = (a + (b - a) * shut) * r
        fun fill(k: Int) { p.style = Paint.Style.FILL; p.color = k }
        fun line(k: Int, w: Float) { p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = k; p.strokeWidth = w * r }
        c.save(); c.translate(width / 2f, height / 2f)
        fill(0x26000000); c.drawCircle(dp(.6f).toFloat(), dp(1.8f).toFloat(), r, p); fill(C.paper); c.drawCircle(0f, 0f, r, p); line(C.deep, .11f); c.drawCircle(0f, 0f, r - .055f * r, p)
        c.translate(0f, mix(.05f, -.10f)); val a = .64f * r; val up = mix(-1.02f, .58f); val dn = mix(.80f, .58f)
        top.rewind(); top.moveTo(-a, 0f); top.quadTo(0f, up, a, 0f); low.rewind(); low.moveTo(-a, 0f); low.quadTo(0f, dn, a, 0f)
        if (shut < .98f) {
            almond.rewind(); almond.moveTo(-a, 0f); almond.quadTo(0f, up, a, 0f); almond.quadTo(0f, dn, -a, 0f); almond.close(); c.save(); c.clipPath(almond)
            fill(Color.WHITE); c.drawRect(-r, -r, r, r, p); val y = -.05f * r; c.save(); c.translate(0f, y); c.drawCircle(0f, 0f, .42f * r, iris); fill(dyes.getValue(Who.now)[3]); c.drawOval(-.155f * r, -.20f * r, .155f * r, .20f * r, p)
            fill(Color.WHITE); c.drawCircle(-.15f * r, -.17f * r, .105f * r, p); p.alpha = 210; c.drawCircle(.17f * r, .16f * r, .055f * r, p); c.restore()
            fill(C.fade(C.deep, 0x2E)); c.drawRect(-r, up * .5f, r, up * .5f + .13f * r, p); c.restore(); line(C.fade(C.deep, 0x99), .05f); c.drawPath(low, p)
        }
        line(C.deep, .15f); c.drawPath(top, p); c.drawLine(a, 0f, a + .13f * r, mix(-.13f, .09f), p)
        if (shut > .4f) { line(C.deep, .10f); p.alpha = ((shut - .4f) / .6f * 255).toInt(); for (k in -1..1) { val x = k * .33f * r; val y = up * .5f * (1 - (x / a) * (x / a)); c.drawLine(x, y, x * 1.14f, y + .17f * r, p) } }
        c.restore()
    }
    companion object { const val SIZE = 48 }
}
