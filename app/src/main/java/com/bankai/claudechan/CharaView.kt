package com.bankai.claudechan

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.Surface
import android.view.TextureView
import android.view.ViewConfiguration
import kotlin.math.hypot

/** 투명 배경 위에 클로드짱을 보여주는 뷰 */
@SuppressLint("ViewConstructor")
class CharaView(ctx: Context, maxTex: Int, smooth: Boolean = true) : TextureView(ctx), TextureView.SurfaceTextureListener {
    val stage = Stage(ctx, maxTex, smooth)
    /** 뷰 크기가 정해지면 발 위치와 크기를 정함 */
    var arrange: (Stage, Int, Int) -> Unit = { s, w, h -> s.ppm = h * .93f / 1.80f; s.ox = w / 2f; s.oy = h * .035f }
    private var s: Surface? = null

    init { isOpaque = false; surfaceTextureListener = this }

    fun rearrange() { if (width > 0) arrange(stage, width, height) }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) { arrange(stage, w, h); s = Surface(st); stage.surface(s, w, h) }
    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) { arrange(stage, w, h); stage.surface(s, w, h) }
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { stage.surface(null, 0, 0); s?.release(); s = null; return true }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
}

/** 손짓을 "톡", "쓰다듬기", "들어서 옮기기"로 나눔 */
class Toucher(ctx: Context, private val stage: Stage, private val cb: Callback, private val canDrag: Boolean) {
    interface Callback {
        fun onTap(part: Int)
        fun onPat(start: Boolean, ms: Long)
        fun onGrab() {}
        fun onDrag(dx: Float, dy: Float, vx: Float, vy: Float) {}
        fun onDrop() {}
    }

    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val slack = 12 * ctx.resources.displayMetrics.density
    private val main = Handler(Looper.getMainLooper())
    private var part = 0
    private var x0 = 0f; private var y0 = 0f; private var rx = 0f; private var ry = 0f; private var t0 = 0L; private var lt = 0L
    private var mode = 0 // 0 대기 1 쓰다듬기 2 옮기기
    private var down = false
    private val longPress = Runnable { if (down && mode == 0 && canDrag) grab() }
    private val lookAway = Runnable { stage.cmd(Native.LOOK, 0f, 0f, 0f) }
    private val still = Runnable { if (mode == 2) stage.cmd(Native.SHOVE, 0f, 0f) }

    private fun grab() { mode = 2; stage.cmd(Native.GRAB, 1f); cb.onGrab() }

    fun onTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                down = true; mode = 0; x0 = e.x; y0 = e.y; rx = e.rawX; ry = e.rawY; t0 = e.eventTime; lt = t0
                part = stage.hit(e.x, e.y, slack); main.removeCallbacks(lookAway)
                stage.cmd(Native.LOOK, e.x, e.y, 1f); main.postDelayed(longPress, 420)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!down) return true
                val far = hypot(e.rawX - rx, e.rawY - ry)
                if (mode == 0 && far > slop) {
                    main.removeCallbacks(longPress)
                    if (part == Part.HEAD || part == Part.HAIR || part == Part.PIN) { mode = 1; cb.onPat(true, 0) } else if (canDrag) grab()
                }
                when (mode) {
                    1 -> { val hd = stage.head(); stage.cmd(Native.PAT, 1f, (e.x - hd[0]) / hd[2].coerceAtLeast(1f)) }
                    2 -> {
                        val dx = e.rawX - rx; val dy = e.rawY - ry; val dt = (e.eventTime - lt).coerceAtLeast(1) / 1000f
                        rx = e.rawX; ry = e.rawY; lt = e.eventTime
                        stage.cmd(Native.SHOVE, (dx / dt).coerceIn(-4000f, 4000f), (-dy / dt).coerceIn(-4000f, 4000f)); cb.onDrag(dx, dy, dx / dt, dy / dt)
                        main.removeCallbacks(still); main.postDelayed(still, 60)
                    }
                    else -> stage.cmd(Native.LOOK, e.x, e.y, 1f)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!down) return true
                down = false; main.removeCallbacks(longPress)
                when (mode) {
                    0 -> if (e.actionMasked == MotionEvent.ACTION_UP && hypot(e.rawX - rx, e.rawY - ry) <= slop) cb.onTap(part)
                    1 -> { stage.cmd(Native.PAT, 0f); cb.onPat(false, e.eventTime - t0) }
                    2 -> { val dx = e.rawX - rx; val dy = e.rawY - ry; if (dx != 0f || dy != 0f) cb.onDrag(dx, dy, 0f, 0f); main.removeCallbacks(still); stage.cmd(Native.SHOVE, 0f, 0f); stage.cmd(Native.GRAB, 0f); cb.onDrop() }
                }
                mode = 0; main.removeCallbacks(lookAway); main.postDelayed(lookAway, 1600)
            }
        }
        return true
    }
}
