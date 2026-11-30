package in.bharatai.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * User-enabled screen reader foundation adapted from Open Jarvis (MIT).
 * It only exposes the active window's visible accessibility text.
 * It does not tap, type, submit forms, or collect data in the background.
 */
class BharatAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 250
        }
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    fun readActiveWindowText(): String {
        val root = rootInActiveWindow ?: return ""
        return try {
            buildString { appendNodeText(root, this) }.trim()
        } finally {
            root.recycle()
        }
    }

    private fun appendNodeText(node: AccessibilityNodeInfo, out: StringBuilder) {
        if (!node.isVisibleToUser) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let {
            if (out.isNotEmpty()) out.append('\n')
            out.append(it)
        }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let {
            if (out.isNotEmpty()) out.append('\n')
            out.append(it)
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            try { appendNodeText(child, out) } finally { child.recycle() }
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: BharatAccessibilityService? = null
            private set
    }
}
