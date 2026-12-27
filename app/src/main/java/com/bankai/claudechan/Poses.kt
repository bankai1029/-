package com.bankai.claudechan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 포즈가 차지하는 자리(m): 발을 기준으로 왼쪽, 오른쪽, 위, 아래와 머리 한가운데 */
class Extent(val l: Float, val r: Float, val t: Float, val u: Float, val hx: Float, val hy: Float)

/** 준비된 포즈와 직접 만든 포즈 */
object Poses {
    class Item(val id: Int, val name: String, val v: FloatArray? = null)

    const val MINE = 100
    private val NAMES = listOf("알아서", "손 모으기", "뒷짐", "허리에 손", "들여다보기", "팔짱", "브이", "볼 콕", "꽃받침", "손하트", "머리 위 하트", "안아 줘", "의자에 앉기", "쪼그려 앉기")
    val ready: List<Item> get() = NAMES.mapIndexed { i, n -> Item(i, n) }

    private fun file(c: Context) = File(c.filesDir, "poses.json")
    fun picture(c: Context, id: Int) = File(c.filesDir, "pose_$id.png")
    fun thumb(c: Context, id: Int): Bitmap? = if (id >= MINE) BitmapFactory.decodeFile(picture(c, id).path) else c.resources.getIdentifier((if (Who.now == Who.GEM) "gpose_" else "pose_") + id, "drawable", c.packageName).let { if (it == 0) null else BitmapFactory.decodeResource(c.resources, it, BitmapFactory.Options().apply { inScaled = false }) }

    @Synchronized fun mine(c: Context): List<Item> = try {
        val a = JSONArray(file(c).readText()); (0 until a.length()).map { i -> val o = a.getJSONObject(i); val v = o.getJSONArray("v"); Item(o.getInt("id"), o.getString("name"), FloatArray(v.length()) { v.getDouble(it).toFloat() }) }
    } catch (e: Exception) { emptyList() }

    private fun write(c: Context, l: List<Item>) { val a = JSONArray(); l.forEach { p -> a.put(JSONObject().put("id", p.id).put("name", p.name).put("v", JSONArray(p.v!!.map { (it * 1e4f).toInt() / 1e4 }))) }; file(c).writeText(a.toString()) }
    /** 저장하고 번호를 돌려줌. id 가 0 이면 새로 만듦 */
    @Synchronized fun save(c: Context, id: Int, name: String, v: FloatArray, pic: Bitmap?): Int {
        val l = mine(c).toMutableList(); val n = if (id >= MINE) id else (l.maxOfOrNull { it.id } ?: MINE) + 1; val at = l.indexOfFirst { it.id == n }; val item = Item(n, name, v.copyOf())
        if (at >= 0) l[at] = item else l.add(item); write(c, l); if (pic != null) picture(c, n).outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }; return n
    }
    @Synchronized fun remove(c: Context, id: Int) { write(c, mine(c).filter { it.id != id }); picture(c, id).delete() }

    /** 지금 정해 둔 포즈를 취하게 함 */
    fun apply(c: Context, s: Stage, p: Prefs) = s.run(wear(c, p))
    fun wear(c: Context, p: Prefs): (Long) -> Unit {
        val id = p.pose; val v = if (id >= MINE) mine(c).firstOrNull { it.id == id }?.v else null
        return { n -> if (v != null && v.size == Native.poseSize()) Native.setPose(n, v) else Native.cmd(n, Native.POSE, if (id < MINE) id.toFloat() else 0f, 0f, 0f) }
    }

    /** 포즈가 차지하는 폭과 높이를 재서 적어 둠 */
    fun measure(s: Stage, p: Prefs, done: () -> Unit) { val main = android.os.Handler(android.os.Looper.getMainLooper()); s.run { n -> val o = FloatArray(6); Native.poseBounds(n, o); p.poseBox = if (p.pose == 0) "" else o.joinToString(","); main.post(done) } }

    /** 앉거나 쪼그린 포즈인지: 뛰거나 허리를 숙이는 동작은 하지 않음 */
    fun low(p: Prefs) = p.pose != 0 && room(p).hy < 1.42f

    /** 창이 이만큼은 되어야 팔을 뻗어도 잘리지 않음. 동작을 모두 그려 보고 잰 값(기지개만 빼고. Stage.snug). 손짓하는 동안에만 이 창에 그리고, 가만히 있을 때는 몸에 딱 맞춘 창(Thin)에 그림 */
    private val CLAUDE = Extent(.50f, .56f, 1.86f, .07f, 0f, 1.625f); private val GEM = Extent(.49f, .53f, 1.88f, .07f, 0f, 1.625f)
    fun room(p: Prefs): Extent {
        val BASE = if (p.who == Who.GEM) GEM else CLAUDE
        val b = if (p.pose == 0) null else p.poseBox.split(',').mapNotNull { it.toFloatOrNull() }.takeIf { it.size == 6 }; if (b == null) return BASE
        return Extent(maxOf(BASE.l, b[0] * 1.06f + .02f), maxOf(BASE.r, b[1] * 1.06f + .02f), maxOf(BASE.t, b[2] * 1.04f + .02f), maxOf(BASE.u, b[3] * 1.05f + .03f), b[4], b[5])
    }
}
