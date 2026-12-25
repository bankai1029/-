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
    override fun onReceive(c: Context, i: Intent) { val p = Prefs(c); if (i.action == Intent.ACTION_BOOT_COMPLETED && p.boot && p.floating) FloatService.start(c) }
}

/** 빠른 설정 창의 버튼 */
class FloatTile : TileService() {
    override fun onStartListening() { qsTile?.apply { state = if (FloatService.running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; label = "클로드짱"; updateTile() } }
    override fun onClick() {
        if (!FloatService.toggle(this)) {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 9, i, android.app.PendingIntent.FLAG_IMMUTABLE)) else @Suppress("DEPRECATION") startActivityAndCollapse(i)
        }
    }
    companion object { fun refresh(c: Context) = try { requestListeningState(c, ComponentName(c, FloatTile::class.java)) } catch (_: Exception) {} }
}

/** 앱 아이콘을 길게 눌렀을 때 나오는 바로가기 */
class ShortcutActivity : android.app.Activity() {
    override fun onCreate(b: android.os.Bundle?) {
        super.onCreate(b)
        when (intent.action) { "com.bankai.claudechan.CLAUDE" -> Launch.claude(this); "com.bankai.claudechan.FLOAT" -> if (!FloatService.toggle(this)) startActivity(Intent(this, MainActivity::class.java)) }
        finish()
    }
}
