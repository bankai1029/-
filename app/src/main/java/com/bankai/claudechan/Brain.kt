package com.bankai.claudechan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import kotlin.random.Random

/** 클로드짱이 서 있는 곳(앱 화면, 둥둥 창, 배경화면)이 해 줘야 하는 일 */
interface Body {
    val ctx: Context
    val stage: Stage
    fun bubble(s: Speech)
    fun thinking()
    fun hideBubble()
    fun leaveFor(open: () -> Unit) = open()
    fun needKey() {}
}

/** 언제 무엇을 하고 무슨 말을 할지 정하는 곳. 전부 메인 스레드에서 돈다. */
class Brain(private val b: Body, private val place: Place) : Toucher.Callback {
    enum class Place { HOME, FLOAT, WALL }

    val p = Prefs(b.ctx)
    private val talk = Talk(b.ctx)
    private val h = Handler(Looper.getMainLooper())
    private val mail = Handler(Looper.getMainLooper()) // 대화 답을 받는 곳. 쉬는 동안에도 비우지 않음
    private var on = false
    private var touched = SystemClock.elapsedRealtime()
    private var nextAct = 0L
    private var nextTalk = 0L
    private var quietUntil = 0L
    private var asleep = false
    private var asking = false
    private var lastBattery = -1
    private var lastPlug = false
    private var toldLow = 0
    private var toldHot = 0L
    private var toldFull = false
    private val now get() = SystemClock.elapsedRealtime()

    private val hide = Runnable { b.hideBubble() }
    private val tick = object : Runnable { override fun run() { if (!on) return; think(); h.postDelayed(this, 1000) } }

    private val events = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BATTERY_CHANGED) battery(i) else applyMotion() }
    }

    // ───────── 켜고 끄기 ─────────
    fun start(greet: Boolean) {
        if (on) return
        on = true; touched = now; nextAct = now + 9000; applyLook()
        // 화면을 껐다 켤 때마다 처음부터 다시 재면 영영 말을 못 거니, 때가 지났으면 켜고 나서 곧 말함
        if (nextTalk == 0L || place == Place.HOME) planTalk() else nextTalk = maxOf(nextTalk, now + Random.nextLong(5000, 14_000))
        applyMotion()
        val f = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
        if (android.os.Build.VERSION.SDK_INT >= 33) b.ctx.registerReceiver(events, f, Context.RECEIVER_NOT_EXPORTED) else b.ctx.registerReceiver(events, f)
        Sky.refresh(b.ctx)
        if (greet) h.postDelayed({ greet() }, 700)
        h.removeCallbacks(tick); h.postDelayed(tick, 1000)
    }

    fun greet() { if (!on || asking) return; if (asleep) doze(false); planTalk(); say(Lines.greet(Status.now(b.ctx).hour, p.nick)) }

    fun stop() {
        if (!on) return
        on = false; h.removeCallbacksAndMessages(null); b.hideBubble(); b.stage.cmd(Native.HUSH)
        try { b.ctx.unregisterReceiver(events) } catch (_: Exception) {}
    }

    /** 신발, 시간대에 따른 빛깔, 지친 정도 */
    fun applyLook() {
        val s = Status.now(b.ctx); b.stage.cmd(Native.SHOES, if (p.shoes) 1f else 0f)
        when (s.hour) { in 7..16 -> b.stage.cmd(Native.TINT, 1f, 1f, 1f); 17, 18, 6 -> b.stage.cmd(Native.TINT, 1f, .97f, .93f); in 19..22 -> b.stage.cmd(Native.TINT, .965f, .95f, .955f); else -> b.stage.cmd(Native.TINT, .90f, .90f, .95f) }
        b.stage.cmd(Native.ENERGY, if (!s.charging && s.battery <= 15) .35f else 1f)
    }

    fun applyMotion() {
        val save = b.ctx.getSystemService(PowerManager::class.java).isPowerSaveMode; val (f, c) = if (save) 24 to 12 else p.fps()
        b.stage.fps = f; b.stage.calmFps = if (asleep) 10 else c
    }

    // ───────── 말하기 ─────────
    fun say(l: Line, hold: Long = 0) {
        if (!on) return
        h.removeCallbacks(hide)
        if (l.act != Act.NONE) b.stage.play(l.act)
        if (l.text.isEmpty()) return
        val s = Speech(l.text); b.bubble(s)
        b.stage.run { Native.speak(it, s.vowels, Speech.UNIT / 1000f) }
        if (l.mood != Mood.CALM) b.stage.mood(l.mood, if (l.mood == Mood.SMILE) .42f else if (l.mood == Mood.SHY) .5f else .85f, s.ms / 1000f + 1.4f) else b.stage.mood(Mood.CALM, 0f, 0f)
        val stay = maxOf(s.stay, hold); quietUntil = now + stay; h.postDelayed(hide, stay); nextAct = maxOf(nextAct, now + stay + 3000)
    }

    fun dismiss() { h.removeCallbacks(hide); b.hideBubble(); quietUntil = now }

    /** Gemini 와 대화 */
    fun ask(text: String) {
        val t = text.trim(); if (t.isEmpty() || asking) return
        poke(); if (p.key.isEmpty()) { say(Lines.noKey()); b.needKey(); return }
        asking = true; h.removeCallbacks(hide); b.thinking(); b.stage.cmd(Native.HUSH); b.stage.play(Act.THINK); quietUntil = now + 60_000
        val again = object : Runnable { override fun run() { if (asking) { b.stage.play(Act.THINK); h.postDelayed(this, 3300) } } }; h.postDelayed(again, 3300)
        Thread {
            var r: Reply? = null; var e: Throwable? = null
            try { r = talk.ask(t) } catch (x: Throwable) { e = x }
            mail.post {
                asking = false; h.removeCallbacks(again); if (!on) return@post
                if (r == null) { say(Lines.error(e!!)); return@post }
                if (r.line.act == Act.NONE) b.stage.play(Act.NONE) // 생각하던 자세를 풀고 말함
                say(r.line)
                when (r.todo) {
                    "open_claude" -> h.postDelayed({ if (on) goClaude() }, (Speech(r.line.text).ms).coerceAtMost(3500))
                    "shoes_off" -> setShoes(false, false); "shoes_on" -> setShoes(true, false); "sleep" -> h.postDelayed({ if (on) doze(true) }, Speech(r.line.text).stay)
                }
            }
        }.start()
    }

    // ───────── 바로가기와 옷 ─────────
    fun openClaude() {
        poke()
        if (Launch.hasClaude(b.ctx)) say(Lines.openClaude()) else say(Lines.noClaude())
        h.postDelayed({ if (on) goClaude() }, 1500)
    }
    private fun goClaude() = b.leaveFor { Launch.claude(b.ctx) }
    fun openApp(pkg: String) { poke(); say(Lines.openApp(Launch.name(b.ctx, pkg))); h.postDelayed({ if (on) b.leaveFor { Launch.app(b.ctx, pkg) } }, 700) }
    fun toggleShoes() { poke(); setShoes(!p.shoes, true) }
    private fun setShoes(v: Boolean, speak: Boolean) { p.shoes = v; b.stage.cmd(Native.SHOES, if (v) 1f else 0f); if (speak) say(if (v) Lines.shoesOn() else Lines.shoesOff()) }

    // ───────── 손길 ─────────
    private fun poke(): Boolean { touched = now; if (asleep) { doze(false); return true }; return false }

    override fun onTap(part: Int) {
        buzz(12); if (asking) return
        if (poke()) { say(Lines.wake()); return }
        when (part) { Part.CHEEK_L, Part.NOSE -> b.stage.play(Act.POKE_L); Part.CHEEK_R -> b.stage.play(Act.POKE_R) }
        say(Lines.tap(part, p.shoes))
    }
    override fun onPat(start: Boolean, ms: Long) { touched = now; if (start) { if (asleep) doze(false); buzz(10) } else if (ms > 700 && !asking) say(Lines.pat(ms > 3500)) }
    override fun onGrab() { poke(); buzz(25); if (!asking && Random.nextInt(3) == 0) say(Lines.grab()) else if (!asking) dismiss() }
    override fun onDrop() { touched = now; if (!asking && Random.nextInt(2) == 0) h.postDelayed({ if (on) say(Lines.drop()) }, 650) }

    private fun buzz(ms: Long) { if (p.vibrate) try { b.ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(ms, 70)) } catch (_: Exception) {} }

    // ───────── 혼자 있을 때 ─────────
    private fun doze(v: Boolean) { asleep = v; b.stage.cmd(Native.SLEEP, if (v) 1f else 0f); if (v) dismiss(); applyMotion() }

    private fun planTalk() {
        nextTalk = now + when { place == Place.HOME -> Random.nextLong(45_000, 100_000); p.chatty == 0 -> Long.MAX_VALUE / 4; p.chatty == 2 -> Random.nextLong(5 * 60_000L, 12 * 60_000L); else -> Random.nextLong(22 * 60_000L, 45 * 60_000L) }
    }

    private fun think() {
        if (asking || now < quietUntil) return
        val idle = now - touched; val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); val night = hour >= 23 || hour < 6
        if (!asleep && idle > (if (night) 4 else 14) * 60_000L) { doze(true); return }
        if (now > nextTalk) {
            planTalk(); if (place == Place.WALL || (asleep && night)) return
            if (asleep) doze(false); applyLook(); Sky.refresh(b.ctx); say(Lines.chat(Status.now(b.ctx))); return
        }
        if (asleep || now < nextAct) return
        nextAct = now + Random.nextLong(14_000, 34_000)
        val st = Status.now(b.ctx); val w = st.weather
        val pool = arrayListOf(Act.LOOK_AROUND, Act.LOOK_AROUND, Act.HAIRPIN, Act.HAIRPIN, Act.STRETCH, Act.THINK, Act.WATCH, Act.STUMBLE)
        if (night) { pool += Act.YAWN; pool += Act.YAWN; pool += Act.YAWN }
        if (w != null && w.temp <= 2) pool += Act.COLD; if ((w != null && w.temp >= 29) || st.heat >= 40) { pool += Act.HOT; pool += Act.HOT }
        if (!st.charging && st.battery <= 20) { pool += Act.TIRED; pool += Act.TIRED }
        val a = pool.random(); b.stage.play(a)
        // 실수한 뒤에는 헛기침하고 아무 일 없던 척
        if (a == Act.STUMBLE || (a == Act.WATCH && Random.nextBoolean())) h.postDelayed({ if (on && now > quietUntil) b.stage.play(Act.COUGH) }, if (a == Act.STUMBLE) 1750 else 3150)
    }

    private fun battery(i: Intent) {
        val lv = Status.level(i); val pl = Status.charging(i); val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) / 10f; val first = lastBattery < 0
        val ch = pl != lastPlug; lastBattery = lv; lastPlug = pl
        if (first) { toldFull = lv >= 100; toldLow = if (lv <= 10) 2 else if (lv <= 20) 1 else 0; return }
        if (ch) applyLook()
        if (asking || place == Place.WALL) return
        when {
            ch && pl -> { toldLow = 0; wakeSay(Lines.plugged(lv)) }
            ch -> { toldFull = false; wakeSay(Lines.unplugged(lv)) }
            pl && lv >= 100 && !toldFull -> { toldFull = true; wakeSay(Lines.full()) }
            !pl && lv <= 10 && toldLow < 2 -> { toldLow = 2; applyLook(); wakeSay(Lines.low(lv)) }
            !pl && lv <= 20 && toldLow < 1 -> { toldLow = 1; wakeSay(Lines.low(lv)) }
            t >= 43 && now - toldHot > 40 * 60_000L -> { toldHot = now; wakeSay(Lines.hot(t)) }
        }
    }
    private fun wakeSay(l: Line) { if (p.chatty == 0 && place != Place.HOME) { if (l.act != Act.NONE) b.stage.play(l.act); return }; if (asleep) doze(false); touched = now; say(l) }
}
