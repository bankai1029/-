package com.bankai.claudechan

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** 캐릭터에서 뽑은 색과 화면 도구들 */
object C {
    val cream = Color.parseColor("#FBF4EB"); val paper = Color.parseColor("#FFFCF7"); val line = Color.parseColor("#EADFD2")
    val ink = Color.parseColor("#33241E"); val sub = Color.parseColor("#8A766B"); val orange = Color.parseColor("#D8663F"); val deep = Color.parseColor("#4A332A")
}

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + .5f).toInt()
fun View.dp(v: Number): Int = context.dp(v)

fun round(fill: Int, r: Float, stroke: Int = 0, sw: Int = 0) = GradientDrawable().apply { setColor(fill); cornerRadius = r; if (sw > 0) setStroke(sw, stroke) }
fun touchable(bg: Drawable, r: Float, tint: Int = 0x22D8663F) = RippleDrawable(ColorStateList.valueOf(tint), bg, round(Color.WHITE, r))

/** 낱말 중간에서 줄이 끊기지 않게, 폭에 맞춰 띄어쓰기를 줄바꿈으로 바꿈 (글자 수는 그대로) */
fun wrapWords(t: String, w: Float, p: Paint): String {
    val o = StringBuilder(t); var start = 0; var gap = -1
    for (i in 0..t.length) {
        val c = if (i == t.length) ' ' else t[i]; if (c != ' ' && c != '\n') continue
        if (gap >= start && p.measureText(t, start, i) > w) { o.setCharAt(gap, '\n'); start = gap + 1 }
        if (c == '\n') { start = i + 1; gap = -1 } else gap = i
    }
    return o.toString()
}

/** 한국어를 낱말 단위로 줄바꿈하는 글 */
class Words(c: Context) : TextView(c) {
    private var raw = ""; private var mine = false
    override fun setText(t: CharSequence?, type: BufferType?) { if (!mine) raw = t?.toString() ?: ""; super.setText(t, type) }
    override fun onMeasure(w: Int, h: Int) {
        if (MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED && raw.indexOf(' ') >= 0 && maxLines != 1) { val s = wrapWords(raw, (MeasureSpec.getSize(w) - paddingLeft - paddingRight).toFloat(), paint); if (s != text.toString()) { mine = true; text = s; mine = false } }
        super.onMeasure(w, h)
    }
}

fun Context.text(s: CharSequence, size: Float, color: Int = C.ink, bold: Boolean = false) = Words(this).apply {
    text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color); includeFontPadding = false; if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); setLineSpacing(0f, 1.18f)
}
fun Context.icon(res: Int, color: Int = C.ink, pad: Int = 10) = ImageView(this).apply { setImageResource(res); if (color != 0) imageTintList = ColorStateList.valueOf(color); val p = dp(pad); setPadding(p, p, p, p); scaleType = ImageView.ScaleType.FIT_CENTER }
fun Context.col(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; f() }
fun Context.row(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; f() }
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
fun lp(w: Int, h: Int, weight: Float = 0f, f: LinearLayout.LayoutParams.() -> Unit = {}) = LinearLayout.LayoutParams(w, h, weight).apply(f)


/** 켜고 끄는 스위치 모양 */
class Toggle(c: Context, on: Boolean) : View(c) {
    var on = on
        set(v) { if (field != v) { field = v; if (isLaidOut) android.animation.ValueAnimator.ofFloat(at, if (v) 1f else 0f).apply { duration = 140; addUpdateListener { at = it.animatedValue as Float; invalidate() }; start() } else { at = if (v) 1f else 0f; invalidate() } } }
    private var at = if (on) 1f else 0f
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun mix(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(dp(46), dp(27))
    override fun onDraw(c: Canvas) {
        val h = height.toFloat(); val r = h / 2; pt.color = mix(Color.parseColor("#CDBFB3"), C.orange, at); c.drawRoundRect(0f, 0f, width.toFloat(), h, r, r, pt)
        pt.color = Color.WHITE; c.drawCircle(r + (width - h) * at, r, r - dp(3), pt)
    }
}
