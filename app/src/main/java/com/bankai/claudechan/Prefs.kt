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
    var nick: String get() = s("nick", "").trim(); set(v) = put { putString("nick", v.trim().take(12)) }

    /** 둥둥 모드 키(dp)와 발 위치(화면 비율) */
    var size: Int get() = sp.getInt("size", 250); set(v) = put { putInt("size", v) }
    var fx: Float get() = sp.getFloat("fx", .84f); set(v) = put { putFloat("fx", v) }
    var fy: Float get() = sp.getFloat("fy", .86f); set(v) = put { putFloat("fy", v) }
    var floating: Boolean get() = sp.getBoolean("floating", false); set(v) = put { putBoolean("floating", v) }

    /** 먼저 말 걸기 0 안 함, 1 가끔, 2 자주 */
    var chatty: Int get() = sp.getInt("chatty", 1); set(v) = put { putInt("chatty", v) }
    /** 움직임 0 절전, 1 보통, 2 부드럽게 */
    var motion: Int get() = sp.getInt("motion", 1); set(v) = put { putInt("motion", v) }
    var shoes: Boolean get() = sp.getBoolean("shoes", true); set(v) = put { putBoolean("shoes", v) }
    var vibrate: Boolean get() = sp.getBoolean("vibrate", true); set(v) = put { putBoolean("vibrate", v) }
    var boot: Boolean get() = sp.getBoolean("boot", false); set(v) = put { putBoolean("boot", v) }
    var hideLand: Boolean get() = sp.getBoolean("hideLand", true); set(v) = put { putBoolean("hideLand", v) }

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
