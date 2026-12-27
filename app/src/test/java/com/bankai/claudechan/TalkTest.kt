package com.bankai.claudechan

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkTest {
    private fun answer(vararg parts: JSONObject) = JSONObject().put("candidates", JSONArray().put(JSONObject().put("content", JSONObject().put("role", "model").put("parts", JSONArray(parts.toList())))))
    private fun text(t: String) = JSONObject().put("text", t)

    @Test fun normal() {
        val r = Talk.parse(answer(text("""{"say":"총 세 가지입니다. 첫째, 둘째… 두 가지였습니다.","mood":"smug","act":"lecture","todo":"none"}""")), Who.CLAUDE)
        assertEquals("총 세 가지입니다. 첫째, 둘째… 두 가지였습니다.", r.line.text); assertEquals(Mood.SMUG, r.line.mood); assertEquals(Act.LECTURE, r.line.act); assertEquals("none", r.todo)
    }
    @Test fun thoughtAndSplit() {
        val r = Talk.parse(answer(JSONObject().put("text", "생각…{").put("thought", true), text("""{"say":"안녕하십니까.","mood":"smi"""), text("""le","act":"wave","todo":"open_claude"}""")), Who.CLAUDE)
        assertEquals("안녕하십니까.", r.line.text); assertEquals(Mood.SMILE, r.line.mood); assertEquals("open_claude", r.todo)
    }
    @Test fun fenced() { val r = Talk.parse(answer(text("```json\n{\"say\":\"**네**, 확인했습니다.\",\"mood\":\"모름\",\"act\":\"없는동작\"}\n```")), Who.CLAUDE); assertEquals("네, 확인했습니다.", r.line.text); assertEquals(Mood.CALM, r.line.mood); assertEquals(Act.NONE, r.line.act); assertEquals("none", r.todo) }
    @Test fun plain() { assertEquals("그냥 글로 온 답입니다.", Talk.parse(answer(text("그냥 글로 온 답입니다.")), Who.CLAUDE).line.text) }
    @Test(expected = TalkError::class) fun blocked() { Talk.parse(JSONObject().put("promptFeedback", JSONObject().put("blockReason", "SAFETY")), Who.CLAUDE) }
    @Test(expected = TalkError::class) fun cut() { Talk.parse(answer(text("""{"say":"중간에 끊""")), Who.CLAUDE) }

    /** 제미짱만 하는 표정과 동작은 제미짱일 때만 */
    @Test fun gem() {
        val t = answer(text("""{"say":"그거 이어지네.","mood":"spark","act":"connect","todo":"open_gemini"}""")); val g = Talk.parse(t, Who.GEM); val c = Talk.parse(t, Who.CLAUDE)
        assertEquals(Mood.SPARK, g.line.mood); assertEquals(Act.CONNECT, g.line.act); assertEquals("open_gemini", g.todo); assertEquals(Mood.CALM, c.line.mood); assertEquals(Act.NONE, c.line.act)
        assertTrue("swap" in Talk.todo(Who.GEM) && "swap" in Talk.todo(Who.CLAUDE) && "kiss" !in Talk.todo(Who.GEM))
    }

    @Test fun speech() {
        val s = Speech("네, 좋습니다…"); assertEquals(s.beats, s.vowels.length); assertEquals('e', s.vowels[0]); assertTrue(s.vowels.contains('o')); assertEquals(1, s.shown(0)); assertEquals(s.text.length, s.shown(s.ms)); assertEquals(2, s.shown(Speech.UNIT * 2))
        assertEquals("aeio", Speech("아에이오").vowels); assertEquals(0, Speech("").beats)
    }
}
