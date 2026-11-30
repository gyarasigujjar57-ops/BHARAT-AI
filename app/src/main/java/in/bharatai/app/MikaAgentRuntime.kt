package `in`.bharatai.app

import com.wangzan101.mika.core.agent.AgentLoop
import com.wangzan101.mika.core.agent.TaskState
import com.wangzan101.mika.core.assembly.toolDispatcher
import com.wangzan101.mika.core.model.Capabilities
import com.wangzan101.mika.core.model.ChatModel
import com.wangzan101.mika.core.model.Message
import com.wangzan101.mika.core.model.ModelError
import com.wangzan101.mika.core.model.ModelReply
import com.wangzan101.mika.core.model.Part
import com.wangzan101.mika.core.model.Role
import com.wangzan101.mika.core.model.StopReason
import com.wangzan101.mika.core.screen.uistate.ActionResult
import com.wangzan101.mika.core.screen.uistate.ScreenPort
import com.wangzan101.mika.core.screen.uistate.ScreenSnapshot
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Runs Mika's real AgentLoop inside BHARAT AI.
 * The model call is routed through the existing Cloudflare Worker; no Gemini key is stored in the APK.
 * Device and web tools remain unavailable until real Android/WebView ports are attached.
 */
internal class MikaAgentRuntime(private val webPort: MikaReadOnlyWebPort) {
    fun answer(question: String, historyJson: String): String {
        val history = runCatching { JSONArray(historyJson) }.getOrDefault(JSONArray())
        val transcript = buildString {
            val start = (history.length() - 12).coerceAtLeast(0)
            for (i in start until history.length()) {
                val item = history.optJSONObject(i) ?: continue
                val role = if (item.optString("role") == "model") "BHARAT AI" else "User"
                val parts = item.optJSONArray("parts") ?: JSONArray()
                val text = parts.optJSONObject(0)?.optString("text").orEmpty().take(2500)
                if (text.isNotBlank()) append(role).append(": ").append(text).append("\n\n")
            }
        }
        val priorContext = if (transcript.isBlank()) "" else
            "Previous conversation (for context only):\n$transcript\n"
        val formPrefix = if (question.startsWith("BHARAT FORM AI MODE:")) "BHARAT FORM AI MODE:\n" else ""
        val cleanQuestion = question.removePrefix("BHARAT FORM AI MODE:").trim()
        val task = formPrefix + priorContext + "Current user request:\n" + cleanQuestion
        return try {
            when (val result = runBlocking {
                val model = WorkerChatModel()
                val tools = toolDispatcher(BlockedScreen(), web = webPort)
                AgentLoop(
                    model = model,
                    tools = tools,
                    basePrompt = "You are BHARAT AI. Mika is only the internal agent engine, not a separate app or assistant identity. Never call the app Mika. Answer in the user’s language, distinguish verified facts from uncertainty, and do not claim to operate a phone or website unless a real connected tool performed that action.",
                    maxSteps = 2,
                    confirmations = null,
                    reviewFinalAnswer = false
                ).run(task)
            }) {
                is TaskState.Succeeded -> result.answer
                is TaskState.Failed -> "Mika Agent रुक गया: ${result.reason}"
                TaskState.Cancelled -> "यह अनुरोध रद्द हुआ।"
                else -> "Mika Agent ने अभी पूरा जवाब नहीं दिया।"
            }
        } catch (e: Exception) {
            "Mika Agent त्रुटि: ${e.message ?: "अनुरोध पूरा नहीं हुआ"}"
        }
    }

    private class WorkerChatModel : ChatModel {
        override val name: String = "BHARAT AI Cloudflare Worker"
        override val capabilities = Capabilities(
            toolCalls = false,
            vision = false,
            contextTokens = 8192,
            reasoning = false
        )

        override suspend fun complete(
            system: String,
            messages: List<Message>,
            tools: List<com.wangzan101.mika.core.model.ToolSpec>
        ): ModelReply {
            val lastUserIndex = messages.indexOfLast { it.role == Role.User }
            if (lastUserIndex < 0) throw ModelError.BadResponse("यूज़र संदेश नहीं मिला")
            val latest = messages[lastUserIndex].parts.filterIsInstance<Part.Text>()
                .joinToString("\n") { it.text }.take(4000)
            val prior = JSONArray()
            messages.take(lastUserIndex).takeLast(12).forEach { message ->
                val role = when (message.role) {
                    Role.User -> "user"
                    Role.Assistant -> "model"
                    else -> return@forEach
                }
                val text = message.parts.filterIsInstance<Part.Text>().joinToString("\n") { it.text }.take(3500)
                if (text.isNotBlank()) {
                    prior.put(JSONObject().put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", text))))
                }
            }
            val body = JSONObject()
                .put("message", latest)
                .put("mode", if (latest.startsWith("BHARAT FORM AI MODE:")) "form" else "assistant")
                .put("history", prior)
                .put("agentSystem", system.take(8000))
            val responseText = try {
                val connection = (URL("https://bharat-ai-api.gyarasigujjar57.workers.dev/api/chat/stream")
                    .openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                connection.disconnect()
                if (code !in 200..299) {
                    val detail = runCatching { JSONObject(raw).optString("error") }.getOrDefault("")
                    throw ModelError.Server(code, detail.ifBlank { raw.take(180) })
                }
                parseSseText(raw)
            } catch (e: ModelError) {
                throw e
            } catch (e: Exception) {
                throw ModelError.Network(e)
            }
            if (responseText.isBlank()) throw ModelError.BadResponse("खाली जवाब मिला")
            return ModelReply(listOf(Part.Text(responseText)), StopReason.EndTurn, null)
        }

        private fun parseSseText(raw: String): String {
            val output = StringBuilder()
            raw.replace("\r\n", "\n").split("\n\n").forEach { event ->
                val data = event.lineSequence().filter { it.startsWith("data:") }
                    .joinToString("\n") { it.removePrefix("data:").trim() }
                if (data.isBlank() || data == "[DONE]") return@forEach
                val packet = runCatching { JSONObject(data) }.getOrNull() ?: return@forEach
                packet.optString("error").takeIf { it.isNotBlank() }?.let {
                    throw ModelError.BadResponse(it)
                }
                output.append(packet.optString("text"))
            }
            return output.toString()
        }
    }

    /** Fail-closed screen placeholder: it cannot inspect or operate the phone. */
    internal class BlockedScreen : ScreenPort {
        override suspend fun snapshot() = ScreenSnapshot("bharat-chat-only", null, emptyList(), 1, 1)
        override suspend fun screenshotPng(): ByteArray? = null
        override suspend fun tapRef(ref: String, snapshotId: String) = ActionResult.Failed("device_port_not_connected")
        override suspend fun tapXY(x: Int, y: Int) = ActionResult.Failed("device_port_not_connected")
        override suspend fun typeText(ref: String?, snapshotId: String?, text: String) = ActionResult.Failed("device_port_not_connected")
        override suspend fun clearText(ref: String?, snapshotId: String?) = ActionResult.Failed("device_port_not_connected")
        override suspend fun scroll(ref: String?, snapshotId: String?, down: Boolean) = ActionResult.Failed("device_port_not_connected")
        override suspend fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Long) = ActionResult.Failed("device_port_not_connected")
        override suspend fun back() = ActionResult.Failed("device_port_not_connected")
        override suspend fun pressKey(keyCode: Int) = ActionResult.Failed("device_port_not_connected")
        override suspend fun openApp(packageName: String, cold: Boolean) = ActionResult.Failed("device_port_not_connected")
        override suspend fun waitStable(timeoutMs: Long) = true
        override suspend fun listApps(): List<Pair<String, String>> = emptyList()
    }
}
