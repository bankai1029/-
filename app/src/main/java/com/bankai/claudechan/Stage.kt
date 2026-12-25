package com.bankai.claudechan

import android.content.Context
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 클로드짱을 그리는 스레드. 앱 화면·둥둥 창·배경화면이 각각 하나씩 가진다.
 * 보이지 않으면 완전히 멈추고, 거의 안 움직일 땐 프레임을 낮춰 배터리를 아낀다.
 */
class Stage(ctx: Context, private val maxTex: Int, private val smooth: Boolean = true) {
    private val app = ctx.applicationContext
    private val th = HandlerThread("chara", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val h = Handler(th.looper)
    private val lock = Any()
    @Volatile private var nat = 0L
    private var egl: Egl? = null
    private var glOk = false
    private var surf: Surface? = null
    private var w = 0
    private var hh = 0
    private var ticking = false
    private var last = 0L
    private val waiting = ArrayList<(Long) -> Unit>()

    /** 발이 놓일 자리(왼쪽 아래 기준 px)와 1m 당 px */
    @Volatile var ox = 0f
    @Volatile var oy = 0f
    @Volatile var ppm = 100f
    @Volatile var fps = 30
    @Volatile var calmFps = 20
    @Volatile private var rushUntil = 0L
    /** 잠깐 동안 60프레임으로 그림 (배경이 미끄러질 때) */
    fun rush(ms: Long) { rushUntil = System.nanoTime() + ms * 1_000_000L }
    @Volatile var visible = false
        set(v) { field = v; h.post { kick() } }
    @Volatile var failed = false
        private set(v) { if (v && !field) onFail?.invoke(); field = v }
    /** 3D 를 쓸 수 없을 때 한 번 불림 */
    var onFail: (() -> Unit)? = null

    /** 동작이 시작되거나 끝날 때(0). 그리기 스레드에서 불림 */
    var onAct: ((Int) -> Unit)? = null
    private var act = 0

    /** GL 이 새로 준비될 때마다(그림을 다시 올려야 함). 그리기 스레드에서 불림 */
    var onReady: ((Long) -> Unit)? = null

    init {
        h.post {
            val n = Native.create(app.assets)
            synchronized(lock) { nat = n }
            if (n == 0L) { failed = true; Log.e("claudechan", "모델을 읽지 못함") }
            kick()
        }
    }

    /** 엔진에 할 일 맡기기 (GL 준비 전이면 준비된 뒤에 실행) */
    fun run(f: (Long) -> Unit) { h.post { if (glOk) f(nat) else if (!failed) waiting.add(f) } }
    fun cmd(op: Int, a: Float = 0f, b: Float = 0f, c: Float = 0f) = run { Native.cmd(it, op, a, b, c) }
    fun play(act: Int, speed: Float = 1f) = cmd(Native.PLAY, act.toFloat(), speed)
    fun mood(m: Int, strength: Float, sec: Float) = cmd(Native.MOOD, m.toFloat(), strength, sec)

    fun hit(x: Float, y: Float, slack: Float = 0f): Int = synchronized(lock) { if (nat != 0L) Native.hit(nat, x, y, slack) else 0 }
    fun action(): Int = synchronized(lock) { if (nat != 0L) Native.action(nat) else 0 }
    /** 머리의 화면 위치 x, y 와 반지름(px, 왼쪽 위 기준) */
    fun head(): FloatArray = FloatArray(3).also { o -> synchronized(lock) { if (nat != 0L) Native.head(nat, o) } }

    /** 그릴 곳을 바꾼다. null 이면 완전히 떼어 낼 때까지 기다린다 */
    fun surface(s: Surface?, width: Int, height: Int) {
        val done = CountDownLatch(1)
        h.post {
            try {
                if (s !== surf || s == null) { egl?.detach(); surf = s }
                w = width; hh = height
                kick()
            } finally { done.countDown() }
        }
        if (s == null) done.await(800, TimeUnit.MILLISECONDS)
    }

    fun release() {
        val done = CountDownLatch(1)
        h.post {
            visible = false; surf = null
            if (glOk) { egl?.pbuffer(); Native.glFree(nat); glOk = false }
            egl?.close(); egl = null
            synchronized(lock) { if (nat != 0L) Native.destroy(nat); nat = 0L }
            done.countDown(); th.quitSafely()
        }
        done.await(1, TimeUnit.SECONDS)
    }

    /** 안 보이는 동안 그래픽 메모리를 비워 둠. 다시 보이면 알아서 새로 올림 */
    fun trim() { h.post { if (!visible && glOk) { egl?.pbuffer(); Native.glFree(nat); glOk = false; egl?.close(); egl = null } } }

    private fun kick() {
        if (ticking || !visible || surf == null || nat == 0L || w <= 0) return
        ticking = true
        Choreographer.getInstance().postFrameCallback(cb)
    }

    private val cb = object : Choreographer.FrameCallback {
        override fun doFrame(ns: Long) {
            val s = surf
            if (!visible || s == null || nat == 0L) { ticking = false; last = 0L; return }
            val step = 1_000_000_000L / (if (ns < rushUntil) 60 else if (glOk && Native.calm(nat)) calmFps else fps).coerceIn(2, 120)
            if (last == 0L || ns - last >= step - 3_000_000L) {
                val dt = if (last == 0L) 1f else (ns - last) / 1e9f
                last = ns
                if (!drawOnce(s, dt)) { ticking = false; last = 0L; return }
            }
            val wait = (last + step - System.nanoTime()) / 1_000_000L - 7
            Choreographer.getInstance().postFrameCallbackDelayed(this, wait.coerceAtLeast(0))
        }
    }

    private fun drawOnce(s: Surface, dt: Float): Boolean {
        try {
            val e = egl ?: Egl(smooth).also { egl = it }
            if (!s.isValid || !e.attach(s)) return false
            if (!glOk) {
                val ok = Native.glInit(nat, maxTex); glOk = true; if (!ok) { failed = true; return false }
                onReady?.invoke(nat)
                waiting.forEach { it(nat) }; waiting.clear()
            }
            Native.frame(nat, w, hh, ox, oy, ppm, dt)
            val a = Native.action(nat); if (a != act) { act = a; onAct?.invoke(a) }
            if (!e.swap()) { // GPU 가 초기화된 경우: 처음부터 다시
                glOk = false; e.close(); egl = null
            }
            return true
        } catch (t: Throwable) {
            Log.e("claudechan", "그리기 실패", t); if (egl == null) failed = true
            return false
        }
    }

    private class Egl(smooth: Boolean) {
        private val d: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val cfg: EGLConfig
        private val ctx: EGLContext
        private var win: EGLSurface = EGL14.EGL_NO_SURFACE
        private var of: Surface? = null
        private var pb: EGLSurface = EGL14.EGL_NO_SURFACE

        init {
            val v = IntArray(2); EGL14.eglInitialize(d, v, 0, v, 1)
            var c: EGLConfig? = null
            for ((sm, dep) in if (smooth) listOf(4 to 24, 4 to 16, 2 to 16, 0 to 24, 0 to 16) else listOf(0 to 24, 0 to 16)) {
                val a = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, dep,
                    EGL14.EGL_SAMPLE_BUFFERS, if (sm > 0) 1 else 0, EGL14.EGL_SAMPLES, sm, EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE)
                val o = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
                if (EGL14.eglChooseConfig(d, a, 0, o, 0, 1, n, 0) && n[0] > 0) { c = o[0]; break }
            }
            cfg = c ?: throw IllegalStateException("맞는 EGL 설정 없음")
            ctx = EGL14.eglCreateContext(d, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            check(ctx != EGL14.EGL_NO_CONTEXT) { "OpenGL ES 3 을 쓸 수 없음" }
        }

        fun attach(s: Surface): Boolean {
            if (of === s && win != EGL14.EGL_NO_SURFACE) return true
            detach()
            win = EGL14.eglCreateWindowSurface(d, cfg, s, intArrayOf(EGL14.EGL_NONE), 0)
            if (win == EGL14.EGL_NO_SURFACE) return false
            of = s
            return EGL14.eglMakeCurrent(d, win, win, ctx)
        }

        fun pbuffer() {
            if (pb == EGL14.EGL_NO_SURFACE) pb = EGL14.eglCreatePbufferSurface(d, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(d, pb, pb, ctx)
        }

        fun detach() {
            if (win == EGL14.EGL_NO_SURFACE) return
            pbuffer()
            EGL14.eglDestroySurface(d, win); win = EGL14.EGL_NO_SURFACE; of = null
        }

        fun swap(): Boolean = EGL14.eglSwapBuffers(d, win) || EGL14.eglGetError() != EGL14.EGL_CONTEXT_LOST

        fun close() {
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (win != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(d, win)
            if (pb != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(d, pb)
            win = EGL14.EGL_NO_SURFACE; pb = EGL14.EGL_NO_SURFACE; of = null
            EGL14.eglDestroyContext(d, ctx); EGL14.eglReleaseThread()
        }
    }
}
