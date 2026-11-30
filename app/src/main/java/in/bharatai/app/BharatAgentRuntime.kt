package `in`.bharatai.app

import android.webkit.JavascriptInterface
import org.json.JSONObject
import java.util.Locale

/**
 * BHARAT AI's in-process service-task coordinator.
 *
 * This is the narrow adapter boundary for the later Mika runtime port. It does
 * not claim to contain Mika's AgentLoop and does not automate websites yet.
 * It only tracks a user-requested task and reports its state to the existing chat.
 */
internal class BharatAgentRuntime {
    data class Snapshot(
        val state: String,
        val category: String,
        val summary: String
    )

    @Volatile
    private var current = Snapshot("idle", "none", "")

    @Synchronized
    fun start(categoryInput: String, summaryInput: String): Snapshot {
        val category = categoryInput.trim().lowercase(Locale.ROOT)
        val allowed = setOf(
            "pan", "emitra", "certificate", "recruitment",
            "scholarship", "pension", "farmer", "vehicle", "other"
        )
        val safeCategory = if (category in allowed) category else "other"
        val summary = summaryInput.trim().take(240)
        current = Snapshot(
            state = if (summary.isBlank()) "needs_details" else "planning",
            category = safeCategory,
            summary = summary
        )
        return current
    }

    @Synchronized
    fun stop(): Snapshot {
        current = Snapshot("stopped", current.category, current.summary)
        return current
    }

    fun snapshot(): Snapshot = current
}

/**
 * Restricted JavaScript bridge used only by BHARAT AI's bundled chat UI.
 * No document values, credentials, arbitrary URLs, or submit actions cross it.
 */
internal class BharatAgentJsBridge(
    private val runtime: BharatAgentRuntime
) {
    @JavascriptInterface
    fun startServiceTask(category: String?, summary: String?): String {
        val snapshot = runtime.start(category.orEmpty(), summary.orEmpty())
        return snapshot.toJson()
    }

    @JavascriptInterface
    fun stopServiceTask(): String = runtime.stop().toJson()

    @JavascriptInterface
    fun getServiceTaskState(): String = runtime.snapshot().toJson()

    private fun BharatAgentRuntime.Snapshot.toJson(): String = JSONObject()
        .put("state", state)
        .put("category", category)
        .put("summary", summary)
        .toString()
}
