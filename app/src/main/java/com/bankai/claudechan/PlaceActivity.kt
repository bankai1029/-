package com.bankai.claudechan

import android.annotation.SuppressLint
import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.widget.FrameLayout
import android.widget.Toast

/** 배경화면에서 클로드짱이 설 자리와 크기, 뒤 사진을 정하는 화면 */
class PlaceActivity : Activity(), Body {
    override val ctx get() = this
    override val stage: Stage get() = view.stage
    private lateinit var view: CharaView
    private lateinit var p: Prefs
    private lateinit var brain: Brain
    @Volatile private var pic: Bitmap? = null
    private var x = .5f; private var y = .13f; private var s = .5f

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); p = Prefs(this); Wall.rememberTone(this); x = p.wx; y = p.wy; s = p.ws; full()
        view = CharaView(this, 2048); view.arrange = { st, w, h -> put(w, h) }; stage.onReady = { n -> Native.sprite(n, 0, picture()) }; brain = Brain(this, Brain.Place.WALL)
        val root = FrameLayout(this); root.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        var lx = 0f; var ly = 0f; var multi = false
        val pinch = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() { override fun onScale(d: ScaleGestureDetector): Boolean { s = (s * d.scaleFactor).coerceIn(.22f, 1.25f); put(view.width, view.height); return true } })
        view.setOnTouchListener { _, e ->
            pinch.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y; multi = false }
                MotionEvent.ACTION_POINTER_DOWN -> multi = true
                MotionEvent.ACTION_MOVE -> if (!multi) { x = (x + (e.x - lx) / view.width).coerceIn(-.05f, 1.05f); y = (y - (e.y - ly) / view.height).coerceIn(-.75f, .75f); lx = e.x; ly = e.y; put(view.width, view.height) }
            }
            true
        }
        val tip = text("끌어서 옮기고, 두 손가락으로 크기를 바꾸세요", 13.5f, C.ink).apply { background = round(0xE6FFFCF7.toInt(), dp(18).toFloat()); setPadding(dp(16), dp(10), dp(16), dp(10)) }
        root.addView(tip, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = dp(56) })
        val bar = row { background = round(C.paper, dp(28).toFloat()); setPadding(dp(8), dp(8), dp(8), dp(8)); elevation = dp(8).toFloat() }
        fun btn(t: String, main: Boolean, f: () -> Unit) = text(t, 14.5f, if (main) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; background = touchable(round(if (main) C.orange else C.cream, dp(20).toFloat()), dp(20).toFloat()); setOnClickListener { f() } }
        bar.addView(btn("사진 고르기", false) { pickPhoto() }, lp(0, dp(46), 1f)); bar.addView(btn("배경화면으로 설정", true) { apply() }, lp(0, dp(46), 1.35f) { leftMargin = dp(8) })
        root.addView(bar, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM).apply { setMargins(dp(16), 0, dp(16), dp(28)) }); setContentView(root)
        root.setOnApplyWindowInsetsListener { _, i -> @Suppress("DEPRECATION") val t = i.systemWindowInsetTop; @Suppress("DEPRECATION") val bt = i.systemWindowInsetBottom; (tip.layoutParams as FrameLayout.LayoutParams).topMargin = t + dp(16); (bar.layoutParams as FrameLayout.LayoutParams).bottomMargin = bt + dp(16); tip.requestLayout(); bar.requestLayout(); i }
        if (b == null && p.photo == 0) root.postDelayed({ if (!isFinishing) ask() }, 500)
    }

    private fun ask() = Sheet(this, "뒤에 깔 사진을 골라 주세요", "안드로이드가 지금 쓰는 배경화면 사진을 앱이 직접 읽지 못하게 막고 있어요. 쓰던 배경 사진을 한 번만 골라 주시면 그 위에 클로드짱이 서 있게 됩니다. 사진은 폰 밖으로 나가지 않아요.")
        .button("사진 고르기", true) { pickPhoto() }.button("사진 없이 할게요", false) {}.show()

    @Synchronized private fun picture(): Bitmap = pic ?: Wall.picture(this).let { b -> (if (b.config == Bitmap.Config.ARGB_8888) b else b.copy(Bitmap.Config.ARGB_8888, false)).also { pic = it } }
    private fun put(w: Int, h: Int) { if (w <= 0) return; stage.ppm = h * s / 1.80f; stage.ox = w * x; stage.oy = h * y; val b = picture(); Wall.cover(stage, b.width, b.height, w, h, .5f) }

    private fun pickPhoto() {
        val i = if (Build.VERSION.SDK_INT >= 33) Intent(MediaStore.ACTION_PICK_IMAGES) else Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
        try { @Suppress("DEPRECATION") startActivityForResult(i, 1) } catch (e: Exception) { @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1) }
    }

    @Deprecated("간단한 화면이라 옛 방식 사용")
    override fun onActivityResult(r: Int, code: Int, d: Intent?) {
        if (r == 1 && code == RESULT_OK) d?.data?.let { u -> if (Wall.save(this, u)) { pic = null; val b = picture(); stage.run { Native.sprite(it, 0, b) }; put(view.width, view.height) } else Toast.makeText(this, "사진을 열지 못했어요. 다른 사진으로 해 주세요", Toast.LENGTH_SHORT).show() }
    }

    private fun apply() {
        p.wx = x; p.wy = y; p.ws = s; val m = WallpaperManager.getInstance(this)
        if (m.wallpaperInfo?.component?.className == WallService::class.java.name) { Toast.makeText(this, "자리를 바꿨어요", Toast.LENGTH_SHORT).show(); finish(); return }
        try { startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, WallService::class.java))) }
        catch (e: Exception) { try { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) } catch (e2: Exception) { Toast.makeText(this, "이 폰은 움직이는 배경화면을 지원하지 않아요", Toast.LENGTH_LONG).show() } }
    }

    override fun onResume() { super.onResume(); FloatService.appFront = true; stage.visible = true; brain.start(false) }
    override fun onPause() { brain.stop(); stage.visible = false; FloatService.appFront = false; super.onPause() }
    override fun onDestroy() { stage.release(); super.onDestroy() }
    override fun bubble(s: Speech) {}
    override fun thinking() {}
    override fun hideBubble() {}
}

/** 상태 표시줄과 내비게이션 바 뒤까지 화면을 씀 */
fun Activity.full(dark: Boolean = true) {
    window.statusBarColor = 0; window.navigationBarColor = 0
    if (Build.VERSION.SDK_INT >= 29) { window.isNavigationBarContrastEnforced = false; window.isStatusBarContrastEnforced = false }
    @Suppress("DEPRECATION") window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or (if (dark) android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
}
