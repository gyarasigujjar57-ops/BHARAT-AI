package `in`.bharatai.app

import android.webkit.JavascriptInterface
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors

/** BHARAT AI service-task coordinator; Mika is an internal engine, not a second app. */
internal class BharatAgentRuntime {
    data class Snapshot(val state: String, val category: String, val summary: String)
    @Volatile private var current = Snapshot("idle", "none", "")

    @Synchronized
    fun start(categoryInput: String, summaryInput: String): Snapshot {
        val category = categoryInput.trim().lowercase(Locale.ROOT)
        val summary = summaryInput.trim().take(240)
        val catalogueMatch = BharatServiceCatalog.findMatches("$category $summary", 1).firstOrNull()
        val allowed = BharatServiceCatalog.services.map { it.id }.toSet() + setOf("certificate", "other")
        val safeCategory = when {
            category in allowed -> category
            catalogueMatch != null -> catalogueMatch.service.id
            else -> "other"
        }
        current = Snapshot(if (summary.isBlank()) "needs_details" else "planning", safeCategory, summary)
        return current
    }

    @Synchronized
    fun stop(): Snapshot {
        current = Snapshot("stopped", current.category, current.summary)
        return current
    }

    fun snapshot(): Snapshot = current
}

/** JS bridge: task state plus asynchronous execution through Mika's real AgentLoop. */
internal class BharatAgentJsBridge(
    private val tasks: BharatAgentRuntime,
    private val mika: MikaAgentRuntime,
    private val offlineAgent: OfflineAgentRuntime,
    private val onOpenAccessibilitySettings: () -> Unit,
    private val onOpenChromeUrl: (String) -> Unit,
    private val onMikaReply: (String, Boolean, String) -> Unit
) {
    private val executor = Executors.newSingleThreadExecutor()

    @JavascriptInterface
    fun getOfflineAgentStatus(): String = offlineAgent.status()

    @JavascriptInterface
    fun runOfflineAgentCommand(command: String?): String = offlineAgent.execute(command)

    @JavascriptInterface
    fun startServiceTask(category: String?, summary: String?): String =
        tasks.start(category.orEmpty(), summary.orEmpty()).toJson()

    @JavascriptInterface
    fun stopServiceTask(): String = tasks.stop().toJson()

    @JavascriptInterface
    fun getServiceTaskState(): String = tasks.snapshot().toJson()

    @JavascriptInterface
    fun startChromePageRead(): String {
        BharatAccessibilityService.startBrowserAssist()
        return if (BharatAccessibilityService.instance != null) "enabled" else "permission_required"
    }

    @JavascriptInterface
    fun readChromePage(): String =
        BharatAccessibilityService.instance?.readActiveWindowText().orEmpty().take(30000)

    @JavascriptInterface
    fun openAccessibilitySettings(): String {
        onOpenAccessibilitySettings()
        return "opened"
    }

    @JavascriptInterface
    fun openChromeUrl(url: String?): String {
        val parsed = runCatching { android.net.Uri.parse(url.orEmpty()) }.getOrNull()
            ?: return "invalid_url"
        if (!parsed.scheme.equals("https", ignoreCase = true) || parsed.host.isNullOrBlank()) {
            return "https_only"
        }
        onOpenChromeUrl(parsed.toString())
        return "opening"
    }

    @JavascriptInterface
    fun fillChromeFields(fieldsJson: String?): String {
        val service = BharatAccessibilityService.instance
            ?: return JSONObject().put("ok", false).put("error", "accessibility_permission_required").toString()
        return service.queueChromeFields(fieldsJson.orEmpty().take(20000))
    }

    @JavascriptInterface
    fun getChromeFillResult(): String =
        BharatAccessibilityService.instance?.readLastFillResult().orEmpty()

    @JavascriptInterface
    fun updateFormOverlayStatus(message: String?): String {
        BharatAccessibilityService.instance?.updateAssistOverlayFromApp(message.orEmpty().take(300))
        return "updated"
    }

    @JavascriptInterface
    fun stopChromePageRead(): String {
        BharatAccessibilityService.stopBrowserAssist()
        return "stopped"
    }

    @JavascriptInterface
    fun runMikaChat(requestId: String?, question: String?, historyJson: String?, pageText: String?): String {
        val id = requestId.orEmpty().take(100)
        val prompt = question.orEmpty().take(30000)
        val history = historyJson.orEmpty().take(48000)
        val page = pageText.orEmpty().take(30000)
        if (id.isBlank() || prompt.isBlank()) return "invalid"
        executor.execute {
            try {
                onMikaReply(id, true, mika.answer(prompt, history, page))
            } catch (e: Exception) {
                onMikaReply(id, false, e.message ?: "Mika Agent अनुरोध पूरा नहीं कर पाया।")
            }
        }
        return "started"
    }

    fun shutdown() { executor.shutdownNow() }

    private fun BharatAgentRuntime.Snapshot.toJson(): String = JSONObject()
        .put("state", state).put("category", category).put("summary", summary).toString()
}
