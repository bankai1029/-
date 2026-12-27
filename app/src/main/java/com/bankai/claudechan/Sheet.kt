package com.bankai.claudechan

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 아래에서 올라오는 안내 창 */
open class Sheet(c: Context, title: String, body: String? = null, scroll: Boolean = true) : Dialog(c, R.style.SheetTheme) {
    val box: LinearLayout = c.col { setPadding(dp(24), dp(24), dp(24), dp(18)); background = round(C.paper, dp(28).toFloat()) }

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        box.addView(c.text(title, 19f, C.ink, true), lp(MATCH, WRAP))
        if (body != null) box.addView(c.text(body, 14.5f, C.sub), lp(MATCH, WRAP) { topMargin = c.dp(10) })
        val lim = (c.resources.displayMetrics.heightPixels * .84f).toInt()
        val v: View = if (!scroll) box else object : ScrollView(c) { override fun onMeasure(w: Int, h: Int) = super.onMeasure(w, MeasureSpec.makeMeasureSpec(minOf(lim, if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED) lim else MeasureSpec.getSize(h)), MeasureSpec.AT_MOST)) }.apply { isVerticalScrollBarEnabled = false; addView(box, ViewGroup.LayoutParams(MATCH, WRAP)) }
        setContentView(v, ViewGroup.LayoutParams(MATCH, WRAP))
        window?.apply { setGravity(Gravity.BOTTOM); setLayout(MATCH, WRAP); setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); val m = c.dp(12); decorView.setPadding(m, m, m, m) }
    }

    fun button(t: String, main: Boolean, close: Boolean = true, f: () -> Unit): Sheet { add(t, main, close, f); return this }
    fun add(t: String, main: Boolean, close: Boolean = true, f: () -> Unit): TextView {
        val c = context; val r = c.dp(16).toFloat(); val b = c.text(t, 15.5f, if (main) C.paper else C.ink, true).apply { gravity = Gravity.CENTER; background = touchable(round(if (main) C.accent else C.cream, r), r, if (main) 0x33FFFFFF else C.fade(C.accent, 0x22)); setOnClickListener { if (close) dismiss(); f() } }
        box.addView(b, lp(MATCH, c.dp(50)) { topMargin = c.dp(if (main) 18 else 8) }); return b
    }
    fun input(hint: String, value: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val c = context; val e = c.field(hint).apply { inputType = type; typeface = android.graphics.Typeface.DEFAULT; imeOptions = EditorInfo.IME_ACTION_DONE; maxLines = 1; setText(value); setSelection(text.length); background = round(C.cream, dp(14).toFloat(), C.line, dp(1)); setPadding(dp(16), dp(13), dp(16), dp(13)) }
        box.addView(e, lp(MATCH, WRAP) { topMargin = c.dp(16) }); return e
    }
    fun note(t: String): TextView { val v = context.text(t, 13f, C.sub); box.addView(v, lp(MATCH, WRAP) { topMargin = context.dp(12) }); return v }
}

/** Gemini 키 넣는 창 */
class KeySheet(a: Activity, done: () -> Unit) : Sheet(a, "Gemini 키 넣기", "대화는 구글 Gemini의 무료 등급으로 해요. 결제 정보는 필요 없어요.\n\n1. 아래 버튼으로 구글 AI Studio를 열고 로그인\n2. ‘API 키 만들기’를 누르고 나온 키를 복사\n3. 돌아와서 아래에 붙여넣기") {
    init {
        val p = Prefs(a); val main = Handler(Looper.getMainLooper())
        button("키 받으러 가기", false, false) { Launch.web(a, "https://aistudio.google.com/apikey") }
        val e = input("여기에 키 붙여넣기", p.key, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        val n = note("키는 이 폰에만 저장돼요. 무료 등급에서는 보낸 대화와 화면 그림이 구글의 서비스 개선에 쓰일 수 있으니, 민감한 내용은 피해 주세요.")
        lateinit var ok: TextView; var busy = false
        fun label() { ok.text = if (busy) "확인하는 중…" else if (e.text.isBlank()) "복사한 키 붙여넣기" else "확인하고 저장" }
        ok = add("", true, false) {
            if (e.text.isBlank()) { val c = a.getSystemService(android.content.ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(a)?.toString()?.trim(); if (c.isNullOrEmpty()) android.widget.Toast.makeText(a, "복사해 둔 게 없어요", android.widget.Toast.LENGTH_SHORT).show() else { e.setText(c.take(200)); e.setSelection(e.text.length) }; return@add }
            val k = e.text.filterNot { it.isWhitespace() }.toString(); if (busy) return@add
            val old = p.key; busy = true; label(); p.key = k
            Thread {
                var err: Throwable? = null; try { Talk(a).check() } catch (x: Throwable) { err = x }
                main.post {
                    busy = false; label()
                    // 키 자체가 틀린 게 아니라 인터넷이나 한도 문제면 저장은 해 둠
                    val x = err; val bad = x is TalkError && (x.code in 400..404)
                    if (x == null || !bad) { if (x != null) android.widget.Toast.makeText(a, "저장은 했지만 지금은 확인하지 못했어요 (인터넷이나 사용량 한도)", android.widget.Toast.LENGTH_LONG).show(); if (isShowing) dismiss(); done() }
                    else { p.key = old; n.setTextColor(C.accent); n.text = "이 키로는 연결되지 않았어요. 앞뒤가 잘리지 않았는지 확인하고 다시 붙여넣어 주세요.\n(구글의 답: ${(x?.message ?: "").take(140)})" }
                }
            }.start()
        }
        label(); e.addTextChangedListener(object : android.text.TextWatcher { override fun beforeTextChanged(s: CharSequence?, x: Int, y: Int, z: Int) {}; override fun onTextChanged(s: CharSequence?, x: Int, y: Int, z: Int) {}; override fun afterTextChanged(s: android.text.Editable?) = label() })
        if (p.key.isNotEmpty()) button("키 지우기", false) { p.key = ""; android.widget.Toast.makeText(a, "키를 지웠어요", android.widget.Toast.LENGTH_SHORT).show() }
    }
}

/** 지난 대화 */
class HistorySheet(a: Activity) : Sheet(a, "대화 기록") {
    init {
        val t = Talk(a); val l = t.history(); val day = SimpleDateFormat("M월 d일", Locale.KOREAN); var last = ""
        if (l.isEmpty()) note("아직 나눈 대화가 없어요.")
        for (s in l) {
            val d = day.format(Date(s.at)); if (d != last) { last = d; box.addView(a.text(d, 12.5f, C.sub).apply { gravity = Gravity.CENTER }, lp(MATCH, WRAP) { topMargin = a.dp(18) }) }
            box.addView(a.text(s.text, 14.5f, if (s.me) C.paper else C.ink).apply { background = round(if (s.me) C.accent else C.cream, dp(16).toFloat()); setPadding(dp(14), dp(10), dp(14), dp(10)); setTextIsSelectable(true) }, lp(WRAP, WRAP) { topMargin = a.dp(8); gravity = if (s.me) Gravity.END else Gravity.START; if (s.me) leftMargin = a.dp(44) else rightMargin = a.dp(44) })
        }
        if (l.isNotEmpty()) button("기록 지우기", false) { t.clear() }
        button("닫기", true) {}
        setOnShowListener { (box.parent as? ScrollView)?.let { it.post { it.fullScroll(View.FOCUS_DOWN) } } }
    }
}

/** 바로가기에 넣을 앱 고르기 (네 개까지) */
class AppSheet(a: Activity, done: () -> Unit) : Sheet(a, "바로가기에 넣을 앱", "네 개까지 고를 수 있어요.", false) {
    init {
        val p = Prefs(a); val on = LinkedHashSet(p.apps); val main = Handler(Looper.getMainLooper()); var items: List<Pair<String, String>> = emptyList(); val icons = HashMap<String, android.graphics.drawable.Drawable?>()
        val ad = object : BaseAdapter() {
            override fun getCount() = items.size; override fun getItem(i: Int) = items[i]; override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, v: View?, g: ViewGroup): View {
                val r = (v as? LinearLayout) ?: a.row { setPadding(0, dp(9), 0, dp(9)); addView(ImageView(a), lp(dp(36), dp(36))); addView(a.text("", 15f), lp(0, WRAP, 1f) { leftMargin = dp(14) }); addView(a.text("", 13f, C.accent, true), lp(WRAP, WRAP)) }
                val (k, n) = items[i]; (r.getChildAt(0) as ImageView).setImageDrawable(icons.getOrPut(k) { Launch.icon(a, k) }); (r.getChildAt(1) as TextView).text = n; (r.getChildAt(2) as TextView).text = if (k in on) "넣음" else ""; return r
            }
        }
        val l = ListView(a).apply { adapter = ad; divider = null; isVerticalScrollBarEnabled = false; setOnItemClickListener { _, _, i, _ -> val k = items[i].first; if (k in on) on.remove(k) else if (on.size < 4) on.add(k) else android.widget.Toast.makeText(a, "네 개까지만 넣을 수 있어요", android.widget.Toast.LENGTH_SHORT).show(); ad.notifyDataSetChanged() } }
        box.addView(l, lp(MATCH, (a.resources.displayMetrics.heightPixels * .5f).toInt()) { topMargin = a.dp(12) })
        button("완료", true) { p.apps = on.toList(); done() }
        Thread { val x = Launch.all(a); main.post { items = x.sortedBy { if (it.first in on) 0 else 1 }; ad.notifyDataSetChanged() } }.start()
    }
}

/** 다른 앱 위에 표시 허용 안내 */
fun overlaySheet(a: Activity) = Sheet(a, "‘다른 앱 위에 표시’를 켜 주세요", "다음 화면 목록에서 클로드짱을 찾아 스위치를 켜고 돌아오면 바로 나와요.\n\n스위치가 회색이거나 ‘제한된 설정’이라고 나오면\n1. ‘앱 정보 열기’를 누르고\n2. 오른쪽 위 ⋮ → ‘제한된 설정 허용’\n3. 돌아와서 스위치를 다시 켜 주세요.")
    .button("허용하러 가기", true) { try { a.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + a.packageName))) } catch (e: Exception) { appInfo(a) } }
    .button("앱 정보 열기", false, false) { appInfo(a) }.show()

fun appInfo(a: Activity) = a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.packageName)))
