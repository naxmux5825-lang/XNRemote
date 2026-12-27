package com.xnremote.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Android accessibility entry point.
 * Gesture dispatch must only be connected to an authenticated, user-approved session.
 * No network command receiver is implemented in this starter.
 */
class RemoteAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no event collection or remote forwarding in the starter.
    }

    override fun onInterrupt() = Unit
}
