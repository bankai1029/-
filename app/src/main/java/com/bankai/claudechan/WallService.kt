package com.bankai.claudechan

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.View
import java.io.File
import kotlin.math.max

/** 배경화면의 배경 그림과 서는 자리 */
object Wall {
    private fun file(c: Context) = File(c.filesDir, "wall.jpg")

    /** 고른 사진이 있으면 사진, 없으면 지금 배경화면 색으로 만든 그라데이션 */
    fun picture(c: Context): Bitmap = (if (Prefs(c).photo > 0) BitmapFactory.decodeFile(file(c).path) else null) ?: gradient(c)

    private fun gradient(c: Context): Bitmap {
        val k = Prefs(c).tone.split(',').mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(Color.parseColor("#F6E3D2"), Color.parseColor("#E9A98A")) }
        val b = Bitmap.createBitmap(8, 256, Bitmap.Config.ARGB_8888); val a = k[0]; val z = k.getOrElse(1) { a }
        Canvas(b).drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, 256f, a, z, Shader.TileMode.CLAMP) }); return b
    }

    /** 우리 배경화면으로 바꾸기 전에 지금 배경화면의 색을 기억해 둠 */
    fun rememberTone(c: Context) {
        val p = Prefs(c); val m = WallpaperManager.getInstance(c); if (m.wallpaperInfo?.packageName == c.packageName) return
        try { if (android.os.Build.VERSION.SDK_INT >= 27) m.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let { w -> p.tone = listOfNotNull(w.primaryColor, w.secondaryColor ?: w.tertiaryColor).joinToString(",") { it.toArgb().toString() } } } catch (_: Exception) {}
    }

    /** 고른 사진을 화면 크기에 맞게 줄여 앱 안에 복사 */
    fun save(c: Context, u: Uri): Boolean = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; c.contentResolver.openInputStream(u).use { BitmapFactory.decodeStream(it, null, o) }
        val d = c.resources.displayMetrics; val want = max(d.widthPixels, d.heightPixels) * 1.15f; var s = 1; while (max(o.outWidth, o.outHeight) / (s * 2) >= want) s *= 2
        var b = c.contentResolver.openInputStream(u).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }!!
        val deg = try { c.contentResolver.openInputStream(u)!!.use { when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f } } } catch (e: Exception) { 0f }
        val k = (want / max(b.width, b.height)).coerceAtMost(1f); if (deg != 0f || k < 1f) b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(k, k); postRotate(deg) }, true)
        file(c).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 93, it) }; val p = Prefs(c); p.photo = p.photo + 1; true
    } catch (e: Exception) { false }

    fun clearPhoto(c: Context) { file(c).delete(); Prefs(c).photo = 0 }

    fun arrange(s: Stage, p: Prefs, w: Int, h: Int) { s.main.at = Spot(w * p.wx, h * p.wy, h * p.ws / 1.80f) }

    /** 화면을 꽉 채우고 남는 만큼 홈 화면 넘김에 따라 움직임 */
    fun cover(stage: Stage, bw: Int, bh: Int, w: Int, h: Int, off: Float) {
        val sa = w / h.toFloat(); val ba = bw / bh.toFloat(); var u0 = 0f; var u1 = 1f; var v0 = 0f; var v1 = 1f
        if (ba > sa) { val f = sa / ba; val room = 1 - f; val travel = minOf(room, f * .35f); u0 = room / 2 + (off - .5f) * travel; u1 = u0 + f } else { val f = ba / sa; v0 = (1 - f) / 2; v1 = v0 + f }
        stage.run { Native.spriteRect(it, 0, 0f, 0f, w.toFloat(), h.toFloat(), 1f, u0, v0, u1, v1) }
    }
}

class WallService : WallpaperService() {
    companion object {
        private val rooms = java.util.concurrent.CopyOnWriteArrayList<Room>()
        /** 화면에 띄우기를 켜고 끌 때: 두 명으로 보이지 않게 배경화면 쪽은 잠시 비워 둠 */
        fun refresh() = rooms.forEach { it.sync() }
    }

    override fun onCreateEngine(): Engine = Room()

    inner class Room : Engine(), Body, SharedPreferences.OnSharedPreferenceChangeListener {
        override val ctx: Context get() = this@WallService
        override val stage = Stage(this@WallService, 2048)
        private val p = Prefs(this@WallService)
        private val brain = Brain(this, Brain.Place.WALL)
        private val h = Handler(Looper.getMainLooper())
        @Volatile private var pic: Bitmap? = null
        private var off = .5f
        private var w = 0; private var hh = 0
        private var seen = 0L
        private var out = false     // 둥둥 창으로 나가 있는 중
        private var shownNow = false
        private val touch = Toucher(this@WallService, stage, object : Toucher.Callback {
            override fun onTap(part: Int) { if (part != Part.NONE) brain.onTap(part) }
            override fun onPat(start: Boolean, ms: Long) = brain.onPat(start, ms)
        }, false)

        init { stage.onReady = { n -> Native.sprite(n, 0, picture()); cover() } }
        @Synchronized private fun picture(): Bitmap = pic ?: Wall.picture(this@WallService).let { b -> (if (b.config == Bitmap.Config.ARGB_8888) b else b.copy(Bitmap.Config.ARGB_8888, false)).also { pic = it } }
        private fun cover() { if (w > 0) { val b = picture(); Wall.cover(stage, b.width, b.height, w, hh, off) } }

        override fun onCreate(sh: SurfaceHolder) { super.onCreate(sh); setTouchEventsEnabled(true); setOffsetNotificationsEnabled(true); p.sp.registerOnSharedPreferenceChangeListener(this); rooms.add(this); sync() }
        override fun onSurfaceChanged(sh: SurfaceHolder, f: Int, ww: Int, hhh: Int) { w = ww; hh = hhh; Wall.arrange(stage, p, w, hh); stage.surface(sh.surface, w, hh); cover() }
        override fun onSurfaceDestroyed(sh: SurfaceHolder) { stage.surface(null, 0, 0); super.onSurfaceDestroyed(sh) }
        override fun onVisibilityChanged(v: Boolean) { shownNow = v; stage.visible = v; sync(); if (v && !out) { wake(); brain.catchUp() } else brain.stop() }
        private fun wake() { val awake = getSystemService(PowerManager::class.java).isInteractive; val long = System.currentTimeMillis() - seen > 2 * 3600_000L; brain.start(awake && (isPreview || (long && p.chatty > 0))); if (long) seen = System.currentTimeMillis() }
        fun sync() {
            val o = FloatService.running && !isPreview; if (o == out) return
            out = o; stage.cmd(Native.SHOW, if (o) 0f else 1f); if (o) { brain.stop(); stage.fps = 2; stage.calmFps = 2 } else { brain.applyMotion(); if (shownNow) { brain.start(false); brain.catchUp() } }
        }
        /** 새로 온 사람은 늘 보이는 채로 오므로, 둥둥 창으로 나가 있는 중이면 다시 비워 둠 */
        override fun changed() { stage.cmd(Native.SHOW, if (out) 0f else 1f); if (out) { stage.fps = 2; stage.calmFps = 2 } }
        override fun onTouchEvent(e: MotionEvent) { if (!out) touch.onTouch(e) }
        override fun onOffsetsChanged(x: Float, y: Float, xs: Float, ys: Float, xp: Int, yp: Int) { val n = if (xs <= 0f || xs >= 1f) .5f else x; if (n != off) { off = n; stage.rush(300); cover() } }
        override fun onSharedPreferenceChanged(s: SharedPreferences?, k: String?) {
            when (k) { "wx", "wy", "ws" -> if (w > 0) Wall.arrange(stage, p, w, hh); "photo", "tone" -> { pic = null; val b = picture(); stage.run { Native.sprite(it, 0, b) }; cover(); if (android.os.Build.VERSION.SDK_INT >= 27) notifyColorsChanged() }; "who" -> if (shownNow && !out) h.post { brain.catchUp() }; "shoes" -> brain.applyLook(); "pose" -> Poses.apply(this@WallService, stage, p); "motion" -> if (!out) brain.applyMotion() }
        }
        override fun onComputeColors(): WallpaperColors? = if (android.os.Build.VERSION.SDK_INT >= 27) try { WallpaperColors.fromBitmap(picture()) } catch (e: Exception) { null } else null
        override fun onDestroy() { rooms.remove(this); p.sp.unregisterOnSharedPreferenceChangeListener(this); brain.stop(); stage.release(); super.onDestroy() }

        // 배경화면에는 창을 얹을 수 없어서 말풍선을 그림으로 그려 넣음
        override fun bubble(s: Speech) {
            if (w <= 0) return
            val hd = stage.head(); if (hd[2] <= 0f) return
            val hx = hd[0]; val hy = hd[1]; val r = hd[2]; val right = hx < w * .52f; val room = (if (right) w - (hx + r * 1.08f) else hx - r * 1.08f) - dp(8); val side = room > dp(120)
            val v = BubbleView(this@WallService, dp(232)); v.tail = if (!side) 0 else if (right) -1 else 1; v.say(s, true)
            v.measure(View.MeasureSpec.makeMeasureSpec((if (side) room.toInt() else w - dp(16)), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED); val bw = v.measuredWidth; val bh = v.measuredHeight; v.layout(0, 0, bw, bh)
            val x = if (side) (if (right) hx + r * 1.08f else hx - r * 1.08f - bw) else (hx - bw / 2f).coerceIn(dp(8).toFloat(), (w - bw - dp(8)).toFloat().coerceAtLeast(dp(8).toFloat())); val y = if (side) hy - bh * .5f else hy - r * 1.2f - bh
            v.tailAt = if (side) .5f else ((hx - x) / bw).coerceIn(.1f, .9f); val b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
            stage.run { Native.sprite(it, 1, b); Native.spriteRect(it, 1, x, y, bw.toFloat(), bh.toFloat(), 1f, 0f, 0f, 1f, 1f) }
        }
        override fun thinking() {}
        override fun hideBubble() = stage.run { Native.sprite(it, 1, null) }
    }

    private fun dp(v: Int) = (this as Context).dp(v)
}
