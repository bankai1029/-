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

/** 발이 놓일 자리(왼쪽 아래 기준 px)와 1m 당 px */
class Spot(val x: Float, val y: Float, val ppm: Float)

/** 그릴 곳 하나 */
class Pane(show: Boolean) {
    internal var surf: Surface? = null
    internal var w = 0
    internal var h = 0
    @Volatile internal var clean = false      // 이미 비워 둠
    @Volatile var at = Spot(0f, 0f, 100f)
    /** 끄면 투명하게 비워 둠 */
    @Volatile var show = show
    /** 얇은 창이면, 작은 창 그림에서 이 조각이 차지하는 자리: 왼쪽, 아래, 폭, 높이 (그리는 px) */
    @Volatile var cut: FloatArray? = null
}

/**
 * 캐릭터를 그리는 스레드. 앱 화면·둥둥 창·배경화면이 각각 하나씩 가진다.
 * 보이지 않으면 완전히 멈추고, 거의 안 움직일 땐 프레임을 낮춰 배터리를 아낀다.
 * 둥둥 모드는 평소에 작은 창(main)에만 그리다가, 크게 움직일 때만 화면 전체 무대(big)로 옮겨 간다.
 */
class Stage(ctx: Context, private val maxTex: Int, private val smooth: Boolean = true) {
    private val app = ctx.applicationContext
    private val th = HandlerThread("chara", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val h = Handler(th.looper)
    private val lock = Any()
    @Volatile private var nat = 0L
    private var egl: Egl? = null
    private var glOk = false
    private var ticking = false
    private var last = 0L
    private val waiting = ArrayList<(Long) -> Unit>()
    /** 지금 그리는 사람. 설정(Prefs.who)과 다르면 바꿔야 할 때 */
    @Volatile var who = Prefs(app).who
        private set

    val main = Pane(true)
    val big = Pane(false)
    /** 가만히 서 있을 때 main 대신 쓰는 얇은 창 세 장 (머리, 윗몸, 다리). main 과 같은 그림을 한 번만 그려서 나눠 붙인다 */
    val slices = List(3) { Pane(false) }
    /** 손짓을 시작하면 true, 다 끝나고 잠깐 가만히 있으면 false. 그리기 스레드에서 불림 */
    @Volatile var onStir: ((Boolean) -> Unit)? = null
    private var stirred = true; private var restAt = 0L
    /** 이 폰에서는 얇은 창에 나눠 그릴 수 없음 */
    @Volatile var thinFailed = false
        private set

    @Volatile var fps = 30
    @Volatile var calmFps = 20
    @Volatile private var rushUntil = 0L
    /** 잠깐 동안 60프레임으로 그림 (크게 움직이거나 배경이 미끄러질 때) */
    fun rush(ms: Long) { rushUntil = System.nanoTime() + ms * 1_000_000L }
    @Volatile var visible = false
        set(v) { field = v; h.post { kick() } }
    @Volatile var failed = false
        private set(v) { if (v && !field) onFail?.invoke(); field = v }
    /** 3D 를 쓸 수 없을 때 한 번 불림 */
    var onFail: (() -> Unit)? = null

    /** GL 이 새로 준비될 때마다(그림을 다시 올려야 함). 그리기 스레드에서 불림 */
    var onReady: ((Long) -> Unit)? = null

    init {
        h.post {
            val n = Native.create(app.assets, who.ordinal)
            synchronized(lock) { nat = n }
            if (n == 0L) { failed = true; Log.e("claudechan", "모델을 읽지 못함") }
            kick()
        }
    }

    // ───────── 교대 ─────────
    // 아래 넷은 그리기 스레드에서만 만짐. guest: 불러 두고 아직 안 바꾼 사람, guestGl: 그 사람 그림도 올려 뒀는지
    private var guest = 0L; private var guestWho = Who.CLAUDE; private var guestGl = false
    private var leaving: (() -> Unit)? = null; private var leaveBy = 0L

    /** 다른 사람을 불러 둠. 오래 걸리는 일(모델 읽기, 그림 풀기)은 따로 하고, 다 되면 메인 스레드에서 ready */
    fun summon(to: Who, ready: (Boolean) -> Unit) {
        val m = Handler(android.os.Looper.getMainLooper())
        Thread({
            val n = try { Native.create(app.assets, to.ordinal) } catch (t: Throwable) { Log.e("claudechan", "모델을 읽지 못함", t); 0L }; if (n != 0L) Native.prep(n, maxTex)
            val ok = n != 0L && h.post {
                drop(); guest = n; guestWho = to
                if (glOk) { guestGl = Native.glInit(n, maxTex) }   // 그림까지 미리 올려 둬야 바뀌는 순간에 멈칫하지 않음
                m.post { ready(true) }
            }
            if (!ok) { if (n != 0L) Native.destroy(n); m.post { ready(false) } }
        }, "summon").start()
    }
    private fun drop() { if (guest != 0L) { if (guestGl) Native.glFree(guest); Native.destroy(guest) }; guest = 0L; guestGl = false }

    /**
     * 불러 둔 사람으로 바꿈. 보이는 중이면 빙글 돌다가 옆모습이 되는 순간에 바뀌고, 이어서 돌면서 들어온다.
     * dress: 새로 온 사람의 첫 그림을 그리기 전에 입힐 것(그리기 스레드), done: 바뀐 직후(메인 스레드)
     */
    fun exchange(dress: (Long) -> Unit, done: () -> Unit) {
        val m = Handler(android.os.Looper.getMainLooper())
        h.post {
            if (guest == 0L) { m.post(done); return@post }
            val spin = glOk && ticking && (main.show || slices.any { it.show }) && !big.show
            val change = {
                val old = nat; if (glOk) Native.glFree(old); synchronized(lock) { nat = guest }; Native.destroy(old); who = guestWho; val ready = glOk && guestGl; if (glOk && !ready) glOk = false; guest = 0L; guestGl = false
                dress(nat); if (spin) Native.cmd(nat, Native.PLAY, Act.TURN_IN.toFloat(), 1f, 0f); if (ready) onReady?.invoke(nat); m.post(done); Unit
            }
            if (spin) { Native.cmd(nat, Native.PLAY, Act.TURN_OUT.toFloat(), 1f, 0f); rush(2600); leaveBy = System.nanoTime() + 1_500_000_000L; leaving = change } else change()
        }
    }

    /** 엔진에 할 일 맡기기 (GL 준비 전이면 준비된 뒤에 실행) */
    fun run(f: (Long) -> Unit) { h.post { if (glOk) f(nat) else if (!failed) waiting.add(f) } }
    fun cmd(op: Int, a: Float = 0f, b: Float = 0f, c: Float = 0f) = run { Native.cmd(it, op, a, b, c) }
    /** 몸에 딱 맞는 작은 창에 있음: 머리 위로 팔을 쭉 뻗는 기지개는 하품으로 바꿈 */
    var snug = false
    fun play(act: Int, speed: Float = 1f) { if (act != Act.NONE) rush((Native.duration(act).coerceAtMost(4f) * 1000).toLong() + 700); cmd(Native.PLAY, (if (snug && act == Act.STRETCH) Act.YAWN else act).toFloat(), speed) }   // 손짓하는 동안엔 60프레임
    /** 콕 찔린 몸이 밀렸다가 돌아옴. x: 닿은 자리(뷰 기준 px) */
    fun nudge(part: Int, x: Float) { rush(1100); cmd(Native.NUDGE, part.toFloat(), x) }
    fun mood(m: Int, strength: Float, sec: Float) = cmd(Native.MOOD, m.toFloat(), strength, sec)
    /** 가로막을 때 설 자리와 표정 */
    fun aim(s: Shield, hot: Boolean) { cmd(Native.AIM, s.x, s.y, s.raise); cmd(Native.HEAT, if (hot) 1f else 0f) }
    fun fly(kind: Float, now: Boolean = false) { rush(1200); cmd(Native.FLY, kind, if (now) 1f else 0f) }
    /** 동작이 t 초에 이르면 실행 (메인 스레드). 폰이 느려도 그림과 어긋나지 않는다 */
    fun at(act: Int, t: Float, f: () -> Unit) { val m = Handler(android.os.Looper.getMainLooper()); val t0 = System.nanoTime(); h.post(object : Runnable {
        var seen = false
        override fun run() { val on = glOk && visible && Native.action(nat) == act; if (on) seen = true; val s = (System.nanoTime() - t0) / 1e9f; if (s > t * 3 + 1 || (seen && !on) || (!seen && s > 1) || (on && Native.actionTime(nat) >= t)) m.post(f) else h.postDelayed(this, 8) } }) }
    /** 제자리로 다 돌아온 뒤에 실행 (메인 스레드) */
    fun landed(f: () -> Unit) { val m = Handler(android.os.Looper.getMainLooper()); val end = System.nanoTime() + 2_500_000_000L; h.post(object : Runnable { override fun run() { if (glOk && visible && Native.flying(nat) && System.nanoTime() < end) h.postDelayed(this, 12) else m.post(f) } }) }

    fun hit(x: Float, y: Float, slack: Float = 0f): Int = synchronized(lock) { if (nat != 0L) Native.hit(nat, x, y, slack) else 0 }
    fun stance(): Int = synchronized(lock) { if (nat != 0L) Native.stance(nat) else 0 }
    fun action(): Int = synchronized(lock) { if (nat != 0L) Native.action(nat) else 0 }
    /** 머리의 화면 위치 x, y 와 반지름(px, 왼쪽 위 기준) */
    fun head(): FloatArray = FloatArray(3).also { o -> synchronized(lock) { if (nat != 0L) Native.head(nat, o) } }

    /** 그릴 곳을 바꾼다. null 이면 완전히 떼어 낼 때까지 기다린다 */
    fun surface(p: Pane, s: Surface?, width: Int, height: Int) {
        val done = CountDownLatch(1)
        h.post {
            try {
                if (s !== p.surf) p.surf?.let { egl?.detach(it) }
                p.surf = s; p.w = width; p.h = height; p.clean = false
                kick()
            } finally { done.countDown() }
        }
        if (s == null) done.await(800, TimeUnit.MILLISECONDS)
    }
    fun surface(s: Surface?, width: Int, height: Int) = surface(main, s, width, height)

    fun release() {
        val done = CountDownLatch(1)
        h.post {
            visible = false; main.surf = null; big.surf = null; slices.forEach { it.surf = null }
            if (glOk) { egl?.pbuffer(); Native.glFree(nat); glOk = false; if (guestGl) Native.glFree(guest) }
            egl?.close(); egl = null; guestGl = false; drop(); leaving = null
            synchronized(lock) { if (nat != 0L) Native.destroy(nat); nat = 0L }
            done.countDown(); th.quitSafely()
        }
        done.await(1, TimeUnit.SECONDS)
    }

    /** 안 보이는 동안 그래픽 메모리를 비워 둠. 다시 보이면 알아서 새로 올림 */
    fun trim() { h.post { if (!visible && glOk) { egl?.pbuffer(); Native.glFree(nat); if (guestGl) Native.glFree(guest); guestGl = false; glOk = false; egl?.close(); egl = null } } }

    private fun lead(): Pane? = if (big.show && big.surf != null) big else if (main.surf != null) main else null
    private fun kick() {
        val p = lead(); if (ticking || !visible || nat == 0L || p == null || p.w <= 0) return
        ticking = true
        Choreographer.getInstance().postFrameCallback(cb)
    }

    private val cb = object : Choreographer.FrameCallback {
        override fun doFrame(ns: Long) {
            if (!visible || nat == 0L || lead() == null) { ticking = false; last = 0L; leaving?.let { leaving = null; it() }; return }   // 교대하다가 가려지면 바로 바꿈
            val step = 1_000_000_000L / (if (ns < rushUntil) 60 else if (glOk && Native.calm(nat)) calmFps else fps).coerceIn(2, 120)
            if (last == 0L || ns - last >= step - 3_000_000L) {
                val dt = if (last == 0L) 1f else (ns - last) / 1e9f
                last = ns
                if (!drawOnce(dt)) { ticking = false; last = 0L; leaving?.let { leaving = null; it() }; return }
                leaving?.let { if (!glOk || Native.turned(nat) || ns > leaveBy) { leaving = null; it() } }
                onStir?.let { f -> if (Native.stirring(nat)) { restAt = 0L; if (!stirred) { stirred = true; f(true) } } else { if (restAt == 0L) restAt = ns; if (stirred && ns - restAt > 450_000_000L) { stirred = false; f(false) } } }
            }
            val wait = (last + step - System.nanoTime()) / 1_000_000L - 7
            Choreographer.getInstance().postFrameCallbackDelayed(this, wait.coerceAtLeast(0))
        }
    }

    private fun drawOnce(dt: Float): Boolean {
        try {
            val e = egl ?: Egl(smooth).also { egl = it }; val p = lead() ?: return false; val s = p.surf!!
            if (!s.isValid || !e.attach(s)) return false
            if (!glOk) {
                val ok = Native.glInit(nat, maxTex); glOk = true; if (!ok) { failed = true; return false }
                onReady?.invoke(nat)
                waiting.forEach { it(nat) }; waiting.clear()
            }
            var a = p.at; var ok = true; val thin = if (p === main) slices.filter { it.show && it.surf?.isValid == true && it.w > 0 } else emptyList()
            // 비워 둘 곳은 한 번만 지움
            fun rest(q: Pane) { val z = q.surf; if (ok && z != null && z.isValid && q.w > 0 && !q.show && !q.clean && e.attach(z)) { Native.blank(nat, q.w, q.h); q.clean = true; ok = e.swap(z) } }
            if (thin.isNotEmpty() && e.attach(thin[0].surf!!) && Native.frameTo(nat, p.w, p.h, a.x, a.y, a.ppm, dt)) { // 한 번 그려서 얇은 창들에 나눠 붙임. 큰 창과 자리를 넘겨주는 동안엔 양쪽 다
                for (q in thin) { val c = q.cut ?: continue; if (ok && e.attach(q.surf!!)) { Native.paste(nat, q.w, q.h, c[0], c[1], c[2], c[3]); q.clean = false; ok = e.swap(q.surf!!) } }
                if (ok && p.show && e.attach(s)) { Native.paste(nat, p.w, p.h, 0f, 0f, p.w.toFloat(), p.h.toFloat()); p.clean = false; ok = e.swap(s) } else rest(p)
            } else {
                if (thin.isNotEmpty()) { thinFailed = true; stirred = true; onStir?.invoke(true); e.attach(s) }; Native.frame(nat, p.w, p.h, a.x, a.y, a.ppm, dt); p.clean = !p.show; if (!p.show) Native.blank(nat, p.w, p.h); ok = e.swap(s)
                // 자리를 넘겨주는 동안엔 두 곳에 똑같이 그림
                val q = if (p === big) main else big; val z = q.surf
                if (q.show) { if (ok && z != null && z.isValid && q.w > 0 && e.attach(z)) { a = q.at; Native.redraw(nat, q.w, q.h, a.x, a.y, a.ppm); q.clean = false; ok = e.swap(z) } } else rest(q)
            }
            slices.forEach { rest(it) }
            if (!ok) { glOk = false; guestGl = false; e.close(); egl = null } // GPU 가 초기화된 경우: 처음부터 다시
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
        private val wins = HashMap<Surface, EGLSurface>()
        private var cur: Surface? = null
        private var pb: EGLSurface = EGL14.EGL_NO_SURFACE

        init {
            val v = IntArray(2); EGL14.eglInitialize(d, v, 0, v, 1)
            var c: EGLConfig? = null
            // 스텐실은 제미짱의 눈썹이 앞머리에 비쳐 보이게 하는 데 씀. 없는 폰이면 없는 대로
            for (st in listOf(8, 0)) { if (c != null) break; for ((sm, dep) in if (smooth) listOf(4 to 24, 4 to 16, 2 to 16, 0 to 24, 0 to 16) else listOf(0 to 24, 0 to 16)) {
                val a = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, dep, EGL14.EGL_STENCIL_SIZE, st,
                    EGL14.EGL_SAMPLE_BUFFERS, if (sm > 0) 1 else 0, EGL14.EGL_SAMPLES, sm, EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE)
                val o = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
                if (EGL14.eglChooseConfig(d, a, 0, o, 0, 1, n, 0) && n[0] > 0) { c = o[0]; break }
            } }
            cfg = c ?: throw IllegalStateException("맞는 EGL 설정 없음")
            ctx = EGL14.eglCreateContext(d, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            check(ctx != EGL14.EGL_NO_CONTEXT) { "OpenGL ES 3 을 쓸 수 없음" }
        }

        /** 이제부터 s 에 그림 */
        fun attach(s: Surface): Boolean {
            val w = wins.getOrPut(s) { EGL14.eglCreateWindowSurface(d, cfg, s, intArrayOf(EGL14.EGL_NONE), 0) }
            if (w == EGL14.EGL_NO_SURFACE) { wins.remove(s); return false }
            if (cur === s) return true
            if (!EGL14.eglMakeCurrent(d, w, w, ctx)) return false
            cur = s; return true
        }

        fun pbuffer() {
            if (pb == EGL14.EGL_NO_SURFACE) pb = EGL14.eglCreatePbufferSurface(d, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(d, pb, pb, ctx); cur = null
        }

        fun detach(s: Surface) { val w = wins.remove(s) ?: return; if (cur === s) pbuffer(); EGL14.eglDestroySurface(d, w) }

        fun swap(s: Surface): Boolean = EGL14.eglSwapBuffers(d, wins[s]) || EGL14.eglGetError() != EGL14.EGL_CONTEXT_LOST

        fun close() {
            EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            wins.values.forEach { EGL14.eglDestroySurface(d, it) }; wins.clear(); cur = null
            if (pb != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(d, pb)
            pb = EGL14.EGL_NO_SURFACE
            EGL14.eglDestroyContext(d, ctx); EGL14.eglReleaseThread()
        }
    }
}
