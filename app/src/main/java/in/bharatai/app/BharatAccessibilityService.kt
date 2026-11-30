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

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!captureEnabled || event == null) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastCaptureAt < 300L) return
        lastCaptureAt = now
        val root = rootInActiveWindow ?: return
        try {
            val packageName = root.packageName?.toString().orEmpty()
            // Capture only the foreground Chrome page during an explicitly enabled task.
            if (packageName != CHROME_PACKAGE) return
            val text = buildString { appendNodeText(root, this) }
                .trim()
                .take(MAX_CAPTURE_CHARS)
            lastForegroundPackage = packageName
            lastPageText = text
            lastCaptureAt = now
        } finally {
            root.recycle()
        }
    }

    override fun onInterrupt() = Unit

    /** Returns only the latest in-memory Chrome accessibility snapshot for the active task. */
    fun readActiveWindowText(): String =
        if (captureEnabled && lastForegroundPackage == CHROME_PACKAGE) lastPageText else ""

    /** Stop capture and immediately clear the transient page snapshot. */
    fun stopBrowserAssist() {
        captureEnabled = false
        lastPageText = ""
        lastForegroundPackage = ""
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
        private const val CHROME_PACKAGE = "com.android.chrome"
        private const val MAX_CAPTURE_CHARS = 12000
        @Volatile private var captureEnabled = false
        @Volatile private var lastPageText = ""
        @Volatile private var lastForegroundPackage = ""
        @Volatile private var lastCaptureAt = 0L

        @Volatile var instance: BharatAccessibilityService? = null
            private set

        /** Must be enabled by an explicit user action for a form task. */
        fun startBrowserAssist() {
            lastPageText = ""
            lastForegroundPackage = ""
            captureEnabled = true
        }

        fun stopBrowserAssist() {
            instance?.stopBrowserAssist() ?: run {
                captureEnabled = false
                lastPageText = ""
                lastForegroundPackage = ""
            }
        }
    }
}
