package com.bankai.claudechan

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var p: Prefs
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var page: LinearLayout
    private var wantFloat = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b); p = Prefs(this); full()
        val root = col { }; page = root
        val bar = row { setPadding(dp(8), dp(6), dp(16), dp(6)) }; bar.addView(icon(R.drawable.ic_back, C.ink, 12).apply { background = touchable(round(0, dp(23).toFloat()), dp(23).toFloat()); contentDescription = "뒤로"; setOnClickListener { finish() } }, lp(dp(46), dp(46))); bar.addView(text("설정", 20f, C.ink, true), lp(WRAP, WRAP) { leftMargin = dp(4) })
        list = col { setPadding(dp(16), 0, dp(16), dp(24)) }; scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false; addView(list) }
        root.addView(bar, lp(MATCH, WRAP)); root.addView(scroll, lp(MATCH, 0, 1f)); setContentView(root)
        root.setOnApplyWindowInsetsListener { _, i -> @Suppress("DEPRECATION") root.setPadding(0, i.systemWindowInsetTop, 0, 0); @Suppress("DEPRECATION") scroll.setPadding(0, 0, 0, i.systemWindowInsetBottom); i }
    }

    override fun onResume() {
        super.onResume(); if (wantFloat && Settings.canDrawOverlays(this)) { FloatService.start(this); if (wantEyes) list.postDelayed({ if (!isDestroyed) FloatService.inst?.askEyes(false) }, 1200) }; wantFloat = false; wantEyes = false
        if (wantUsage) { wantUsage = false; if (Front.allowed(this)) p.apptalk = true }; list.postDelayed({ if (!isDestroyed) build() }, 60); build()
        Sky.refresh(this) { if (!isDestroyed && it != null) build() }
    }

    private var card: LinearLayout? = null
    private fun group(t: String, f: () -> Unit) {
        list.addView(text(t, 13.5f, C.accent, true), lp(MATCH, WRAP) { topMargin = dp(if (list.childCount == 0) 8 else 24); leftMargin = dp(6); bottomMargin = dp(8) })
        card = col { background = round(C.paper, dp(20).toFloat()); setPadding(0, dp(4), 0, dp(4)) }; f(); list.addView(card, lp(MATCH, WRAP))
    }
    private fun line(t: String, sub: String?, end: View?, f: (() -> Unit)?): LinearLayout {
        val k = card!!; if (k.childCount > 0) k.addView(View(this).apply { setBackgroundColor(C.line) }, lp(MATCH, 1) { leftMargin = dp(18); rightMargin = dp(18) })
        val r = row { minimumHeight = dp(56); setPadding(dp(18), dp(11), dp(16), dp(11)); if (f != null) { background = touchable(round(0, 0f), 0f); setOnClickListener { f() } } }
        r.addView(col { addView(text(t, 15.5f)); if (!sub.isNullOrEmpty()) addView(text(sub, 13f, C.sub), lp(WRAP, WRAP) { topMargin = dp(3) }) }, lp(0, WRAP, 1f)); if (end != null) r.addView(end, lp(WRAP, WRAP) { leftMargin = dp(12) }); k.addView(r, lp(MATCH, WRAP)); return r
    }
    private fun nav(t: String, sub: String?, value: String = "", f: () -> Unit) = line(t, sub, row { if (value.isNotEmpty()) addView(text(value, 14f, C.sub), lp(WRAP, WRAP) { rightMargin = dp(4) }); addView(icon(R.drawable.ic_next, C.sub, 0), lp(dp(16), dp(16))) }, f)

    private fun toggle(t: String, sub: String?, v: Boolean, f: (Boolean) -> Unit) {
        val s = Toggle(this, v); lateinit var r: LinearLayout
        fun tell() { if (android.os.Build.VERSION.SDK_INT >= 30) r.stateDescription = if (s.on) "켜짐" else "꺼짐" }
        r = line(t, sub, s) { s.on = !s.on; tell(); f(s.on) }; tell()
    }
    private fun choice(t: String, sub: String?, names: List<String>, now: Int, f: (Int) -> Unit) {
        val box = row { background = round(C.cream, dp(13).toFloat()); setPadding(dp(3), dp(3), dp(3), dp(3)) }; val vs = ArrayList<TextView>()
        fun paint(k: Int) = vs.forEachIndexed { i, v -> v.isSelected = i == k; v.setTextColor(if (i == k) C.paper else C.sub); v.background = touchable(round(if (i == k) C.accent else 0, dp(11).toFloat()), dp(11).toFloat()) }
        names.forEachIndexed { i, n -> val v = text(n, 13.5f, C.sub, true).apply { gravity = Gravity.CENTER; setOnClickListener { paint(i); f(i) } }; vs.add(v); box.addView(v, lp(0, dp(36), 1f)) }; paint(now)
        val r = line(t, sub, null, null); r.orientation = LinearLayout.VERTICAL; r.gravity = Gravity.START; (r.getChildAt(0).layoutParams as LinearLayout.LayoutParams).apply { width = MATCH; height = WRAP; weight = 0f }; r.addView(box, lp(MATCH, WRAP) { topMargin = dp(10); bottomMargin = dp(3) })
    }

    private fun build() {
        val y = scroll.scrollY; val w = p.who; list.removeAllViews(); page.setBackgroundColor(C.cream)
        group("나와 있는 사람") { choice("누구를 부를까요", "톡 누르면 나오는 메뉴에서도 교대할 수 있어요. 말투와 기억, 여는 앱이 서로 달라요", Who.values().map { it.label }, w.ordinal) { k -> if (Who.of(k) != p.who) { p.who = Who.of(k); changed(); list.postDelayed({ if (!isDestroyed) build() }, 160) } } }
        group("대화") {
            nav("Gemini 키", if (p.key.isEmpty()) "넣으면 대화할 수 있어요 (무료)" else "연결할 준비가 됐어요", if (p.key.isEmpty()) "없음" else "있음") { KeySheet(this) { build() }.apply { setOnDismissListener { build() } }.show() }
            nav("나를 부르는 이름", null, p.nick.ifEmpty { "안 정함" }) { ask("나를 부르는 이름", "적은 그대로 불러요. 비워 두면 이름 없이 말해요.", "예: 반카이", p.nick) { p.nick = it; build() } }
            nav("대화 기록", "${w.label}과 나눈 최근 60마디까지 이 폰에만 남아요") { HistorySheet(this).show() }
        }
        group("화면에 띄우기") {
            toggle("다른 앱 위에 띄우기", "꾹 눌러 옮기고, 톡 누르면 메뉴가 나와요. 그때 화면 구석에 나오는 눈동자를 누르면 잠깐 숨어요", FloatService.running) { on -> if (!on) FloatService.stop(this) else if (!FloatService.start(this)) { wantFloat = true; build(); overlaySheet(this) } }
            val at = p.place(false); val sub = text(name(at.size), 14f, C.sub); val r = line("크기", null, sub, null); r.orientation = LinearLayout.VERTICAL
            r.removeAllViews(); r.addView(row { addView(text("크기", 15.5f), lp(0, WRAP, 1f)); addView(sub) }, lp(MATCH, WRAP)); r.addView(text("두 손가락으로 벌리거나 오므려도 돼요. 가로 화면의 자리와 크기는 따로 기억해요.", 13f, C.sub), lp(MATCH, WRAP) { topMargin = dp(3) })
            r.addView(SeekBar(this).apply { max = (FloatService.LARGEST - FloatService.SMALLEST) / 10; progress = (at.size - FloatService.SMALLEST) / 10; progressTintList = ColorStateList.valueOf(C.accent); thumbTintList = ColorStateList.valueOf(C.accent); contentDescription = "크기"; setPadding(dp(10), dp(12), dp(10), dp(8)); setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(s: SeekBar, v: Int, u: Boolean) { if (u) { val n = FloatService.SMALLEST + v * 10; val q = p.place(false); p.place(false, Prefs.Place(q.x, q.y, n)); sub.text = name(n); changed() } }; override fun onStartTrackingTouch(s: SeekBar) {}; override fun onStopTrackingTouch(s: SeekBar) {} }) }, lp(MATCH, WRAP))
            if (w == Who.GEM) toggle("Gemini 열 때 터널로 떨어지기", "화면을 밀치면 터널을 지나 Gemini가 나와요. 끄면 바로 열려요", p.swipe) { p.swipe = it } else toggle("Claude 열 때 뽀뽀", "화면까지 튀어나와서 한 번 하고 열어 줘요", p.kiss) { p.kiss = it }
            choice("먼저 말 걸기", "충전, 배터리 부족 같은 알림도 여기에 따라요", listOf("안 함", "가끔", "자주"), p.chatty) { p.chatty = it }
            toggle("가로 화면에서 숨기기", "켜 두지 않아도 가로 화면에서는 먼저 말을 걸지 않아요", p.hideLand) { p.hideLand = it; changed() }
            toggle("폰을 켜면 자동으로 띄우기", null, p.boot) { p.boot = it }
        }
        group("화면 보기") {
            choice("야한 장면이 나오면", "이 폰 안에서만 판별해요. 화면 그림은 저장하거나 보내지 않아요", listOf("그냥 두기", "얼굴만 붉힘", "가로막기"), p.guard) { setGuard(it) }
            if (p.guard > 0) {
                val on = FloatService.inst?.watch?.on == true; val hid = on && p.tucked
                nav(if (hid) "숨어 있어서 안 보는 중" else if (on) "화면을 같이 보는 중" else "지금은 눈을 감고 있어요", if (hid) "구석의 눈동자를 눌러 다시 부르면 이어서 지켜볼게요" else if (on) "야한 장면이 나오는지 지켜보고 있어요" else "화면을 잠그거나 폰을 껐다 켜면 다시 켜야 해요", if (on) "끄기" else "켜기") { if (on) { FloatService.inst?.closeEyes(false); build() } else openEyes() }
                choice("눈치", "사진은 둔하게면 노골적인 것만, 보통이면 수영복이나 속옷 차림까지, 예민하게면 살짝만 야해도 알아채요. 만화와 애니 그림은 노골적인 것 위주로 봐요", listOf("둔하게", "보통", "예민하게"), p.sense) { p.sense = it; changed() }
                if (p.guard == 2) nav("가로막기 미리 보기", if (w == Who.GEM) "차갑게 노려봐요. 노골적인 장면이면 볼도 붉어져요" else "질투하는 표정과 부끄러워하는 표정이 번갈아 나와요") { needFloat { FloatService.inst?.previewBlock() } }
                val known = FloatService.inst?.watch?.known ?: Known(this); if (known.size > 0) nav("오해라고 알려 준 그림들", "그림은 남기지 않고 특징만 숫자로 적어 뒀어요. 비슷한 그림은 막지 않아요", "지우기") { known.clear(); build() }
            }
            toggle("켠 앱을 알아보고 한마디", "앱 이름만 이 폰 안에서 읽어요. 은행처럼 모르는 앱에서는 조용히 있어요", p.apptalk && Front.allowed(this)) { on -> if (!on) p.apptalk = false else if (Front.allowed(this)) p.apptalk = true else { wantUsage = true; usageSheet(); build() } }
            line("화면 보여 주고 물어보기", "${w.label}을 톡 누르고 ‘화면 묻기’를 누르면, 그때 한 장만 찍어서 Gemini에게 물어봐요.", null, null)
        }
        group("배경화면") { nav("서는 자리와 뒤 사진", "움직이는 배경화면으로 세워 둬요") { startActivity(Intent(this, PlaceActivity::class.java)) } }
        group(w.label) {
            nav("포즈", "골라서 세워 두거나 직접 만들 수 있어요", (Poses.ready + Poses.mine(this)).firstOrNull { it.id == p.pose }?.name ?: "알아서") { startActivity(Intent(this, PoseActivity::class.java)) }
            if (w.barefoot) toggle("신발", null, p.shoes) { p.shoes = it; changed() }
            choice("움직임", "부드러울수록 배터리를 더 써요", listOf("절전", "보통", "부드럽게"), p.motion) { p.motion = it; changed() }
            toggle("만질 때 진동", null, p.vibrate) { p.vibrate = it }
        }
        group("날씨") {
            val w = Sky.last(this); choice("날씨 이야기", "위치는 약 1km 단위로 뭉뚱그려 Open-Meteo에만 보내요", listOf("끔", "현재 위치", "도시"), p.weather) { pickWeather(it) }
            if (p.weather != 0) nav(if (p.weather == 2) p.city.ifEmpty { "도시 정하기" } else "현재 위치", if (w != null) "지금 ${w.word}, ${Math.round(w.temp)}도" else if (p.hasSpot) "날씨를 불러오는 중이에요" else "아직 위치를 몰라요", if (p.weather == 2) "바꾸기" else "새로 고침") { pickWeather(p.weather) }
        }
        group("바로가기") { nav("메뉴에 넣을 앱", if (p.apps.isEmpty()) "자주 쓰는 앱을 메뉴에 둘 수 있어요" else p.apps.joinToString(", ") { Launch.name(this, it) }) { AppSheet(this) { build() }.show() }
            if (android.os.Build.VERSION.SDK_INT >= 33) nav("빠른 설정에 단추 넣기", "화면 위에서 내린 창에서 바로 띄우고 들여보내요") { getSystemService(android.app.StatusBarManager::class.java)?.requestAddTileService(android.content.ComponentName(this, FloatTile::class.java), "클로드짱", android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_stat), mainExecutor) {} }
            line("앱 아이콘에서 바로 열기", "앱 아이콘을 길게 누르면 Claude 열기, Gemini 열기, 띄우기, 말 걸기가 나와요", null, null)
        }
        group("알아 두기") {
            line("비공식 팬 앱", "Anthropic이나 Google이 만든 앱이 아니며, 대화는 구글 Gemini가 만들어요. 답이 틀릴 수 있으니 중요한 건 꼭 확인해 주세요.", null, null)
            line("도움받은 것들", "날씨 Open-Meteo.com (CC BY 4.0)\n아이콘 Phosphor Icons (MIT)\n발 모양 참고 MakeHuman (CC0)\n그림 읽기 stb_image (퍼블릭 도메인)\n야한 장면 판별 PE-Core-Tiny (Apache 2.0)", null) { Sheet(this, "도움받은 것들", assets.open("licenses.txt").bufferedReader().use { it.readText() }).button("닫기", true) {}.show() }
        }
        list.addView(text("클로드짱 ${packageManager.getPackageInfo(packageName, 0).versionName}", 12.5f, C.sub).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP) { topMargin = dp(22) }); scroll.post { scroll.scrollTo(0, y) }
    }

    private fun name(v: Int) = when { v < 150 -> "아주 작게"; v < 210 -> "작게"; v < 290 -> "보통"; v < 380 -> "크게"; else -> "아주 크게" }
    private fun changed() { FloatService.inst?.settingsChanged() }

    // ───────── 화면 보기 ─────────
    private var wantUsage = false; private var wantEyes = false
    private fun needFloat(f: () -> Unit) { if (FloatService.running) f() else if (FloatService.start(this)) list.postDelayed({ if (!isDestroyed) { build(); f() } }, 900) else { wantFloat = true; overlaySheet(this) } }
    private fun openEyes() { if (!Settings.canDrawOverlays(this)) wantEyes = true; needFloat { FloatService.inst?.askEyes(false) } }
    private fun setGuard(k: Int) {
        if (k == 0) { p.guard = 0; changed(); if (FloatService.inst?.watch?.on == true) FloatService.inst?.closeEyes(false); build(); return }
        if (FloatService.inst?.watch?.on == true) { p.guard = k; changed(); build(); return }
        val old = p.guard; var yes = false
        Sheet(this, "화면을 같이 볼게요", "야한 장면이 나오는지 ${p.who.label}이 옆에서 지켜봐요.\n\n· 판별은 이 폰 안에서만 해요. 화면 그림은 저장하지도, 보내지도 않아요.\n· 다음에 나오는 안드로이드의 화면 공유 창에서 허락해 주세요. 보는 동안 위쪽에 공유 표시가 떠 있고, 안드로이드 15부터는 알림 내용이 가려질 수 있어요.\n· 화면을 잠그면 꺼질 수 있어요. 그땐 ${p.who.label}을 눌러 다시 켜면 돼요.\n· 시크릿 탭처럼 캡처를 막은 화면은 까맣게만 보여서 못 막아요.\n· 가끔 아무것도 아닌 걸 야하다고 착각할 수 있어요. 그땐 ‘야한 거 아니야’를 누르면 그 그림은 기억해 둬요.")
            .button("켜기", true) { yes = true; p.guard = k; changed(); build(); openEyes() }.button("나중에", false) {}.apply { setOnDismissListener { if (!yes) { p.guard = old; build() } } }.show()
    }
    private fun usageSheet() = Sheet(this, "‘사용 정보 접근’을 켜 주세요", "지금 앞에 떠 있는 앱이 무엇인지 이름만 알아보는 데 써요. 이 폰 안에서만 읽고 어디에도 보내지 않아요.\n\n다음 화면에서 클로드짱을 찾아 스위치를 켜고 돌아와 주세요.\n\n스위치가 회색이면 ‘앱 정보 열기’ → 오른쪽 위 ⋮ → ‘제한된 설정 허용’을 먼저 눌러 주세요.")
        .button("허용하러 가기", true) { try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, android.net.Uri.parse("package:$packageName"))) } catch (e: Exception) { try { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (e2: Exception) { Toast.makeText(this, "이 폰에는 그 설정 화면이 없어요", Toast.LENGTH_LONG).show() } } }
        .button("앱 정보 열기", false, false) { appInfo(this) }.show()

    private fun ask(t: String, d: String, hint: String, v: String, done: (String) -> Unit) { val s = Sheet(this, t, d); val e = s.input(hint, v); s.button("저장", true) { done(e.text.toString()) }; s.show(); e.requestFocus() }

    private fun pickWeather(k: Int) {
        when (k) {
            0 -> { p.weather = 0; Sky.forget(); build() }
            1 -> if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 5) else locate()
            2 -> ask("어느 도시인가요?", "날씨를 알려 줄 곳이에요.", "예: 서울", if (p.weather == 2) p.city else "") { n -> if (n.isNotBlank()) Sky.find(this, n) { r -> if (r == null) Toast.makeText(this, "‘$n’을 찾지 못했어요", Toast.LENGTH_SHORT).show() else { p.weather = 2; Sky.refresh(this, true) { if (!isDestroyed) build() } }; if (!isDestroyed) build() } else build() }
        }
    }
    private fun locate() { p.weather = 1; build(); Sky.locate(this) { ok -> if (!ok) Toast.makeText(this, "위치를 알아내지 못했어요. 도시로 정해 주세요", Toast.LENGTH_LONG).show(); Sky.forget(); Sky.refresh(this, true) { if (!isDestroyed) build() } } }
    override fun onRequestPermissionsResult(r: Int, n: Array<String>, g: IntArray) { if (r == 5) { if (g.firstOrNull() == PackageManager.PERMISSION_GRANTED) locate() else { Toast.makeText(this, "위치 권한이 없어서 도시로 정해야 해요", Toast.LENGTH_SHORT).show(); build() } } }
}
