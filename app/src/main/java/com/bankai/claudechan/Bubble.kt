package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.view.View
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sin

/** 글자가 하나씩 나오는 박자와 입 모양. 쉼표·마침표·말줄임표에서 뜸을 들인다. */
class Speech(val text: String) {
    private val at = IntArray(text.length)
    val vowels: String
    val beats: Int

    init {
        val sb = StringBuilder(); var n = 0
        text.forEachIndexed { i, c -> at[i] = n; val b = beat(c); sb.append(vowel(c)); repeat(b - 1) { sb.append('.') }; n += b }
        vowels = sb.toString(); beats = n
    }

    val ms get() = beats * UNIT
    fun shown(elapsed: Long): Int { val b = (elapsed / UNIT).toInt(); if (b >= beats) return text.length; val k = at.binarySearch(b); return if (k >= 0) k + 1 else -k - 1 }
    /** 다 읽을 때까지 남겨 둘 시간 */
    val stay get() = ms + 2200L + text.length * 45L

    companion object {
        const val UNIT = 68L
        private fun beat(c: Char) = when (c) { '…' -> 7; '.', '!', '?', '\n' -> 4; ',' -> 3; else -> 1 }
        private const val JUNG = "aeaeoeoeoaeeouoeiuuii" // ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ
        private fun vowel(c: Char): Char = when {
            c in '가'..'힣' -> JUNG[(c - '가') % 588 / 28]
            c.isDigit() -> "oiaaouuai"[(c - '0').coerceIn(0, 8)]
            c.lowercaseChar() in "aiueo" -> c.lowercaseChar()
            c.isLetter() -> 'i'
            else -> '.'
        }
    }
}

/** 머리 옆 말풍선 */
@SuppressLint("ViewConstructor")
class BubbleView(ctx: Context, private val maxW: Int) : View(ctx) {
    /** 꼬리가 향하는 쪽: -1 왼쪽, 1 오른쪽, 0 아래, 2 위 */
    var tail = -1
        set(v) { if (field != v) { field = v; requestLayout(); invalidate() } }
    /** 꼬리 높이(위에서부터 비율). 위나 아래 꼬리일 땐 가로 비율 */
    var tailAt = .45f
    var speech: Speech? = null
        private set
    var thinking = false
        private set
    private var t0 = 0L
    private var lay: StaticLayout? = null
    private var span: SpannableString? = null
    private val hidden = ForegroundColorSpan(Color.TRANSPARENT)
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = C.ink; textSize = dp(1) * 14.5f * ctx.resources.configuration.fontScale.coerceIn(.85f, 1.3f); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.paper }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.deep; style = Paint.Style.STROKE; strokeWidth = dp(2).toFloat(); strokeJoin = Paint.Join.ROUND }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26000000 }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.accent }
    private val path = Path(); private val box = RectF()
    private val px = dp(14); private val py = dp(11); private val tw = dp(11); private val lines = 9

    init { accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE }

    /** 지금 나와 있는 사람의 색으로 */
    private fun tint() { tp.color = C.ink; fill.color = C.paper; edge.color = C.deep; dot.color = C.accent }
    fun say(s: Speech, instant: Boolean = false) { tint(); speech = s; thinking = false; t0 = if (instant) 0 else SystemClock.uptimeMillis(); span = SpannableString(s.text); lay = null; contentDescription = s.text; requestLayout(); invalidate() }
    fun think() { tint(); speech = null; thinking = true; t0 = SystemClock.uptimeMillis(); lay = null; contentDescription = "생각 중"; requestLayout(); invalidate() }
    /** 다 안 나왔으면 한 번에 보여 줌 */
    fun hurry(): Boolean { val s = speech ?: return false; if (SystemClock.uptimeMillis() - t0 >= s.ms) return false; t0 = 0; invalidate(); return true }

    override fun onMeasure(ws: Int, hs: Int) {
        val flat = tail == 0 || tail == 2; val side = if (flat) 0 else tw; val under = if (flat) tw else 0; val lim = min(maxW, if (MeasureSpec.getMode(ws) == MeasureSpec.UNSPECIFIED) maxW else MeasureSpec.getSize(ws))
        if (thinking || span == null) { setMeasuredDimension(px * 2 + dp(34) + side + dp(3), py * 2 + dp(12) + under + dp(4)); return }
        val inner = lim - px * 2 - side - dp(3); val t = speech!!.text
        val want = min(inner, ceil(Layout.getDesiredWidth(t, tp)).toInt() + 1).coerceAtLeast(dp(20)); val had = lay
        if (had != null && want == fitted) { done(had, side, under); return } // 끌고 다니는 동안 같은 계산을 되풀이하지 않음
        fitted = want; var s = SpannableString(fit(t, want)); var l = build(s, want)
        // 마지막 줄에 한두 글자만 남지 않게 폭을 조금 줄여 고르게
        if (l.lineCount in 2..7) { var w = want; while (w > inner * .6f) { val s2 = SpannableString(fit(t, w - dp(5))); val c = build(s2, w - dp(5)); if (c.lineCount > l.lineCount) break; l = c; s = s2; w -= dp(5) } }
        lay = l; span = s; done(l, side, under)
    }
    private var fitted = -1
    private fun done(l: StaticLayout, side: Int, under: Int) = setMeasuredDimension(l.width + px * 2 + side + dp(3), l.getLineBottom(min(l.lineCount, lines) - 1) + py * 2 + under + dp(4))

    private fun fit(t: String, w: Int) = wrapWords(t, w.toFloat(), tp)

    private fun build(s: CharSequence, w: Int) = StaticLayout.Builder.obtain(s, 0, s.length, tp, w).setLineSpacing(0f, 1.16f).setIncludePad(false).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build()

    override fun onDraw(c: Canvas) {
        val e = edge.strokeWidth / 2 + dp(.5f); val l = if (tail < 0) tw.toFloat() else 0f; val r = if (tail == 1) tw.toFloat() else 0f; val u = if (tail == 0) tw.toFloat() else 0f; val o = if (tail == 2) tw.toFloat() else 0f
        box.set(l + e, o + e, width - r - e - dp(1), height - u - e - dp(3)); val rad = min(dp(18).toFloat(), box.height() / 2)
        path.rewind(); path.addRoundRect(box, rad, rad, Path.Direction.CW)
        val t = Path(); val hw = dp(7).toFloat()
        if (tail == 0) { val x = (box.left + box.width() * tailAt).coerceIn(box.left + rad + hw, (box.right - rad - hw).coerceAtLeast(box.left + rad + hw)); t.moveTo(x - hw, box.bottom - dp(2)); t.quadTo(x, box.bottom + dp(3), x + dp(1), box.bottom + u - dp(1)); t.quadTo(x + hw * .8f, box.bottom + dp(4), x + hw, box.bottom - dp(2)); t.close() }
        else if (tail == 2) { val x = (box.left + box.width() * tailAt).coerceIn(box.left + rad + hw, (box.right - rad - hw).coerceAtLeast(box.left + rad + hw)); t.moveTo(x - hw, box.top + dp(2)); t.quadTo(x, box.top - dp(3), x + dp(1), box.top - o + dp(1)); t.quadTo(x + hw * .8f, box.top - dp(4), x + hw, box.top + dp(2)); t.close() }
        else { val y = (box.top + box.height() * tailAt).coerceIn(box.top + min(rad, box.height() / 2 - 1), box.bottom - min(rad, box.height() / 2 - 1)); val s = if (tail < 0) -1 else 1; val x = if (s < 0) box.left else box.right; t.moveTo(x - s * dp(2), y - hw); t.quadTo(x + s * dp(3), y - dp(1), x + s * (tw - dp(1)), y + dp(4)); t.quadTo(x + s * dp(3), y + dp(5), x - s * dp(2), y + hw); t.close() }
        path.op(t, Path.Op.UNION)
        c.save(); c.translate(dp(1).toFloat(), dp(2.5f).toFloat()); c.drawPath(path, shade); c.restore(); c.drawPath(path, fill); c.drawPath(path, edge)
        val el = SystemClock.uptimeMillis() - t0
        if (thinking) { for (i in 0..2) { val k = (sin(el / 180.0 - i * .9) * .5 + .5).toFloat(); dot.alpha = (90 + 165 * k).toInt(); c.drawCircle(box.centerX() + (i - 1) * dp(12), box.centerY() - k * dp(3), dp(3.4f).toFloat(), dot) }; postInvalidateOnAnimation(); return }
        val s = speech ?: return; val la = lay ?: return; val sp = span ?: return; val n = if (t0 == 0L) sp.length else s.shown(el)
        sp.removeSpan(hidden); if (n < sp.length) sp.setSpan(hidden, n, sp.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        c.save(); c.clipRect(box.left, box.top + dp(3), box.right, box.bottom - dp(3)); val ln = la.getLineForOffset((n - 1).coerceAtLeast(0)); val up = if (ln >= lines) la.getLineTop(ln - lines + 1) else 0
        c.translate(box.left + px - e, box.top + py - e - up); la.draw(c); c.restore()
        if (n < sp.length) postInvalidateDelayed(34)
    }

    fun done(): Boolean { val s = speech ?: return !thinking; return SystemClock.uptimeMillis() - t0 >= s.ms }
}
