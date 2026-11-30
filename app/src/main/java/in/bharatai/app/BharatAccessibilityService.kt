package `in`.bharatai.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import org.json.JSONObject

/**
 * User-enabled screen reader foundation adapted from Open Jarvis (MIT).
 * It reads visible Chrome text and supports explicit, label-matched text filling.
 * It never submits forms, clicks consent/payment controls, or collects in background.
 */
class BharatAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            packageNames = arrayOf(CHROME_PACKAGE)
            notificationTimeout = 250
        }
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!captureEnabled || event == null) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastCaptureAt < 300L) return
        val root = rootInActiveWindow ?: return
        try {
            val packageName = root.packageName?.toString().orEmpty()
            // Capture only the foreground Chrome page during an explicitly enabled task.
            if (packageName != CHROME_PACKAGE) return
            lastCaptureAt = now
            val text = buildString { appendNodeText(root, this) }
                .trim()
                .take(MAX_CAPTURE_CHARS)
            lastForegroundPackage = packageName
            lastPageText = text
            val queuedFields = pendingFillJson
            if (queuedFields.isNotBlank()) processQueuedFill(root, queuedFields)
        } finally {
            root.recycle()
        }
    }

    override fun onInterrupt() = Unit

    /** Returns only the latest in-memory Chrome accessibility snapshot for the active task. */
    fun readActiveWindowText(): String =
        if (captureEnabled && lastForegroundPackage == CHROME_PACKAGE) lastPageText else ""

    @Synchronized
    private fun processQueuedFill(root: AccessibilityNodeInfo, queuedFields: String) {
        val result = runCatching {
            BharatFormFillEngine.fill(root, queuedFields)
        }.getOrElse {
            JSONObject().put("ok", false).put("error", "fill_failed").toString()
        }
        val parsed = runCatching { JSONObject(result) }.getOrNull() ?: return
        val resultItems = parsed.optJSONArray("results") ?: JSONArray()
        for (i in 0 until resultItems.length()) {
            val item = resultItems.optJSONObject(i) ?: continue
            val label = item.optString("label")
            val status = item.optString("status")
            if (label.isNotBlank()) cumulativeFillResults[label] = status
        }
        pendingFillAttempts++
        val original = runCatching { JSONArray(pendingOriginalFields) }.getOrNull() ?: JSONArray()
        val remaining = JSONArray()
        for (i in 0 until original.length()) {
            val field = original.optJSONObject(i) ?: continue
            val label = field.optString("label")
            if (cumulativeFillResults[label] == "not_found") remaining.put(field)
        }
        if (remaining.length() > 0 && pendingFillAttempts < MAX_FILL_RETRIES) {
            pendingFillJson = remaining.toString()
            return
        }
        val finalResults = JSONArray()
        var filledCount = 0
        for (i in 0 until original.length()) {
            val field = original.optJSONObject(i) ?: continue
            val label = field.optString("label")
            val status = cumulativeFillResults[label] ?: "not_found"
            if (status == "filled") filledCount++
            finalResults.put(JSONObject().put("label", label).put("status", status))
        }
        lastFillResult = JSONObject()
            .put("ok", true)
            .put("filled", filledCount)
            .put("requested", original.length())
            .put("results", finalResults)
            .put("submit_performed", false)
            .toString()
        pendingFillJson = ""
        pendingOriginalFields = ""
        pendingFillAttempts = 0
        cumulativeFillResults.clear()
    }

    /** Queue a reviewed fill; execution waits until the user returns to Chrome. */
    @Synchronized
    fun queueChromeFields(fieldsJson: String): String {
        if (!captureEnabled) return """{"ok":false,"error":"browser_assist_not_enabled"}"""
        if (fieldsJson.isBlank() || fieldsJson.length > 20000) {
            return """{"ok":false,"error":"invalid_fields"}"""
        }
        val parsed = runCatching { JSONArray(fieldsJson) }.getOrNull()
            ?: return """{"ok":false,"error":"invalid_fields"}"""
        if (parsed.length() == 0 || parsed.length() > 40) {
            return """{"ok":false,"error":"invalid_fields"}"""
        }
        pendingFillJson = fieldsJson
        pendingOriginalFields = fieldsJson
        pendingFillAttempts = 0
        cumulativeFillResults.clear()
        lastFillResult = ""
        return """{"ok":true,"queued":true,"message":"Return to Chrome to fill visible fields"}"""
    }

    fun readLastFillResult(): String = lastFillResult



    /** Stop capture and immediately clear the transient page snapshot. */
    @Synchronized
    fun stopBrowserAssist() {
        captureEnabled = false
        lastPageText = ""
        lastForegroundPackage = ""
        lastCaptureAt = 0L
        pendingFillJson = ""
        pendingOriginalFields = ""
        pendingFillAttempts = 0
        cumulativeFillResults.clear()
        lastFillResult = ""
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
        stopBrowserAssist()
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
        @Volatile private var pendingFillJson = ""
        @Volatile private var pendingOriginalFields = ""
        @Volatile private var pendingFillAttempts = 0
        private const val MAX_FILL_RETRIES = 5
        private val cumulativeFillResults = java.util.concurrent.ConcurrentHashMap<String, String>()
        @Volatile private var lastFillResult = ""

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
                pendingFillJson = ""
                pendingOriginalFields = ""
                pendingFillAttempts = 0
                cumulativeFillResults.clear()
                lastFillResult = ""
            }
        }
    }
}
