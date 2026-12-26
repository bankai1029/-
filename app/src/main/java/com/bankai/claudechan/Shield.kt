package com.bankai.claudechan

import android.graphics.Rect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.min

/**
 * 가로막을 때 설 자리. 야한 부분이 몸과 팔에 가려지게 얼굴 자리와 팔 각도를 정한다.
 * x, y: 얼굴 가운데(화면 비율), raise: 팔을 드는 각도(도), m: 1m 가 몇 px 로 보이는지(render.cpp 의 settle 과 같은 값)
 */
class Shield(val x: Float, val y: Float, val raise: Float, val m: Float, private val w: Int, private val h: Int) {
    /** 머리 꼭대기와 턱 밑 (px) */
    val top get() = y * h - .150f * m
    val chin get() = y * h + .115f * m
    /** 머리 옆 (px) */
    fun side(right: Boolean) = x * w + (if (right) .165f else -.165f) * m

    companion object {
        fun at(w: Int, h: Int, r: Rect?): Shield = at(w, h, r?.exactCenterX() ?: (w * .5f), r?.exactCenterY() ?: (h * .48f))
        fun at(w: Int, h: Int, cx: Float, cy: Float): Shield {
            val land = w > h; val m = 1.70f * (if (land) h * .78f else min(w.toFloat(), h * .60f)) * 1.036f; val u = cx / w; val v = cy / h
            val x = if (land) u.coerceIn(.26f, .74f) else .5f + ((u - .5f) * .5f).coerceIn(-.12f, .12f)
            val y = if (land) (v - .20f).coerceIn(.30f, .36f) else (v - .16f).coerceIn(.20f, .42f)
            // 어깨보다 위에 있으면 팔을 치켜들고, 한참 아래에 있으면 조금 내림
            val a = atan2((y * h + .13f * m) - cy, .30f * m) * 180f / PI.toFloat(); return Shield(x, y, if (a > 0) min(a, 34f) else (a * .3f).coerceAtLeast(-12f), m, w, h)
        }
    }
}
