package com.xnremote.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import org.json.JSONObject

/**
 * Remote gestures are disabled by default. The device owner must enable this service
 * in Android Settings and explicitly arm control for the current approved session.
 * Only bounded tap/swipe gestures are accepted; no text, key, or content extraction.
 */
class RemoteAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        armed = false
        activeService = null
        super.onDestroy()
    }

    private fun performApprovedGesture(command: JSONObject): Boolean {
        if (!armed) return false
        val width = resources.displayMetrics.widthPixels.toFloat()
        val height = resources.displayMetrics.heightPixels.toFloat()
        val type = command.optString("type")
        val x = command.optDouble("x", -1.0)
        val y = command.optDouble("y", -1.0)
        val x2 = command.optDouble("x2", x)
        val y2 = command.optDouble("y2", y)
        if (!valid(x, y) || !valid(x2, y2)) return false

        val path = Path().apply {
            moveTo((x * width).toFloat(), (y * height).toFloat())
            if (type == "swipe") lineTo((x2 * width).toFloat(), (y2 * height).toFloat())
            else if (type != "tap") return false
        }
        val duration = if (type == "swipe") command.optLong("durationMs", 350L).coerceIn(100L, 800L) else 60L
        val stroke = GestureDescription.StrokeDescription(path, 0L, duration)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun valid(value: Double, other: Double): Boolean =
        value.isFinite() && other.isFinite() && value in 0.0..1.0 && other in 0.0..1.0

    companion object {
        @Volatile private var activeService: RemoteAccessibilityService? = null
        @Volatile private var armed = false

        fun setRemoteControlArmed(enabled: Boolean) {
            armed = enabled && activeService != null
        }

        fun isServiceConnected(): Boolean = activeService != null
        fun isRemoteControlArmed(): Boolean = armed && activeService != null

        /** Internal WebRTC data-channel entry point. Call only after approved pairing. */
        fun receiveRemoteGesture(raw: String): Boolean {
            if (!isRemoteControlArmed() || raw.length > 1024) return false
            return try {
                activeService?.performApprovedGesture(JSONObject(raw)) == true
            } catch (_: Exception) {
                false
            }
        }
    }
}
