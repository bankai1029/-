package com.bankai.claudechan

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * 화면 전체 무대. 크기를 바꿀 때, 뽀뽀하러 튀어나올 때, 화면을 가로막을 때만 잠깐 깔린다.
 * 작은 창과 똑같은 자리에 먼저 그린 다음 작은 창을 비우기 때문에 옮겨 가는 티가 나지 않는다.
 */
@SuppressLint("ViewConstructor")
class Big(private val ui: Context, private val stage: Stage, private val small: CharaView, private val add: (View) -> Boolean, private val remove: (View) -> Unit) {
    private val h = Handler(Looper.getMainLooper())
    val curtain = CurtainView(ui)
    val view = CharaView(ui, stage, stage.big, 2400)
    val fx = FxView(ui)
    val root = FrameLayout(ui).apply { addView(curtain, FrameLayout.LayoutParams(MATCH, MATCH)); addView(view, FrameLayout.LayoutParams(MATCH, MATCH)); addView(fx, FrameLayout.LayoutParams(MATCH, MATCH)) }
    var bubble: BubbleView? = null
        private set
    private var panel: View? = null
    private var up = false; private var ready = false; private var shutter: ValueAnimator? = null
    /** 큰 무대를 쓰는 중 */
    val busy get() = up

    /** 작은 창에서 그려지던 바로 그 자리 */
    private fun same(): Spot? {
        val a = IntArray(2); val b = IntArray(2); small.getLocationOnScreen(a); root.getLocationOnScreen(b); val s = small.pane.at; if (root.height == 0) return null
        return Spot(a[0] - b[0] + s.x, root.height - (a[1] - b[1] + small.height - s.y), s.ppm)
    }
    fun put(footX: Float, footY: Float, m: Float) { if (root.height > 0) view.put(Spot(footX, root.height - footY, m)) }

    fun open(onReady: () -> Unit, onFail: () -> Unit) {
        if (up) { onFail(); return }
        up = true; ready = false; view.arrange = { _, _ -> if (ready) null else same() }; stage.big.show = true; stage.rush(1500)
        if (!add(root)) { up = false; stage.big.show = false; onFail(); return }
        val late = Runnable { if (up && !ready) { kill(); onFail() } }; h.postDelayed(late, 1500)
        view.after(1) { root.postOnAnimation { if (up && !ready) {
            h.removeCallbacks(late); ready = true; stage.main.show = false
            // 작은 창이 비워진 게 화면에 나간 다음에 움직이기 시작해야, 느린 폰에서도 둘로 겹쳐 보이지 않음
            var went = false; val go = { if (up && !went) { went = true; onReady() } }; small.whenBlank(go); h.postDelayed(go, 300)
        } } }
    }

    /** 작은 창으로 돌아감. 부르기 전에 작은 창을 알맞은 자리와 크기로 맞춰 둔다 */
    fun close(done: () -> Unit) {
        if (!up) { done(); return }
        var fin = false; val end = { if (!fin && up) { fin = true; kill(); done() } }
        small.post { if (up) { stage.main.show = true; stage.rush(600); small.after(2) { root.postOnAnimation { end() } } } }; h.postDelayed({ end() }, 1200)
    }

    /** 바로 치움 */
    fun kill() {
        if (!up) return
        up = false; ready = false; h.removeCallbacksAndMessages(null); view.forget(); small.forget(); stage.main.show = true; stage.big.show = false; shutter?.cancel(); curtain.shut = 0f; fx.stop(); clear(); remove(root)
    }
    private fun clear() { bubble?.let { root.removeView(it) }; bubble = null; panel?.let { root.removeView(it) }; panel = null }

    fun shut(on: Boolean, ms: Long) { shutter?.cancel(); shutter = ValueAnimator.ofFloat(curtain.shut, if (on) 1f else 0f).apply { duration = ms; addUpdateListener { curtain.shut = it.animatedValue as Float }; start() } }

    fun say(s: Speech) {
        val w = root.width; if (w == 0) return; val land = w > root.height
        val b = bubble ?: BubbleView(ui, ui.dp(260)).also { bubble = it; it.tail = if (land) -1 else 0; it.tailAt = if (land) .5f else .5f; root.addView(it, FrameLayout.LayoutParams(WRAP, WRAP, if (land) Gravity.TOP or Gravity.LEFT else Gravity.TOP or Gravity.CENTER_HORIZONTAL)) }
        b.say(s); b.measure(View.MeasureSpec.makeMeasureSpec(w - ui.dp(32), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED)
        (b.layoutParams as FrameLayout.LayoutParams).apply { if (land) { leftMargin = (w * .5f + root.height * .20f).toInt(); topMargin = (root.height * .36f - b.measuredHeight * .5f).toInt().coerceAtLeast(ui.dp(24)) } else topMargin = (root.height * .235f - b.measuredHeight).toInt().coerceAtLeast(ui.dp(52)) }
        b.alpha = 0f; b.animate().alpha(1f).setDuration(140).start(); b.requestLayout()
    }
    fun hush() { bubble?.let { b -> b.animate().alpha(0f).setDuration(120).start() } }

    /** 아래쪽 단추들 */
    fun buttons(l: List<Pair<String, () -> Unit>>) {
        panel?.let { root.removeView(it) }; val land = root.width > root.height
        val c = ui.col { gravity = Gravity.CENTER_HORIZONTAL; alpha = 0f; translationY = dp(24).toFloat() }
        l.forEachIndexed { i, (t, f) -> val r = ui.dp(24).toFloat(); c.addView(ui.text(t, 15.5f, if (i == 0) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; setPadding(dp(22), 0, dp(22), 0); background = touchable(round(if (i == 0) C.orange else 0xF5FFFCF7.toInt(), r), r, if (i == 0) 0x44FFFFFF else 0x22D8663F); setOnClickListener { f() } }, lp(ui.dp(230), ui.dp(48)) { topMargin = if (i == 0) 0 else ui.dp(9) }) }
        root.addView(c, FrameLayout.LayoutParams(WRAP, WRAP, if (land) Gravity.CENTER_VERTICAL or Gravity.LEFT else Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { if (land) leftMargin = ui.dp(48) else bottomMargin = ui.dp(64) }); panel = c; c.animate().alpha(1f).translationY(0f).setDuration(220).start()
    }
    fun noButtons() { panel?.let { c -> panel = null; c.animate().alpha(0f).setDuration(120).withEndAction { root.removeView(c) }.start() } }
}
