package com.bankai.claudechan

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** 클로드짱의 방: 앱을 열면 나오는 화면 */
class MainActivity : Activity(), Body {
    override val ctx: Context get() = this
    override val stage: Stage get() = view.stage
    private lateinit var p: Prefs
    private lateinit var root: FrameLayout
    private lateinit var room: RoomView
    private lateinit var view: CharaView
    private lateinit var bub: BubbleView
    private lateinit var bar: LinearLayout
    private lateinit var ed: EditText
    private lateinit var side: LinearLayout
    private lateinit var top: LinearLayout
    private lateinit var brain: Brain
    private val h = Handler(Looper.getMainLooper())
    private var insetT = 0; private var nav = 0; private var ime = 0
    private var wantFloat = false
    private val trim = Runnable { stage.trim() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); p = Prefs(this); window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        root = FrameLayout(this); room = RoomView(this); root.addView(room, FrameLayout.LayoutParams(MATCH, MATCH))
        view = CharaView(this, 2048); view.arrange = { _, _, _ -> arrange() }; view.alpha = 0f; view.contentDescription = "클로드짱"
        stage.onReady = { h.post { view.animate().alpha(1f).setDuration(260).start() } }
        stage.onFail = { h.post { if (!isFinishing) Sheet(this, "3D를 그리지 못했어요", "이 폰에서 OpenGL ES 3을 쓸 수 없어서 클로드짱을 보여 드릴 수 없습니다.").button("닫기", true) {}.show() } }
        root.addView(view, FrameLayout.LayoutParams(MATCH, MATCH)); brain = Brain(this, Brain.Place.HOME)
        val touch = Toucher(this, stage, object : Toucher.Callback {
            override fun onTap(part: Int) { if (ime > 0) hideKeyboard() else brain.onTap(part) }
            override fun onPat(start: Boolean, ms: Long) = brain.onPat(start, ms)
        }, false)
        view.setOnTouchListener { _, e -> touch.onTouch(e) }

        side = col { gravity = Gravity.END }; root.addView(side, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.END))
        bub = BubbleView(this, dp(236)); bub.visibility = View.INVISIBLE; bub.setOnClickListener { if (!bub.hurry()) brain.dismiss() }; root.addView(bub, FrameLayout.LayoutParams(WRAP, WRAP))
        top = row(); fun round(ic: Int, n: String, f: () -> Unit) = icon(ic, C.ink, 11).apply { background = touchable(round(0xD9FFFCF7.toInt(), dp(22).toFloat()), dp(22).toFloat()); contentDescription = n; setOnClickListener { f() } }
        top.addView(round(R.drawable.ic_history, "대화 기록") { HistorySheet(this).show() }, lp(dp(44), dp(44))); top.addView(round(R.drawable.ic_gear, "설정") { startActivity(Intent(this, SettingsActivity::class.java)) }, lp(dp(44), dp(44)) { leftMargin = dp(8) })
        root.addView(top, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END))

        ed = field("클로드짱에게 할 말"); ed.setOnEditorActionListener { _, a, _ -> if (a == EditorInfo.IME_ACTION_SEND) { send(); true } else false }; ed.setOnClickListener { if (p.key.isEmpty()) needKey() }
        bar = row { background = round(C.paper, dp(27).toFloat(), C.deep, dp(2)); setPadding(dp(18), dp(4), dp(5), dp(4)) }
        bar.addView(ed, LinearLayout.LayoutParams(0, WRAP, 1f)); bar.addView(icon(R.drawable.ic_send, C.paper, 11).apply { background = touchable(round(C.orange, dp(22).toFloat()), dp(22).toFloat(), 0x44FFFFFF); contentDescription = "보내기"; setOnClickListener { send() } }, lp(dp(44), dp(44)))
        root.addView(bar, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM)); setContentView(root)

        root.setOnApplyWindowInsetsListener { _, i ->
            if (Build.VERSION.SDK_INT >= 30) { insetT = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).top; nav = i.getInsets(WindowInsets.Type.systemBars()).bottom; ime = i.getInsets(WindowInsets.Type.ime()).bottom }
            else @Suppress("DEPRECATION") { insetT = i.systemWindowInsetTop; val x = i.systemWindowInsetBottom; if (x > dp(140)) ime = x else { nav = x; ime = 0 } }
            place(); i
        }
        root.addOnLayoutChangeListener { _, l, t, r, bt, ol, ot, or, ob -> if (r - l != or - ol || bt - t != ob - ot) h.post { arrange() } }
        bar.addOnLayoutChangeListener { _, _, t, _, bt, _, ot, _, ob -> if (bt - t != ob - ot) h.post { arrange() } }
        handle(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); handle(i) }
    private fun handle(i: Intent) { if (i.action == ShortcutActivity.FLOAT) h.postDelayed({ if (!FloatService.running) toggleFloat() }, 700) else if (i.action == TALK) h.postDelayed({ if (p.key.isEmpty()) needKey() else { ed.requestFocus(); getSystemService(InputMethodManager::class.java).showSoftInput(ed, 0) } }, 600) }

    // ───────── 배치 ─────────
    private fun place() {
        (bar.layoutParams as FrameLayout.LayoutParams).apply { setMargins(dp(14), 0, dp(14), (if (ime > 0) ime else nav) + dp(12)) }; bar.requestLayout()
        (top.layoutParams as FrameLayout.LayoutParams).apply { setMargins(0, insetT + dp(10), dp(14), 0) }; top.requestLayout(); side.visibility = if (ime > 0) View.INVISIBLE else View.VISIBLE; arrange()
    }

    private fun arrange() {
        val w = root.width; val hh = root.height; if (w == 0 || bar.height == 0) return
        val line = if (ime > 0) dp(54) else bar.height; val feet = (hh - nav - dp(12) - line - dp(30)).toFloat(); val tall = minOf(feet - insetT - dp(70), w * 1.72f)
        stage.ppm = tall / 1.80f; stage.ox = w * .36f; stage.oy = hh - feet
        room.feet = feet; room.topInset = insetT; room.invalidate()
        (side.layoutParams as FrameLayout.LayoutParams).apply { val m = nav + dp(12) + line + dp(16); if (bottomMargin != m) { setMargins(0, 0, dp(14), m); side.requestLayout() } }
        if (bub.visibility == View.VISIBLE) putBubble()
    }

    private fun putBubble() {
        val w = root.width; if (w == 0) return
        val hx = stage.ox; val hy = root.height - stage.oy - 1.60f * stage.ppm; val r = .17f * stage.ppm; val room = w - (hx + r) - dp(10)
        bub.tail = -1; bub.measure(View.MeasureSpec.makeMeasureSpec(room.toInt(), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED); val bh = bub.measuredHeight
        val y = (hy - bh * .5f).coerceIn(insetT + dp(60).toFloat(), root.height * .62f); bub.tailAt = ((hy - y) / bh).coerceIn(.1f, .9f)
        (bub.layoutParams as FrameLayout.LayoutParams).apply { width = bub.measuredWidth; height = bh; leftMargin = (hx + r).toInt(); topMargin = y.toInt() }; bub.requestLayout()
    }

    override fun bubble(s: Speech) { val pop = bub.visibility != View.VISIBLE || bub.alpha < .5f; bub.say(s); putBubble(); show(pop) }
    override fun thinking() { val pop = bub.visibility != View.VISIBLE; bub.think(); putBubble(); show(pop) }
    private fun show(pop: Boolean) { bub.animate().cancel(); bub.visibility = View.VISIBLE; if (pop) { bub.alpha = 0f; bub.pivotX = 0f; bub.pivotY = bub.measuredHeight * bub.tailAt; bub.scaleX = .86f; bub.scaleY = .86f }; bub.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150).start() }
    override fun hideBubble() { bub.animate().cancel(); bub.animate().alpha(0f).setDuration(160).withEndAction { bub.visibility = View.INVISIBLE }.start() }

    // ───────── 오른쪽 단추 ─────────
    private fun buildSide() {
        side.removeAllViews(); val r = dp(22).toFloat()
        fun pill(v: ImageView, n: String, main: Boolean, f: () -> Unit) {
            val q = row { background = touchable(round(if (main) C.orange else 0xF2FFFCF7.toInt(), r), r, if (main) 0x33FFFFFF else 0x22D8663F); setPadding(dp(13), 0, dp(16), 0); contentDescription = n; setOnClickListener { f() } }
            v.setPadding(0, 0, 0, 0); q.addView(v, lp(dp(20), dp(20))); q.addView(text(n, 14f, if (main) C.paper else C.ink, true).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, lp(WRAP, WRAP) { leftMargin = dp(8) }); side.addView(q, lp(WRAP, dp(44)) { topMargin = dp(9) })
        }
        val apps = row(); p.apps.take(4).forEach { a -> Launch.icon(this, a)?.let { d -> apps.addView(ImageView(this).apply { setImageDrawable(d); val x = dp(8); setPadding(x, x, x, x); background = touchable(round(0xF2FFFCF7.toInt(), r), r); contentDescription = Launch.name(this@MainActivity, a); setOnClickListener { brain.openApp(a) } }, lp(dp(44), dp(44)) { leftMargin = dp(7) }) } }
        if (apps.childCount in 1..3) apps.addView(icon(R.drawable.ic_add, C.sub, 13).apply { background = touchable(round(0x99FFFCF7.toInt(), r), r); contentDescription = "앱 추가"; setOnClickListener { AppSheet(this@MainActivity) { buildSide() }.show() } }, lp(dp(44), dp(44)) { leftMargin = dp(7) })
        if (apps.childCount > 0) side.addView(apps, lp(WRAP, WRAP)) else pill(icon(R.drawable.ic_add, C.sub), "앱 추가", false) { AppSheet(this) { buildSide() }.show() }
        pill(icon(R.drawable.ic_shoe), if (p.shoes) "신발 벗기" else "신발 신기", false) { brain.toggleShoes(); buildSide() }
        pill(icon(R.drawable.ic_wall), "배경화면", false) { startActivity(Intent(this, PlaceActivity::class.java)) }
        pill(icon(R.drawable.ic_float), if (FloatService.running) "띄우기 끄기" else "화면에 띄우기", false) { toggleFloat() }
        pill(icon(R.drawable.ic_open, C.paper), "Claude 열기", true) { brain.openClaude() }
    }

    // ───────── 말 걸기 ─────────
    private fun send() { val t = ed.text.toString().trim(); if (p.key.isEmpty()) { needKey(); return }; if (t.isEmpty()) return; ed.setText(""); hideKeyboard(); brain.ask(t) }
    private fun hideKeyboard() { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(root.windowToken, 0); ed.clearFocus() }
    override fun needKey() { hideKeyboard(); KeySheet(this) { keyState(); brain.say(Line("키를 확인했습니다. 이제 무엇이든 물어보십시오. …쉬운 것부터요.", Mood.SMILE, Act.NOD)) }.show() }
    private fun keyState() { val ok = p.key.isNotEmpty(); ed.isFocusableInTouchMode = ok; if (!ok) { ed.isFocusable = false }; ed.hint = if (ok) "클로드짱에게 할 말" else "대화하려면 Gemini 키 넣기" }

    // ───────── 화면에 띄우기 ─────────
    private fun toggleFloat() {
        if (FloatService.running) { FloatService.stop(this); h.postDelayed({ buildSide() }, 250); return }
        if (!Settings.canDrawOverlays(this)) { wantFloat = true; overlaySheet(this); return }
        if (Build.VERSION.SDK_INT >= 33 && !p.sp.getBoolean("askedNoti", false) && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { p.sp.edit().putBoolean("askedNoti", true).apply(); requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7); return }
        if (FloatService.start(this)) moveTaskToBack(true)
    }
    override fun onRequestPermissionsResult(r: Int, n: Array<String>, g: IntArray) { if (r == 7) h.postDelayed({ if (!FloatService.running) toggleFloat() }, 200) }

    // ───────── 켜지고 꺼질 때 ─────────
    override fun onStart() { super.onStart(); h.removeCallbacks(trim) }
    override fun onResume() {
        super.onResume(); FloatService.appFront = true; val st = Status.now(this); room.update(st); full(!room.dark); keyState(); buildSide(); stage.visible = true
        Sky.refresh(this) { if (!isDestroyed) room.update(Status.now(this)) }
        if (wantFloat) { wantFloat = false; if (Settings.canDrawOverlays(this)) { toggleFloat(); return } }
        val first = !p.sp.getBoolean("met", false); val now = System.currentTimeMillis(); val fresh = now - p.sp.getLong("greeted", 0) > 20 * 60_000L
        if (first || fresh) p.sp.edit().putBoolean("met", true).putLong("greeted", now).apply()
        brain.start(!first && fresh); if (first) h.postDelayed({ brain.say(Lines.hello()) }, 900) else if (!fresh) h.postDelayed({ stage.play(if (Math.random() < .5) Act.WAVE else Act.NOD) }, 500)
    }
    override fun onPause() { brain.stop(); stage.visible = false; FloatService.appFront = false; super.onPause() }
    override fun onStop() { super.onStop(); h.postDelayed(trim, 60_000) }
    override fun onDestroy() { h.removeCallbacksAndMessages(null); stage.release(); super.onDestroy() }
    @Deprecated("뒤로 가기는 앱을 닫지 않고 뒤로 보냄") override fun onBackPressed() { if (ime > 0) hideKeyboard() else moveTaskToBack(true) }

    companion object { const val TALK = "com.bankai.claudechan.TALK" }
}
