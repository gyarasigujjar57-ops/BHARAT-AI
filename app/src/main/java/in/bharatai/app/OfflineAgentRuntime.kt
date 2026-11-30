package `in`.bharatai.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A genuinely network-free starter runtime for the separate Offline Agent workspace.
 * It intentionally does not claim to be a local LLM or full phone-control agent.
 * Notes live only in this process and disappear when the app process is destroyed.
 */
internal class OfflineAgentRuntime {
    @Volatile private var temporaryNote: String = ""

    fun status(): String = JSONObject()
        .put("mode", "offline")
        .put("networkRequired", false)
        .put("localModelReady", false)
        .put("phoneControlReady", false)
        .put("capabilities", JSONArray(listOf("time_date", "basic_calculator", "temporary_note", "help")))
        .put("notice", "स्थानीय कमांड उपलब्ध हैं। Offline AI model और व्यापक phone control अभी install/enable नहीं हैं।")
        .toString()

    @Synchronized
    fun execute(input: String?): String {
        val raw = input.orEmpty().trim().take(500)
        if (raw.isBlank()) return "कोई कमांड नहीं मिली। उदाहरण: समय बताओ, 25 + 17, नोट लिखो दूध लेना है।"
        val q = raw.lowercase(Locale.ROOT)

        if (q in setOf("help", "मदद", "सहायता", "क्या कर सकते हो", "commands", "कमांड")) {
            return "Offline Agent अभी बिना इंटरनेट ये स्थानीय काम कर सकता है:\n• समय और तारीख बताना\n• साधारण जोड़, घटाव, गुणा, भाग\n• अस्थायी नोट लिखना, दिखाना और मिटाना\n\nLocal AI model, offline voice और दूसरे ऐप्स का phone control अभी उपलब्ध नहीं हैं।"
        }

        if (q.contains("समय") || q == "time" || q.contains("what time")) {
            val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
            return "अभी समय: " + now.format(DateTimeFormatter.ofPattern("hh:mm a", Locale("hi", "IN"))) + " IST"
        }

        if (q.contains("तारीख") || q.contains("आज कौन सा दिन") || q == "date" || q.contains("today's date")) {
            val now = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"))
            return "आज: " + now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale("hi", "IN"))) + " (IST)"
        }

        val notePrefix = listOf("नोट लिखो", "नोट बनाओ", "note:", "note ", "याद रखो")
            .firstOrNull { q.startsWith(it) }
        if (notePrefix != null) {
            val value = raw.drop(notePrefix.length).trim()
            if (value.isBlank()) return "नोट का टेक्स्ट भी लिखें। उदाहरण: नोट लिखो कल किताब लेनी है।"
            temporaryNote = value.take(400)
            return "नोट इसी ऐप की अस्थायी मेमोरी में रखा गया है। यह account या cloud में save नहीं हुआ।\nनोट: $temporaryNote"
        }

        if (q in setOf("नोट दिखाओ", "मेरा नोट", "show note", "show notes")) {
            return if (temporaryNote.isBlank()) "अभी कोई अस्थायी नोट नहीं है।"
            else "अस्थायी नोट: $temporaryNote"
        }

        if (q in setOf("नोट मिटाओ", "नोट हटाओ", "clear note", "delete note")) {
            temporaryNote = ""
            return "अस्थायी नोट मिटा दिया गया।"
        }

        val math = Regex("^(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x×])\\s*(-?\\d+(?:\\.\\d+)?)$")
            .matchEntire(raw.replace(",", ""))
        if (math != null) {
            val a = math.groupValues[1].toDouble()
            val b = math.groupValues[3].toDouble()
            val result = when (math.groupValues[2]) {
                "+" -> a + b
                "-" -> a - b
                "*", "x", "×" -> a * b
                "/" -> if (b == 0.0) return "शून्य से भाग नहीं किया जा सकता।" else a / b
                else -> return "यह गणना समझ नहीं आई।"
            }
            return "उत्तर: " + if (result.isFinite()) result.toString().removeSuffix(".0") else "गणना उपलब्ध नहीं"
        }

        return "यह कमांड अभी Offline Agent के स्थानीय command set में नहीं है। इंटरनेट इस्तेमाल नहीं किया गया। समय, तारीख, साधारण गणना या अस्थायी नोट आज़माएँ। व्यापक भाषा-समझ के लिए local AI model अभी जोड़ना और फोन पर test करना बाकी है।"
    }
}
