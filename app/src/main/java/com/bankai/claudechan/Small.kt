package com.bankai.claudechan

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** 폰을 켜면 둥둥 모드를 다시 띄움 (설정에서 켠 경우만) */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { val p = Prefs(c); if (i.action == Intent.ACTION_BOOT_COMPLETED && p.boot && p.floating) FloatService.start(c, false) }
}

/** 빠른 설정 창의 버튼 */
class FloatTile : TileService() {
    override fun onStartListening() { qsTile?.apply { state = if (FloatService.running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; label = "클로드짱"; updateTile() } }
    override fun onClick() {
        // 알림창을 닫으면서 켜고 끔
        val i = Intent(this, ShortcutActivity::class.java).setAction(ShortcutActivity.FLOAT).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 9, i, android.app.PendingIntent.FLAG_IMMUTABLE)) else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(i)
    }
    companion object { fun refresh(c: Context) = try { requestListeningState(c, ComponentName(c, FloatTile::class.java)) } catch (_: Exception) {} }
}

/** 화면 없이 할 일만 하고 사라짐: 앱 아이콘 바로가기, 빠른 설정 단추, 알림의 '말 걸기' */
class ShortcutActivity : android.app.Activity() {
    override fun onCreate(b: android.os.Bundle?) {
        super.onCreate(b)
        when (intent.action) {
            MainActivity.CLAUDE -> { val f = FloatService.inst; if (!Prefs(this).kiss) Launch.claude(this) else if (f != null) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ f.kiss { Launch.claude(f) } }, 350) else startActivity(Intent(this, MainActivity::class.java).setAction(MainActivity.CLAUDE)) }
            FLOAT -> if (!FloatService.toggle(this)) startActivity(Intent(this, MainActivity::class.java).setAction(FLOAT))
            FloatService.ASK -> if (FloatService.running) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ FloatService.inst?.run { comeOut(false); openInput() } }, 350) else startActivity(Intent(this, MainActivity::class.java).setAction(MainActivity.TALK))
        }
        finish()
    }
    companion object { const val FLOAT = "com.bankai.claudechan.FLOAT" }
}
