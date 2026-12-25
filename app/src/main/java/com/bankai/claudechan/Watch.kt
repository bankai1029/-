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
import android.os.Process
import android.util.Log
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 화면 보기. 안드로이드의 화면 공유로 받은 그림을 가끔 한 장씩 살펴보고 바로 버린다.
 * 야한 장면인지는 폰 안에 든 작은 신경망(Native.eyeLook)으로만 판별하고, 그림을 저장하거나 보내지 않는다.
 */
class Watch(private val c: Context, private val cb: Callback) {
    interface Callback {
        fun onWatch(on: Boolean)
        /** 1 아슬아슬, 2 확실 */
        fun onLewd(level: Int)
        /** 클로드짱이 서 있는 네모(화면 px). 판별에서 뺀다 */
        fun mine(): Rect?
    }

    private val main = Handler(Looper.getMainLooper())
    private val th = HandlerThread("watch", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }
    private val h = Handler(th.looper)
    private var mp: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var rd: ImageReader? = null
    private var w = 0; private var hh = 0; private var k = 1f
    private var net = 0L
    private var paused = false
    private var restUntil = 0L
    private var hits = 0; private var mild = 0
    private var sign: IntArray? = null; private var same = 0
    @Volatile private var guard = 0
    @Volatile private var sense = 1
    @Volatile var on = false
        private set

    fun tune() { val p = Prefs(c); guard = p.guard; sense = p.sense; h.post { sign = null; plan(900) } }
    /** 잠시 판별을 쉼 */
    fun rest(ms: Long) { h.post { restUntil = now() + ms; hits = 0; mild = 0; sign = null; plan(ms) } }
    fun pause(v: Boolean) { h.post { paused = v; if (!v) { sign = null; plan(1500) } } }
    private fun now() = android.os.SystemClock.elapsedRealtime()

    private fun screen(): Point { val wm = c.getSystemService(WindowManager::class.java); return if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { Point(it.width(), it.height()) } else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) } }
    /** 짧은 쪽이 720px 정도인 크기로 받음. 글씨를 읽을 만하면서 가벼운 크기 */
    private fun measure() { val s = screen(); k = min(1f, 720f / min(s.x, s.y)); w = (s.x * k).toInt() / 2 * 2; hh = (s.y * k).toInt() / 2 * 2 }
    private fun reader() = ImageReader.newInstance(w, hh, PixelFormat.RGBA_8888, 2)

    /** 화면 공유 허락을 받은 직후에 한 번 부름 */
    fun start(code: Int, data: Intent): Boolean {
        val m = c.getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) ?: return false
        m.registerCallback(object : MediaProjection.Callback() { override fun onStop() { main.post { if (mp === m) stop() } } }, main); measure(); val r = reader()
        // 평소에는 표면을 떼어 둬서 화면을 복사하지 않게 함 (볼 때만 잠깐 붙임)
        val v = try { m.createVirtualDisplay("claudechan", w, hh, c.resources.displayMetrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, main) } catch (e: Exception) { Log.w("claudechan", "화면을 받지 못함", e); null }
        if (v == null) { r.close(); m.stop(); return false }
        mp = m; vd = v; rd = r; on = true; misses = 0; keepOn = false; cb.onWatch(true); h.post { sign = null; hits = 0; mild = 0; plan(2500) }; return true
    }

    fun stop() {
        val was = on; on = false; h.removeCallbacks(look); val v = vd; val r = rd; val m = mp; vd = null; rd = null; mp = null
        h.post { try { v?.release(); r?.close() } catch (_: Exception) {} }; try { m?.stop() } catch (_: Exception) {}; if (was) cb.onWatch(false)
    }
    fun close() { stop(); h.post { if (net != 0L) Native.eyeClose(net); net = 0L; th.quitSafely() } }

    /** 화면을 돌렸을 때 */
    fun turned() { h.post { val v = vd ?: return@post; val r = rd; measure(); v.surface = null; v.resize(w, hh, c.resources.displayMetrics.densityDpi); rd = reader(); r?.close(); sign = null; hits = 0; mild = 0; plan(1500) } }

    // ───────── 한 장 받기 ─────────
    private var buf: Bitmap? = null; private var misses = 0; private var keepOn = false
    /** 지금 화면 한 장. h 스레드에서만 부름 */
    private fun grab(wait: Long): Bitmap? {
        val v = vd ?: return null; val r = rd ?: return null; var im: Image? = null
        try {
            if (!keepOn) { while (true) (r.acquireLatestImage() ?: break).close(); v.surface = r.surface } else im = r.acquireLatestImage()
            val end = now() + wait
            while (im == null && now() < end) { Thread.sleep(24); im = r.acquireLatestImage() }
            if (im == null) { if (keepOn) return buf; if (++misses >= 3) { keepOn = true; v.surface = r.surface }; return null } // 붙일 때마다 새 그림을 안 주는 기기에서는 계속 붙여 둠
            misses = 0; var b: Bitmap? = null
            while (true) { // 막 붙였을 때는 새까만 그림이 먼저 오는 폰이 있어서, 까맣지 않은 그림이 올 때까지 조금 더 기다림
                val i = im
                if (i != null) { val pl = i.planes[0]; val bw = pl.rowStride / pl.pixelStride; b = buf?.takeIf { it.width == bw && it.height == i.height } ?: Bitmap.createBitmap(bw, i.height, Bitmap.Config.ARGB_8888).also { buf = it }; pl.buffer.rewind(); b.copyPixelsFromBuffer(pl.buffer); i.close(); im = null; if (!dark(b)) break }
                if (now() > end) break; Thread.sleep(24); im = r.acquireLatestImage()
            }
            return b
        } catch (e: Exception) { Log.w("claudechan", "화면 한 장을 못 받음: $e"); return null } finally { try { im?.close(); if (!keepOn) v.surface = null } catch (_: Exception) {} }
    }
    /** 물어볼 때 쓸 화면 한 장 */
    fun shot(done: (Bitmap?) -> Unit) { h.post { val b = grab(1500)?.let { Bitmap.createBitmap(it, 0, 0, min(w, it.width), min(hh, it.height)) }; main.post { done(b) } } }

    // ───────── 야한 장면 살피기 ─────────
    private fun plan(ms: Long) { h.removeCallbacks(look); if (on && guard > 0) h.postDelayed(look, ms) }
    private val look = object : Runnable {
        override fun run() {
            if (!on || guard == 0 || paused) return
            if (now() < restUntil) { plan(restUntil - now() + 100); return }
            val b = grab(700); if (b == null) { plan(3000); return }
            cb.mine()?.let { Native.eyeHide(b, (it.left * k).toInt(), (it.top * k).toInt(), (it.right * k).toInt(), (it.bottom * k).toInt()) }
            // 화면이 그대로면 다시 계산하지 않음
            val s = signature(b); val old = sign; sign = s
            if (old != null && hits == 0 && mild == 0 && diff(old, s) < 3) { same++; plan(if (same > 20) 4000 else 2000); return }
            same = 0; val (hot, warm) = judge(b)
            val a = if (sense == 0) .95f else .84f; val z = if (sense == 2) .80f else .93f
            hits = if (hot >= a || (sense == 2 && warm >= z)) hits + 1 else 0; mild = if (sense > 0 && warm >= z) mild + 1 else 0
            if (hits >= 2) { hits = 0; mild = 0; restUntil = now() + 6000; main.post { if (on) cb.onLewd(2) }; plan(6100) }
            else if (hits == 0 && mild >= 2) { mild = 0; restUntil = now() + 90_000; main.post { if (on) cb.onLewd(1) }; plan(90_100) }
            else plan(if (hits > 0 || mild > 0) 500 else 2000) // 의심스러우면 곧 한 번 더 확인
        }
    }
    private val out = FloatArray(6); private val spot = IntArray(4)
    /** 화면을 겹치는 정사각형들로 나눠 살핌. 확실히 야한 정도와 아슬아슬한 정도 */
    private fun judge(b: Bitmap): Pair<Float, Float> {
        if (net == 0L) net = Native.eyeOpen(c.assets); if (net == 0L) return 0f to 0f
        var hot = 0f; var warm = 0f; val s = min(w, hh); val l = max(w, hh); val n = max(1, ceil(l / s.toFloat() + .3f).toInt())
        // 그림, 야한 그림, 평범, 야한 사진, 아슬아슬, 살색 비율
        fun see(x: Int, y: Int, a: Int, z: Int) { Native.eyeLook(net, b, x, y, a, z, .10f, out); hot = max(hot, out[1] + out[3]); warm = max(warm, out[1] + out[3] + out[4]) }
        if (Native.eyeFocus(b, w, hh, spot)) see(spot[0], spot[1], spot[2], spot[3]) // 작게 나오는 영상이나 사진
        for (i in 0 until n) { val o = if (n == 1) 0 else (l - s) * i / (n - 1); if (w < hh) see(0, o, s, s) else see(o, 0, s, s) }
        return hot to warm
    }
    private fun signature(b: Bitmap): IntArray { val a = IntArray(12 * 20); for (y in 0 until 20) for (x in 0 until 12) { val p = b.getPixel((x * 2 + 1) * min(w, b.width) / 24, (y * 2 + 1) * min(hh, b.height) / 40); a[y * 12 + x] = ((p shr 16 and 255) * 3 + (p shr 8 and 255) * 6 + (p and 255)) / 10 }; return a }
    private fun diff(a: IntArray, b: IntArray): Int { var s = 0; for (i in a.indices) s += abs(a[i] - b[i]); return s / a.size }

    init { tune() }

    companion object {
        /** 화면을 못 찍게 막은 앱이면 새까맣게 나옴 */
        fun dark(b: Bitmap): Boolean { var n = 0; for (y in 1..24) for (x in 1..12) { val p = b.getPixel(b.width * x / 13, b.height * y / 25); if ((p shr 16 and 255) + (p shr 8 and 255) + (p and 255) > 24) n++ }; return n < 12 }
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
    enum class Kind { VIDEO, SHORTS, MUSIC, WEB, CHAT, SNS, CAMERA, GALLERY, FOOD, SHOP, TOON, MAP, MINE, GAME, CLAUDE, CALC, CLOCK, NOTE, STORE }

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
        Kind.MINE to "com.mojang.minecraftpe", Kind.CLAUDE to "com.anthropic.claude", Kind.CALC to "com.sec.android.app.popupcalculator com.google.android.calculator",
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
