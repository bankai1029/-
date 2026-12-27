package com.bankai.claudechan

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

/** engine.h 의 Pose 와 같은 순서로 놓인 값들 */
private object At {
    const val ARM = 28; const val TWIST = 9; const val FLEX = 10; const val DEV = 11; const val FINGER = 15; const val SPREAD = 20
    const val FOOT = 56; const val HIP_X = 68; const val HIP_YAW = 72; const val HIP_R = 73; const val SP_YAW = 75; const val SP_R = 76; const val CH_YAW = 78; const val CH_R = 79; const val NK_YAW = 81; const val NK_R = 82; const val HD_YAW = 84; const val HD_R = 85
    const val SH_L = 86; const val SH_R = 87; const val TURN = 88; const val SMILE = 89; const val SHY = 90; const val WINK = 91; const val LID = 92; const val SEAT = 93
}

/** 관절에 붙는 동그란 손잡이와, 빈 곳을 끌어 돌려 보기 */
@SuppressLint("ViewConstructor")
class HandleView(ctx: Context) : View(ctx) {
    interface On { fun grab(h: Int, x: Float, y: Float); fun drag(h: Int, x: Float, y: Float); fun turn(dx: Float); fun zoom(k: Float, x: Float, y: Float, dx: Float, dy: Float); fun tap() }
    var on: On? = null
    var edit = false
        set(v) { field = v; if (!v) hot = -1; invalidate() }
    var hot = -1
    /** 손잡이 11개의 x, y */
    var at = FloatArray(22)
        set(v) { field = v; if (edit) invalidate() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG); private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp(2.4f).toFloat() }
    private var held = -1; private var lx = 0f; private var ly = 0f; private var span = 0f; private var two = false; private var moved = false
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private fun size(i: Int) = if (i == 0 || i == 3 || i == 4 || i == 7 || i == 8) 12f else if (i == 1 || i == 2) 10f else 7.5f

    override fun onDraw(c: Canvas) {
        if (!edit) return
        for (i in 0 until 11) {
            val x = at[i * 2]; val y = at[i * 2 + 1]; val r = dp(size(i)).toFloat() * (if (i == held) 1.25f else 1f); val h = i == hot
            fill.color = if (h) C.accent else Color.WHITE; fill.alpha = if (h) 255 else 225; edge.color = if (h) Color.WHITE else if (i == 1 || i == 2) C.deep else C.accent
            fill.setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), 0x40000000)
            if (i == 1 || i == 2) { c.save(); c.rotate(45f, x, y); c.drawRoundRect(x - r * .8f, y - r * .8f, x + r * .8f, y + r * .8f, dp(3).toFloat(), dp(3).toFloat(), fill); c.drawRoundRect(x - r * .8f, y - r * .8f, x + r * .8f, y + r * .8f, dp(3).toFloat(), dp(3).toFloat(), edge); c.restore() }
            else { c.drawCircle(x, y, r, fill); c.drawCircle(x, y, r, edge) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lx = e.x; ly = e.y; two = false; moved = false; held = -1
                if (edit) { var best = dp(30).toFloat(); for (i in 0 until 11) { val d = hypot(at[i * 2] - e.x, at[i * 2 + 1] - e.y) - dp(size(i)) * .5f; if (d < best) { best = d; held = i } }; if (held >= 0) { hot = held; on?.grab(held, e.x, e.y); invalidate() } }
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (e.pointerCount == 2) { two = true; held = -1; span = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)); lx = (e.getX(0) + e.getX(1)) / 2; ly = (e.getY(0) + e.getY(1)) / 2; invalidate() }
            MotionEvent.ACTION_MOVE -> {
                if (two) { if (e.pointerCount >= 2) { val s = hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)); val x = (e.getX(0) + e.getX(1)) / 2; val y = (e.getY(0) + e.getY(1)) / 2; on?.zoom(s / span.coerceAtLeast(1f), x, y, x - lx, y - ly); span = s; lx = x; ly = y }; moved = true; return true }
                if (!moved && hypot(e.x - lx, e.y - ly) < slop) return true
                if (!moved) { moved = true; if (held < 0) lx = e.x }
                if (held >= 0) on?.drag(held, e.x, e.y) else { on?.turn(e.x - lx); lx = e.x }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { if (!moved && held < 0 && !two) on?.tap(); held = -1; invalidate() }
        }
        return true
    }
}

/** 포즈 고르기와 직접 만들기 */
class PoseActivity : Activity() {
    private lateinit var p: Prefs
    private lateinit var root: FrameLayout
    private lateinit var view: CharaView
    private lateinit var pad: HandleView
    private lateinit var panel: LinearLayout
    private lateinit var tools: LinearLayout
    private lateinit var title: TextView
    private lateinit var tip: TextView
    private val stage get() = view.stage
    private val h = Handler(Looper.getMainLooper())
    private var insetT = 0; private var nav = 0
    private var yaw = 0f; private var zoom = 1f; private var panX = 0f; private var panY = 0f
    // 만드는 중
    private var edit = false; private var from = 0; private var v = FloatArray(0); private val past = ArrayList<FloatArray>(); private var hand = 1; private var tab = 0; private var changed = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); p = Prefs(this); full()
        root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, if (p.who == Who.GEM) intArrayOf(Color.parseColor("#F4F6FE"), Color.parseColor("#CFDAF8")) else intArrayOf(Color.parseColor("#FCF6EE"), Color.parseColor("#F6DFCD"))) }
        view = CharaView(this, 2048); view.contentDescription = p.who.label; view.arrange = { _, _ -> spot() }; view.alpha = 0f; stage.onReady = { h.post { view.animate().alpha(1f).setDuration(220).start() } }; stage.fps = 60; stage.calmFps = 30
        pad = HandleView(this); pad.on = object : HandleView.On {
            override fun grab(h: Int, x: Float, y: Float) { keep(); if (h == 3 || h == 4) { hand = h - 3; if (tab == 0) build() }; stage.run { Native.drag(it, h, x, y, true) } }
            override fun drag(h: Int, x: Float, y: Float) { changed = true; stage.run { Native.drag(it, h, x, y, false) } }
            override fun turn(dx: Float) { yaw += dx * 200f / root.width; stage.cmd(Native.EDIT, if (edit) 1f else 0f, yaw) }
            override fun zoom(k: Float, x: Float, y: Float, dx: Float, dy: Float) { val z = (zoom * k).coerceIn(1f, 4f); val r = z / zoom; val s = spot() ?: return; val fy = root.height - s.y; panX += dx + (x - s.x) * (1 - r); panY += dy + (y - fy) * (1 - r); zoom = z; if (z == 1f) { panX *= .6f; panY *= .6f }; view.rearrange() }
            override fun tap() {}
        }
        root.addView(view, FrameLayout.LayoutParams(MATCH, MATCH)); root.addView(pad, FrameLayout.LayoutParams(MATCH, MATCH))
        val bar = row { setPadding(dp(8), dp(6), dp(12), dp(6)) }; bar.addView(ring(R.drawable.ic_back, "뒤로") { @Suppress("DEPRECATION") onBackPressed() }, lp(dp(44), dp(44))); title = text("포즈", 19f, C.ink, true); bar.addView(title, lp(0, WRAP, 1f) { leftMargin = dp(10) }); tools = row(); bar.addView(tools)
        root.addView(bar, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))
        tip = text("", 13f, C.ink).apply { background = round(C.veil(0xE6), dp(16).toFloat()); setPadding(dp(14), dp(8), dp(14), dp(8)); visibility = View.GONE; gravity = Gravity.CENTER }; root.addView(tip, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        panel = col { background = round(C.paper, dp(26).toFloat()); elevation = dp(10).toFloat() }; root.addView(panel, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM)); setContentView(root)
        root.setOnApplyWindowInsetsListener { _, i -> @Suppress("DEPRECATION") run { insetT = i.systemWindowInsetTop; nav = i.systemWindowInsetBottom }; bar.setPadding(dp(8), insetT + dp(6), dp(12), dp(6)); (tip.layoutParams as FrameLayout.LayoutParams).topMargin = insetT + dp(62); tip.requestLayout(); (panel.layoutParams as FrameLayout.LayoutParams).setMargins(dp(10), 0, dp(10), nav + dp(10)); panel.requestLayout(); i }
        panel.addOnLayoutChangeListener { _, _, t, _, bt, _, ot, _, ob -> if (bt - t != ob - ot) h.post { view.rearrange() } }
        stage.cmd(Native.SHOES, if (p.shoes) 1f else 0f); Poses.apply(this, stage, p); build()
    }

    /** 발을 아래쪽 판 바로 위에 두고, 손을 들어도 보이게 맞춤 */
    private fun spot(): Spot? { val w = root.width; val hh = root.height; if (w == 0 || panel.height == 0) return null; val feet = hh - nav - dp(10) - panel.height - dp(26); val m = minOf((feet - insetT - dp(66)) / 2.02f, w / 1.15f).coerceAtLeast(60f); return Spot(w / 2f + panX, hh - (feet + panY), m * zoom) }

    private fun ring(ic: Int, n: String, f: () -> Unit) = icon(ic, C.ink, 11).apply { background = touchable(round(C.veil(0xD9), dp(22).toFloat()), dp(22).toFloat()); contentDescription = n; tooltipText = n; setOnClickListener { f() } }
    private fun chip(t: String, on: Boolean, f: () -> Unit) = text(t, 13.5f, if (on) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; setPadding(dp(13), 0, dp(13), 0); background = touchable(round(if (on) C.accent else C.cream, dp(17).toFloat()), dp(17).toFloat()); isSelected = on; setOnClickListener { f() } }
    private fun wide(vararg c: View) = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; clipToPadding = false; setPadding(dp(14), 0, dp(14), 0); addView(row { c.forEachIndexed { i, v -> addView(v, lp(WRAP, dp(34)) { if (i > 0) leftMargin = dp(7) }) } }) }

    private fun build() { panel.removeAllViews(); tools.removeAllViews(); if (edit) editor() else picker() }

    // ───────── 고르기 ─────────
    private var strip: HorizontalScrollView? = null
    private fun picker() {
        title.text = "포즈"; val mine = Poses.mine(this); val now = (Poses.ready + mine).firstOrNull { it.id == p.pose } ?: Poses.ready[0]; if (now.id != p.pose) p.pose = 0
        val head = row { setPadding(dp(20), dp(16), dp(12), dp(4)) }; head.addView(col { addView(text(now.name, 16.5f, C.ink, true)); addView(text(if (now.id == 0) "가만히 있다가 가끔 움직여요" else "이 포즈로 계속 있어요", 12.5f, C.sub), lp(WRAP, WRAP) { topMargin = dp(3) }) }, lp(0, WRAP, 1f))
        if (now.id >= Poses.MINE) head.addView(icon(R.drawable.ic_trash, C.sub, 11).apply { background = touchable(round(0, dp(21).toFloat()), dp(21).toFloat()); contentDescription = "지우기"; setOnClickListener { Sheet(this@PoseActivity, "‘${now.name}’을 지울까요?", "지우면 되돌릴 수 없어요.").button("지우기", true) { Poses.remove(this@PoseActivity, now.id); choose(0) }.button("그대로 두기", false) {}.show() } }, lp(dp(42), dp(42)))
        head.addView(text(if (now.id >= Poses.MINE) "고치기" else "직접 만들기", 14f, C.accent, true).apply { gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0); background = touchable(round(C.cream, dp(20).toFloat()), dp(20).toFloat()); setOnClickListener { startEdit() } }, lp(WRAP, dp(40)) { leftMargin = dp(4) }); panel.addView(head, lp(MATCH, WRAP))
        val old = strip?.scrollX ?: -1; val line = row { gravity = Gravity.TOP }; var target: View? = null
        for (k in listOf(Poses.ready[0]) + mine + Poses.ready.drop(1)) {
            val sel = k.id == now.id; val r = dp(16).toFloat(); val card = col { gravity = Gravity.CENTER_HORIZONTAL; contentDescription = k.name; isSelected = sel; setOnClickListener { choose(k.id) } }
            card.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(Poses.thumb(this@PoseActivity, k.id)); background = round(if (sel) C.soft else C.cream, r); clipToOutline = true; foreground = round(0, r, if (sel) C.accent else C.line, dp(if (sel) 2.5f else 1f)) }, lp(dp(84), dp(112)))
            card.addView(text(k.name, 12f, if (sel) C.accent else C.sub, sel).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(dp(84), WRAP) { topMargin = dp(6) }); line.addView(card, lp(WRAP, WRAP) { leftMargin = if (line.childCount == 0) 0 else dp(9) }); if (sel) target = card
        }
        val s = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; clipToPadding = false; setPadding(dp(16), dp(8), dp(16), dp(16)); addView(line) }; panel.addView(s, lp(MATCH, WRAP)); strip = s
        s.post { if (old >= 0) s.scrollTo(old, 0) else target?.let { s.scrollTo((it.left - s.width / 2 + it.width / 2).coerceAtLeast(0), 0) } }
    }

    private fun choose(id: Int) { p.pose = id; p.poseBox = ""; yaw = 0f; stage.cmd(Native.EDIT, 0f, 0f); Poses.apply(this, stage, p); Poses.measure(stage, p) {}; build() }

    // ───────── 만들기 ─────────
    private fun startEdit() {
        val me = Poses.mine(this).firstOrNull { it.id == p.pose }; from = me?.id ?: 0; v = me?.v?.copyOf() ?: FloatArray(Native.poseSize()).also { Native.preset(p.pose, p.who.ordinal, it) }
        edit = true; changed = false; past.clear(); tab = 0; hand = 1; yaw = 0f; put(); stage.cmd(Native.EDIT, 1f, 0f); pad.edit = true; build(); follow()
        hint("동그라미를 끌면 움직이고, 빈 곳을 끌면 돌아가요.\n옆으로 돌려서 끌면 앞뒤로도 움직여요."); p.sp.edit().putBoolean("posed", true).apply()
    }
    private fun hint(t: String) { tip.text = t; tip.visibility = View.VISIBLE; tip.alpha = 1f; tip.animate().cancel(); tip.animate().alpha(0f).setStartDelay(6500).setDuration(400).withEndAction { tip.visibility = View.GONE }.start() }
    private fun endEdit() { edit = false; pad.edit = false; tip.animate().cancel(); tip.visibility = View.GONE; zoom = 1f; panX = 0f; panY = 0f; yaw = 0f; stage.cmd(Native.EDIT, 0f, 0f); Poses.apply(this, stage, p); build(); view.rearrange() }
    private fun put() { val a = v.copyOf(); stage.run { Native.setPose(it, a) } }

    /** 되돌리기용으로 지금 모양을 기억하고, 엔진이 바꾼 값을 받아 옴 */
    private fun keep() { past.add(v.copyOf()); if (past.size > 40) past.removeAt(0) }
    private fun undo() { val a = past.removeLastOrNull() ?: return; v = a; put(); build() }
    private fun change(f: (FloatArray) -> Unit) { keep(); f(v); changed = true; put() }

    /** 만드는 동안 손잡이 자리와 포즈 값을 계속 받아 옴 */
    private fun follow() {
        if (!edit || isDestroyed) return
        stage.run { n -> val a = FloatArray(22); val b = FloatArray(Native.poseSize()); Native.handles(n, a); Native.getPose(n, b); h.post { if (edit) { pad.at = a; if (sliding == 0) v = b } } }; h.postDelayed({ follow() }, 24)
    }
    private var sliding = 0

    private fun slider(name: String, lo: Float, hi: Float, now: Float, set: (Float) -> Unit) = row {
        setPadding(dp(20), 0, dp(14), 0); addView(text(name, 13.5f, C.ink), lp(dp(84), WRAP))
        addView(SeekBar(this@PoseActivity).apply { max = 200; progress = ((now - lo) / (hi - lo) * 200).toInt(); contentDescription = name; progressTintList = android.content.res.ColorStateList.valueOf(C.accent); thumbTintList = android.content.res.ColorStateList.valueOf(C.accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar, x: Int, u: Boolean) { if (u) { set(lo + (hi - lo) * x / 200f); changed = true; put() } }; override fun onStartTrackingTouch(s: SeekBar) { sliding++; keep() }; override fun onStopTrackingTouch(s: SeekBar) { h.postDelayed({ sliding-- }, 120) } }) }, lp(0, dp(36), 1f))
    }
    private val hands get() = if (hand == 2) listOf(0, 1) else listOf(hand)
    private fun arm(i: Int, k: Int) = i * At.ARM + k

    private fun editor() {
        title.text = "포즈 만들기"
        tools.addView(ring(R.drawable.ic_undo, "되돌리기") { undo() }, lp(dp(42), dp(42))); tools.addView(ring(R.drawable.ic_front, "정면 보기") { yaw = 0f; zoom = 1f; panX = 0f; panY = 0f; stage.cmd(Native.EDIT, 1f, 0f); view.rearrange() }, lp(dp(42), dp(42)) { leftMargin = dp(7) }); tools.addView(ring(R.drawable.ic_flip, "좌우 바꾸기") { change { mirror(it) }; hand = if (hand < 2) 1 - hand else 2; build() }, lp(dp(42), dp(42)) { leftMargin = dp(7) })
        val tabs = row { setPadding(dp(14), dp(14), dp(14), dp(8)) }; listOf("손", "표정", "몸").forEachIndexed { i, n -> tabs.addView(text(n, 14.5f, if (tab == i) C.accent else C.sub, true).apply { gravity = Gravity.CENTER; background = touchable(round(if (tab == i) C.cream else 0, dp(18).toFloat()), dp(18).toFloat()); isSelected = tab == i; setOnClickListener { tab = i; build() } }, lp(0, dp(38), 1f)) }; panel.addView(tabs, lp(MATCH, WRAP))
        when (tab) {
            0 -> {
                panel.addView(wide(chip("왼쪽 손", hand == 1) { hand = 1; build() }, chip("오른쪽 손", hand == 0) { hand = 0; build() }, chip("양손", hand == 2) { hand = 2; build() }), lp(MATCH, WRAP))
                panel.addView(wide(*SHAPES.map { (n, c) -> chip(n, near(c)) { change { a -> for (i in hands) { for (k in 0 until 5) a[arm(i, At.FINGER + k)] = c[k]; a[arm(i, At.SPREAD)] = c[5] } }; build() } }.toTypedArray()), lp(MATCH, WRAP) { topMargin = dp(9); bottomMargin = dp(6) })
                val i = hands[0]; panel.addView(slider("손목 꺾기", -75f, 75f, v[arm(i, At.FLEX)]) { x -> for (k in hands) v[arm(k, At.FLEX)] = x }); panel.addView(slider("손목 기울기", -50f, 50f, v[arm(i, At.DEV)]) { x -> for (k in hands) v[arm(k, At.DEV)] = x }); panel.addView(slider("손목 돌리기", -110f, 110f, v[arm(i, At.TWIST)]) { x -> for (k in hands) v[arm(k, At.TWIST)] = x })
            }
            1 -> {
                panel.addView(slider("웃기", 0f, 1f, v[At.SMILE]) { v[At.SMILE] = it }); panel.addView(slider("부끄러움", 0f, 1f, v[At.SHY]) { v[At.SHY] = it }); panel.addView(slider("눈 감기", 0f, 1f, v[At.LID]) { v[At.LID] = it })
                panel.addView(wide(chip("윙크 안 함", v[At.WINK] == 0f) { change { it[At.WINK] = 0f }; build() }, chip("왼쪽 윙크", v[At.WINK] < 0) { change { it[At.WINK] = -1f }; build() }, chip("오른쪽 윙크", v[At.WINK] > 0) { change { it[At.WINK] = 1f }; build() }), lp(MATCH, WRAP) { topMargin = dp(8); bottomMargin = dp(8) })
            }
            else -> {
                panel.addView(slider("몸 방향", -180f, 180f, v[At.TURN]) { v[At.TURN] = it }); panel.addView(slider("허리 비틀기", -40f, 40f, v[At.SP_YAW] + v[At.CH_YAW]) { v[At.SP_YAW] = it * .5f; v[At.CH_YAW] = it * .5f }); panel.addView(slider("고개 갸웃", -28f, 28f, -v[At.HD_R]) { v[At.HD_R] = -it }); panel.addView(slider("어깨 으쓱", -4f, 16f, v[At.SH_L]) { v[At.SH_L] = it; v[At.SH_R] = it })
                panel.addView(wide(chip("의자 없이", v[At.SEAT] < .5f) { change { it[At.SEAT] = 0f }; build() }, chip("의자 놓기", v[At.SEAT] >= .5f) { change { it[At.SEAT] = 1f }; build() }, chip("처음부터 다시", false) { change { Native.preset(0, p.who.ordinal, it) }; build() }), lp(MATCH, WRAP) { topMargin = dp(8); bottomMargin = dp(8) })
            }
        }
        val end = row { setPadding(dp(14), dp(8), dp(14), dp(14)) }; fun btn(t: String, main: Boolean, f: () -> Unit) = text(t, 15f, if (main) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; background = touchable(round(if (main) C.accent else C.cream, dp(16).toFloat()), dp(16).toFloat(), if (main) 0x33FFFFFF else C.fade(C.accent, 0x22)); setOnClickListener { f() } }
        end.addView(btn("그만두기", false) { leave() }, lp(0, dp(46), 1f)); end.addView(btn("저장", true) { askName() }, lp(0, dp(46), 1.5f) { leftMargin = dp(8) }); panel.addView(end, lp(MATCH, WRAP))
    }
    private fun near(c: FloatArray): Boolean { val i = hands[0]; return (0 until 5).all { Math.abs(v[arm(i, At.FINGER + it)] - c[it]) < .02f } }

    private fun mirror(a: FloatArray) {
        for (k in 0 until At.ARM) { val t = a[k]; a[k] = a[At.ARM + k]; a[At.ARM + k] = t }; for (i in 0..1) for (k in intArrayOf(1, 6, 22, 25)) a[arm(i, k)] = -a[arm(i, k)]   // x, 팔꿈치 방향, 손가락·손바닥 방향
        for (k in 0 until 6) { val t = a[At.FOOT + k]; a[At.FOOT + k] = a[At.FOOT + 6 + k]; a[At.FOOT + 6 + k] = t }; for (i in 0..1) for (k in intArrayOf(0, 3, 5)) a[At.FOOT + i * 6 + k] = -a[At.FOOT + i * 6 + k]
        for (k in intArrayOf(At.HIP_X, At.HIP_YAW, At.HIP_R, At.SP_YAW, At.SP_R, At.CH_YAW, At.CH_R, At.NK_YAW, At.NK_R, At.HD_YAW, At.HD_R, At.TURN, At.WINK)) a[k] = -a[k]
        val t = a[At.SH_L]; a[At.SH_L] = a[At.SH_R]; a[At.SH_R] = t
    }

    private fun askName() {
        val mine = Poses.mine(this); val old = mine.firstOrNull { it.id == from }; val s = Sheet(this, "포즈 이름"); val e = s.input("예: 책 읽는 척", old?.name ?: "내 포즈 ${mine.size + 1}"); e.selectAll()
        s.button("저장", true) { save(from, e.text.toString().trim().take(14).ifEmpty { "내 포즈" }) }; if (old != null) s.button("새 포즈로 저장", false) { save(0, e.text.toString().trim().take(14).let { n -> if (n == old.name || n.isEmpty()) "내 포즈 ${mine.size + 1}" else n }) }; s.show()
    }

    /** 정면으로 돌린 다음 사진을 찍어서 같이 저장 */
    private fun save(id: Int, name: String) {
        pad.edit = false; yaw = 0f; zoom = 1f; panX = 0f; panY = 0f; stage.cmd(Native.EDIT, 1f, 0f); view.rearrange(); val val_ = v.copyOf()
        h.postDelayed({
            if (isDestroyed) return@postDelayed
            stage.run { n -> val o = FloatArray(6); Native.poseBounds(n, o); h.post { p.poseBox = o.joinToString(","); p.pose = Poses.save(this, id, name, val_, picture(o)); Toast.makeText(this, "‘$name’을 저장했어요", Toast.LENGTH_SHORT).show(); strip = null; endEdit() } }
        }, 520)
    }
    /** 서 있는 포즈는 허리 위만, 앉은 포즈는 전체를 담음 */
    private fun picture(o: FloatArray): Bitmap? {
        val b = view.bitmap ?: return null; val s = spot() ?: return null; val m = s.ppm; val feet = b.height - s.y; val low = o[5] < 1.42f; val y0 = if (low) -.05f else minOf(.90f, o[2] - 1.0f); val y1 = o[2] + .04f; val tall = maxOf(y1 - y0, (o[0] + o[1]) * 1.05f / .75f, .9f); val cx = s.x + (o[1] - o[0]) / 2 * m
        val out = Bitmap.createBitmap(210, 280, Bitmap.Config.ARGB_8888); val k = 280f / (tall * m); val c = Canvas(out); c.translate(105f - cx * k, 280f - (feet - y0 * m) * k); c.scale(k, k); c.drawBitmap(b, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)); return out
    }

    private fun leave() { if (!changed) endEdit() else Sheet(this, "만들던 포즈를 버릴까요?", "저장하지 않은 모양은 사라져요.").button("계속 만들기", true) {}.button("버리고 나가기", false) { endEdit() }.show() }
    @Deprecated("만드는 중이면 먼저 물어봄") override fun onBackPressed() { if (edit) leave() else { FloatService.inst?.settingsChanged(); finish() } }

    override fun onResume() { super.onResume(); FloatService.appFront = true; if (stage.who != p.who) recreate() else stage.visible = true }
    override fun onPause() { stage.visible = false; FloatService.inst?.settingsChanged(); FloatService.appFront = false; super.onPause() }
    override fun onDestroy() { h.removeCallbacksAndMessages(null); stage.release(); super.onDestroy() }

    private companion object {
        /** 손가락 다섯 개를 굽힌 정도와 벌린 정도 (arms.h 와 같은 값) */
        val SHAPES = listOf(
            "자연스럽게" to floatArrayOf(.2f, .22f, .26f, .3f, .34f, 0f), "펴기" to floatArrayOf(.05f, .04f, .04f, .05f, .07f, .8f), "주먹" to floatArrayOf(.75f, .92f, .95f, .97f, .98f, 0f),
            "가리키기" to floatArrayOf(.75f, .02f, .95f, .97f, .98f, 0f), "브이" to floatArrayOf(.85f, .02f, .02f, .95f, .96f, 2.6f), "오므리기" to floatArrayOf(.10f, .16f, .18f, .20f, .22f, .4f), "따봉" to floatArrayOf(0f, .92f, .95f, .97f, .98f, 0f))
    }
}
