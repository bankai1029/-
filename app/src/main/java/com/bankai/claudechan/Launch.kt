package com.bankai.claudechan

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri

/** 다른 앱 열기 */
object Launch {
    const val CLAUDE = "com.anthropic.claude"

    private fun intent(c: Context, pkg: String): Intent? = c.packageManager.getLaunchIntentForPackage(pkg)
    fun hasClaude(c: Context) = intent(c, CLAUDE) != null
    private fun go(c: Context, i: Intent): Boolean = try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
    fun claude(c: Context) { val i = intent(c, CLAUDE); if (i == null || !go(c, i)) web(c, "https://claude.ai") }
    fun web(c: Context, u: String) = go(c, Intent(Intent.ACTION_VIEW, Uri.parse(u)))
    fun app(c: Context, pkg: String) = intent(c, pkg)?.let { go(c, it) } ?: false
    fun name(c: Context, pkg: String): String = try { c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
    fun icon(c: Context, pkg: String): Drawable? = try { c.packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }
    /** 홈 화면에 있는 앱 목록 (이름순) */
    fun all(c: Context): List<Pair<String, String>> = c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.activityInfo.packageName to it.loadLabel(c.packageManager).toString() }.filter { it.first != c.packageName }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
}
