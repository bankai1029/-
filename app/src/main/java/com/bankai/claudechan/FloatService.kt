package com.bankai.claudechan

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import java.lang.reflect.Proxy

/** 둥둥 모드: 다른 앱 위에 클로드짱을 띄우는 서비스 */
class FloatService : Service(), Body, Toucher.Callback {
    companion object {
        private const val STOP = "com.bankai.claudechan.STOP"
        const val ASK = "com.bankai.claudechan.ASK"
        private const val CH = "float"
        // 창 크기를 정하는 몸의 폭과 높이(m). 실제 동작들을 그려 보고 잰 값
        private const val SLIM = .40f; private const val WIDE = .62f; private const val TALL = 1.83f; private const val HIGH = 2.01f; private const val UNDER = .07f
        @Volatile var inst: FloatService? = null
            private set
        val running get() = inst != null
        /** 우리 앱 화면이 열려 있으면 자리를 비켜 줌 */
        var appFront = false
            set(v) { field = v; inst?.refresh() }

        fun start(c: Context): Boolean {
            if (!Settings.canDrawOverlays(c)) return false
            return try { c.startForegroundService(Intent(c, FloatService::class.java)); Prefs(c).floating = true; true } catch (e: Exception) { false }
        }
        fun stop(c: Context) { Prefs(c).floating = false; c.stopService(Intent(c, FloatService::class.java)) }
        fun toggle(c: Context): Boolean = if (running) { stop(c); true } else start(c)
    }

    override val ctx: Context get() = this
    private val ui by lazy { ContextThemeWrapper(this, R.style.AppTheme) }
    override val stage: Stage get() = view.stage
    private lateinit var p: Prefs
    private lateinit var wm: WindowManager
    private lateinit var box: FrameLayout
    private lateinit var view: CharaView
    private lateinit var vp: WindowManager.LayoutParams
    private lateinit var brain: Brain
    private lateinit var touch: Toucher
    private val h = Handler(Looper.getMainLooper())
    private var bub: BubbleView? = null
    private var bp: WindowManager.LayoutParams? = null
    private var menu: GridLayout? = null
    private var mp: WindowManager.LayoutParams? = null
    private var input: View? = null
    private var shown = false
    private var screen = true
    private var dragging = false
    private var greeted = 0L
    private var acting = false
    private var big = false                    // 팔을 뻗는 동안만 창을 넓힘
    private var footX = 0f; private var footY = 0f   // 발이 있는 화면 위치(px)
    private val region = Region()
    private val m get() = dp(p.size) / 1.80f     // 1m 당 px

    override fun onBind(i: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate(); p = Prefs(this); wm = getSystemService(WindowManager::class.java)
        try { foreground() } catch (e: Exception) { stopSelf(); return }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        inst = this
        view = CharaView(this, 1024); view.alpha = 0f; view.contentDescription = "클로드짱"; view.arrange = { s, w, _ -> s.ppm = m; s.ox = w / 2f; s.oy = Math.round(UNDER * m).toFloat() }
        stage.onReady = { h.post { view.animate().alpha(1f).setDuration(240).start() } }; stage.onFail = { h.post { stopSelf() } }; stage.onAct = { a -> h.post { acting = a != 0; grow() } }
        brain = Brain(this, Brain.Place.FLOAT); touch = Toucher(this, stage, this, true); view.setOnTouchListener { _, e -> touch.onTouch(e) }
        box = FrameLayout(this); box.addView(view, FrameLayout.LayoutParams(0, 0, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)); box.visibility = View.GONE
        vp = params(0, 0, 0); resize(false); if (!add(box, vp)) { stopSelf(); return }; box.post { onlyBody() }
        val f = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(power, f, RECEIVER_NOT_EXPORTED) else registerReceiver(power, f)
        screen = getSystemService(PowerManager::class.java).isInteractive; refresh(); FloatTile.refresh(this); WallService.refresh()
        h.postDelayed({ if (shown) { greeted = System.currentTimeMillis(); brain.say(Lines.floatOn()) } }, 900)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == STOP) { p.floating = false; stopSelf() }
        return START_STICKY
    }

    override fun onDestroy() {
        inst = null; h.removeCallbacksAndMessages(null)
        if (::view.isInitialized) {
            brain.stop(); try { unregisterReceiver(power) } catch (_: Exception) {}
            listOf(menu, input, bub, box).forEach { v -> if (v != null) try { wm.removeViewImmediate(v) } catch (_: Exception) {} }
            stage.release()
        }
        FloatTile.refresh(this); WallService.refresh(); super.onDestroy()
    }

    // ───────── 알림 ─────────
    private fun foreground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "둥둥 모드", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        fun svc(a: String, r: Int) = PendingIntent.getService(this, r, Intent(this, FloatService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle("클로드짱이 화면에 나와 있습니다").setContentText("꾹 누르면 옮기고, 톡 누르면 메뉴가 나와요")
            .setColor(C.orange).setOngoing(true).setShowWhen(false).setContentIntent(PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null, "말 걸기", PendingIntent.getActivity(this, 2, Intent(this, ShortcutActivity::class.java).setAction(ASK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)).build()).addAction(Notification.Action.Builder(null, "들여보내기", svc(STOP, 3)).build()).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> { screen = false; closeInput(); closeMenu() }
                Intent.ACTION_SCREEN_ON -> screen = true
                Intent.ACTION_USER_PRESENT -> if (shown && p.chatty > 0 && System.currentTimeMillis() - greeted > 3 * 3600_000L) { greeted = System.currentTimeMillis(); h.postDelayed({ if (shown) brain.say(Lines.greet(Status.now(this@FloatService).hour, p.nick)) }, 900) }
            }
            refresh()
        }
    }

    // ───────── 창 ─────────
    private fun params(w: Int, hh: Int, extra: Int) = WindowManager.LayoutParams(w, hh, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or extra, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT; if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; title = "클로드짱" }

    /** 도중에 '다른 앱 위에 표시'가 꺼졌으면 조용히 물러남 */
    private fun add(v: View, q: WindowManager.LayoutParams): Boolean = try { wm.addView(v, q); true } catch (e: Exception) { Log.w("claudechan", "창을 띄울 수 없음", e); h.post { stopSelf() }; false }

    private fun screenSize(): Point = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { Point(it.width(), it.height()) } else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) }
    private fun landscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** 크기나 화면이 바뀌었을 때 처음부터 다시 맞춤 */
    fun resize(update: Boolean = true) {
        val s = screenSize(); footX = p.fx * s.x; footY = p.fy * s.y; clamp(s)
        (view.layoutParams as FrameLayout.LayoutParams).apply { width = 2 * Math.round(WIDE * m); height = Math.round(HIGH * m) + Math.round(UNDER * m) }; view.requestLayout(); view.rearrange(); apply(update)
    }
    private fun clamp(s: Point) { footX = footX.coerceIn(0f, s.x.toFloat()); footY = footY.coerceIn(1.82f * m, (s.y + .9f * m).coerceAtLeast(1.83f * m)) }

    /** 안드로이드 12부터는 투명한 곳도 뒤쪽 앱의 터치를 막기 때문에, 창을 되도록 몸에 딱 맞춤 */
    private fun apply(update: Boolean = true) {
        val half = Math.round((if (big) WIDE else SLIM) * m); val top = Math.round((if (big) HIGH else TALL) * m); val under = Math.round(UNDER * m)
        vp.width = half * 2; vp.height = top + under; vp.x = Math.round(footX) - half; vp.y = Math.round(footY) - top; body(half, top)
        if (update && box.parent != null) wm.updateViewLayout(box, vp)
    }
    private val shrink = Runnable { if (!acting && !dragging && big) { big = false; apply() } }
    private fun grow() { h.removeCallbacks(shrink); if (acting || dragging) { if (!big) { big = true; apply() } } else h.postDelayed(shrink, 550) }

    /** 안드로이드 11까지: 몸이 있는 곳만 손길을 받고 나머지는 뒤쪽 앱으로 통과시킴 */
    private fun body(half: Int, top: Int) {
        val k = m; fun r(x: Float, y0: Float, y1: Float) = Rect((half - x * k).toInt(), (top - y1 * k).toInt(), (half + x * k).toInt(), (top - y0 * k).toInt())
        region.set(r(.17f, 0f, 1.82f)); region.op(r(.31f, .95f, 1.42f), Region.Op.UNION); region.op(r(.23f, .88f, 1.72f), Region.Op.UNION)
    }

    private fun onlyBody() {
        if (Build.VERSION.SDK_INT >= 31) return
        try {
            val li = Class.forName("android.view.ViewTreeObserver\$OnComputeInternalInsetsListener"); val info = Class.forName("android.view.ViewTreeObserver\$InternalInsetsInfo")
            val set = info.getMethod("setTouchableInsets", Int::class.javaPrimitiveType); val reg = info.getField("touchableRegion")
            val px = Proxy.newProxyInstance(li.classLoader, arrayOf(li)) { self, m, a ->
                when (m.name) {
                    "onComputeInternalInsets" -> { val t = a!![0]; if (dragging) set.invoke(t, 0) else { set.invoke(t, 3); (reg.get(t) as Region).set(region) }; null }
                    "hashCode" -> System.identityHashCode(self); "equals" -> self === a!![0]; "toString" -> "insets"; else -> null
                }
            }
            ViewTreeObserver::class.java.getMethod("addOnComputeInternalInsetsListener", li).invoke(box.viewTreeObserver, px)
        } catch (e: Throwable) { Log.w("claudechan", "빈 곳 터치 통과를 쓸 수 없음", e) }
    }

    /** 보일지 말지 다시 정함 */
    fun refresh() {
        if (!::view.isInitialized) return
        val v = screen && !appFront && !(p.hideLand && landscape())
        if (v == shown) return
        shown = v; box.visibility = if (v) View.VISIBLE else View.GONE; stage.visible = v
        if (v) brain.start(false) else { brain.stop(); closeMenu(); closeInput() }
    }
    fun settingsChanged() { resize(); brain.applyLook(); brain.applyMotion(); refresh() }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); if (!::view.isInitialized) return; closeMenu(); closeInput(); glide?.cancel(); resize(); refresh(); follow() }

    // ───────── 손길 ─────────
    override fun onTap(part: Int) { brain.onTap(part); if (part != Part.NONE) openMenu() else closeMenu() }
    override fun onPat(start: Boolean, ms: Long) { closeMenu(); brain.onPat(start, ms) }
    override fun onGrab() { dragging = true; glide?.cancel(); back = null; grow(); closeMenu(); brain.onGrab() }
    override fun onDrag(dx: Float, dy: Float, vx: Float, vy: Float) { val s = screenSize(); footX = (footX + dx).coerceIn(0f, s.x.toFloat()); footY = (footY + dy).coerceIn(m, s.y + 1.2f * m); apply(); follow() }
    override fun onDrop() {
        dragging = false; grow(); val s = screenSize(); val y0 = footY; clamp(s); val y1 = footY; p.fx = footX / s.x; p.fy = footY / s.y
        if (y1 != y0) { footY = y0; ValueAnimator.ofFloat(y0, y1).apply { duration = 220; interpolator = DecelerateInterpolator(); addUpdateListener { if (!dragging) { footY = it.animatedValue as Float; apply(); follow() } }; start() } }
        brain.onDrop()
    }

    // ───────── 말풍선 ─────────
    override fun bubble(s: Speech) { val b = ensureBubble(); pop(b); b.say(s); follow() }
    override fun thinking() { val b = ensureBubble(); pop(b); b.think(); follow() }
    override fun hideBubble() { val b = bub ?: return; b.animate().alpha(0f).setDuration(160).withEndAction { b.visibility = View.GONE }.start() }
    private fun pop(b: BubbleView) { b.animate().cancel(); if (b.visibility != View.VISIBLE) { b.visibility = View.VISIBLE; b.alpha = 0f }; b.animate().alpha(1f).setDuration(140).start() }

    private fun ensureBubble(): BubbleView = bub ?: BubbleView(ui, dp(232)).also { b ->
        b.setOnClickListener { if (!b.hurry()) { if (p.key.isEmpty()) openSettings() else openInput() } }
        bp = params(WRAP, WRAP, 0).apply { title = "클로드짱 말풍선" }; b.visibility = View.GONE; add(b, bp!!); bub = b
    }

    /** 말풍선과 메뉴를 머리 옆에 맞춤 */
    private fun follow() {
        val s = screenSize(); val hx = footX; val hy = footY - (if (p.shoes) 1.625f else 1.595f) * m; val r = .165f * m; val right = hx < s.x / 2f; val room = if (right) s.x - (hx + r * 1.08f) else hx - r * 1.08f
        val b = bub; val q = bp; var bottom = hy + r
        if (b != null && q != null && b.visibility == View.VISIBLE) {
            val side = room > dp(132); b.tail = if (!side) 0 else if (right) -1 else 1; val un = View.MeasureSpec.UNSPECIFIED
            b.measure(if (side) View.MeasureSpec.makeMeasureSpec((room - dp(6)).toInt(), View.MeasureSpec.AT_MOST) else View.MeasureSpec.makeMeasureSpec(s.x - dp(12), View.MeasureSpec.AT_MOST), un)
            val bw = b.measuredWidth; val bh = b.measuredHeight; val top = dp(30)
            if (side) { q.x = (if (right) hx + r * 1.08f else hx - r * 1.08f - bw).toInt(); q.y = (hy - bh * .5f).toInt().coerceIn(top, (s.y - bh - dp(8)).coerceAtLeast(top)); b.tailAt = ((hy - q.y) / bh).coerceIn(.12f, .88f) }
            else { q.x = (hx - bw / 2f).toInt().coerceIn(dp(6), (s.x - bw - dp(6)).coerceAtLeast(dp(6))); q.y = (hy - r * 1.2f - bh).toInt().coerceAtLeast(top); b.tailAt = ((hx - q.x) / bw).coerceIn(.1f, .9f) }
            q.width = bw; q.height = bh; b.invalidate(); if (b.parent != null) wm.updateViewLayout(b, q); if (side) bottom = maxOf(bottom, (q.y + bh).toFloat())
        }
        val m = menu; val mq = mp
        if (m != null && mq != null) {
            // 아래쪽 자리가 좁으면 옆으로 넓게 펼침
            val low = s.y - dp(28); val rows = ((low - bottom - dp(6)) / dp(42)).toInt().coerceIn(2, 5); m.columnCount = (m.childCount + rows - 1) / rows
            m.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED); val g = .32f * this.m
            mq.x = (if (right) hx + g else hx - g - m.measuredWidth).toInt(); mq.y = (bottom + dp(6)).toInt().coerceIn(dp(30), (low - m.measuredHeight).coerceAtLeast(dp(30))); if (m.parent != null) wm.updateViewLayout(m, mq)
        }
    }

    // ───────── 메뉴 ─────────
    private val menuOff = Runnable { closeMenu() }
    private fun closeMenu() { h.removeCallbacks(menuOff); menu?.let { try { wm.removeView(it) } catch (_: Exception) {} }; menu = null; mp = null }

    @SuppressLint("ClickableViewAccessibility")
    private fun openMenu() {
        h.removeCallbacks(menuOff); h.postDelayed(menuOff, 6000); if (menu != null) { follow(); return }
        val items = ArrayList<Triple<View, String, () -> Unit>>()
        fun add(v: View, n: String, f: () -> Unit) { items.add(Triple(v, n, f)) }
        add(ui.icon(R.drawable.ic_chat, C.orange), "말 걸기") { openInput() }
        add(appIcon(Launch.CLAUDE) ?: ui.icon(R.drawable.ic_open, C.ink), "Claude 열기") { brain.openClaude() }
        p.apps.take(4).forEach { a -> appIcon(a)?.let { add(it, Launch.name(this, a)) { brain.openApp(a) } } }
        add(ui.icon(R.drawable.ic_shoe, if (p.shoes) C.ink else C.orange), if (p.shoes) "신발 벗기" else "신발 신기") { brain.toggleShoes() }
        add(ui.icon(R.drawable.ic_gear, C.ink), "설정") { openSettings() }
        add(ui.icon(R.drawable.ic_hide, C.sub), "들여보내기") { stop(this) }
        val g = GridLayout(ui).apply { background = round(C.paper, dp(24).toFloat(), C.deep, dp(2)); setPadding(dp(4), dp(4), dp(4), dp(4)); alpha = 0f; animate().alpha(1f).setDuration(130).start() }
        for ((v, n, f) in items) { v.contentDescription = n; v.tooltipText = n; v.background = touchable(round(0, dp(20).toFloat()), dp(20).toFloat()); v.setOnClickListener { closeMenu(); f() }; g.addView(v, GridLayout.LayoutParams().apply { width = dp(42); height = dp(42) }) }
        g.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closeMenu(); false }
        mp = params(WRAP, WRAP, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH).apply { title = "클로드짱 메뉴" }; menu = g; follow(); add(g, mp!!)
    }
    private fun appIcon(pkg: String): View? = Launch.icon(this, pkg)?.let { d -> ImageView(ui).apply { setImageDrawable(d); val q = dp(7); setPadding(q, q, q, q) } }
    private fun openSettings() { closeMenu(); brain.dismiss(); startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    // ───────── 입력칸 ─────────
    private var back: FloatArray? = null    // 입력칸 위에 올라서기 전에 서 있던 자리
    private var glide: ValueAnimator? = null

    /** 폴짝 뛰어 자리를 옮김 */
    private fun glideTo(x: Float, y: Float) {
        glide?.cancel(); val x0 = footX; val y0 = footY; val up = .12f * m
        glide = ValueAnimator.ofFloat(0f, 1f).apply { duration = 300; addUpdateListener { val t = it.animatedValue as Float; footX = x0 + (x - x0) * t; footY = y0 + (y - y0) * t - up * Math.sin(Math.PI * t).toFloat(); apply(); follow() }; start() }
    }

    private fun closeInput() {
        val v = input ?: return; input = null; getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0); try { wm.removeView(v) } catch (_: Exception) {}
        back?.let { if (shown) { stage.play(Act.LAND); glideTo(it[0], it[1]) } else { footX = it[0]; footY = it[1]; apply() } }; back = null
    }

    @SuppressLint("ClickableViewAccessibility")
    fun openInput() {
        closeMenu(); if (!shown || input != null) return
        if (p.key.isEmpty()) { brain.say(Lines.noKey()); return }
        val root = object : FrameLayout(ui) { override fun dispatchKeyEvent(e: KeyEvent): Boolean { if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) closeInput(); return true }; return super.dispatchKeyEvent(e) } }
        val ed = ui.field("클로드짱에게 할 말"); fun send() { val t = ed.text.toString(); closeInput(); brain.ask(t) }
        ed.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        val r = ui.row { background = round(C.paper, dp(26).toFloat(), C.deep, dp(2)); setPadding(dp(16), dp(4), dp(4), dp(4)); elevation = dp(4).toFloat() }
        r.addView(ed, LinearLayout.LayoutParams(0, WRAP, 1f)); r.addView(ui.icon(R.drawable.ic_send, C.paper, 11).apply { background = touchable(round(C.orange, dp(22).toFloat()), dp(22).toFloat(), 0x44FFFFFF); contentDescription = "보내기"; setOnClickListener { send() } }, lp(dp(44), dp(44)))
        root.addView(r, FrameLayout.LayoutParams(MATCH, WRAP).apply { val m = dp(6); setMargins(m, m, m, m) })
        root.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closeInput(); false }
        val s = screenSize(); val q = params(minOf(s.x - dp(24), dp(440)), WRAP, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        q.flags = q.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv(); q.x = (s.x - q.width) / 2; q.title = "클로드짱 입력"; q.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
        root.measure(View.MeasureSpec.makeMeasureSpec(q.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); val tall = root.measuredHeight; val shelf = (s.y * .45f).toInt()
        if (!landscape() && 1.86f * m < shelf) { // 키보드에 가리지 않게 입력칸 위에 올라섬
            q.y = shelf; if (back == null) back = floatArrayOf(footX, footY); stage.play(Act.HOP); glideTo(footX.coerceIn(q.x + .32f * m, q.x + q.width - .32f * m), shelf + dp(8) - .055f * m)
        } else { // 얼굴을 가리지 않는 높이에 놓음
            val hy = footY - 1.61f * m; val top = hy - .24f * m; val low = hy + .24f * m; var y = s.y * (if (landscape()) .06f else .28f); if (y < low && y + tall > top) y = if (top - tall > dp(28)) top - tall else low; q.y = y.toInt()
        }
        input = root; if (!add(root, q)) return; ed.requestFocus(); h.postDelayed({ if (input === root) getSystemService(InputMethodManager::class.java).showSoftInput(ed, 0) }, 180)
    }
}

/** 공통 입력칸 모양 */
fun Context.field(hint: String) = EditText(this).apply {
    this.hint = hint; setHintTextColor(C.sub); setTextColor(C.ink); setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f); background = null; setPadding(0, dp(8), dp(8), dp(8)); maxLines = 4
    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT; imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
}
