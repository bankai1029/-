package com.bankai.claudechan

import kotlin.random.Random

/** 한마디: 대사 + 표정 + 동작 */
class Line(val text: String, val mood: Int = Mood.CALM, val act: Int = Act.NONE)

/** 화면에 나올 수 있는 사람. 순서는 engine.h 의 Who 와 같다. home: 이 사람이 여는 앱 */
enum class Who(val label: String, val voice: Voice, val home: String, val homeName: String, val web: String, val face: Int) {
    CLAUDE("클로드짱", ClaudeVoice, "com.anthropic.claude", "Claude", "https://claude.ai", R.drawable.face_claude),
    GEM("제미짱", GemVoice, "com.google.android.apps.bard", "Gemini", "https://gemini.google.com/app", R.drawable.face_gem);

    val other: Who get() = if (this == CLAUDE) GEM else CLAUDE
    /** 신발을 벗을 수 있는지. 제미짱 모델은 신발 안에 발이 없음 */
    val barefoot: Boolean get() = this == CLAUDE

    companion object {
        /** 지금 나와 있는 사람 (Prefs.who 와 늘 같음) */
        @Volatile var now = CLAUDE
        fun of(i: Int) = if (i == 1) GEM else CLAUDE
    }
}

/** 지금 나와 있는 사람의 대사집 */
val Lines: Voice get() = Who.now.voice

/** 대사집이 갖춰야 하는 말들. 시간·배터리·날씨 같은 정보는 누가 말하든 맞아야 한다 */
abstract class Voice {
    private val used = HashMap<String, ArrayDeque<Int>>()

    /** 방금 한 말은 피해서 고름 */
    protected fun pick(key: String, vararg l: Line): Line {
        val q = used.getOrPut(key) { ArrayDeque() }
        val keep = (l.size * 2 / 3).coerceAtMost(l.size - 1)
        while (q.size > keep) q.removeFirst()
        val i = l.indices.filter { it !in q }.random()
        q.addLast(i); return l[i]
    }

    // ───────── 조사와 이름 ─────────
    protected fun batchim(s: String): Boolean { val c = s.lastOrNull() ?: return false; return if (c in '가'..'힣') (c - '가') % 28 != 0 else c in "013678lmnrLMNR" }
    protected fun be(s: String) = s + if (batchim(s)) "이에요" else "예요"
    /** 반말로 "~이야" */
    protected fun ya(s: String) = s + if (batchim(s)) "이야" else "야"
    protected fun topic(s: String) = s + if (batchim(s)) "은" else "는"
    /** 설정에 적어 둔 이름으로 부름. 안 적었으면 부르지 않음 */
    protected fun call(nick: String, chance: Float = 1f, tail: String = "~") = if (nick.isEmpty() || Random.nextFloat() >= chance) "" else "$nick$tail "
    /** 오후 3시 5분 */
    protected fun clock(h: Int, m: Int): String { val ap = if (h < 12) "오전" else "오후"; val h12 = if (h % 12 == 0) 12 else h % 12; return if (m == 0) "$ap ${h12}시" else "$ap ${h12}시 ${m}분" }

    // ───────── 손길 ─────────
    abstract fun tap(part: Int, shoes: Boolean): Line
    abstract fun pat(long: Boolean): Line
    abstract fun grab(): Line
    abstract fun drop(): Line
    abstract fun resized(bigger: Boolean): Line

    // ───────── 인사와 먼저 거는 말 ─────────
    abstract fun greet(hour: Int, nick: String): Line
    abstract fun chat(st: Status, nick: String): Line
    abstract fun time(st: Status): Line
    abstract fun battery(st: Status): Line
    abstract fun plugged(b: Int): Line
    abstract fun unplugged(b: Int): Line
    abstract fun full(): Line
    abstract fun low(b: Int): Line
    abstract fun hot(t: Float): Line
    abstract fun weather(st: Status): Line
    abstract fun app(k: Front.Kind, night: Boolean): Line
    abstract fun found(): Line

    // ───────── 화면 보기 ─────────
    abstract fun eyesOn(): Line
    abstract fun eyesOff(): Line
    abstract fun eyesOffer(): Line
    abstract fun eyesFail(): Line
    abstract fun shotFail(): Line
    abstract fun shotDark(): Line
    abstract fun eyesBlack(): Line
    abstract fun block(hot: Boolean): Line
    abstract fun blockAgain(): Line
    abstract fun blockStill(): Line
    /** 0 안 보기로 함, 1 이번만, 2 오해, 3 팔이 아픔, 4 또 오해, 5 자꾸 오해 */
    abstract fun afterBlock(why: Int): Line
    abstract fun blush(): Line

    // ───────── 기능 ─────────
    /** 자기 앱을 열 때 */
    abstract fun openHome(): Line
    /** 자기 앱을 열어 주고 제자리로 돌아온 뒤 (클로드짱은 뽀뽀, 제미짱은 화면 넘기기) */
    abstract fun kissed(): Line
    abstract fun noHome(): Line
    /** 상대방의 앱을 열어 달라고 할 때 */
    abstract fun toRival(): Line
    abstract fun openApp(n: String): Line
    abstract fun shoesOff(): Line
    abstract fun shoesOn(): Line
    /** 교대하러 들어가면서, 교대해서 나오면서 */
    abstract fun bye(): Line
    abstract fun swapped(): Line
    abstract fun hello(): Line
    abstract fun askNick(): Line
    abstract fun gotNick(n: String): Line
    abstract fun posed(): Line
    abstract fun floatOn(): Line
    abstract fun wake(): Line
    abstract fun noKey(): Line
    abstract fun gotKey(): Line
    abstract fun error(e: Throwable): Line
}
