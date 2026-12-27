package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * 화면 전체 무대. 크기를 바꿀 때, 뽀뽀하러 튀어나올 때, 화면을 가로막을 때만 잠깐 깔린다.
 * 작은 창과 똑같은 자리에 먼저 그린 다음 작은 창을 비우기 때문에 옮겨 가는 티가 나지 않는다.
 */
@SuppressLint("ViewConstructor")
class Big(private val ui: Context, private val stage: Stage, private val small: Small, private val add: (View) -> Boolean, private val remove: (View) -> Unit) {
    /** 평소에 그리는 작은 창들 (네모난 창 하나, 또는 얇은 창 세 장) */
    interface Small {
        val view: CharaView
        /** 발이 있는 화면 위치(왼쪽 위 기준 px)와 1m 당 px */
        fun foot(): Spot
        /** 비움. 비워진 게 화면에 나가면 go */
        fun hide(go: () -> Unit)
        /** 다시 그림 */
        fun show()
    }
    private val h = Handler(Looper.getMainLooper())
    val view = CharaView(ui, stage, stage.big, 2400)
    val fx = FxView(ui)
    val root = FrameLayout(ui).apply { addView(view, FrameLayout.LayoutParams(MATCH, MATCH)); addView(fx, FrameLayout.LayoutParams(MATCH, MATCH)) }
    var bubble: BubbleView? = null
        private set
    private var panel: View? = null
    private var up = false; private var ready = false
    /** 무대를 깔거나 치울 때마다 달라지는 번호. 늦게 도착한 예전 일이 새로 깐 무대를 건드리지 못하게 함 */
    var turn = 0
        private set
    /** 가로막고 서 있는 자리. 말풍선과 단추를 여기에 맞춘다 */
    var shield: Shield? = null
    /** 큰 무대를 쓰는 중 */
    val busy get() = up

    /** 작은 창에서 그려지던 바로 그 자리 */
    private fun same(): Spot? { val b = IntArray(2); root.getLocationOnScreen(b); val s = small.foot(); return if (root.height == 0) null else Spot(s.x - b[0], root.height - (s.y - b[1]), s.ppm) }
    fun put(footX: Float, footY: Float, m: Float) { if (root.height > 0) view.put(Spot(footX, root.height - footY, m)) }

    /** quick: 작은 창이 비워지기를 기다리지 않고 바로 시작 (급할 때. 처음 0.06초는 제자리에서 움츠리는 동작이라 티가 안 남) */
    fun open(onReady: () -> Unit, onFail: () -> Unit, quick: Boolean = false) {
        if (up) { onFail(); return }
        val me = ++turn; up = true; ready = false; view.arrange = { _, _ -> if (ready) null else same() }; stage.big.show = true; stage.rush(1500)
        if (!add(root)) { up = false; stage.big.show = false; onFail(); return }
        val late = Runnable { if (me == turn && !ready) { kill(); onFail() } }; h.postDelayed(late, 1500)
        view.after(1) { next { if (me == turn && !ready) {
            h.removeCallbacks(late); ready = true
            // 작은 창이 비워진 게 화면에 나간 다음에 움직이기 시작해야, 느린 폰에서도 둘로 겹쳐 보이지 않음
            var went = false; val go = { if (me == turn && !went) { went = true; onReady() } }; small.hide { if (!quick) go() }; if (quick) go() else h.postDelayed(go, 300)
        } } }
    }

    /** 작은 창으로 돌아감. 부르기 전에 작은 창을 알맞은 자리와 크기로 맞춰 둔다 */
    fun close(done: () -> Unit) {
        if (!up) { done(); return }
        val me = turn; val end = { if (me == turn) { kill(); done() } }
        small.view.post { if (me == turn) { small.show(); stage.rush(600); small.view.after(2) { next { end() } } } }; h.postDelayed({ end() }, 1200)
    }
    /** 다음 프레임에. 뷰에 맡기면, 이미 치운 뷰는 다시 붙을 때까지 미뤄 두었다가 엉뚱한 때에 실행함 */
    private fun next(f: () -> Unit) { Choreographer.getInstance().postFrameCallback { f() } }

    /** 바로 치움 */
    fun kill() {
        if (!up) return
        turn++; up = false; ready = false; h.removeCallbacksAndMessages(null); view.forget(); small.view.forget(); small.show(); stage.big.show = false; shield = null; fx.stop(); clear(); remove(root)
    }
    private fun clear() { bubble?.let { root.removeView(it) }; bubble = null; panel?.let { root.removeView(it) }; panel = null }

    fun say(s: Speech) {
        val w = root.width; val hh = root.height; if (w == 0) return; val land = w > hh; val g = shield; val right = g == null || g.x < .55f
        val b = bubble ?: BubbleView(ui, ui.dp(260)).also { bubble = it; root.addView(it, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.LEFT)) }
        b.tail = if (land) (if (right) -1 else 1) else 0; b.tailAt = .5f; b.say(s); val un = View.MeasureSpec.UNSPECIFIED; val lim = View.MeasureSpec.makeMeasureSpec(if (land) w * 2 / 5 else w - ui.dp(32), View.MeasureSpec.AT_MOST); b.measure(lim, un)
        var x: Float; var y: Float
        if (land) { val hx = g?.side(right) ?: (w * .5f + hh * .20f); x = if (right) hx + ui.dp(4) else hx - ui.dp(4) - b.measuredWidth; y = (g?.y ?: .36f) * hh - b.measuredHeight * .5f }
        else {
            x = (g?.x ?: .5f) * w - b.measuredWidth * .5f; y = (g?.top ?: (hh * .235f)) - b.measuredHeight
            if (g != null && y < ui.dp(34)) { b.tail = 2; b.measure(lim, un); y = g.chin + ui.dp(10) }                    // 머리 위에 자리가 없으면 턱 밑에
        }
        (b.layoutParams as FrameLayout.LayoutParams).apply { leftMargin = x.toInt().coerceIn(ui.dp(8), (w - b.measuredWidth - ui.dp(8)).coerceAtLeast(ui.dp(8))); topMargin = y.toInt().coerceAtLeast(ui.dp(if (land) 12 else 34)); if (!land) b.tailAt = (((g?.x ?: .5f) * w - leftMargin) / b.measuredWidth).coerceIn(.15f, .85f) }
        b.alpha = 0f; b.animate().alpha(1f).setDuration(140).start(); b.requestLayout()
    }
    fun hush() { bubble?.let { b -> b.animate().alpha(0f).setDuration(120).start() } }

    /** 아래쪽 단추들. 가로 화면에서는 뻗은 팔을 가리지 않게 맨 아래에 한 줄로 */
    fun buttons(l: List<Pair<String, () -> Unit>>) {
        panel?.let { root.removeView(it) }; val land = root.width > root.height
        val c = (if (land) ui.row() else ui.col()).apply { gravity = Gravity.CENTER_HORIZONTAL; alpha = 0f; translationY = dp(24).toFloat() }
        l.forEachIndexed { i, (t, f) ->
            val r = ui.dp(24).toFloat(); val b = ui.text(t, if (land) 14.5f else 15.5f, if (i == 0) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; maxLines = 1; val x = dp(if (land) 8 else 22); setPadding(x, 0, x, 0); background = touchable(round(if (i == 0) C.accent else C.veil(0xF5), r), r, if (i == 0) 0x44FFFFFF else C.fade(C.accent, 0x22)); setOnClickListener { f() } }
            c.addView(b, if (land) lp(ui.dp(152), ui.dp(46)) { leftMargin = if (i == 0) 0 else ui.dp(9) } else lp(ui.dp(230), ui.dp(48)) { topMargin = if (i == 0) 0 else ui.dp(9) })
        }
        root.addView(c, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = ui.dp(if (land) 20 else 64) }); panel = c; c.animate().alpha(1f).translationY(0f).setDuration(220).start()
    }
    fun noButtons() { panel?.let { c -> panel = null; c.animate().alpha(0f).setDuration(120).withEndAction { root.removeView(c) }.start() } }
}
