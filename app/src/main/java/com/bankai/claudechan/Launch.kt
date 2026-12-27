package com.bankai.claudechan

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle

/** 다른 앱 열기 */
object Launch {
    private fun intent(c: Context, pkg: String): Intent? = c.packageManager.getLaunchIntentForPackage(pkg)
    fun has(c: Context, w: Who) = intent(c, w.home) != null
    private fun go(c: Context, i: Intent, o: Bundle? = null): Boolean = try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), o); true } catch (e: Exception) { false }
    /** 그 사람의 앱(Claude, Gemini)을 엶. 없으면 웹으로. 앞에서 이미 화면을 덮고 있으므로 새 화면은 조용히 나타나게 함 */
    fun home(c: Context, w: Who) { val i = intent(c, w.home); val o = try { ActivityOptions.makeCustomAnimation(c, android.R.anim.fade_in, android.R.anim.fade_out).toBundle() } catch (e: Exception) { null }; if (i == null || !go(c, i, o)) page(c, w.web) }
    /** 문지기(DoorActivity)를 거쳐서 엶 */
    fun door(c: Context, w: Who) { if (!go(c, Intent(c, DoorActivity::class.java).putExtra("who", w.ordinal).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))) home(c, w) }
    /** 늘 쓰는 브라우저로 엶. 그냥 열면 구글 앱 같은 데서 가로챘다가 바로 닫히는 폰이 있음 */
    private fun page(c: Context, u: String): Boolean { val b = c.packageManager.resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName; return (b != null && b != "android" && go(c, Intent(Intent.ACTION_VIEW, Uri.parse(u)).setPackage(b))) || web(c, u) }
    fun web(c: Context, u: String) = go(c, Intent(Intent.ACTION_VIEW, Uri.parse(u)))
    fun app(c: Context, pkg: String) = intent(c, pkg)?.let { go(c, it) } ?: false
    fun name(c: Context, pkg: String): String = try { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
    fun icon(c: Context, pkg: String): Drawable? = try { c.packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }
    /** 홈 화면에 있는 앱 목록 (이름순) */
    fun all(c: Context): List<Pair<String, String>> = c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName to it.loadLabel(c.packageManager).toString() }.filter { it.first != c.packageName }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
}
