package com.bankai.claudechan

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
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

fun Context.text(s: CharSequence, size: Float, color: Int = C.ink, bold: Boolean = false) = TextView(this).apply {
    text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, size); setTextColor(color); includeFontPadding = false; if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); setLineSpacing(0f, 1.18f)
}
fun Context.icon(res: Int, color: Int = C.ink, pad: Int = 10) = ImageView(this).apply { setImageResource(res); if (color != 0) imageTintList = ColorStateList.valueOf(color); val p = dp(pad); setPadding(p, p, p, p); scaleType = ImageView.ScaleType.FIT_CENTER }
fun Context.col(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; f() }
fun Context.row(f: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; f() }
const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
fun lp(w: Int, h: Int, weight: Float = 0f, f: LinearLayout.LayoutParams.() -> Unit = {}) = LinearLayout.LayoutParams(w, h, weight).apply(f)
