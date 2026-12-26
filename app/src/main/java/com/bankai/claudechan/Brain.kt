package com.bankai.claudechan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/** 클로드짱이 서 있는 곳(앱 화면, 둥둥 창, 배경화면)이 해 줘야 하는 일 */
interface Body {
    val ctx: Context
    val stage: Stage
    fun bubble(s: Speech)
    fun thinking()
    fun hideBubble()
    fun leaveFor(open: () -> Unit) = open()
    /** 화면 앞까지 튀어나와 뽀뽀하고, 입술이 닿은 다음 then 을 실행 */
    fun kiss(then: () -> Unit) = then()
    fun needKey() {}
    /** 포즈가 바뀌어서 차지하는 자리가 달라졌을 때 */
    fun posed() {}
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
    /** 뽀뽀하거나 가로막는 중이면 true. 그동안엔 혼자 놀기나 알림 말이 끼어들지 않음 */
    var occupied: () -> Boolean = { false }
    /** 가로 화면(영상이나 게임)에서는 먼저 말을 걸지 않음 */
    var hush = false
    private var odd = 0; private var front: String? = null; private var frontAt = 0L; private var lastApp = 0L; private val told = HashMap<Front.Kind, Long>()

    private val hide = Runnable { b.hideBubble() }
    private val tick = object : Runnable { override fun run() { if (!on) return; think(); h.postDelayed(this, 1000) } }

    private val events = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BATTERY_CHANGED) battery(i) else applyMotion() }
    }

    // ───────── 켜고 끄기 ─────────
    fun start(greet: Boolean) {
        if (on) return
        b.stage.action().let { if (it == Act.PEEK || it == Act.BLOCK) b.stage.play(Act.NONE) }
        on = true; touched = now; nextAct = now + 9000; applyLook(); Poses.apply(b.ctx, b.stage, p); front = null
        // 화면을 껐다 켤 때마다 처음부터 다시 재면 영영 말을 못 거니, 때가 지났으면 켜고 나서 곧 말함
        if (nextTalk == 0L || place == Place.HOME) planTalk() else nextTalk = maxOf(nextTalk, now + Random.nextLong(5000, 14_000))
        applyMotion()
        val f = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
        if (android.os.Build.VERSION.SDK_INT >= 33) b.ctx.registerReceiver(events, f, Context.RECEIVER_NOT_EXPORTED) else b.ctx.registerReceiver(events, f)
        Sky.refresh(b.ctx)
        if (greet) h.postDelayed({ greet() }, 700)
        h.removeCallbacks(tick); h.postDelayed(tick, 1000)
    }

    fun greet() { if (!on || asking || occupied()) return; if (asleep) doze(false); planTalk(); say(Lines.greet(Status.now(b.ctx).hour, p.nick)) }
    fun wake() { if (asleep) doze(false); touched = now }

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
        h.removeCallbacks(hide); act(l.act)
        if (l.text.isEmpty()) return
        val s = voice(l); b.bubble(s)
        val stay = maxOf(s.stay, hold); quietUntil = now + stay; h.postDelayed(hide, stay); nextAct = maxOf(nextAct, now + stay + 3000)
    }

    /** 입과 표정만 움직임 (말풍선은 부르는 쪽에서) */
    fun voice(l: Line, face: Boolean = true): Speech {
        val s = Speech(l.text); b.stage.run { Native.speak(it, s.vowels, Speech.UNIT / 1000f) }
        if (face && l.mood != Mood.CALM) b.stage.mood(l.mood, if (l.mood == Mood.SMILE) .42f else if (l.mood == Mood.SHY) .5f else .85f, s.ms / 1000f + 1.4f) else b.stage.mood(Mood.CALM, 0f, 0f); return s
    }

    /** 포즈를 잡고 있을 땐 그 포즈를 흐트러뜨리는 동작은 하지 않음 */
    private fun act(a: Int) {
        if (a == Act.NONE || (p.pose != 0 && a in BODY) || (a in LEGS && Poses.low(p))) return
        b.stage.play(a); h.removeCallbacks(unhide); if (a == Act.PEEK) h.postDelayed(unhide, 5200)
    }
    private val unhide = Runnable { if (!occupied()) b.stage.play(Act.NONE) } // 눈 가리기는 풀어 줄 때까지 계속됨

    fun dismiss() { h.removeCallbacks(hide); b.hideBubble(); quietUntil = now }

    /** Gemini 와 대화 */
    fun ask(text: String, shot: Bitmap? = null) {
        val t = text.trim().ifEmpty { if (shot != null) "이 화면 좀 봐 줘. 뭐가 있어?" else "" }; if (t.isEmpty() || asking) return
        poke(); if (p.key.isEmpty()) { say(Lines.noKey()); b.needKey(); return }
        asking = true; h.removeCallbacks(hide); b.thinking(); b.stage.cmd(Native.HUSH); b.stage.play(Act.THINK); quietUntil = now + 60_000
        val again = object : Runnable { override fun run() { if (asking) { b.stage.play(Act.THINK); h.postDelayed(this, 3300) } } }; h.postDelayed(again, 3300)
        Thread {
            var r: Reply? = null; var e: Throwable? = null
            try { r = talk.ask(t, shot?.let { squeeze(it) }) } catch (x: Throwable) { e = x }
            mail.post {
                asking = false; h.removeCallbacks(again); if (!on) return@post
                if (r == null) { say(Lines.error(e!!)); return@post }
                if (r.line.act == Act.NONE) b.stage.play(Act.NONE) // 생각하던 자세를 풀고 말함
                say(r.line)
                when (r.todo) {
                    "open_claude" -> h.postDelayed({ if (on) goClaude() }, (Speech(r.line.text).ms).coerceAtMost(3500))
                    "kiss" -> h.postDelayed({ if (on) b.kiss {} }, (Speech(r.line.text).ms + 500).coerceAtMost(3500))
                    "sit" -> setPose(12); "stand" -> setPose(0)
                    "shoes_off" -> setShoes(false, false); "shoes_on" -> setShoes(true, false); "sleep" -> h.postDelayed({ if (on) doze(true) }, Speech(r.line.text).stay)
                }
            }
        }.start()
    }

    /** 글씨를 읽을 수 있는 정도로만 줄여서 보냄 */
    private fun squeeze(b: Bitmap): ByteArray { val o = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 82, o); return o.toByteArray() }

    // ───────── 바로가기와 옷 ─────────
    fun openClaude() {
        poke(); val has = Launch.hasClaude(b.ctx)
        if (p.kiss && place != Place.WALL && has) { goClaude(); return }
        val l = if (has) Lines.openClaude() else Lines.noClaude(); say(l); h.postDelayed({ if (on) goClaude() }, if (has) 1500 else Speech(l.text).ms + 500)
    }
    private fun goClaude() { if (p.kiss && place != Place.WALL) b.kiss { b.leaveFor { Launch.claude(b.ctx) } } else b.leaveFor { Launch.claude(b.ctx) } }
    /** 뽀뽀하고 제자리로 돌아온 뒤 */
    fun kissed() { touched = now; if (on && Random.nextInt(5) < 3) say(Lines.kissed()) }
    fun resized(bigger: Boolean?) { touched = now; if (on && !asking && bigger != null && Random.nextInt(5) < 2) say(Lines.resized(bigger)) }
    fun blush() { if (on && !asking) { wake(); buzz(14); say(Lines.blush()) } }
    fun afterBlock(why: Int) { touched = now; if (on) say(Lines.afterBlock(why)) }
    private fun setPose(id: Int) { p.pose = id; p.poseBox = ""; Poses.apply(b.ctx, b.stage, p); Poses.measure(b.stage, p) { b.posed() } }
    fun openApp(pkg: String) { poke(); say(Lines.openApp(Launch.name(b.ctx, pkg))); h.postDelayed({ if (on) b.leaveFor { Launch.app(b.ctx, pkg) } }, 700) }
    fun toggleShoes() { poke(); setShoes(!p.shoes, true) }
    private fun setShoes(v: Boolean, speak: Boolean) { p.shoes = v; b.stage.cmd(Native.SHOES, if (v) 1f else 0f); if (speak) say(if (v) Lines.shoesOn() else Lines.shoesOff()) }

    // ───────── 손길 ─────────
    private fun poke(): Boolean { touched = now; if (asleep) { doze(false); return true }; return false }

    override fun onTap(part: Int) {
        buzz(12); if (asking) return
        if (poke()) { say(Lines.wake()); return }
        val l = Lines.tap(part, p.shoes)
        if (l.act == Act.NONE) when (part) { Part.CHEEK_L, Part.NOSE -> b.stage.play(Act.POKE_L); Part.CHEEK_R -> b.stage.play(Act.POKE_R) }
        say(l)
    }
    override fun onPat(start: Boolean, ms: Long) { touched = now; if (start) { if (asleep) doze(false); buzz(10) } else if (ms > 700 && !asking) say(Lines.pat(ms > 3500)) }
    override fun onGrab() { poke(); buzz(25); if (!asking && Random.nextInt(3) == 0) say(Lines.grab()) else if (!asking) dismiss() }
    override fun onDrop() { touched = now; if (!asking && Random.nextInt(2) == 0) h.postDelayed({ if (on) say(Lines.drop()) }, 650) }

    fun buzz(ms: Long) { if (p.vibrate) try { b.ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(ms, 70)) } catch (_: Exception) {} }

    // ───────── 혼자 있을 때 ─────────
    private fun doze(v: Boolean) { asleep = v; b.stage.cmd(Native.SLEEP, if (v) 1f else 0f); if (v) dismiss(); applyMotion() }

    private fun planTalk() {
        nextTalk = now + when { place == Place.HOME -> Random.nextLong(45_000, 100_000); p.chatty == 0 -> Long.MAX_VALUE / 4; p.chatty == 2 -> Random.nextLong(5 * 60_000L, 12 * 60_000L); else -> Random.nextLong(22 * 60_000L, 45 * 60_000L) }
    }

    private fun think() {
        if (asking || now < quietUntil || occupied()) return
        val idle = now - touched; val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); val night = hour >= 23 || hour < 6
        if (!asleep && idle > (if (night) 4 else 14) * 60_000L) { doze(true); return }
        if (now > nextTalk) {
            planTalk(); if (place == Place.WALL || hush || (asleep && night)) return
            if (asleep) doze(false); applyLook(); Sky.refresh(b.ctx); say(Lines.chat(Status.now(b.ctx), p.nick)); return
        }
        if (place == Place.FLOAT && p.apptalk && ++odd % 2 == 0 && watchApp(night)) return
        if (asleep || now < nextAct) return
        if (p.pose != 0) { nextAct = now + Random.nextLong(30_000, 70_000); b.stage.play(if (night) listOf(Act.YAWN, Act.LOOK_AROUND).random() else Act.LOOK_AROUND); return }
        nextAct = now + Random.nextLong(14_000, 34_000)
        val st = Status.now(b.ctx); val w = st.weather
        val pool = arrayListOf(Act.LOOK_AROUND, Act.LOOK_AROUND, Act.HAIRPIN, Act.HAIRPIN, Act.STRETCH, Act.THINK, Act.WATCH, Act.STUMBLE)
        if (night) { pool += Act.YAWN; pool += Act.YAWN; pool += Act.YAWN }
        if (w != null && w.temp <= 2) pool += Act.COLD; if ((w != null && w.temp >= 29) || st.heat >= 40) { pool += Act.HOT; pool += Act.HOT }
        if (!st.charging && st.battery <= 20) { pool += Act.TIRED; pool += Act.TIRED }
        val a = pool.random(); b.stage.play(a)
        // 실수한 뒤에는 헛기침하고 아무 일 없던 척
        if (a == Act.STUMBLE || (a == Act.WATCH && Random.nextBoolean())) h.postDelayed({ if (on && now > quietUntil && !occupied()) b.stage.play(Act.COUGH) }, if (a == Act.STUMBLE) 1750 else 3150)
    }

    /** 켠 앱을 알아보고 가끔 한마디. 같은 종류는 세 시간에 한 번, 아무리 자주여도 12분에 한 번 */
    private fun watchApp(night: Boolean): Boolean {
        val f = Front.now(b.ctx) ?: return false
        if (f != front) { val first = front == null; front = f; frontAt = if (first) 0 else now; return false }
        if (frontAt == 0L || now - frontAt < 4000) return false
        frontAt = 0; if (hush || p.chatty == 0 || asleep && night) return false
        val k = Front.kind(b.ctx, f) ?: return false; val gap = if (p.chatty == 2) 6 * 60_000L else 12 * 60_000L
        if (now - lastApp < gap || now - (told[k] ?: -10_000_000_000L) < 3 * 3600_000L) return false
        if (asleep) doze(false); lastApp = now; told[k] = now; say(Lines.app(k, night)); return true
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
    private fun wakeSay(l: Line) { if (occupied()) return; if ((p.chatty == 0 || hush) && place != Place.HOME) { if (l.act != Act.NONE) b.stage.play(l.act); return }; if (asleep) doze(false); touched = now; say(l) }

    private companion object {
        /** 포즈를 잡고 있을 때 하지 않는 동작 */
        val BODY = setOf(Act.BOW, Act.HOP, Act.STUMBLE, Act.STRETCH, Act.LAND)
        /** 앉아 있을 때 하지 않는 동작 */
        val LEGS = setOf(Act.CHEER, Act.STARTLE, Act.BLOWKISS, Act.POKE_BELLY, Act.TIRED)
    }
}
