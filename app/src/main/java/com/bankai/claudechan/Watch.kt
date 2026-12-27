package com.bankai.claudechan

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PerformanceHintManager
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 화면 보기. 안드로이드의 화면 공유로 받은 그림을 그때그때 살펴보고 바로 버린다.
 * 야한 장면인지는 폰 안에 든 작은 신경망(Native.eyeLook)으로만 판별하고, 그림을 저장하거나 보내지 않는다.
 *
 * 금방 알아채면서도 배터리를 아끼는 방법
 * - 화면이 바뀌거나 손이 닿는 동안에는 0.1초마다 보고, 잠잠하면 1초에 한 번만 본다.
 * - 마지막으로 다 살핀 화면에서 바뀐 곳만 다시 살핀다.
 * - 살필 곳들을 빠른 코어 몇 개에 나눠 맡긴다. 오래 움직이는 영상이면 1초에 몇 군데씩만 본다.
 */
class Watch(private val c: Context, private val cb: Callback) {
    interface Callback {
        fun onWatch(on: Boolean)
        /** 야한 장면을 봄. hot: 살짝이 아니라 노골적인 쪽, at: 야한 부분(화면 px) */
        fun onLewd(hot: Boolean, at: Rect)
        /** 캡처를 막은 앱이라 새까맣게만 보임 */
        fun onBlack()
        /** 클로드짱이 서 있는 네모(화면 px). 판별에서 뺀다 */
        fun mine(): Rect?
    }

    private val main = Handler(Looper.getMainLooper())
    private val th = HandlerThread("watch", Process.THREAD_PRIORITY_FOREGROUND).apply { start() }
    private val h = Handler(th.looper)
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var rd: ImageReader? = null
    private var w = 0; private var hh = 0; private var k = 1f
    private var net = 0L
    private var paused = false
    private var restUntil = 0L
    private var gone = emptyList<FloatArray>(); private var sameUntil = 0L; private var softUntil = 0L   // gone: 방금 비켜 준 화면에 있던 그림들
    private var lean = 0f; private var leanUntil = 0L                          // 노골적인 그림은 한 장 나오면 잇따라 나오기 마련이라, 막은 뒤 5분은 그림 쪽 기준을 후하게. 오해였으면 10분은 깐깐하게
    @Volatile private var guard = 0
    @Volatile private var sense = 1
    @Volatile var on = false
        private set
    val known = Known(c)

    fun tune() { val p = Prefs(c); guard = p.guard; sense = p.sense; h.post { again(); plan(400) } }
    /** 잠시 판별을 쉼 */
    fun rest(ms: Long) { h.post { restUntil = now() + ms; again(); plan(ms) } }
    /**
     * 막았다가 비켜선 뒤. quiet 동안은 아예 안 보고, 그 뒤로는 새로운 야한 그림이 나오면 바로 막되 방금 그 그림만은 same 까지 봐줌 (조금 넘겨서 자리가 달라져도).
     * wrong: 야한 게 아니라고 하니 외워 둠, soft: 잇따라 틀렸으니 10분 동안은 노골적인 것만 막음
     */
    fun release(quiet: Long, same: Long, wrong: Boolean = false, soft: Boolean = false) {
        h.post {
            val t = now(); restUntil = t + quiet; sameUntil = t + same; if (soft) softUntil = t + 10 * 60_000L; val b = buf; val l = spots.map { Look(it.x, it.y, it.w, it.h) }
            rank = LOW; gone = try { if (b != null) for (q in l.chunked(lanes)) { see(b, q, 1e9f); grade(b, q) }; l.filter { it.score > MID[sense] - .6f }.map { it.e } } catch (e: Exception) { Log.w("claudechan", "그림을 다시 못 봄", e); emptyList() }
            if (wrong) { known.add(gone); if (drawn) { lean = -1f; leanUntil = t + 10 * 60_000L } }; again(); plan(restUntil - now())
        }
    }
    fun pause(v: Boolean) { h.post { paused = v; if (v) untie() else { again(); plan(300) } } }
    /** 화면에 손이 닿음. 곧 뭔가 바뀔 테니 바짝 지켜봄 */
    fun wake() { if (!on || guard == 0) return; val t = now(); touches++; dull = 0; val asleep = t > awakeUntil; awakeUntil = t + 5000; if (asleep) h.post { if (!paused && now() >= restUntil) plan(0) } }
    private fun now() = SystemClock.elapsedRealtime()
    private fun again() { held = false; if (net != 0L) Native.eyeKeep(net, false) }

    private fun screen(): Point { val wm = c.getSystemService(WindowManager::class.java); return if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { Point(it.width(), it.height()) } else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) } }
    /** 짧은 쪽이 720px 정도인 크기로 받음. 글씨를 읽을 만하면서 가벼운 크기 */
    private fun measure() { val s = screen(); k = min(1f, 720f / min(s.x, s.y)); w = (s.x * k).toInt() / 2 * 2; hh = (s.y * k).toInt() / 2 * 2 }
    private fun reader() = ImageReader.newInstance(w, hh, PixelFormat.RGBA_8888, 3)

    /** 화면 공유 허락을 받은 직후에 한 번 부름 */
    fun start(code: Int, data: Intent): Boolean {
        val m = c.getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) ?: return false
        m.registerCallback(object : MediaProjection.Callback() { override fun onStop() { main.post { if (mp === m) stop() } } }, main); measure(); val r = reader()
        // 평소에는 표면을 떼어 둬서 화면을 복사하지 않게 함 (볼 때만 붙임)
        val v = try { m.createVirtualDisplay("claudechan", w, hh, c.resources.displayMetrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, main) } catch (e: Exception) { Log.w("claudechan", "화면을 받지 못함", e); null }
        if (v == null) { r.close(); m.stop(); return false }
        mp = m; vd = v; rd = r; on = true; cb.onWatch(true); h.post { tied = false; stayUntil = 0; misses = 0; again(); plan(1500) }; return true
    }

    fun stop() {
        val was = on; on = false; h.removeCallbacks(look); val v = vd; val r = rd; val m = mp; vd = null; rd = null; mp = null
        h.post { tied = false; try { v?.release(); r?.close() } catch (_: Exception) {} }; try { m?.stop() } catch (_: Exception) {}; if (was) cb.onWatch(false)
    }
    fun close() { stop(); h.post { if (Build.VERSION.SDK_INT >= 31) try { (hint as? PerformanceHintManager.Session)?.close() } catch (_: Throwable) {}; hint = null; pool.shutdownNow(); if (net != 0L) Native.eyeClose(net); net = 0L; th.quitSafely() } }

    /** 화면을 돌렸을 때 */
    fun turned() { h.post { val v = vd ?: return@post; val r = rd; measure(); v.surface = null; tied = false; v.resize(w, hh, c.resources.displayMetrics.densityDpi); rd = reader(); r?.close(); again(); plan(500) } }

    // ───────── 화면 받기 ─────────
    private var buf: Bitmap? = null; private var spare: Bitmap? = null; private var held = false   // buf: 마지막으로 받은 화면, held: 받아 두고 아직 안 살핌
    private var tied = false; private var tiedAt = 0L; private var shown = 0L
    private fun tie() { val v = vd ?: return; val r = rd ?: return; if (tied) return; while (true) (r.acquireLatestImage() ?: break).close(); v.surface = r.surface; tied = true; tiedAt = now() }
    private fun untie() { if (tied && !stay) { tied = false; try { vd?.surface = null } catch (_: Exception) {} } }
    private var misses = 0; private var stayUntil = 0L; private val stay get() = now() < stayUntil   // 붙여도 새 그림을 안 주는 때가 잇따르면 한동안 떼지 않고 붙여 둠. 붙여 둔 채로 멎는 폰도 있어서 영영 그러지는 않음
    private var gotAt = 0L

    /** 새로 나온 화면. 지난번 그대로면 null. h 스레드에서만 부름 */
    private fun fresh(wait: Long): Bitmap? {
        var im: Image? = null
        try {
            tie(); val r = rd ?: return null; val end = now() + wait
            while (true) {
                im = r.acquireLatestImage()
                val i = im
                if (i != null) {
                    val pl = i.planes[0]; val bw = pl.rowStride / pl.pixelStride; val b = spare?.takeIf { it.width == bw && it.height == i.height } ?: Bitmap.createBitmap(bw, i.height, Bitmap.Config.ARGB_8888); spare = buf; buf = b
                    pl.buffer.rewind(); b.copyPixelsFromBuffer(pl.buffer); shown = i.timestamp; i.close(); im = null
                    if (now() - tiedAt > 700 || !dark(b)) return b // 막 붙였을 때는 새까만 그림이 먼저 오는 폰이 있어서, 그땐 다음 그림을 기다림
                }
                if (now() >= end) return null; Thread.sleep(8)
            }
        } catch (e: Exception) { Log.w("claudechan", "화면 한 장을 못 받음: $e"); return null } finally { try { im?.close() } catch (_: Exception) {} }
    }
    /** 물어볼 때 쓸 화면 한 장 */
    fun shot(done: (Bitmap?) -> Unit) { h.post { stayUntil = 0; untie(); val b = fresh(1500)?.let { Bitmap.createBitmap(it, 0, 0, min(w, it.width), min(hh, it.height)) }; again(); main.post { done(b) } } }

    // ───────── 야한 장면 살피기 ─────────
    private class Look(val x: Int, val y: Int, val w: Int, val h: Int) {
        val out = FloatArray(7); val e = FloatArray(512); var ms = 0L; var more = 0f   // more: 등급을 보고 그림 점수에 더한 값
        val art get() = out[6] + more; val score get() = max(out[0], art); val drawn get() = art > out[0]; val hot get() = drawn || out[1] > 0
    }
    private val lanes: Int; private val pool: ExecutorService; private val tids = Collections.synchronizedSet(LinkedHashSet<Int>())
    private var hint: Any? = null; private var asked = false                   // 안드로이드 12부터: 계산이 급하다고 알려서 CPU 속도를 빨리 올리게 함
    private val plan = IntArray(3 + 96)
    private var coins = PURSE; private var coinT = 0L; private var cost = 60f   // coins: 지금 살필 수 있는 네모 수. 살핀 만큼 줄고 시간이 지나면 채워짐. cost: 네모 하나에 걸리는 시간(ms)
    private var spots = emptyList<Look>(); private var turn = 0; private var rank = LOW; @Volatile private var dull = 0; private var passed = 0L; private var moved = 0L; @Volatile private var awakeUntil = 0L; @Volatile private var touches = 0
    private var blackT = 0L; private var blackN = 0

    init {
        val n = Native.eyeCores(); lanes = if (n >= 6) 4 else if (n >= 3) 3 else 2
        pool = Executors.newFixedThreadPool(lanes) { r -> Thread({ tids.add(Process.myTid()); Native.eyePin(); r.run() }, "eye") }; tune()
    }

    private fun plan(ms: Long) { h.removeCallbacks(look); if (on && guard > 0) h.postDelayed(look, ms) }
    private val look = Runnable {
        val t = now()
        if (!on || guard == 0 || paused) untie()
        else if (t < restUntil) { untie(); plan(restUntil - t + 10) }
        else {
            if (gone.isNotEmpty() && t >= sameUntil) { gone = emptyList(); again() } // 봐주는 시간이 끝났으니 아직도 그 그림이면 다시 막음
            val busy = try { step(t) } catch (e: Exception) { Log.w("claudechan", "화면을 살피지 못함", e); false }; val lively = now() - moved < 3500 || now() < awakeUntil
            if (!lively) untie(); if (now() >= restUntil) plan(if (busy) (if (held) 0 else 30) else if (lively) 90 else if (saver()) 2500 else 900)
        }
    }
    private fun saver() = c.getSystemService(PowerManager::class.java).isPowerSaveMode

    private val me = IntArray(4)
    private fun whereAmI() { val m = cb.mine(); me[0] = ((m?.left ?: 0) * k).toInt(); me[1] = ((m?.top ?: 0) * k).toInt(); me[2] = ((m?.right ?: 0) * k).toInt(); me[3] = ((m?.bottom ?: 0) * k).toInt() }

    /** 한 번 살핌. 화면이 바뀌어서 계산을 했으면 true */
    private fun step(t: Long): Boolean {
        if (net == 0L) net = Native.eyeOpen(c.assets); if (net == 0L) return false
        if (t >= leanUntil) lean = 0f; Native.eyeLean(net, lean)
        val first = !tied; val got = fresh(if (first) 700 else 0); if (first) { misses = if (got == null) misses + 1 else 0; if (misses >= 3) { misses = 0; stayUntil = now() + 20_000 } }
        // 손이 닿거나 화면이 바뀌는 중인데 붙여 둔 채로 한참 새 그림이 없으면, 뗐다 붙여서 한 장을 새로 받음 (받는 쪽이 멎었을 수 있음)
        if (got != null) gotAt = now() else if (now() - max(gotAt, tiedAt) > 1500) untie()
        val b = got ?: (if (held) buf else null) ?: return false; held = false
        whereAmI(); val n = Native.eyePlan(net, b, w, hh, me[0], me[1], me[2], me[3], plan); black(t); if (n == 0) return false
        // 영상이 오래 이어지면 천천히 본다. 화면이 확 바뀌었을 땐 조금 당겨 씀. 느린 폰이면 코어 하나를 다 쓰지 않을 만큼만
        moved = t; coins = min(PURSE, coins + (t - coinT) / 1000f * (if (saver()) 2.5f else min(7f, 900f / cost))); coinT = t; if (coins < (if (plan[0] > 200) -12f else 3f)) { held = true; return false }
        val all = List(n) { i -> Look(plan[3 + i * 4], plan[4 + i * 4], plan[5 + i * 4], plan[6 + i * 4]) }; val s = if (t < softUntil) 0 else sense; val hi = HIGH[s]; val mid = MID[s]; spots = all
        // 글자 사이의 작은 광고처럼 한구석만 계속 움직이고 별일 없으면 점점 뜸하게 봄
        if (plan[2] > 60) dull = 0; if (plan[2] > 40) turn = 0
        if (plan[0] <= 200 && t - passed < (if (plan[0] > 60) 200 else 500) * (1 + min(dull, 5))) { held = true; return false }
        passed = t; var top = -99f
        // 둘러보는 중이거나 화면이 확 바뀌었으면 앞순위로, 게임이나 영상처럼 계속 움직이는 중이면 뒷순위로 (버벅이지 않게 양보)
        rank = if (coins > 12 || plan[0] > 200) Process.THREAD_PRIORITY_FOREGROUND else LOW
        // 여유가 없으면 몇 군데씩 번갈아 봄. 화면이 또 바뀌었으면 많이 바뀐 곳부터 다시
        val sets = all.chunked(lanes); val rounds = if (coins > 6 || sets.size == 1) sets else listOf(sets[turn % sets.size]); turn += rounds.size; var done = turn >= sets.size; var newer = false
        for ((i, l) in rounds.withIndex()) {
            see(b, l, mid); grade(b, l); top = max(top, l.maxOf { it.score }); val q = l.filter { (s > 0 || it.hot) && it.score >= mid && !known.has(it.e, ::same) && gone.none { g -> same(g, it.e) > NEAR } }.maxByOrNull { it.score }
            if (q != null && (q.score >= hi || sure(b, q, SURE[s]))) { found(q); return true }
            // 살피는 사이에 화면이 확 바뀌었으면 남은 곳은 버리고 새 화면부터
            if (i < rounds.size - 1) { val f = fresh(0) ?: continue; newer = true; whereAmI(); if (Native.eyePeek(net, f, w, hh, me[0], me[1], me[2], me[3]) > 120) { done = false; break } }
        }
        if (top < mid - 1.5f) dull++ else dull = 0
        held = newer; if (done) Native.eyeKeep(net, true); return true
    }
    private fun see(b: Bitmap, l: List<Look>, need: Float, flip: Boolean = false) {
        val left = CountDownLatch(l.size); val t0 = System.nanoTime(); val r = rank
        for (q in l) pool.execute { try { Process.setThreadPriority(r); val t = SystemClock.currentThreadTimeMillis(); Native.eyeLook(net, b, q.x, q.y, q.w, q.h, flip, need, q.out, q.e); q.ms = SystemClock.currentThreadTimeMillis() - t } finally { left.countDown() } }
        left.await(); for (q in l) { coins -= 1; cost += (q.ms - cost) * .1f }
        if (Build.VERSION.SDK_INT >= 31) try {
            if (!asked && tids.size >= lanes) { asked = true; hint = c.getSystemService(PerformanceHintManager::class.java)?.createHintSession(tids.toIntArray(), 24_000_000L) }
            (hint as? PerformanceHintManager.Session)?.reportActualWorkDuration(System.nanoTime() - t0)
        } catch (e: Throwable) { hint = null }
    }
    /** 그림 기준이 조금이라도 의심한 것은 그림 등급을 매기는 신경망에 한 번 더 물어봄. 따로 배운 둘이라 틀리는 그림도 달라서, 합치면 덜 놓치고 덜 헷갈림 */
    private fun grade(b: Bitmap, l: List<Look>) {
        val z = l.filter { it.out[6] in DOUBT..CERTAIN && it.out[0] < HIGH[1] }; if (z.isEmpty()) return
        val left = CountDownLatch(z.size); val r = rank
        for (q in z) pool.execute { try { Process.setThreadPriority(r); q.more = Grade.more(Native.eyeRate(net, b, q.x, q.y, q.w, q.h)) } finally { left.countDown() } }
        left.await(); coins -= 2 * z.size
    }
    /** 같은 그림인지. 만화끼리, 애니끼리는 서로 다른 그림이라도 뜻이 아주 비슷해서, 그냥 견주면 하나를 봐준 뒤에 다음 그림까지 봐주게 된다 */
    private fun same(a: FloatArray, b: FloatArray) = Native.eyeSame(net, a, b)
    /** 아리송하면 좌우를 뒤집고 조금 당겨서 한 번 더 봄 */
    private fun sure(b: Bitmap, q: Look, need: Float): Boolean {
        val z = Look(q.x + q.w / 20, q.y + q.h / 20, q.w * 9 / 10, q.h * 9 / 10); val y = Look(q.x, q.y, q.w, q.h); see(b, listOf(y, z), 1e9f, true); y.more = q.more; z.more = q.more; return (q.score + y.score + z.score) / 3 >= need
    }
    private var drawn = false                                                  // 마지막으로 막은 것이 그림 전용 기준으로 본 그림인지
    private fun found(q: Look) {
        drawn = q.drawn; if (drawn && lean >= 0) { lean = 1.5f; leanUntil = now() + 5 * 60_000L }
        fun s(v: Float) = (v / k).toInt()
        val r = Rect(s(q.out[2]), s(q.out[3]), s(q.out[2] + q.out[4]), s(q.out[3] + q.out[5])); val hot = q.hot
        Log.i("claudechan", "야한 장면: ${"%.1f".format(q.score)}점${if (hot) " (노골)" else ""}${if (drawn) " (그림 ${"%.1f".format(q.out[6])}, 등급 ${"%+.1f".format(q.more)})" else ""}, 그림이 나온 지 ${(System.nanoTime() - shown) / 1_000_000}ms, 계산 ${q.ms}ms x $lanes"); restUntil = now() + 1500; again(); plan(1510); main.post { if (on) cb.onLewd(hot, r) }
    }
    /** 여러 번 만지는데도 계속 새까맣기만 하면, 캡처를 막은 화면(시크릿 탭 따위) */
    private fun black(t: Long) { if (plan[1] < 900) { blackT = 0; return }; if (blackT == 0L) { blackT = t; blackN = touches } else if (t - blackT > 4000 && touches - blackN >= 3) { blackT = 0; Log.i("claudechan", "까만 화면만 보임"); main.post { if (on) cb.onBlack() } } }

    companion object {
        private const val PURSE = 40f; private const val LOW = Process.THREAD_PRIORITY_DEFAULT + 4
        private const val DOUBT = -4f; private const val CERTAIN = 4.5f      // 그림 점수가 이 사이면 등급까지 봄 (DOUBT 는 eye.h 에도 있음)
        private const val NEAR = .62f        // 방금 비켜 준 그림으로 보는 선. 같은 그림은 조금 넘기거나 다르게 잘라도 99%가 넘고, 다른 그림은 만화끼리라도 500번에 한 번쯤 넘음
        /**
         * 눈치에 따른 기준. 앞에서부터 둔하게, 보통, 예민하게. HIGH 를 넘으면 바로 막고, MID 를 넘으면 두 번 더 봐서 평균이 SURE 를 넘을 때 막는다.
         * 점수 0 은 평범한 화면 100장 중 1장, 0.8 은 500장 중 1장쯤이 넘는 선 (시험 화면 5,450장으로 맞춤. tools/convert_eye.py 참고)
         */
        val HIGH = floatArrayOf(.9f, .9f, 0f); val MID = floatArrayOf(.2f, -.2f, -1f); val SURE = floatArrayOf(.5f, .3f, -.5f)
        /** 화면을 못 찍게 막은 앱이면 새까맣게 나옴 */
        fun dark(b: Bitmap): Boolean { var n = 0; for (y in 1..24) for (x in 1..12) { val p = b.getPixel(b.width * x / 13, b.height * y / 25); if ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255) > 24) n++ }; return n < 12 }
    }
}

/** 18금 그림일 확률을 그림 점수에 더할 값으로. 평범한 그림(가짜 폰 화면 2,070장)과 18금 그림(그 신경망의 공개된 시험 성적)에서 그 확률이 얼마나 자주 나오는지의 비율로 정함 */
object Grade {
    private val P = floatArrayOf(.03f, .15f, .30f, .50f, .70f, .80f, .86f); private val V = floatArrayOf(-3.6f, -2.2f, -.9f, .5f, 1.8f, 3.2f, 4.4f)
    fun more(p: Float): Float { if (p < 0) return 0f; if (p <= P[0]) return V[0]; for (i in 1 until P.size) if (p < P[i]) return V[i - 1] + (V[i] - V[i - 1]) * (p - P[i - 1]) / (P[i] - P[i - 1]); return V.last() }
}

/** 야한 게 아니라고 알려 준 그림들. 그림은 남기지 않고, 무슨 그림인지를 나타내는 숫자 512개만 이 폰에 적어 둔다 */
class Known(c: Context) {
    private val f = File(c.filesDir, "known.bin"); private val l = ArrayList<FloatArray>()
    val size: Int @Synchronized get() = l.size

    init { try { if (f.exists()) DataInputStream(f.inputStream().buffered()).use { i -> repeat(min(i.readInt(), MOST)) { l.add(FloatArray(512) { i.readByte() / 127f / SPAN }) } } } catch (e: Exception) { l.clear() } }

    @Synchronized fun has(e: FloatArray, same: (FloatArray, FloatArray) -> Float): Boolean = l.any { same(it, e) > SAME }
    @Synchronized fun add(n: List<FloatArray>) { for (e in n) if (l.none { like(it, e) > .985f }) l.add(e.copyOf()); while (l.size > MOST) l.removeAt(0); if (n.isNotEmpty()) save() }
    @Synchronized fun clear() { l.clear(); f.delete() }
    private fun save() = try { DataOutputStream(f.outputStream().buffered()).use { o -> o.writeInt(l.size); for (e in l) for (v in e) o.writeByte((v * SPAN * 127).toInt().coerceIn(-127, 127)) } } catch (_: Exception) {}

    companion object {
        private const val MOST = 160; private const val SPAN = 4f; const val SAME = .7f
        fun like(a: FloatArray, b: FloatArray): Float { var s = 0f; var x = 0f; var y = 0f; for (i in a.indices) { s += a[i] * b[i]; x += a[i] * a[i]; y += b[i] * b[i] }; return s / max(1e-6f, sqrt(x * y)) }
    }
}

/** 화면 공유 허락 창만 띄우고 사라짐 */
class EyeActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); if (b != null) return
        val m = getSystemService(MediaProjectionManager::class.java)
        try { @Suppress("DEPRECATION") startActivityForResult(if (Build.VERSION.SDK_INT >= 34) m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()) else m.createScreenCaptureIntent(), 1) } catch (e: Exception) { finish() }
    }
    @Deprecated("간단한 화면이라 옛 방식 사용")
    override fun onActivityResult(r: Int, code: Int, d: Intent?) {
        val s = FloatService.inst; val shot = intent.getBooleanExtra("shot", false)
        if (r == 1 && code == RESULT_OK && d != null && s != null) s.gotEyes(code, d, shot); finish(); @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }
}

/** 지금 앞에 떠 있는 앱 알아보기. 앱 이름만 폰 안에서 읽고 어디에도 보내지 않는다 */
object Front {
    enum class Kind { VIDEO, SHORTS, MUSIC, WEB, CHAT, SNS, CAMERA, GALLERY, FOOD, SHOP, TOON, MAP, MINE, GAME, CLAUDE, CALC, CLOCK, NOTE, STORE, GEMINI }

    private val KNOWN = mapOf(
        Kind.VIDEO to "com.google.android.youtube app.revanced.android.youtube app.rvx.android.youtube com.netflix.mediaclient net.cj.cjhv.gs.tving com.coupang.mobile.play com.disney.disneyplus kr.co.captv.pooqV2 com.frograms.wplay com.nhn.android.naverchzzk kr.co.nowcom.mobile.afreeca tv.twitch.android.app com.laftel",
        Kind.SHORTS to "com.zhiliaoapp.musically com.ss.android.ugc.trill",
        Kind.MUSIC to "com.google.android.apps.youtube.music com.iloen.melon com.spotify.music com.ktmusic.geniemusic skplanet.musicmate com.nhn.android.music com.sec.android.app.music com.soundcloud.android",
        Kind.WEB to "com.android.chrome com.sec.android.app.sbrowser org.mozilla.firefox com.microsoft.emmx com.brave.browser com.naver.whale com.opera.browser com.nhn.android.search",
        Kind.CHAT to "com.kakao.talk com.discord org.telegram.messenger jp.naver.line.android com.samsung.android.messaging com.google.android.apps.messaging com.whatsapp",
        Kind.SNS to "com.instagram.android com.twitter.android com.instagram.barcelona com.facebook.katana com.reddit.frontpage com.dcinside.app.android com.everytime.v2",
        Kind.CAMERA to "com.sec.android.app.camera com.google.android.GoogleCamera com.android.camera2 com.android.camera",
        Kind.GALLERY to "com.sec.android.gallery3d com.google.android.apps.photos",
        Kind.FOOD to "com.sampleapp com.coupang.mobile.eats com.fineapp.yogiyo",
        Kind.SHOP to "com.coupang.mobile com.ebay.kr.gmarket com.elevenst com.musinsa.store com.towneers.www com.amazon.mShop.android.shopping com.alibaba.aliexpresshd com.einnovation.temu com.zigzag.android",
        Kind.TOON to "com.nhn.android.webtoon com.kakao.page net.daum.android.webtoon com.lezhin.comics com.ridi.books",
        Kind.MAP to "com.nhn.android.nmap net.daum.android.map com.skt.tmap.ku com.google.android.apps.maps com.kakao.taxi",
        Kind.MINE to "com.mojang.minecraftpe", Kind.CLAUDE to Who.CLAUDE.home, Kind.GEMINI to Who.GEM.home, Kind.CALC to "com.sec.android.app.popupcalculator com.google.android.calculator",
        Kind.CLOCK to "com.sec.android.app.clockpackage com.google.android.deskclock", Kind.NOTE to "com.samsung.android.app.notes com.google.android.keep notion.id", Kind.STORE to "com.android.vending com.sec.android.app.samsungapps"
    ).flatMap { (k, v) -> v.split(' ').map { it to k } }.toMap()

    /** 말을 걸어도 괜찮은 앱만 종류를 돌려줌. 은행이나 건강처럼 모르는 앱이면 null */
    fun kind(c: Context, pkg: String): Kind? = KNOWN[pkg] ?: try { if (c.packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_GAME) Kind.GAME else null } catch (e: Exception) { null }

    fun allowed(c: Context): Boolean = try {
        val m = c.getSystemService(AppOpsManager::class.java); val id = Process.myUid(); @Suppress("DEPRECATION")
        (if (Build.VERSION.SDK_INT >= 29) m.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, id, c.packageName) else m.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, id, c.packageName)) == AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    private var last: String? = null; private var seen = 0L
    /** 마지막으로 앞에 나온 앱 */
    fun now(c: Context): String? = try {
        val t = System.currentTimeMillis(); val q = c.getSystemService(UsageStatsManager::class.java).queryEvents(if (seen == 0L) t - 60_000 else seen - 1500, t); val e = UsageEvents.Event(); seen = t
        while (q.hasNextEvent()) { q.getNextEvent(e); if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) last = e.packageName }; last
    } catch (e: Exception) { null }
}
