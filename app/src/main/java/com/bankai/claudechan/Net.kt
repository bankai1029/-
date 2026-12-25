package com.bankai.claudechan

import android.content.Context
import android.graphics.Point
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

/**
 * 창 밖에 닿은 두 번째 손가락을 받는 그물.
 * 안드로이드 15까지는 첫 손가락을 받은 창이 두 번째 손가락도 받았는데, 16부터는 손가락마다 그 자리에 있는 창으로 보낸다.
 * 클로드짱이 작으면 두 손가락이 다 몸 위에 올라가지 않으므로, 첫 손가락이 닿아 있는 동안에만 뒤에 투명한 판을 편다.
 * 쉬는 동안에는 1px 에 투명도 0, 손길 안 받음이라서 다른 앱에는 없는 것과 같다.
 */
class Net(ctx: Context, private val wm: WindowManager, make: (Int) -> WindowManager.LayoutParams, onTouch: (MotionEvent) -> Boolean) {
    val view = View(ctx)
    val q = make(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).apply { title = "클로드짱 그물"; width = 1; height = 1; alpha = 0f }
    private var open = false

    init { view.setOnTouchListener { _, e -> if (!onTouch(e)) fold(); true } }

    fun spread(s: Point) {
        if (open) return
        // 투명도는 1 이어야 한다. 요즘 안드로이드(17, 삼성)는 흐린 창에는 손길을 보내지 않는다. 그리는 게 없으니 눈에는 안 보임
        open = true; q.width = s.x; q.height = s.y; q.alpha = 1f; q.flags = q.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv(); push()
    }
    fun fold() {
        if (!open) return
        open = false; q.width = 1; q.height = 1; q.alpha = 0f; q.flags = q.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; push()
    }
    private fun push() { if (view.isAttachedToWindow) try { wm.updateViewLayout(view, q) } catch (_: Exception) {} }
}
