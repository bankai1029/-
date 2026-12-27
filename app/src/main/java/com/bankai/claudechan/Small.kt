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
    override fun onStartListening() { qsTile?.apply { state = if (FloatService.running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; label = Prefs(this@FloatTile).who.label; updateTile() } }
    override fun onClick() {
        // 알림창을 닫으면서 켜고 끔
        val i = Intent(this, ShortcutActivity::class.java).setAction(ShortcutActivity.FLOAT).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 9, i, android.app.PendingIntent.FLAG_IMMUTABLE)) else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(i)
    }
    companion object { fun refresh(c: Context) = try { requestListeningState(c, ComponentName(c, FloatTile::class.java)) } catch (_: Exception) {} }
}

/**
 * 문지기: 화면을 덮어 둔 동안 앱을 열어 주고 그 뒤에 서 있다가, 새 앱이 화면을 다 덮으면(onStop) 알려 줌.
 * 언제 떴는지 알아내는 데 아무 권한도 필요 없는 방법. 스스로는 투명해서 보이지 않는다
 */
class DoorActivity : android.app.Activity() {
    private var sent = false
    override fun onCreate(b: android.os.Bundle?) { super.onCreate(b); if (b != null) finish() }
    override fun onResume() { super.onResume(); if (isFinishing) return; if (sent) finish() else { sent = true; Launch.home(this, Who.of(intent.getIntExtra("who", 0))) } }
    override fun onStop() { super.onStop(); if (sent) passed?.invoke(); passed = null; finish() }
    companion object { var passed: (() -> Unit)? = null }
}

/** 화면 없이 할 일만 하고 사라짐: 앱 아이콘 바로가기, 빠른 설정 단추, 알림의 '말 걸기' */
class ShortcutActivity : android.app.Activity() {
    override fun onCreate(b: android.os.Bundle?) {
        super.onCreate(b)
        when (intent.action) {
            MainActivity.CLAUDE -> go(Who.CLAUDE); MainActivity.GEMINI -> go(Who.GEM)
            FLOAT -> if (!FloatService.toggle(this)) startActivity(Intent(this, MainActivity::class.java).setAction(FLOAT))
            FloatService.ASK -> if (FloatService.running) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ FloatService.inst?.run { comeOut(false); openInput() } }, 350) else startActivity(Intent(this, MainActivity::class.java).setAction(MainActivity.TALK))
        }
        finish()
    }
    /** 나와 있는 사람의 앱이면 그 사람의 장면을 보여 주면서 열고, 상대방의 앱이면 한마디 하고 엶 */
    private fun go(w: Who) {
        val p = Prefs(this); val f = FloatService.inst; val main = android.os.Handler(android.os.Looper.getMainLooper())
        if (f != null) main.postDelayed({ f.visit(w) }, 350) else if (p.who == w && p.leap) startActivity(Intent(this, MainActivity::class.java).setAction(if (w == Who.GEM) MainActivity.GEMINI else MainActivity.CLAUDE)) else Launch.home(this, w)
    }
    companion object { const val FLOAT = "com.bankai.claudechan.FLOAT" }
}
