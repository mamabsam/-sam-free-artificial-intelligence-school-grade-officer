package ir.sam.aim

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class AimService : AccessibilityService() {

    companion object {
        @Volatile var alive = false
        @Volatile var flickPx = 55f
        var inst: AimService? = null
    }

    override fun onServiceConnected() { alive = true; inst = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { alive = false; inst = null; super.onDestroy() }

    fun fire(x: Float, y: Float) {
        if (!alive) return
        val up = flickPx.coerceIn(10f, 400f)
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(
                Path().apply { moveTo(x, y); lineTo(x, y - up) }, 0, 45))
            .addStroke(GestureDescription.StrokeDescription(
                Path().apply { moveTo(x, y); lineTo(x, y + 1f) }, 70, 45))
            .build()
        runCatching { dispatchGesture(g, null, null) }
    }
}
