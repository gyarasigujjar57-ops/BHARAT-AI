package `in`.bharatai.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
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
        if (captureEnabled) showAssistOverlay()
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
            updateAssistOverlay("Chrome पेज पढ़ा गया · 0 अक्षर। BHARAT AI में सवाल भेजकर निर्देश लें।")
            val queuedFields = pendingFillJson
            if (queuedFields.isNotBlank()) {
                updateAssistOverlay("जाँची हुई जानकारी के लिए मिलते-जुलते फॉर्म फ़ील्ड खोजे जा रहे हैं…")
                processQueuedFill(root, queuedFields)
            }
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
        updateAssistOverlay("फॉर्म फ़ील्ड की जाँच पूरी। BHARAT AI में लौटकर परिणाम देखें।")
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
        updateAssistOverlayFromApp("आपकी जाँची हुई जानकारी कतार में है। Chrome में खुले फॉर्म पर सामान्य टेक्स्ट/टिक बॉक्स मिलान होगा।")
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
        Handler(Looper.getMainLooper()).post { removeAssistOverlay() }
    }

    private var overlayView: View? = null
    private var overlayStatus: TextView? = null
    private var overlayDetails: TextView? = null
    private var overlayExpanded = true
    private var overlayParams: WindowManager.LayoutParams? = null

    private fun showAssistOverlay() {
        if (overlayView != null) return
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(205, 215, 226))
            }
            elevation = dp(8).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "BHARAT AI · LIVE FORM"
            textSize = 13f
            setTextColor(Color.rgb(20, 35, 52))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val minimize = Button(this).apply {
            text = "−"
            isAllCaps = false
            setOnClickListener {
                overlayExpanded = !overlayExpanded
                overlayDetails?.visibility = if (overlayExpanded) View.VISIBLE else View.GONE
                overlayStatus?.visibility = if (overlayExpanded) View.VISIBLE else View.GONE
                text = if (overlayExpanded) "−" else "+"
            }
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(40), 1f))
        header.addView(minimize, LinearLayout.LayoutParams(dp(44), dp(40)))
        header.setOnTouchListener(object : View.OnTouchListener {
            var startX = 0
            var startY = 0
            var touchX = 0f
            var touchY = 0f
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val params = overlayParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = params.x
                        startY = params.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = startX + (touchX - event.rawX).toInt()
                        params.y = startY + (event.rawY - touchY).toInt()
                        runCatching { manager.updateViewLayout(panel, params) }
                        return true
                    }
                }
                return false
            }
        })
        overlayStatus = TextView(this).apply {
            text = "सरकारी वेबसाइट पढ़ने के लिए तैयार।"
            textSize = 12f
            setTextColor(Color.rgb(45, 58, 72))
            setPadding(0, dp(6), 0, dp(6))
        }
        overlayDetails = TextView(this).apply {
            text = "केवल स्पष्ट रूप से जाँची गई जानकारी पर काम होगा। OTP, CAPTCHA, भुगतान, घोषणा और अंतिम Submit आपके नियंत्रण में रहेंगे।"
            textSize = 11f
            setTextColor(Color.rgb(80, 92, 106))
        }
        val stop = Button(this).apply {
            text = "सहायता रोकें"
            isAllCaps = false
            setOnClickListener { stopBrowserAssist() }
        }
        panel.addView(header)
        panel.addView(overlayStatus)
        panel.addView(overlayDetails)
        panel.addView(stop)
        val params = WindowManager.LayoutParams(
            dp(280), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(120)
        }
        runCatching {
            manager.addView(panel, params)
            overlayView = panel
            overlayParams = params
        }
    }

    fun updateAssistOverlayFromApp(message: String) {
        Handler(Looper.getMainLooper()).post { updateAssistOverlay(message) }
    }

    private fun updateAssistOverlay(message: String) {
        overlayStatus?.text = message.take(300)
    }

    private fun removeAssistOverlay() {
        val view = overlayView ?: return
        runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view) }
        overlayView = null
        overlayStatus = null
        overlayDetails = null
        overlayParams = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun appendNodeText(node: AccessibilityNodeInfo, out: StringBuilder) {
        if (!node.isVisibleToUser || isSensitiveNode(node)) return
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

    /**
     * Never forward password/PIN or Android-marked sensitive accessibility nodes to Mika.
     * Adapted from the MIT-licensed Jarvis ScreenReader privacy filter.
     */
    private fun isSensitiveNode(node: AccessibilityNodeInfo): Boolean {
        if (node.isPassword) return true
        val type = node.inputType
        val variation = type and InputType.TYPE_MASK_VARIATION
        val passwordInput = when (type and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
        if (passwordInput) return true
        return Build.VERSION.SDK_INT >= 34 && node.isAccessibilityDataSensitive
    }

    override fun onDestroy() {
        stopBrowserAssist()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private const val CHROME_PACKAGE = "com.android.chrome"
        private const val MAX_CAPTURE_CHARS = 30000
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
            instance?.let { service -> Handler(Looper.getMainLooper()).post { service.showAssistOverlay() } }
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
