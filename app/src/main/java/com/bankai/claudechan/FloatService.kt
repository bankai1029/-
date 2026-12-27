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
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.Region
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.view.WindowInsets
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
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.min

/** 둥둥 모드: 다른 앱 위에 캐릭터를 띄우는 서비스 */
class FloatService : Service(), Body, Toucher.Callback, Watch.Callback {
    companion object {
        private const val STOP = "com.bankai.claudechan.STOP"
        const val ASK = "com.bankai.claudechan.ASK"
        /** 포커스를 안 받는 창에 이걸 붙이면 자판 뒤에 깔림 */
        private const val UNDER_KEYS = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
        private const val OUT = "com.bankai.claudechan.OUT"
        private const val CH = "float"
        private const val AWAY = -20000             // 네모난 창을 치워 두는 곳
        const val SMALLEST = 110; const val LARGEST = 560
        @Volatile var inst: FloatService? = null
            private set
        val running get() = inst != null
        /** 우리 앱 화면이 열려 있으면 자리를 비켜 줌 */
        var appFront = false
            set(v) { field = v; inst?.refresh() }

        /** fresh: 사용자가 직접 띄움. 전에 숨겨 뒀더라도 나옴 */
        fun start(c: Context, fresh: Boolean = true): Boolean {
            if (!Settings.canDrawOverlays(c)) return false
            if (fresh) Prefs(c).tucked = false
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
    private lateinit var big: Big
    private var net: Net? = null
    lateinit var watch: Watch
        private set
    private val h = Handler(Looper.getMainLooper())
    private var bub: BubbleView? = null
    private var bp: WindowManager.LayoutParams? = null
    private var menu: GridLayout? = null
    private var mp: WindowManager.LayoutParams? = null
    private var input: View? = null
    private var shown = false
    private var screen = true
    private var dragging = false
    private var pinching = false
    private var greeted = 0L
    private var land = false
    private var size = 250                           // 지금 방향에서의 키(dp)
    private var footX = 0f; private var footY = 0f   // 발이 있는 화면 위치(px)
    private var room = Extent(.46f, .48f, 1.84f, .07f, 0f, 1.625f)   // 포즈가 차지하는 자리(m)
    private var left = 0; private var above = 0; private var under = 0  // 창 안에서 발의 위치(px)
    private val region = Region()
    private val m get() = dp(size) / 1.80f     // 1m 당 px

    override fun onBind(i: Intent?): IBinder? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate(); p = Prefs(this); tucked = p.tucked; wm = getSystemService(WindowManager::class.java)
        try { foreground(false) } catch (e: Exception) { stopSelf(); return }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        inst = this
        view = CharaView(this, 1024); view.alpha = 0f; view.contentDescription = p.who.label; view.arrange = { _, _ -> Spot(left.toFloat(), under.toFloat(), m) }
        stage.onReady = { h.post { if (!tucked) view.animate().alpha(1f).setDuration(240).start() } }; stage.onFail = { h.post { stopSelf() } }
        brain = Brain(this, Brain.Place.FLOAT); brain.occupied = { big.busy || blocking }; stage.snug = true; touch = Toucher(this, stage, this, true) { x, y -> val t = thin; if (t != null && view.pane.clean) t.solid(x, y, dp(6).toFloat(), .13f * m) else view.solid(x, y, dp(6).toFloat(), .13f * m) }; view.setOnTouchListener { _, e -> finger(view, 0f, 0f, e); true }
        big = Big(ui, stage, small, { v -> add(v, whole()) }, { v -> try { wm.removeViewImmediate(v) } catch (_: Exception) {} }); watch = Watch(this, this)
        box = FrameLayout(this); box.addView(view, FrameLayout.LayoutParams(MATCH, MATCH)); box.visibility = View.GONE; box.setOnTouchListener { _, e -> if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) watch.wake(); false }
        if (Build.VERSION.SDK_INT >= 35) net = Net(this, wm, { f -> params(1, 1, f) }, { e -> touch.onFar(e) }).also { if (!add(it.view, it.q)) return } // 몸보다 먼저 넣어야 몸 뒤에 깔림
        land = landscape(); vp = params(0, 0, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH); resize(false); if (!add(box, vp)) { stopSelf(); return }; box.post { onlyBody() }
        if (Build.VERSION.SDK_INT >= 31) thin = Thin(this, stage, wm, { params(1, 1, 0) }) { v, x, y, e -> finger(v, x, y, e) }.also { t -> for (c in t.slices) if (!add(c.view, c.q)) return }
        stage.onStir = { v -> h.post { still = !v; if (v) thicken() else slimDown() } }; stage.cmd(Native.SHADOW, .28f, if (thin != null) 1f else 0f)
        val f = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(power, f, RECEIVER_NOT_EXPORTED) else registerReceiver(power, f)
        screen = getSystemService(PowerManager::class.java).isInteractive; refresh(); FloatTile.refresh(this); WallService.refresh()
        h.postDelayed({ makeEye() }, 1500)                                    // 미리 만들어 둬야 처음 만졌을 때도 바로 나옴
        h.postDelayed({ if (shown) { greeted = System.currentTimeMillis(); brain.say(brain.news() ?: Lines.floatOn()); if (p.guard > 0 && !watch.on) h.postDelayed({ offerEyes() }, 9000) } }, 900)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == STOP) { p.floating = false; stopSelf() } else if (i?.action == OUT) comeOut()
        return START_STICKY
    }

    override fun onDestroy() {
        inst = null; h.removeCallbacksAndMessages(null); bh.removeCallbacksAndMessages(null)
        if (::view.isInitialized) {
            brain.stop(); watch.close(); big.kill(); try { unregisterReceiver(power) } catch (_: Exception) {}
            (listOf(menu, input, bub, box, net?.view, peek) + (thin?.views ?: emptyList())).forEach { v -> if (v != null) try { wm.removeViewImmediate(v) } catch (_: Exception) {} }
            stage.release()
        }
        FloatTile.refresh(this); WallService.refresh(); super.onDestroy()
    }

    // ───────── 알림 ─────────
    private fun foreground(eyes: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "둥둥 모드", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        fun svc(a: String, r: Int) = PendingIntent.getService(this, r, Intent(this, FloatService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(p.who.label + if (tucked) "이 숨어 있어요" else if (eyes) "이 화면을 같이 보고 있어요" else "이 화면에 나와 있어요").setContentText(if (tucked) "화면 구석의 눈동자를 누르면 다시 나와요" else "꾹 누르면 옮기고, 톡 누르면 메뉴가 나와요")
            .setColor(C.accent).setOngoing(true).setShowWhen(false).setContentIntent(PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(if (tucked) Notification.Action.Builder(null, "다시 나오기", svc(OUT, 4)).build() else Notification.Action.Builder(null, "말 걸기", PendingIntent.getActivity(this, 2, Intent(this, ShortcutActivity::class.java).setAction(ASK).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)).build()).addAction(Notification.Action.Builder(null, "들여보내기", svc(STOP, 3)).build()).build()
        val sp = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        if (Build.VERSION.SDK_INT >= 29) { val t = sp or (if (eyes) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0); if (t != 0) startForeground(1, n, t) else startForeground(1, n) } else startForeground(1, n)
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> { screen = false; closeInput(); closeMenu(); calmDown() }
                Intent.ACTION_SCREEN_ON -> screen = true
                Intent.ACTION_USER_PRESENT -> if (shown) { if (p.chatty > 0 && System.currentTimeMillis() - greeted > 3 * 3600_000L) { greeted = System.currentTimeMillis(); h.postDelayed({ brain.greet() }, 900) } else if (p.guard > 0 && !watch.on) h.postDelayed({ offerEyes() }, 1800) }
            }
            refresh()
        }
    }

    // ───────── 창 ─────────
    private fun params(w: Int, hh: Int, extra: Int) = WindowManager.LayoutParams(w, hh, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or UNDER_KEYS or extra, PixelFormat.TRANSLUCENT).apply {
        gravity = Gravity.TOP or Gravity.LEFT; title = "클로드짱"
        if (Build.VERSION.SDK_INT >= 30) { fitInsetsTypes = 0; layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS } else if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        // 안드로이드는 창이 움직일 때마다 미끄러지는 효과를 넣는데, 그러면 옮길 때 몸이 뒤처지고 옆으로 밀려 보임
        if (Build.VERSION.SDK_INT >= 34) setCanPlayMoveAnimation(false) else try { val f = WindowManager.LayoutParams::class.java.getField("privateFlags"); f.setInt(this, f.getInt(this) or 0x40) } catch (_: Throwable) {}
    }
    /** 화면 전체 무대. 손길을 안 받는 창으로 만들면 안드로이드가 투명도를 80%로 낮춰서 얼굴이 비쳐 보인다 */
    private fun whole(): WindowManager.LayoutParams { val s = screenSize(); return params(s.x, s.y, 0).apply { title = "클로드짱 무대"; flags = flags and UNDER_KEYS.inv() } }  // 가로막을 때 단추가 자판에 가리지 않게

    /** 도중에 '다른 앱 위에 표시'가 꺼졌으면 조용히 물러남 */
    private fun add(v: View, q: WindowManager.LayoutParams): Boolean = try { wm.addView(v, q); true } catch (e: Exception) { Log.w("claudechan", "창을 띄울 수 없음", e); h.post { stopSelf() }; false }

    private fun screenSize(): Point = if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { Point(it.width(), it.height()) } else Point().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealSize(it) }
    private fun landscape() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** 크기나 화면이 바뀌었을 때 처음부터 다시 맞춤 */
    fun resize(update: Boolean = true) {
        thickNow(); val s = screenSize(); val a = p.place(land); size = a.size; footX = a.x * s.x; footY = a.y * s.y; room = Poses.room(p); clamp(s); fit(); apply(update); view.rearrange()
    }
    private fun clamp(s: Point) { footX = footX.coerceIn(0f, s.x.toFloat()); footY = footY.coerceIn(minOf(room.hy + .2f, 1.82f) * m, (s.y + .9f * m).coerceAtLeast(1.83f * m)) }
    private fun keep() { val s = screenSize(); p.place(land, Prefs.Place(footX / s.x, footY / s.y, size)) }

    /** 창 크기는 포즈나 크기를 바꿀 때만 바뀐다. 움직이는 도중에 창을 늘였다 줄였다 하면 몸이 옆으로 튀어 보인다 */
    private fun fit() { val k = m; left = ceil(room.l * k).toInt(); above = ceil(room.t * k).toInt(); under = ceil(room.u * k).toInt(); vp.width = left + ceil(room.r * k).toInt(); vp.height = above + under; body() }
    private fun apply(update: Boolean = true) { vp.x = if (slim == 2) AWAY else Math.round(footX) - left; vp.y = Math.round(footY) - above; if (update && box.parent != null) wm.updateViewLayout(box, vp); if (slim > 0) thin?.move(Math.round(footX), Math.round(footY)) }

    // ───────── 얇은 창 ─────────
    // 안드로이드 12부터는 창의 빈 곳이 뒤쪽 앱의 손길을 막는다. 그래서 가만히 서 있는 동안엔 네모난 창 대신 몸에 딱 맞춘 얇은 창 세 장에 그림
    private var thin: Thin? = null
    private var slim = 0                             // 0 네모난 창에 그림, 1 얇은 창으로 옮기는 중, 2 얇은 창에 그림 (네모난 창은 화면 밖에)
    private var still = false                        // 손짓도 자세 바꾸기도 없이 가만히 있음
    private var fingers = false
    private var owner: View? = null                  // 첫 손가락이 닿은 창
    private val trySlim = Runnable { slimDown() }
    private fun later(ms: Long = 600) { h.removeCallbacks(trySlim); if (thin != null) h.postDelayed(trySlim, ms) }
    private fun next(f: () -> Unit) { android.view.Choreographer.getInstance().postFrameCallback { f() } }

    private fun slimDown() {
        val t = thin; if (t == null) { if (Build.VERSION.SDK_INT < 31 && still && shown && !dragging) { body(); box.requestLayout() }; return }; h.removeCallbacks(trySlim); if (slim != 0 || !still || !shown || tucked || stage.thinFailed) return
        if (fingers || dragging || pinching || big.busy || brain.swapping || glide?.isRunning == true || view.width == 0) { later(1500); return }
        val b = (if (p.pose == 0) Thin.bands(p.who, stage.stance()) else Thin.bands(view, m, left, under)) ?: return
        slim = 1; t.lay(b, m, vp.width, vp.height, left, under, view.k); t.move(Math.round(footX), Math.round(footY))
        t.show(2) { if (slim == 1) { stage.main.show = false; view.whenBlank { if (slim == 1) { slim = 2; apply() } } } }
    }
    /** 네모난 창으로 돌아감. 양쪽에 함께 그리다가, 네모난 창에 그림이 나온 다음 얇은 창을 치움 */
    private fun thicken() {
        if (slim == 0) return
        val away = slim == 2; slim = 0; if (away) apply(); stage.main.show = true; stage.rush(300); view.after(2) { next { if (slim == 0) tidy() } }
    }
    private fun thickNow() { if (thin == null) return; if (slim != 0) { slim = 0; view.forget(); if (!big.busy) stage.main.show = true }; tidy(); later() }
    private fun tidy() { thin?.let { if (fingers) it.blank() else it.gone() } }

    private val small = object : Big.Small {
        override val view get() = this@FloatService.view
        override fun foot() = Spot(Math.round(footX).toFloat(), Math.round(footY).toFloat(), m)
        override fun hide(go: () -> Unit) {
            val l = (listOf(view) + (thin?.views ?: emptyList())).filter { it.visibility == View.VISIBLE && it.isAvailable && !it.pane.clean }; var n = l.size; val was = slim; slim = 0
            l.forEach { v -> v.forget(); v.whenBlank { if (--n == 0) { go(); if (slim == 0) tidy() } } }; stage.main.show = false; thin?.slices?.forEach { it.pane.show = false }; if (was == 2) apply(); if (l.isEmpty()) go()
        }
        override fun show() { slim = 0; stage.main.show = true; later() }
    }

    /** 손가락이 닿은 창의 좌표를 네모난 창 기준으로 바꿔서 넘김. 두 번째 손가락이 다른 조각에 닿았으면 멀리 닿은 손가락으로 침 */
    private fun finger(v: View, dx: Float, dy: Float, e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && (owner == null || !fingers)) owner = v
        if (owner !== v) { touch.onFar(e); return }
        val c = MotionEvent.obtain(e); c.offsetLocation(dx, dy); touch.onTouch(c); c.recycle(); if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) owner = null
    }

    /** 안드로이드 11까지: 몸이 있는 곳만 손길을 받고 나머지는 뒤쪽 앱으로 통과시킴 */
    private fun body() {
        val k = m; fun r(x: Float, y0: Float, y1: Float) = Rect((left - x * k).toInt(), (above - y1 * k).toInt(), (left + x * k).toInt(), (above - y0 * k).toInt())
        val b = if (p.pose == 0) Thin.bands(p.who, stage.stance()) else if (Build.VERSION.SDK_INT < 31) Thin.bands(view, m, left, under) else null
        if (b != null) { region.setEmpty(); b.forEach { region.op(Rect((left - it.l * k).toInt(), (above - it.t * k).toInt(), (left + it.r * k).toInt(), (above - it.b * k).toInt()), Region.Op.UNION) } } else region.set(r(.34f, 0f, room.hy + .20f))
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
        val room = screen && !appFront && !(p.hideLand && land); val v = room && !tucked; brain.hush = land
        if (tucked) showEye(room) else if (!v) showEye(false)
        if (v == shown) return
        shown = v; if (!v) { net?.fold(); calmDown() }; thickNow(); box.visibility = if (v) View.VISIBLE else View.GONE; stage.visible = v
        if (v) { brain.start(false); brain.catchUp(); watch.pause(false) } else { brain.stop(); watch.pause(true); closeMenu(); closeInput() }
    }
    fun settingsChanged() { if (big.busy) calmDown(); brain.catchUp(); resize(); brain.applyLook(); brain.applyMotion(); Poses.apply(this, stage, p); watch.tune(); refresh() }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c); if (!::view.isInitialized) return
        net?.fold(); closeMenu(); closeInput(false); glide?.cancel(); calmDown(); brain.dismiss(); land = landscape(); resize(); refresh(); watch.turned(); follow(); placeEye()
    }

    /** 큰 무대에서 하던 일을 그만두고 제자리로 */
    private fun calmDown() { if (blocking) { blocking = false; bh.removeCallbacksAndMessages(null); watch.rest(3_000) }; pinching = false; if (big.busy) { stage.fly(Fly.HOME, true); stage.play(Act.NONE); big.kill() } }

    // ───────── 손길 ─────────
    override fun onFinger(on: Boolean) { fingers = on; if (on) { net?.spread(screenSize()); thicken() } else { net?.fold(); if (slim == 0 && !big.busy) view.after(1) { if (slim == 0 && !fingers) tidy() }; later() } }
    override fun onTap(part: Int) { if (big.busy) return; brain.onTap(part); if (part != Part.NONE) { openMenu(); peekIn() } else closeMenu() }
    override fun onPat(start: Boolean, ms: Long) { closeMenu(); brain.onPat(start, ms); peekIn() }
    // 옮기는 동안은 화면 전체 무대에 그린다. 작은 창에 그리면 흔들리는 팔과 옷자락이 창 끝에서 잘리고, 창이 손가락보다 한 박자 늦게 따라온다
    override fun onGrab() {
        peekIn(); dragging = true; glide?.cancel(); back = null; closeMenu(); s0 = size; nowX = footX; nowY = footY; nowS = size.toFloat(); wantX = nowX; wantY = nowY; wantS = nowS
        if (!big.busy) big.open({ view.postOnAnimation(ease) }, { }); brain.onGrab()
    }
    override fun onDrag(dx: Float, dy: Float, vx: Float, vy: Float) { val s = screenSize(); footX = (footX + dx).coerceIn(0f, s.x.toFloat()); footY = (footY + dy).coerceIn(m, s.y + 1.2f * m); wantX = footX; wantY = footY; if (!big.busy) apply(); follow() }
    override fun onDrop() {
        val s = screenSize(); val y0 = footY; clamp(s); val y1 = footY; keep(); wantX = footX; wantY = footY; dragging = false
        if (!big.busy && y1 != y0) { footY = y0; ValueAnimator.ofFloat(y0, y1).apply { duration = 220; interpolator = DecelerateInterpolator(); addUpdateListener { if (!dragging && !pinching) { footY = it.animatedValue as Float; apply(); follow() } }; start() } }
        follow(); brain.onDrop(); peekIn()
    }

    // ───────── 두 손가락으로 크기 바꾸기 ─────────
    private var px0 = 0f; private var py0 = 0f; private var fx0 = 0f; private var fy0 = 0f; private var s0 = 0
    private var wantX = 0f; private var wantY = 0f; private var wantS = 0f; private var nowX = 0f; private var nowY = 0f; private var nowS = 0f
    private val ease = object : Runnable {
        override fun run() { // 손가락을 부드럽게 따라감
            if (!big.busy) return
            if (!pinching && !dragging && Math.abs(nowS - wantS) < .4f && Math.abs(nowX - wantX) < .6f && Math.abs(nowY - wantY) < .6f) { settle(); return }
            val k = if (dragging) .62f else .42f; nowS += (wantS - nowS) * k; nowX += (wantX - nowX) * k; nowY += (wantY - nowY) * k; stage.rush(200); big.put(nowX, nowY, dpf(nowS) / 1.80f); view.postOnAnimation(this)
        }
    }
    private fun dpf(v: Float) = v * resources.displayMetrics.density

    override fun onPinchStart(x: Float, y: Float): Boolean {
        if ((big.busy && !dragging) || input != null || brain.swapping) return false
        val held = big.busy; dragging = false; pinching = true; glide?.cancel(); closeMenu(); showEye(false); brain.dismiss(); px0 = x; py0 = y; fx0 = footX; fy0 = footY; s0 = size; nowX = footX; nowY = footY; nowS = size.toFloat(); wantX = nowX; wantY = nowY; wantS = nowS
        if (!held) big.open({ view.postOnAnimation(ease) }, { pinching = false; settle() }); return true
    }
    override fun onPinch(scale: Float, x: Float, y: Float) {
        if (!pinching) return
        val s = (s0 * scale).coerceIn(SMALLEST.toFloat(), LARGEST.toFloat()); val k = s / s0; if ((s <= SMALLEST || s >= LARGEST) != (wantS <= SMALLEST || wantS >= LARGEST)) brain.buzz(10); wantS = s; wantX = x + (fx0 - px0) * k; wantY = y + (fy0 - py0) * k
    }
    override fun onPinchEnd() {
        if (!pinching) return
        pinching = false; size = Math.round(wantS); footX = wantX; footY = wantY; clamp(screenSize()); wantS = size.toFloat(); wantX = footX; wantY = footY; keep()
    }
    /** 정해진 크기로 작은 창을 다시 맞추고 넘겨줌 */
    private fun settle() { fit(); apply(); view.rearrange(); val d = size - s0; big.close { if (d != 0) brain.resized(if (Math.abs(d) < 24) null else d > 0); later() } }
    override fun posed() = resize()

    // ───────── 화면 쪽으로 튀어나오기 ─────────
    override fun kiss(then: () -> Unit) {
        if (!shown || big.busy || dragging || brain.swapping) { then(); return }
        closeMenu(); closeInput(); showEye(false); brain.dismiss(); glide?.end(); var went = false; val go = { if (!went) { went = true; then() } }
        big.open({
            stage.mood(Mood.CALM, 0f, 0f); stage.play(Act.KISS); stage.fly(Fly.KISS); stage.rush(3200)
            val id = big.turn
            stage.at(Act.KISS, 1.08f) { if (big.turn == id) { brain.buzz(16); big.fx.kiss(big.root.width * .5f, big.root.height * .60f) } }
            stage.at(Act.KISS, 1.42f) { go() }
            stage.at(Act.KISS, 1.95f) { if (big.turn == id) { stage.fly(Fly.HOME); stage.landed { if (big.turn == id) { if (!Poses.low(p)) stage.play(Act.LAND); big.close { brain.kissed() } } } } }
        }, { go() })
    }

    /** Gemini 를 여는 장면: 가까이 와서 주먹을 내밀고, 손을 펴서 화면을 밀면, 육각 터널 속으로 떨어지다가 번쩍하면서 앱이 나타남. 앱은 떨어지는 동안 뒤에서 뜬다 */
    override fun fall(then: () -> Unit) {
        if (!shown || big.busy || dragging || brain.swapping) { then(); return }
        closeMenu(); closeInput(); showEye(false); brain.dismiss(); glide?.end(); var went = false; val go = { if (!went) { went = true; then() } }
        big.open({
            stage.mood(Mood.SMUG, .3f, 3f); stage.play(Act.FALL); stage.rush(8000); val id = big.turn
            stage.at(Act.FALL, 1.05f) { if (big.turn == id) brain.buzz(30) }
            stage.at(Act.FALL, 1.18f) { up = false; DoorActivity.passed = { up = true }; go(); unveil(id, 0) }
        }, { go() })
    }
    private var up = false                                                     // 연 앱이 화면을 다 덮었음
    /** 번쩍하고 뒤에 뜬 앱을 보여 줌. 앱이 화면을 다 덮기를 기다리되 늦어도 3초. 그동안은 계속 떨어진다 */
    private fun unveil(id: Int, n: Int) {
        if (big.turn != id) return
        if (n < 60 && !(up && n >= 21)) { h.postDelayed({ unveil(id, n + 1) }, 50); return }
        DoorActivity.passed = null
        stage.cmd(Native.REVEAL); h.postDelayed({ if (big.turn == id) stage.landed { if (big.turn == id) big.close { brain.kissed() } } }, 300)
    }
    /** 앱 아이콘 바로가기로 앱을 열 때 */
    fun visit(w: Who) { if (!shown || big.busy || brain.swapping || (w == p.who && !p.leap)) Launch.home(this, w) else if (w == p.who) brain.openHome() else brain.openApp(w.home) }
    /** 다른 사람으로 바뀐 직후 */
    override fun changed() {
        view.contentDescription = p.who.label; peek?.dye(); closeMenu(); closeInput(false); resize(); try { foreground(watch.on) } catch (_: Exception) {}; FloatTile.refresh(this)
    }

    /** 양팔을 쭉 뻗어 화면을 가로막음. at: 야한 부분 */
    private var blocking = false
    private val bh = Handler(Looper.getMainLooper())                          // 가로막는 동안의 예약들. 비켜서면 한꺼번에 취소
    private var broke = 0L; private var broken = -1; private var wrong = 0L; private var fuss = 0   // 지난번에 언제 어떻게 비켜 줬는지, 잇따라 몇 번 틀렸는지
    private fun block(hot: Boolean, at: Rect?) {
        if (!shown || big.busy || dragging || input != null || brain.swapping) return
        val s = screenSize(); val g = Shield.at(s.x, s.y, at); val t = SystemClock.elapsedRealtime(); val since = t - broke
        val line = if (since < 120_000 && broken == 0) Lines.blockAgain() else if (since < 90_000 && broken == 3) Lines.blockStill() else Lines.block(hot)
        blocking = true; bh.removeCallbacksAndMessages(null); watch.rest(60_000); closeMenu(); showEye(false); brain.dismiss(); brain.wake(); glide?.end(); brain.buzz(30)
        stage.aim(g, hot); stage.rush(1500); stage.play(if (p.who == Who.GEM) Act.GLARE else Act.STARTLE)   // 큰 무대가 깔리는 0.1초 동안 먼저 화들짝. 제미짱은 놀라지 않고 노려봄
        big.open({
            big.shield = g; stage.play(Act.BLOCK); stage.fly(Fly.BLOCK); stage.rush(4500); Log.i("claudechan", "가로막기 시작 ${SystemClock.elapsedRealtime() - t}ms")
            bh.postDelayed({ brain.buzz(25) }, 270)
            bh.postDelayed({ big.say(brain.voice(line, false)) }, 420)
            bh.postDelayed({ big.buttons(listOf("알았어, 안 볼게" to { unblock(0) }, "이번만 봐줘" to { unblock(1) }, "야한 거 아니야" to { unblock(2) })) }, 650)
            bh.postDelayed({ unblock(3) }, 16_000)
        }, { blocking = false; watch.rest(1500) }, true)
        bh.postDelayed({ if (blocking && !big.busy) { blocking = false; watch.rest(300) } }, 2500)     // 어쩌다 무대가 치워졌으면 다시 살핌
    }
    /** 0 안 보기로 함, 1 이번만, 2 오해, 3 팔이 아픔 */
    private fun unblock(why: Int) {
        if (!blocking) return
        bh.removeCallbacksAndMessages(null); val t = SystemClock.elapsedRealtime(); broke = t; broken = why; blocking = false; big.noButtons(); big.hush()
        if (why == 2) { fuss = if (t - wrong < 3 * 60_000L) fuss + 1 else 1; wrong = t }
        when { why == 0 -> watch.rest(5_000L); why == 1 -> watch.rest(5 * 60_000L); why == 3 -> watch.release(4_000L, 20_000L); fuss > 2 -> watch.release(10 * 60_000L, 10 * 60_000L, true); else -> watch.release(4_000L, 60_000L, true, fuss == 2) }
        val said = if (why == 2 && fuss > 1) min(fuss, 3) + 2 else why
        if (why == 0) try { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
        val id = big.turn; h.postDelayed({ if (big.turn == id) { stage.play(Act.NONE); stage.fly(Fly.HOME); stage.landed { if (big.turn == id) big.close { brain.afterBlock(said) } } } }, if (why == 0) 240 else 40)
    }
    fun previewBlock() { comeOut(false); h.postDelayed({ hotNext = !hotNext; block(hotNext, null) }, 700) }
    private var hotNext = false

    // ───────── 화면 보기 ─────────
    override fun onWatch(on: Boolean) { if (on || inst == null) return; try { foreground(false) } catch (_: Exception) {}; if (shown && p.guard > 0 && !once) h.postDelayed({ offerEyes() }, 1500) }
    override fun onLewd(hot: Boolean, at: Rect) { if (!shown || big.busy || input != null || dragging || brain.swapping) return; if (p.guard == 2) block(hot, at) else { watch.rest(25_000); brain.blush() } }
    private var blackSaid = -10 * 3600_000L
    override fun onBlack() { val t = SystemClock.elapsedRealtime(); if (!shown || big.busy || input != null || p.guard == 0 || t - blackSaid < 6 * 3600_000L) return; blackSaid = t; brain.say(Lines.eyesBlack()) }
    override fun mine(): Rect? = if (shown) { val x = Math.round(footX) - left; val y = Math.round(footY) - above; Rect(x, y, x + vp.width, y + vp.height) } else null

    private var once = false; private var offered = -10 * 3600_000L
    /** 화면 보기가 꺼져 있으면 다시 켤지 물어봄. 귀찮지 않게 세 시간에 한 번만 */
    private fun offerEyes() { val t = SystemClock.elapsedRealtime(); if (!shown || watch.on || p.guard == 0 || big.busy || blocking || t - offered < 3 * 3600_000L) return; offered = t; brain.say(Lines.eyesOffer()); tapBubble = { askEyes(false) } }
    fun askEyes(shot: Boolean) { closeMenu(); startActivity(Intent(this, EyeActivity::class.java).putExtra("shot", shot).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
    /** 화면 공유 허락을 받은 뒤 */
    fun gotEyes(code: Int, data: Intent, shot: Boolean) {
        watch.stop(); once = shot && p.guard == 0
        val ok = try { foreground(true); watch.start(code, data) } catch (e: Exception) { Log.w("claudechan", "화면 보기를 켜지 못함", e); false }
        if (!ok) { try { foreground(false) } catch (_: Exception) {}; brain.say(Lines.eyesFail()); return }
        offered = -10 * 3600_000L; if (shot) h.postDelayed({ snap() }, 700) else h.postDelayed({ brain.say(Lines.eyesOn()) }, 500)
    }
    fun closeEyes(speak: Boolean) { offered = SystemClock.elapsedRealtime(); watch.stop(); if (speak) brain.say(Lines.eyesOff()) }

    /** 화면을 찍어서 물어보기 */
    private fun showScreen() { closeMenu(); if (p.key.isEmpty()) { brain.say(Lines.noKey()); return }; if (watch.on) snap() else askEyes(true) }
    private fun snap() {
        if (!shown || big.busy) return
        brain.dismiss(); closeMenu(); peek?.visibility = View.GONE; bub?.visibility = View.GONE; vp.alpha = 0f; if (box.parent != null) wm.updateViewLayout(box, vp); thin?.alpha(0f)
        val back = { if (vp.alpha == 0f) { vp.alpha = 1f; if (box.parent != null) wm.updateViewLayout(box, vp); thin?.alpha(1f) } }; h.postDelayed({ back() }, 2600)
        h.postDelayed({ watch.shot { b -> back(); if (once) { once = false; watch.stop() }; if (b == null) brain.say(Lines.shotFail()) else if (Watch.dark(b)) brain.say(Lines.shotDark()) else openInput(b) } }, 170)
    }

    // ───────── 눈동자 단추: 잠깐 숨기 ─────────
    private var peek: PeekView? = null; private var ep: WindowManager.LayoutParams? = null; private var tucked = false
    private val eyeOff = Runnable { showEye(false) }
    private val eyeDim = Runnable { if (tucked) peek?.animate()?.alpha(.45f)?.setDuration(500)?.start() }

    /** 캐릭터를 만지면 구석에 잠깐 나옴 */
    private fun peekIn() { if (tucked || !shown || big.busy) return; showEye(true); h.removeCallbacks(eyeOff); h.postDelayed(eyeOff, 7000) }
    private fun showEye(on: Boolean) {
        h.removeCallbacks(eyeOff); h.removeCallbacks(eyeDim)
        if (!on) { val v = peek ?: return; if (v.visibility == View.VISIBLE) v.animate().alpha(0f).setDuration(160).withEndAction { v.visibility = View.GONE }.start(); return }
        val v = peek ?: makeEye() ?: return; v.hiding = tucked; v.animate().cancel(); if (v.visibility != View.VISIBLE) { v.alpha = 0f; v.visibility = View.VISIBLE; placeEye() }
        v.animate().alpha(1f).setDuration(160).withEndAction(null).start(); if (tucked) h.postDelayed(eyeDim, 2500)
    }
    /** 끌어서 다른 데로 옮길 수도 있음 (뒤쪽 앱의 단추를 가릴 때) */
    @SuppressLint("ClickableViewAccessibility")
    private fun makeEye(): PeekView? {
        peek?.let { return it }; val v = PeekView(ui); val q = params(dp(PeekView.SIZE), dp(PeekView.SIZE), 0).apply { title = "클로드짱 눈동자" }; v.visibility = View.GONE; if (!add(v, q)) return null
        val slop = ViewConfiguration.get(this).scaledTouchSlop; var x0 = 0f; var y0 = 0f; var qx = 0; var qy = 0; var far = false; peek = v; ep = q; v.setOnClickListener { tuck(!tucked) }
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; qx = q.x; qy = q.y; far = false; v.press(true); h.removeCallbacks(eyeOff); h.removeCallbacks(eyeDim); v.animate().alpha(1f).setDuration(60).start() }
                MotionEvent.ACTION_MOVE -> { if (!far && hypot(e.rawX - x0, e.rawY - y0) > slop) far = true; if (far) { val z = eyeRoom(); q.x = (qx + e.rawX - x0).toInt().coerceIn(z.left, z.right); q.y = (qy + e.rawY - y0).toInt().coerceIn(z.top, z.bottom); wm.updateViewLayout(v, q) } }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.press(false); if (far) { val z = eyeRoom(); p.eye(land, (q.x - z.left) / z.width().coerceAtLeast(1).toFloat(), (q.y - z.top) / z.height().coerceAtLeast(1).toFloat()) }
                    if (tucked) h.postDelayed(eyeDim, 2500) else h.postDelayed(eyeOff, 7000); if (!far && e.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                }
            }; true
        }
        return v
    }
    /** 단추의 왼쪽 위가 있을 수 있는 자리. 상태 표시줄, 카메라 구멍, 내비게이션 막대는 피함 */
    private fun eyeRoom(): Rect {
        val s = screenSize(); val z = dp(PeekView.SIZE)
        if (Build.VERSION.SDK_INT >= 30) { val i = wm.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); return Rect(i.left, i.top, s.x - i.right - z, s.y - i.bottom - z) }
        val id = resources.getIdentifier("status_bar_height", "dimen", "android"); return Rect(0, if (id > 0) resources.getDimensionPixelSize(id) else dp(24), s.x - z, s.y - z - dp(24))
    }
    private fun placeEye() { val v = peek ?: return; val q = ep ?: return; val z = eyeRoom(); val (a, b) = p.eye(land); q.x = z.left + (z.width() * a).toInt(); q.y = z.top + (z.height() * b).toInt(); if (v.parent != null) wm.updateViewLayout(v, q) }

    /** 숨기: 몸은 사라지고 눈동자만 남음. 그동안은 말도 안 걸고, 화면도 안 보고, 그림도 안 그림 */
    private fun tuck(on: Boolean, say: Boolean = true) {
        if (tucked == on || (on && (big.busy || brain.swapping))) return
        tucked = on; p.tucked = on; brain.buzz(12); peek?.hiding = on; try { foreground(watch.on) } catch (_: Exception) {}
        if (on) { closeMenu(); closeInput(); brain.dismiss(); thickNow(); view.animate().alpha(0f).setDuration(170).withEndAction { if (tucked) refresh() }.start(); showEye(true) }
        else { view.animate().cancel(); view.alpha = 0f; refresh(); view.animate().alpha(1f).setDuration(220).withEndAction(null).start(); peekIn(); if (say) h.postDelayed({ if (shown && !big.busy && input == null) brain.say(Lines.found()) }, 260) }
    }
    /** 숨어 있으면 나오게 함 */
    fun comeOut(say: Boolean = true) { if (tucked) tuck(false, say) }

    // ───────── 말풍선 ─────────
    private var tapBubble: (() -> Unit)? = null
    override fun bubble(s: Speech) { tapBubble = null; if (big.busy && !dragging && !pinching) { big.say(s); return }; val b = ensureBubble(); pop(b); b.say(s); follow() }
    override fun thinking() { val b = ensureBubble(); pop(b); b.think(); follow() }
    override fun hideBubble() { tapBubble = null; val b = bub ?: return; b.animate().alpha(0f).setDuration(160).withEndAction { b.visibility = View.GONE }.start() }
    private fun pop(b: BubbleView) { b.animate().cancel(); if (b.visibility != View.VISIBLE) { b.visibility = View.VISIBLE; b.alpha = 0f }; b.animate().alpha(1f).setDuration(140).start() }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureBubble(): BubbleView = bub ?: BubbleView(ui, dp(232)).also { b ->
        // 글을 넘기다가 말풍선을 스치면, 누른 걸로 치지 않고 말풍선만 치움
        val far = ViewConfiguration.get(this).scaledTouchSlop * 1.5f; var x0 = 0f; var y0 = 0f; var swept = false
        b.setOnTouchListener { v, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) { x0 = e.rawX; y0 = e.rawY; swept = false }
            if (!swept && hypot(e.rawX - x0, e.rawY - y0) > far) { swept = true; v.isPressed = false; brain.dismiss(); watch.wake() }; swept
        }
        b.setOnClickListener { val f = tapBubble; if (f != null) { brain.dismiss(); f() } else if (!b.hurry()) { if (p.key.isEmpty()) openSettings() else openInput() } }
        bp = params(WRAP, WRAP, 0).apply { title = "클로드짱 말풍선" }; b.visibility = View.GONE; add(b, bp!!); bub = b
    }

    /** 말풍선과 메뉴를 머리 옆에 맞춤 */
    private fun follow() {
        val s = screenSize(); val hx = footX + room.hx * m; val hy = footY - (room.hy - (if (p.shod) 0f else .03f)) * m; val r = .165f * m; val right = hx < s.x / 2f; val room = if (right) s.x - (hx + r * 1.08f) else hx - r * 1.08f
        val b = bub; val q = bp; var bottom = hy + r
        if (b != null && q != null && b.visibility == View.VISIBLE) {
            val side = room > dp(132); b.tail = if (!side) 0 else if (right) -1 else 1; val un = View.MeasureSpec.UNSPECIFIED
            b.measure(if (side) View.MeasureSpec.makeMeasureSpec((room - dp(6)).toInt(), View.MeasureSpec.AT_MOST) else View.MeasureSpec.makeMeasureSpec(s.x - dp(12), View.MeasureSpec.AT_MOST), un)
            val bw = b.measuredWidth; val bh = b.measuredHeight; val top = dp(if (land) 8 else 30)
            if (side) { q.x = (if (right) hx + r * 1.08f else hx - r * 1.08f - bw).toInt(); q.y = (hy - bh * .5f).toInt().coerceIn(top, (s.y - bh - dp(8)).coerceAtLeast(top)); b.tailAt = ((hy - q.y) / bh).coerceIn(.12f, .88f) }
            else { q.x = (hx - bw / 2f).toInt().coerceIn(dp(6), (s.x - bw - dp(6)).coerceAtLeast(dp(6))); q.y = (hy - r * 1.2f - bh).toInt().coerceAtLeast(top); b.tailAt = ((hx - q.x) / bw).coerceIn(.1f, .9f) }
            q.width = bw; q.height = bh; b.invalidate(); if (b.parent != null) wm.updateViewLayout(b, q); if (side) bottom = maxOf(bottom, (q.y + bh).toFloat())
        }
        val g = menu; val mq = mp
        if (g != null && mq != null) {
            // 아래쪽 자리가 좁으면 옆으로 넓게 펼침
            val low = s.y - dp(if (land) 10 else 28); val high = dp(if (land) 8 else 30); val rows = ((low - bottom - dp(6)) / dp(CELL_H)).toInt().coerceIn(2, 4); g.columnCount = ((g.childCount + rows - 1) / rows).coerceAtMost(if (land) 6 else 4)
            g.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED); val gap = .30f * m
            mq.x = (if (right) hx + gap else hx - gap - g.measuredWidth).toInt().coerceIn(dp(4), (s.x - g.measuredWidth - dp(4)).coerceAtLeast(dp(4))); mq.y = (bottom + dp(6)).toInt().coerceIn(high, (low - g.measuredHeight).coerceAtLeast(high)); if (g.parent != null) wm.updateViewLayout(g, mq)
        }
    }

    // ───────── 메뉴 ─────────
    private val CELL_W = 58; private val CELL_H = 54
    private val menuOff = Runnable { closeMenu() }
    private fun closeMenu() { h.removeCallbacks(menuOff); menu?.let { try { wm.removeView(it) } catch (_: Exception) {} }; menu = null; mp = null }

    @SuppressLint("ClickableViewAccessibility")
    private fun openMenu() {
        h.removeCallbacks(menuOff); h.postDelayed(menuOff, 7000); if (menu != null) { follow(); return }
        val g = GridLayout(ui).apply { background = round(C.paper, dp(22).toFloat(), C.deep, dp(2)); setPadding(dp(5), dp(6), dp(5), dp(6)); alpha = 0f; animate().alpha(1f).setDuration(130).start() }
        fun add(v: ImageView, label: String, full: String = label, f: () -> Unit) {
            v.setPadding(0, 0, 0, 0); val c = ui.col { gravity = Gravity.CENTER; addView(v, lp(dp(25), dp(25))); addView(ui.text(label, 10.5f, C.sub).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, lp(MATCH, WRAP) { topMargin = dp(4) }) }
            c.contentDescription = full; c.background = touchable(round(0, dp(16).toFloat()), dp(16).toFloat()); c.setOnClickListener { closeMenu(); f() }; g.addView(c, GridLayout.LayoutParams().apply { width = dp(CELL_W); height = dp(CELL_H) })
        }
        add(ui.icon(R.drawable.ic_chat, C.accent), "말 걸기") { openInput() }
        add(ui.icon(R.drawable.ic_scan, C.accent), "화면 묻기", "화면 보여 주고 물어보기") { showScreen() }
        val w = p.who; add(appIcon(w.home) ?: ui.icon(R.drawable.ic_open, C.accent), w.homeName, "${w.homeName} 열기") { brain.openHome() }
        add(ImageView(ui).apply { setImageResource(w.other.face) }, w.other.label, "${w.other.label}과 교대하기") { brain.trade() }
        p.apps.filter { it != w.home }.take(4).forEach { a -> appIcon(a)?.let { v -> val n = Launch.name(this, a); add(v, n) { brain.openApp(a) } } }
        add(ui.icon(R.drawable.ic_pose, C.ink), "포즈") { closeMenu(); brain.dismiss(); startActivity(Intent(this, PoseActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        if (p.guard > 0) { if (watch.on) add(ui.icon(R.drawable.ic_eye, C.accent), "보는 중", "화면 보기 끄기") { closeEyes(true) } else add(ui.icon(R.drawable.ic_eye_off, C.ink), "눈 뜨기", "화면 보기 켜기") { askEyes(false) } }
        if (w.barefoot) add(ui.icon(R.drawable.ic_shoe, if (p.shoes) C.ink else C.accent), "신발", if (p.shoes) "신발 벗기" else "신발 신기") { brain.toggleShoes() }
        add(ui.icon(R.drawable.ic_gear, C.ink), "설정") { openSettings() }
        add(ui.icon(R.drawable.ic_hide, C.sub), "들어가기", "들여보내기") { stop(this) }
        g.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closeMenu(); false }
        mp = params(WRAP, WRAP, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH).apply { title = "클로드짱 메뉴" }; menu = g; follow(); add(g, mp!!)
    }
    private fun appIcon(pkg: String): ImageView? = Launch.icon(this, pkg)?.let { d -> ImageView(ui).apply { setImageDrawable(d) } }
    private fun openSettings() { closeMenu(); brain.dismiss(); startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    // ───────── 입력칸 ─────────
    private var back: FloatArray? = null    // 입력칸 위에 올라서기 전에 서 있던 자리
    private var glide: ValueAnimator? = null

    /** 폴짝 뛰어 자리를 옮김 */
    private fun glideTo(x: Float, y: Float) {
        glide?.cancel(); val x0 = footX; val y0 = footY; val up = .12f * m
        glide = ValueAnimator.ofFloat(0f, 1f).apply { duration = 300; addUpdateListener { val t = it.animatedValue as Float; footX = x0 + (x - x0) * t; footY = y0 + (y - y0) * t - up * Math.sin(Math.PI * t).toFloat(); apply(); follow() }; start() }
    }

    private fun closeInput(hop: Boolean = true) {
        val v = input ?: return; input = null; getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0); try { wm.removeView(v) } catch (_: Exception) {}
        back?.let { if (shown && hop) { if (!Poses.low(p)) stage.play(Act.LAND); glideTo(it[0], it[1]) } else { footX = it[0]; footY = it[1]; apply() } }; back = null
    }

    @SuppressLint("ClickableViewAccessibility")
    fun openInput(shot: Bitmap? = null) {
        closeMenu(); if (!shown || input != null || big.busy || brain.swapping) return
        if (p.key.isEmpty()) { brain.say(Lines.noKey()); return }
        val root = object : FrameLayout(ui) { override fun dispatchKeyEvent(e: KeyEvent): Boolean { if (e.keyCode == KeyEvent.KEYCODE_BACK) { if (e.action == KeyEvent.ACTION_UP) closeInput(); return true }; return super.dispatchKeyEvent(e) } }
        val ed = ui.field(if (shot != null) "이 화면에서 궁금한 것" else "${p.who.label}에게 할 말"); fun send() { val t = ed.text.toString().trim(); if (t.isEmpty() && shot == null) return; closeInput(); brain.ask(t, shot) }
        ed.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_SEND) { send(); true } else false }
        val c = ui.col { background = round(C.paper, dp(26).toFloat(), C.deep, dp(2)); elevation = dp(4).toFloat() }
        if (shot != null) c.addView(ui.row { setPadding(dp(14), dp(12), dp(14), 0)
            addView(ImageView(ui).apply { setImageBitmap(shot); scaleType = ImageView.ScaleType.CENTER_CROP; background = round(C.cream, dp(8).toFloat()); clipToOutline = true; contentDescription = "보여 줄 화면" }, lp(dp(if (land) 84 else 46), dp(if (land) 46 else 72)))
            addView(ui.text("이 화면 한 장을 구글 Gemini로 보내요. 비밀번호나 계좌가 보이면 보내지 마세요.", 12.5f, C.sub), lp(0, WRAP, 1f) { leftMargin = dp(12) }) }, lp(MATCH, WRAP))
        val r = ui.row { setPadding(dp(16), dp(4), dp(4), dp(4)) }
        r.addView(ed, LinearLayout.LayoutParams(0, WRAP, 1f)); r.addView(ui.icon(R.drawable.ic_send, C.paper, 11).apply { background = touchable(round(C.accent, dp(22).toFloat()), dp(22).toFloat(), 0x44FFFFFF); contentDescription = "보내기"; setOnClickListener { send() } }, lp(dp(44), dp(44))); c.addView(r, lp(MATCH, WRAP))
        root.addView(c, FrameLayout.LayoutParams(MATCH, WRAP).apply { val m = dp(6); setMargins(m, m, m, m) })
        root.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closeInput(); false }
        val s = screenSize(); val q = params(minOf(s.x - dp(24), dp(440)), WRAP, WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        q.flags = q.flags and (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or UNDER_KEYS).inv(); q.x = (s.x - q.width) / 2; q.title = "클로드짱 입력"; q.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
        root.measure(View.MeasureSpec.makeMeasureSpec(q.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); val tall = root.measuredHeight; val shelf = (s.y * (if (shot != null) .34f else .45f)).toInt()
        if (!land && (room.hy + .24f) * m < shelf) { // 키보드에 가리지 않게 입력칸 위에 올라섬
            q.y = shelf; if (back == null) back = floatArrayOf(footX, footY); if (!Poses.low(p)) stage.play(Act.HOP); glideTo(footX.coerceIn(q.x + .32f * m, q.x + q.width - .32f * m), shelf + dp(8) - .055f * m)
        } else { // 얼굴을 가리지 않는 높이에 놓음
            val hy = footY - room.hy * m; val top = hy - .24f * m; val low = hy + .24f * m; var y = s.y * (if (land) .04f else .28f); if (!land && y < low && y + tall > top) y = if (top - tall > dp(28)) top - tall else low; q.y = y.toInt()
        }
        input = root; if (!add(root, q)) return; ed.requestFocus(); h.postDelayed({ if (input === root) getSystemService(InputMethodManager::class.java).showSoftInput(ed, 0) }, 180)
    }
}

/** 공통 입력칸 모양 */
fun Context.field(hint: String) = EditText(this).apply {
    this.hint = hint; setHintTextColor(C.sub); setTextColor(C.ink); setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f); background = null; setPadding(0, dp(8), dp(8), dp(8)); maxLines = 4
    inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or android.text.InputType.TYPE_TEXT_FLAG_AUTO_CORRECT; imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
}
