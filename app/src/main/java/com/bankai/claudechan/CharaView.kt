package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.ViewConfiguration
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** 투명 배경 위에 클로드짱을 보여주는 뷰. cap 은 그림의 긴 쪽 최대 픽셀(0 이면 그대로) */
@SuppressLint("ViewConstructor")
class CharaView(ctx: Context, val stage: Stage, val pane: Pane, private val cap: Int = 0) : TextureView(ctx), TextureView.SurfaceTextureListener {
    constructor(ctx: Context, maxTex: Int) : this(ctx, Stage(ctx, maxTex))
    private constructor(ctx: Context, s: Stage) : this(ctx, s, s.main)

    /** 뷰 크기가 정해지면 발 위치와 크기를 정함. 뷰 기준 px 로 돌려준다 */
    var arrange: (Int, Int) -> Spot? = { w, h -> val k = h * .93f / 1.80f; Spot(w / 2f, h * .035f, k) }
    private var s: Surface? = null
    /** 뷰 크기 대비 실제로 그리는 크기 */
    var k = 1f
        private set
    /** 실제로 그리는 크기를 직접 정함 (얇은 창을 큰 창과 똑같이 맞출 때) */
    var zoom = 0f
    private var frames = 0
    private val waits = ArrayList<Pair<Int, () -> Unit>>()
    private var blank: (() -> Unit)? = null

    init { isOpaque = false; surfaceTextureListener = this }

    fun put(p: Spot) { pane.at = if (k == 1f) p else Spot(p.x * k, p.y * k, p.ppm * k) }
    fun rearrange() { if (width > 0) arrange(width, height)?.let { put(it) } }

    private fun fit(st: SurfaceTexture, w: Int, h: Int) {
        k = if (zoom > 0) zoom else if (cap > 0 && max(w, h) > cap) cap / max(w, h).toFloat() else 1f; val a = max(1, if (zoom > 0) ceil(w * k).toInt() else (w * k).toInt()); val b = max(1, if (zoom > 0) ceil(h * k).toInt() else (h * k).toInt())
        if (k != 1f) st.setDefaultBufferSize(a, b)
        arrange(w, h)?.let { put(it) }; val f = s ?: Surface(st).also { s = it }; stage.surface(pane, f, a, b)
    }
    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = fit(st, w, h)
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = fit(st, w, h)
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { stage.surface(pane, null, 0, 0); s?.release(); s = null; return true }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) { frames++; if (waits.isNotEmpty()) { val now = waits.filter { it.first <= frames }; waits.removeAll(now.toSet()); now.forEach { postOnAnimation(it.second) } }; if (pane.clean) blank?.let { blank = null; postOnAnimation(it) } }

    private var peep: Bitmap? = null
    /** 지금 보이는 그림에서 (x, y) 둘레 near(px) 안에 몸이 그려져 있는지. 다리 사이처럼 양옆이 다 몸인 좁은 틈(gap)도 몸으로 침. 머리카락이나 옷자락까지 눈에 보이는 그대로. 그림을 못 읽으면 null */
    fun solid(x: Float, y: Float, near: Float, gap: Float): Boolean? {
        if (!isAvailable || width < 1 || height < 1) return null
        val z = min(1f, 360f / max(width, height)); val w = max(1, (width * z).toInt()); val h = max(1, (height * z).toInt()); val b = peep?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { peep = it }
        try { b.eraseColor(0); getBitmap(b) } catch (e: Exception) { return null }
        val r = near * z; val n = ceil(r).toInt(); val cx = (x * z).toInt(); val cy = (y * z).toInt()
        fun body(a: Int, c: Int) = a in 0 until w && c in 0 until h && Color.alpha(b.getPixel(a, c)) > 150   // 발밑 그림자는 흐려서 안 걸림
        for (j in -n..n) for (i in -n..n) if (i * i + j * j <= r * r + 1 && body(cx + i, cy + j)) return true
        val g = 1..ceil(gap * z).toInt(); return g.any { body(cx - it, cy) } && g.any { body(cx + it, cy) }
    }

    /** 지금 보이는 그림의 줄마다 몸이 시작하고 끝나는 x (뷰 기준 px). 줄은 높이를 360칸쯤으로 나눈 것. 빈 줄은 시작이 끝보다 큼 */
    fun rows(): Pair<FloatArray, FloatArray>? {
        if (!isAvailable || width < 1 || height < 1) return null
        val z = min(1f, 360f / max(width, height)); val w = max(1, (width * z).toInt()); val h = max(1, (height * z).toInt()); val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); try { getBitmap(b) } catch (e: Exception) { return null }
        val p = IntArray(w * h); b.getPixels(p, 0, w, 0, 0, w, h); b.recycle(); val lo = FloatArray(h) { 1f }; val hi = FloatArray(h) { 0f }; val q = width.toFloat() / w
        for (y in 0 until h) { var a = -1; var c = -1; for (x in 0 until w) if (Color.alpha(p[y * w + x]) > 60) { if (a < 0) a = x; c = x }; if (a >= 0) { lo[y] = a * q; hi[y] = (c + 1) * q } }
        return lo to hi
    }

    /** 새 그림이 n 번 화면에 나간 뒤에 실행 */
    fun after(n: Int, f: () -> Unit) { waits.add(frames + n to f) }
    /** 비워 둔 그림이 화면에 나간 뒤에 실행 */
    fun whenBlank(f: () -> Unit) { blank = f }
    fun forget() { waits.clear(); blank = null }
}

/** 손짓을 "톡", "쓰다듬기", "들어서 옮기기", "두 손가락으로 크기 바꾸기"로 나눔 */
class Toucher(ctx: Context, private val stage: Stage, private val cb: Callback, private val canDrag: Boolean, private val solid: ((Float, Float) -> Boolean?)? = null) {
    interface Callback {
        /** 첫 손가락이 닿음 / 다 떨어짐 */
        fun onFinger(on: Boolean) {}
        fun onTap(part: Int)
        fun onPat(start: Boolean, ms: Long)
        fun onGrab() {}
        fun onDrag(dx: Float, dy: Float, vx: Float, vy: Float) {}
        fun onDrop() {}
        /** 두 손가락. 가운데의 화면 위치. 돌려주는 값이 false 면 무시 */
        fun onPinchStart(x: Float, y: Float): Boolean = false
        fun onPinch(scale: Float, x: Float, y: Float) {}
        fun onPinchEnd() {}
    }

    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val slack = 12 * ctx.resources.displayMetrics.density
    private val main = Handler(Looper.getMainLooper())
    private var part = 0
    private var rx = 0f; private var ry = 0f; private var t0 = 0L; private var lt = 0L
    private var mode = 0 // 0 대기 1 쓰다듬기 2 옮기기 3 두 손가락 4 손을 다 뗄 때까지 무시
    private var span = 1f
    private var down = false
    private var ax = 0f; private var ay = 0f                                 // 첫 손가락의 화면 위치
    private var far = false; private var bx = 0f; private var by = 0f        // 창 밖에 닿은 두 번째 손가락
    private val longPress = Runnable { if (down && mode == 0 && canDrag) grab() }
    private val lookAway = Runnable { stage.cmd(Native.LOOK, 0f, 0f, 0f) }
    private val still = Runnable { if (mode == 2) stage.cmd(Native.SHOVE, 0f, 0f) }

    private companion object { const val HOLD = 700L }

    private fun grab() { mode = 2; stage.cmd(Native.GRAB, 1f); cb.onGrab() }
    private fun apart(e: MotionEvent) = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)).coerceAtLeast(slop.toFloat())
    private fun midX(e: MotionEvent) = (e.getX(0) + e.getX(1)) / 2 + e.rawX - e.x
    private fun midY(e: MotionEvent) = (e.getY(0) + e.getY(1)) / 2 + e.rawY - e.y

    private fun begin(d: Float, x: Float, y: Float) {
        main.removeCallbacks(longPress); main.removeCallbacks(still)
        when (mode) { 1 -> { stage.cmd(Native.PAT, 0f); cb.onPat(false, 0) }; 2 -> { stage.cmd(Native.SHOVE, 0f, 0f); stage.cmd(Native.GRAB, 0f) } }
        span = d; mode = if (cb.onPinchStart(x, y)) 3 else 4; stage.cmd(Native.LOOK, 0f, 0f, 0f)
    }
    private fun farApart() = hypot(bx - ax, by - ay).coerceAtLeast(slop.toFloat())

    /** 창 밖에 닿은 두 번째 손가락. 그물(Net)이 받아서 넘겨준다. 첫 손가락이 없으면 false */
    fun onFar(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { if (!down) return false; if (canDrag && mode < 3) { far = true; bx = e.rawX; by = e.rawY; begin(farApart(), (ax + bx) / 2, (ay + by) / 2) } }
            MotionEvent.ACTION_MOVE -> if (far && mode == 3) { bx = e.rawX; by = e.rawY; cb.onPinch(farApart() / span, (ax + bx) / 2, (ay + by) / 2) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (far) { far = false; if (mode == 3) { mode = 4; cb.onPinchEnd() } }
        }
        return true
    }

    fun onTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                down = true; mode = 0; far = false; ax = e.rawX; ay = e.rawY; cb.onFinger(true); rx = e.rawX; ry = e.rawY; t0 = e.eventTime; lt = t0
                main.removeCallbacks(lookAway); part = when (solid?.invoke(e.x, e.y)) { null -> stage.hit(e.x, e.y, slack); false -> Part.NONE; true -> stage.hit(e.x, e.y, slack * 3).let { if (it == Part.NONE) Part.ARM else it } }
                if (!canDrag || part != Part.NONE) { stage.cmd(Native.LOOK, e.x, e.y, 1f); main.postDelayed(longPress, HOLD) }   // 몸이 아닌 빈 곳을 누르면 아무 반응도 안 함
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (down && canDrag && e.pointerCount == 2 && mode < 3) begin(apart(e), midX(e), midY(e))
            MotionEvent.ACTION_MOVE -> {
                ax = e.rawX; ay = e.rawY
                if (!down || mode == 4) return true
                if (mode == 3) { if (far) cb.onPinch(farApart() / span, (ax + bx) / 2, (ay + by) / 2) else if (e.pointerCount > 1) cb.onPinch(apart(e) / span, midX(e), midY(e)); return true }
                val far = hypot(e.rawX - rx, e.rawY - ry)
                if (mode == 0 && far > slop) {
                    main.removeCallbacks(longPress)
                    if (part == Part.HEAD || part == Part.HAIR || part == Part.PIN) { mode = 1; cb.onPat(true, 0) } // 다른 데는 가만히 HOLD 만큼 누르고 있어야만 옮겨짐
                }
                when (mode) {
                    1 -> { val hd = stage.head(); stage.cmd(Native.PAT, 1f, (e.x - hd[0]) / hd[2].coerceAtLeast(1f)) }
                    2 -> {
                        val dx = e.rawX - rx; val dy = e.rawY - ry; val dt = (e.eventTime - lt).coerceAtLeast(1) / 1000f
                        rx = e.rawX; ry = e.rawY; lt = e.eventTime
                        stage.cmd(Native.SHOVE, (dx / dt).coerceIn(-4000f, 4000f), (-dy / dt).coerceIn(-4000f, 4000f)); cb.onDrag(dx, dy, dx / dt, dy / dt)
                        main.removeCallbacks(still); main.postDelayed(still, 60)
                    }
                    else -> if (!canDrag || part != Part.NONE) stage.cmd(Native.LOOK, e.x, e.y, 1f)
                }
            }
            MotionEvent.ACTION_POINTER_UP -> if (mode == 3 && (!far || e.actionIndex == 0)) { mode = 4; cb.onPinchEnd() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!down) return true
                down = false; far = false; cb.onFinger(false); main.removeCallbacks(longPress)
                when (mode) {
                    0 -> if (e.actionMasked == MotionEvent.ACTION_UP && hypot(e.rawX - rx, e.rawY - ry) <= slop) { if (part != Part.NONE) stage.nudge(part, e.x); cb.onTap(part) }
                    1 -> { stage.cmd(Native.PAT, 0f); cb.onPat(false, e.eventTime - t0) }
                    2 -> { val dx = e.rawX - rx; val dy = e.rawY - ry; if (dx != 0f || dy != 0f) cb.onDrag(dx, dy, 0f, 0f); main.removeCallbacks(still); stage.cmd(Native.SHOVE, 0f, 0f); stage.cmd(Native.GRAB, 0f); cb.onDrop() }
                    3 -> cb.onPinchEnd()
                }
                mode = 0; main.removeCallbacks(lookAway); main.postDelayed(lookAway, 1600)
            }
        }
        return true
    }
}
