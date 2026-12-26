package com.bankai.claudechan

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 대사집: 말투가 섞이지 않았는지, 정보가 맞는 값으로 끝나는지 */
class LinesTest {
    private fun st(h: Int, m: Int, b: Int, ch: Boolean = false, w: Weather? = null) = Status(h, m, b, ch, 25f, w)
    private fun all(f: () -> Line) = (0 until 400).map { f().text }.toSet()

    private fun everything(): Set<String> {
        val o = HashSet<String>(); val sky = listOf(95 to 10f, 71 to -3f, 61 to 12f, 1 to 20f, 3 to 5f, 0 to -8f, 0 to 33f).map { (c, t) -> Weather(t, c, t - 4, t + 5, 20, "서울", 0) } + Weather(9f, 3, 5f, 11f, 80, "", 0) + Weather(8f, 3, 5f, 11f, 10, "제주", 0)
        for (p in 0..15) for (s in listOf(true, false)) o += all { Lines.tap(p, s) }
        for (h in 0..23) { o += all { Lines.greet(h, "반카이") }; o += all { Lines.time(st(h, 7, 50)) } }
        for (w in sky) { o += all { Lines.weather(st(10, 0, 50, false, w)) }; o += all { Lines.chat(st(10, 30, 50, false, w), "여보") } }
        for (b in listOf(5, 15, 40, 60, 90, 100)) for (c in listOf(true, false)) o += all { Lines.battery(st(10, 0, b, c)) }
        for (k in Front.Kind.values()) o += all { Lines.app(k, true) }
        for (i in 0..5) o += all { Lines.afterBlock(i) }
        for (f in listOf<() -> Line>({ Lines.pat(true) }, { Lines.pat(false) }, Lines::grab, Lines::drop, { Lines.block(true) }, { Lines.block(false) }, Lines::blockAgain, Lines::blockStill, Lines::eyesBlack, Lines::blush, Lines::found, Lines::openClaude, Lines::kissed, Lines::noClaude, Lines::shoesOff, Lines::shoesOn, Lines::hello, Lines::askNick, Lines::posed, Lines::floatOn, Lines::wake, Lines::noKey, Lines::gotKey, Lines::eyesOn, Lines::eyesOff, Lines::eyesOffer, Lines::eyesFail, Lines::shotFail, Lines::shotDark, Lines::full,
            { Lines.resized(true) }, { Lines.resized(false) }, { Lines.plugged(40) }, { Lines.unplugged(40) }, { Lines.low(8) }, { Lines.low(18) }, { Lines.hot(44f) }, { Lines.openApp("시계") }, { Lines.gotNick("반카이") }, { Lines.error(TalkError(429, "")) }, { Lines.error(java.io.IOException()) })) o += all(f)
        return o
    }

    @Test fun softVoice() {
        val bad = everything().filter { t -> listOf("습니다", "십시오", "입니다", "니까?", "군요", "해라").any { it in t } }
        assertTrue("딱딱한 말투가 남음: $bad", bad.isEmpty())
    }

    @Test fun fitsBubble() { val long = everything().filter { it.length > 78 }; assertTrue("말풍선에 넣기엔 김: $long", long.isEmpty()) }

    @Test fun particles() {
        val t = everything(); val bad = t.filter { x -> listOf("시이에요", "분예요", "서울는", "제주은", "밖는", "  ", "null").any { it in x } }
        assertTrue("조사가 틀림: $bad", bad.isEmpty()); assertTrue(t.any { "서울은" in it }); assertTrue(t.any { "제주는" in it })
    }

    /** 시간을 일부러 틀렸다가도 끝은 맞아야 함 */
    @Test fun timeEndsRight() { for (x in all { Lines.time(st(15, 25, 50)) }) if ("24분" in x) assertTrue(x, "25분" in x) else assertTrue(x, "3시 25분" in x) }

    @Test fun noNameNoCall() { val t = all { Lines.greet(9, "") }; assertFalse(t.any { it.startsWith("~") || it.startsWith(" ") }); assertTrue(all { Lines.greet(9, "반카이") }.any { it.startsWith("반카이~ ") }) }
}
