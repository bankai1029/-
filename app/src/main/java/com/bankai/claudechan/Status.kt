package com.bankai.claudechan

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import kotlin.math.roundToInt

class Weather(val temp: Float, val code: Int, val min: Float, val max: Float, val pop: Int, val place: String, val at: Long) {
    val snow get() = code in 71..77 || code == 85 || code == 86
    val wet get() = code in 51..67 || code in 80..82 || code >= 95
    val word get() = when { code >= 95 -> "천둥번개"; snow -> "눈"; code in 51..57 -> "이슬비"; wet -> "비"; code == 45 || code == 48 -> "안개"; code == 3 -> "흐림"; code == 2 -> "구름 조금"; else -> "맑음" }
}

/** 지금 시간·배터리·날씨를 한데 모은 것 */
class Status(val hour: Int, val minute: Int, val battery: Int, val charging: Boolean, val heat: Float, val weather: Weather?) {
    val night get() = hour >= 23 || hour < 6

    companion object {
        fun now(c: Context): Status {
            val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); val k = Calendar.getInstance()
            return Status(k.get(Calendar.HOUR_OF_DAY), k.get(Calendar.MINUTE), level(b), charging(b), (b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250) / 10f, Sky.last(c))
        }
        fun level(b: Intent?): Int { val s = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100; return ((b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 50) ?: 50) * 100f / s.coerceAtLeast(1)).roundToInt() }
        fun charging(b: Intent?): Boolean = (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }
}

/** 날씨: 가입 없이 쓰는 Open-Meteo. 위치는 약 1km 단위로 뭉뚱그려 보낸다 */
object Sky {
    private var cache: Weather? = null
    private var busy = false
    private var tried = 0L
    private val main = Handler(Looper.getMainLooper())

    fun last(c: Context): Weather? {
        if (Prefs(c).weather == 0) return null
        return cache?.takeIf { System.currentTimeMillis() - it.at < 3 * 3600_000L }
    }

    fun forget() { cache = null; tried = 0 }

    /** 45분마다 새로 받아 옴. 배경 스레드에서 처리하고 끝나면 done */
    fun refresh(c: Context, force: Boolean = false, done: ((Weather?) -> Unit)? = null) {
        val app = c.applicationContext; val p = Prefs(app); val now = System.currentTimeMillis()
        if (p.weather == 0 || !p.hasSpot || busy || (!force && (now - (cache?.at ?: 0) < 45 * 60_000L || now - tried < 5 * 60_000L))) { done?.invoke(cache); return }
        busy = true; tried = now
        Thread {
            var w: Weather? = null
            for (k in 0..2) try { if (k > 0) Thread.sleep(4000L * k); w = fetch(p); break } catch (e: Exception) { android.util.Log.w("claudechan", "날씨를 못 받음: $e") }
            if (w != null) cache = w
            busy = false
            main.post { done?.invoke(w) }
        }.start()
    }

    private fun fetch(p: Prefs): Weather {
        val la = (p.lat * 100).roundToInt() / 100.0; val lo = (p.lon * 100).roundToInt() / 100.0
        val j = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=$la&longitude=$lo&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1"))
        val cur = j.getJSONObject("current"); val d = j.getJSONObject("daily")
        return Weather(cur.getDouble("temperature_2m").toFloat(), cur.getInt("weather_code"), d.getJSONArray("temperature_2m_min").getDouble(0).toFloat(), d.getJSONArray("temperature_2m_max").getDouble(0).toFloat(),
            d.getJSONArray("precipitation_probability_max").optInt(0, 0), p.city, System.currentTimeMillis())
    }

    private fun get(u: String): String {
        val c = URL(u).openConnection() as HttpURLConnection
        try { c.connectTimeout = 10000; c.readTimeout = 10000; return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    /** 도시 이름으로 위치 찾기 */
    fun find(c: Context, name: String, done: (String?) -> Unit) {
        val app = c.applicationContext
        Thread {
            val r = try {
                val a = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=ko&name=" + URLEncoder.encode(name.trim(), "UTF-8"))).optJSONArray("results")?.optJSONObject(0)
                if (a == null) null else { val n = a.optString("name", name); Prefs(app).spot(a.getDouble("latitude"), a.getDouble("longitude"), n); n }
            } catch (e: Exception) { null }
            main.post { forget(); done(r) }
        }.start()
    }

    /** 앱을 켰을 때 대략적인 현재 위치를 받아 둠 (권한이 있을 때만) */
    @android.annotation.SuppressLint("MissingPermission")
    fun locate(c: Context, done: (Boolean) -> Unit) {
        val app = c.applicationContext
        if (app.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) { done(false); return }
        val lm = app.getSystemService(LocationManager::class.java)
        fun ok(l: Location) { Prefs(app).spot(l.latitude, l.longitude, ""); done(true) }
        val old = lm.allProviders.mapNotNull { try { lm.getLastKnownLocation(it) } catch (e: Exception) { null } }.maxByOrNull { it.time }
        if (old != null && System.currentTimeMillis() - old.time < 6 * 3600_000L) { ok(old); return }
        val pv = listOf(LocationManager.NETWORK_PROVIDER, "fused", LocationManager.GPS_PROVIDER).firstOrNull { try { lm.isProviderEnabled(it) } catch (e: Exception) { false } }
        if (pv == null) { if (old != null) ok(old) else done(false); return }
        var fin = false
        val ls = object : android.location.LocationListener {
            override fun onLocationChanged(l: Location) { if (!fin) { fin = true; lm.removeUpdates(this); ok(l) } }
            @Deprecated("옛 안드로이드용") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        }
        try { lm.requestLocationUpdates(pv, 0L, 0f, ls, Looper.getMainLooper()) } catch (e: Exception) { done(false); return }
        main.postDelayed({ if (!fin) { fin = true; lm.removeUpdates(ls); if (old != null) ok(old) else done(false) } }, 15000)
    }
}
