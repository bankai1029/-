package com.bankai.claudechan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 가로막을 자리: 야한 부분이 몸이나 팔 뒤에 오는지, 얼굴이 화면 안에 있는지 */
class ShieldTest {
    private val phones = listOf(1080 to 2400, 1440 to 3120, 720 to 1600, 1080 to 1920, 1768 to 2208, 2400 to 1080, 1920 to 1080)

    @Test fun faceOnScreen() {
        val r = Random(1)
        for ((w, h) in phones) repeat(400) { val g = Shield.at(w, h, r.nextInt(w).toFloat(), r.nextInt(h).toFloat()); assertTrue("$w x $h", g.x * w in w * .2f..w * .8f && g.top > -h * .02f && g.chin < h * .75f && g.raise in -12f..34f) }
    }
    @Test fun covers() { // 야한 부분의 가운데가 (팔을 다 편) 몸이 덮는 네모 안에 들어오는지
        val r = Random(2)
        for ((w, h) in phones) repeat(400) {
            val cx = w * (.12f + .76f * r.nextFloat()); val cy = h * (.10f + .85f * r.nextFloat()); val g = Shield.at(w, h, cx, cy); val arm = .52f * g.m
            assertTrue("$w x $h ($cx, $cy)", cx in g.x * w - arm..g.x * w + arm && cy > g.top)
        }
    }
    @Test fun armsFollow() { val up = Shield.at(1080, 2400, 540f, 300f); val mid = Shield.at(1080, 2400, 540f, 1200f); val low = Shield.at(1080, 2400, 540f, 2200f); assertTrue(up.raise > 20); assertTrue(up.y < mid.y && mid.y < low.y); assertTrue(low.raise < 0); assertEquals(.5f, mid.x, .001f) }

    @Test fun grade() { assertEquals(0f, Grade.more(-1f), 0f); assertEquals(-3.6f, Grade.more(0f), 0f); assertEquals(4.4f, Grade.more(.93f), 0f); assertEquals(.5f, Grade.more(.5f), .001f); var a = -9f; for (i in 0..100) { val v = Grade.more(i / 100f); assertTrue(v >= a && (v - a < .3f || i == 0)); a = v } }
    @Test fun known() { val r = Random(3); val a = FloatArray(512) { r.nextFloat() - .5f }; val b = FloatArray(512) { a[it] + (r.nextFloat() - .5f) * .2f }; val c = FloatArray(512) { r.nextFloat() - .5f }; assertTrue(Known.like(a, b) > .9f); assertTrue(Known.like(a, c) < .3f) }
}
