package com.bankai.claudechan

import android.content.Context
import android.content.SharedPreferences

/** 설정 저장소 */
class Prefs(c: Context) {
    val sp: SharedPreferences = c.applicationContext.getSharedPreferences("claudechan", Context.MODE_PRIVATE)

    private fun s(k: String, d: String) = sp.getString(k, d) ?: d
    private fun put(f: SharedPreferences.Editor.() -> Unit) { sp.edit().apply(f).apply() }

    var key: String get() = s("key", "").trim(); set(v) = put { putString("key", v.trim()) }
    var model: String get() = s("model", "").trim(); set(v) = put { putString("model", v.trim()) }
    /** 나와 있는 사람. 바꾸면 말투와 색도 따라 바뀐다 */
    var who: Who get() = Who.of(sp.getInt("who", 0)); set(v) { Who.now = v; put { putInt("who", v.ordinal); putString("poseBox", "") } }
    init { Who.now = who }
    var nick: String get() = s("nick", "").trim(); set(v) = put { putString("nick", v.trim().take(12)) }

    /** 둥둥 모드에서 서는 자리. 세로 화면과 가로 화면을 따로 기억한다. x, y: 발 위치(화면 비율), size: 키(dp) */
    class Place(val x: Float, val y: Float, val size: Int)
    fun place(land: Boolean) = if (land) Place(sp.getFloat("lx", .93f), sp.getFloat("ly", 1f), sp.getInt("lsize", 200)) else Place(sp.getFloat("fx", .84f), sp.getFloat("fy", .86f), sp.getInt("size", 250))
    fun place(land: Boolean, v: Place) = put { putFloat(if (land) "lx" else "fx", v.x); putFloat(if (land) "ly" else "fy", v.y); putInt(if (land) "lsize" else "size", v.size) }
    /** 눈동자 단추로 잠깐 숨어 있는 중, 그 단추의 자리(움직일 수 있는 범위에서의 비율. 처음엔 오른쪽 위) */
    var tucked: Boolean get() = sp.getBoolean("tucked", false); set(v) = put { putBoolean("tucked", v) }
    fun eye(land: Boolean) = Pair(sp.getFloat(if (land) "elx" else "ex", 1f), sp.getFloat(if (land) "ely" else "ey", 0f))
    fun eye(land: Boolean, x: Float, y: Float) = put { putFloat(if (land) "elx" else "ex", x); putFloat(if (land) "ely" else "ey", y) }
    var floating: Boolean get() = sp.getBoolean("floating", false); set(v) = put { putBoolean("floating", v) }

    /** 먼저 말 걸기 0 안 함, 1 가끔, 2 자주 */
    var chatty: Int get() = sp.getInt("chatty", 1); set(v) = put { putInt("chatty", v) }
    /** 움직임 0 절전, 1 보통, 2 부드럽게 */
    var motion: Int get() = sp.getInt("motion", 1); set(v) = put { putInt("motion", v) }
    var shoes: Boolean get() = sp.getBoolean("shoes", true); set(v) = put { putBoolean("shoes", v) }
    var vibrate: Boolean get() = sp.getBoolean("vibrate", true); set(v) = put { putBoolean("vibrate", v) }
    var boot: Boolean get() = sp.getBoolean("boot", false); set(v) = put { putBoolean("boot", v) }
    var hideLand: Boolean get() = sp.getBoolean("hideLand", false); set(v) = put { putBoolean("hideLand", v) }
    /** Claude 를 열 때 뽀뽀 */
    var kiss: Boolean get() = sp.getBoolean("kiss", true); set(v) = put { putBoolean("kiss", v) }
    /** Gemini 를 열 때 터널로 떨어지는 장면 */
    var swipe: Boolean get() = sp.getBoolean("swipe", true); set(v) = put { putBoolean("swipe", v) }
    /** 지금 나와 있는 사람이 자기 앱을 열 때 화면까지 튀어나오는지 */
    val leap: Boolean get() = if (who == Who.GEM) swipe else kiss
    /** 지금 신발을 신고 있는지 */
    val shod: Boolean get() = shoes || !who.barefoot

    /** 붙잡아 둔 포즈. 0 알아서, 1~ 준비된 포즈, 100~ 직접 만든 포즈. poseBox 는 그 포즈가 차지하는 폭과 높이 */
    var pose: Int get() = sp.getInt("pose", 0); set(v) = put { putInt("pose", v) }
    var poseBox: String get() = s("poseBox", ""); set(v) = put { putString("poseBox", v) }

    /** 화면에 야한 장면이 나오면: 0 그냥 둠, 1 얼굴만 붉힘, 2 가로막음 */
    var guard: Int get() = sp.getInt("guard", 0); set(v) = put { putInt("guard", v) }
    /** 눈치: 0 둔하게, 1 보통, 2 예민하게 */
    var sense: Int get() = sp.getInt("sense", 1); set(v) = put { putInt("sense", v) }
    /** 켠 앱을 알아보고 한마디 */
    var apptalk: Boolean get() = sp.getBoolean("apptalk", false); set(v) = put { putBoolean("apptalk", v) }

    /** 날씨 0 끔, 1 현재 위치, 2 직접 정한 도시 */
    var weather: Int get() = sp.getInt("weather", 0); set(v) = put { putInt("weather", v) }
    var city: String get() = s("city", ""); set(v) = put { putString("city", v) }
    val hasSpot: Boolean get() = sp.contains("lat")
    val lat: Float get() = sp.getFloat("lat", 0f)
    val lon: Float get() = sp.getFloat("lon", 0f)
    fun spot(la: Double, lo: Double, name: String) = put { putFloat("lat", la.toFloat()); putFloat("lon", lo.toFloat()); putString("city", name) }
    fun clearSpot() = put { remove("lat"); remove("lon"); remove("city") }

    /** 배경화면: 가로 위치(0~1), 발 높이(0~1), 키(화면 높이 대비), 사진 버전 */
    var wx: Float get() = sp.getFloat("wx", .5f); set(v) = put { putFloat("wx", v) }
    var wy: Float get() = sp.getFloat("wy", .13f); set(v) = put { putFloat("wy", v) }
    var ws: Float get() = sp.getFloat("ws", .50f); set(v) = put { putFloat("ws", v) }
    var photo: Int get() = sp.getInt("photo", 0); set(v) = put { putInt("photo", v) }
    var tone: String get() = s("tone", ""); set(v) = put { putString("tone", v) }

    /** 메뉴에 넣은 앱 바로가기 (패키지 이름) */
    var apps: List<String> get() = s("apps", "").split(',').filter { it.isNotBlank() }; set(v) = put { putString("apps", v.joinToString(",")) }

    fun fps(): Pair<Int, Int> = when (motion) { 0 -> 24 to 12; 2 -> 60 to 30; else -> 30 to 20 }
}
