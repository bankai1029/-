package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.ceil
import kotlin.math.floor

/** 발을 기준으로 잰 띠 하나(m): 왼쪽, 오른쪽으로 얼마나, 아래에서 위까지 */
class Band(val l: Float, val r: Float, val b: Float, val t: Float)

/**
 * 몸에 딱 맞춘 얇은 창 세 장(다리, 윗몸, 머리). 안드로이드 12부터는 창의 빈 곳도 뒤쪽 앱의 손길을 막기 때문에,
 * 가만히 서 있는 동안에는 네모난 큰 창을 화면 밖으로 치우고 이 세 장에 나눠 그린다. 손짓을 시작하면 큰 창으로 돌아간다.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Thin(ctx: Context, private val stage: Stage, private val wm: WindowManager, make: () -> WindowManager.LayoutParams, onTouch: (CharaView, Float, Float, MotionEvent) -> Unit) {
    inner class Slice(val pane: Pane, val view: CharaView, val q: WindowManager.LayoutParams) {
        internal var dx = 0; internal var dy = 0                // 발에서 이 창의 왼쪽 위까지 (px)
        internal var x = 0; internal var y = 0                  // 큰 창 안에서 이 조각의 왼쪽 위 (px)
    }
    val slices = stage.slices.mapIndexed { i, p ->
        val v = CharaView(ctx, stage, p); v.arrange = { _, _ -> null }; v.visibility = View.GONE; v.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        Slice(p, v, make().apply { title = "클로드짱 조각$i"; width = 1; height = 1 }).also { s -> v.setOnTouchListener { _, e -> onTouch(v, s.x.toFloat(), s.y.toFloat(), e); true } }
    }
    val views get() = slices.map { it.view }

    /** 발이 큰 창(w x h)의 왼쪽에서 left, 아래에서 under 만큼 떨어져 있을 때 자리를 정함. k: 큰 창을 실제로 그리는 비율 */
    fun lay(b: List<Band>, m: Float, w: Int, h: Int, left: Int, under: Int, k: Float) {
        for ((s, d) in slices.zip(b)) {
            val x0 = maxOf(floor(-d.l * m).toInt(), -left); val x1 = minOf(ceil(d.r * m).toInt(), w - left); val y0 = maxOf(Math.round(d.b * m), -under); val y1 = minOf(Math.round(d.t * m), h - under)
            s.dx = x0; s.dy = -y1; s.x = left + x0; s.y = h - under - y1; s.q.width = x1 - x0; s.q.height = y1 - y0; s.view.zoom = k
            s.pane.cut = floatArrayOf((left + x0) * k, (under + y0) * k, (x1 - x0) * k, (y1 - y0) * k)
        }
    }
    fun move(footX: Int, footY: Int) { for (s in slices) { s.q.x = footX + s.dx; s.q.y = footY + s.dy; push(s) } }
    fun alpha(a: Float) { for (s in slices) { s.q.alpha = a; push(s) } }
    private fun push(s: Slice) { if (s.view.isAttachedToWindow) try { wm.updateViewLayout(s.view, s.q) } catch (_: Exception) {} }

    /** 창을 꺼내고, 세 장 모두 그림이 n 번 나간 뒤에 done */
    fun show(n: Int, done: () -> Unit) { var left = slices.size; for (s in slices) { s.view.visibility = View.VISIBLE; s.pane.show = true; s.view.after(n) { if (--left == 0) done() } } }
    /** 비움. 창은 그대로 둠 (만지던 손가락을 놓치지 않게) */
    fun blank() { for (s in slices) { s.pane.show = false; s.view.forget() } }
    fun gone() { blank(); for (s in slices) s.view.visibility = View.GONE }

    /** 큰 창 기준 (x, y) 에 몸이 그려져 있는지 */
    fun solid(x: Float, y: Float, near: Float, gap: Float): Boolean? { val s = slices.firstOrNull { x >= it.x && x < it.x + it.q.width && y >= it.y && y < it.y + it.q.height } ?: return false; return s.view.solid(x - s.x, y - s.y, near, gap) }

    companion object {
        /** 쉬는 자세마다 몸이 차지하는 자리. 자세 하나로 1분 넘게 서 있게 해 보고 잰 값에 2cm 를 더함: 나누는 높이 둘, 맨 위, 다리·윗몸·머리의 왼쪽과 오른쪽 */
        private val GEM = arrayOf(floatArrayOf(.68f, 1.44f, 1.815f, .220f, .220f, .286f, .305f, .202f, .212f), floatArrayOf(.80f, 1.44f, 1.815f, .228f, .260f, .409f, .405f, .209f, .212f),
            floatArrayOf(.80f, 1.48f, 1.815f, .225f, .260f, .396f, .402f, .199f, .212f), floatArrayOf(.68f, 1.48f, 1.815f, .220f, .220f, .351f, .293f, .199f, .212f))
        private val CLAUDE = arrayOf(floatArrayOf(.92f, 1.40f, 1.793f, .220f, .220f, .367f, .367f, .209f, .225f), floatArrayOf(.92f, 1.42f, 1.793f, .220f, .220f, .325f, .328f, .205f, .215f),
            floatArrayOf(.88f, 1.36f, 1.793f, .220f, .220f, .338f, .335f, .218f, .228f), floatArrayOf(.88f, 1.48f, 1.793f, .220f, .220f, .402f, .335f, .205f, .209f))
        fun bands(w: Who, stance: Int): List<Band> { val v = (if (w == Who.GEM) GEM else CLAUDE)[stance.coerceIn(0, 3)]; return listOf(Band(v[3], v[4], -.065f, v[0]), Band(v[5], v[6], v[0], v[1]), Band(v[7], v[8], v[1], v[2])) }

        /** 붙잡아 둔 포즈: 지금 보이는 그림에서 몸의 폭을 재서, 세 창의 넓이가 가장 작아지게 나눔. left, under: 그림 안에서 발의 자리(px) */
        fun bands(v: CharaView, m: Float, left: Int, under: Int, gap: Float = .035f): List<Band>? {
            val rows = v.rows() ?: return null; val lo = rows.first; val hi = rows.second; val n = lo.size; val q = v.height.toFloat() / n
            val y0 = (0 until n).firstOrNull { hi[it] >= lo[it] } ?: return null; val y1 = (n - 1 downTo 0).first { hi[it] >= lo[it] }; if (y1 - y0 < 12) return null
            // 위에서부터, 아래에서부터 모은 왼쪽·오른쪽 끝
            val topL = FloatArray(n); val topR = FloatArray(n); val lowL = FloatArray(n); val lowR = FloatArray(n); var a = 1e9f; var b = -1e9f
            for (i in y0..y1) { if (hi[i] >= lo[i]) { a = minOf(a, lo[i]); b = maxOf(b, hi[i]) }; topL[i] = a; topR[i] = b }
            a = 1e9f; b = -1e9f
            for (i in y1 downTo y0) { if (hi[i] >= lo[i]) { a = minOf(a, lo[i]); b = maxOf(b, hi[i]) }; lowL[i] = a; lowR[i] = b }
            var best = 1e18f; var s = y0; var t = y1; var midL = 0f; var midR = 0f
            for (i in y0 + 3 until y1 - 6) {
                a = 1e9f; b = -1e9f; val head = (topR[i] - topL[i]) * (i + 1 - y0)
                for (j in i + 1 until y1 - 2) {
                    if (hi[j] >= lo[j]) { a = minOf(a, lo[j]); b = maxOf(b, hi[j]) }
                    val c = head + (b - a).coerceAtLeast(0f) * (j - i) + (lowR[j + 1] - lowL[j + 1]) * (y1 - j); if (c < best) { best = c; s = i; t = j; midL = a; midR = b }
                }
            }
            val foot = (v.height - under).toFloat(); val e1 = (foot - (s + 1) * q) / m; val e2 = (foot - (t + 1) * q) / m
            return listOf(Band(maxOf((left - lowL[t + 1]) / m + gap, .22f), maxOf((lowR[t + 1] - left) / m + gap, .22f), minOf((foot - (y1 + 1) * q) / m - .02f, -.065f), e2),
                Band((left - midL) / m + gap, (midR - left) / m + gap, e2, e1), Band((left - topL[s]) / m + gap, (topR[s] - left) / m + gap, e1, (foot - y0 * q) / m + .02f))
        }
    }
}
