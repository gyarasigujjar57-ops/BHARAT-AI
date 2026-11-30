package `in`.bharatai.app

import java.util.Calendar
import java.util.Locale
import java.net.URI

/**
 * Deterministic eligibility evaluator. It contains NO hard-coded recruitment limits:
 * callers must supply values parsed from a verified official notification.
 * Missing rules or candidate facts are reported as UNKNOWN, never guessed.
 */
internal object EligibilityEngine {
    enum class Decision { ELIGIBLE, NOT_ELIGIBLE, UNKNOWN }
    enum class Education { CLASS_10, CLASS_12, ITI, DIPLOMA, GRADUATE, POSTGRADUATE }

    data class Candidate(
        val dateOfBirthMillis: Long? = null,
        val category: String? = null,
        val state: String? = null,
        val education: Education? = null,
        val percentage: Double? = null
    )

    data class VerifiedRules(
        val noticeTitle: String,
        val officialSourceUrl: String,
        val sourceCheckedAtMillis: Long,
        val applicationDeadlineMillis: Long?,
        val ageCutoffMillis: Long?,
        val minimumAgeYears: Int?,
        val maximumAgeYears: Int?,
        val categoryAgeRelaxationYears: Map<String, Int> = emptyMap(),
        val minimumEducation: Education?,
        val minimumPercentage: Double? = null,
        val acceptedStates: Set<String> = emptySet(),
        val requiredDocuments: List<String> = emptyList()
    )

    data class Check(val name: String, val decision: Decision, val explanation: String)
    data class Report(
        val decision: Decision,
        val noticeTitle: String,
        val officialSourceUrl: String,
        val checks: List<Check>,
        val requiredDocuments: List<String>,
        val missingFacts: List<String>
    )

    fun evaluate(candidate: Candidate, rules: VerifiedRules, nowMillis: Long = System.currentTimeMillis()): Report {
        val checks = mutableListOf<Check>()
        val missing = mutableListOf<String>()
        val host = runCatching { URI(rules.officialSourceUrl).host?.lowercase(Locale.ROOT) }.getOrNull()
        val officialHost = host == "gov.in" || host?.endsWith(".gov.in") == true ||
            host == "nic.in" || host?.endsWith(".nic.in") == true
        if (!rules.officialSourceUrl.startsWith("https://") || !officialHost) {
            checks += Check("आधिकारिक स्रोत", Decision.UNKNOWN, "सरकारी अधिसूचना का सत्यापित HTTPS स्रोत उपलब्ध नहीं है।")
        } else {
            checks += Check("आधिकारिक स्रोत", Decision.ELIGIBLE, "नियम दिए गए आधिकारिक स्रोत से लिए गए हैं; आवेदन से पहले मूल अधिसूचना मिलाएँ।")
        }

        rules.applicationDeadlineMillis?.let {
            checks += Check("आवेदन की तारीख", if (nowMillis <= it) Decision.ELIGIBLE else Decision.NOT_ELIGIBLE,
                if (nowMillis <= it) "दिए गए नियमों के अनुसार अंतिम तारीख अभी बाकी है।" else "दिए गए नियमों के अनुसार अंतिम तारीख निकल चुकी है।")
        } ?: run { missing += "आवेदन की अंतिम तारीख"; checks += unknown("आवेदन की तारीख") }

        val dob = candidate.dateOfBirthMillis
        val cutoff = rules.ageCutoffMillis
        val minAge = rules.minimumAgeYears
        val maxAge = rules.maximumAgeYears
        if (dob == null || cutoff == null || minAge == null || maxAge == null) {
            missing += "जन्मतिथि या अधिसूचना की आयु-सीमा/कट-ऑफ तारीख"
            checks += unknown("आयु")
        } else {
            val age = completedYears(dob, cutoff)
            val relaxation = candidate.category?.let { rules.categoryAgeRelaxationYears[it.uppercase(Locale.ROOT)] } ?: 0
            val upper = maxAge + relaxation
            val ok = age >= minAge && age <= upper
            checks += Check("आयु", if (ok) Decision.ELIGIBLE else Decision.NOT_ELIGIBLE,
                "कट-ऑफ तारीख पर आयु $age वर्ष; लागू अधिकतम सीमा $upper वर्ष।")
        }

        if (candidate.education == null || rules.minimumEducation == null) {
            missing += "शैक्षणिक योग्यता या अधिसूचना की न्यूनतम योग्यता"
            checks += unknown("शिक्षा")
        } else {
            val ok = candidate.education.ordinal >= rules.minimumEducation.ordinal
            checks += Check("शिक्षा", if (ok) Decision.ELIGIBLE else Decision.NOT_ELIGIBLE,
                "उम्मीदवार: ${candidate.education}; न्यूनतम: ${rules.minimumEducation}.")
        }

        if (rules.minimumPercentage != null) {
            val marks = candidate.percentage
            if (marks == null) {
                missing += "प्रतिशत/अंक"
                checks += unknown("न्यूनतम अंक")
            } else {
                val ok = marks >= rules.minimumPercentage
                checks += Check("न्यूनतम अंक", if (ok) Decision.ELIGIBLE else Decision.NOT_ELIGIBLE,
                    "उपलब्ध प्रतिशत $marks%; जरूरी ${rules.minimumPercentage}%.")
            }
        }

        if (rules.acceptedStates.isNotEmpty()) {
            val state = candidate.state
            if (state.isNullOrBlank()) {
                missing += "राज्य"
                checks += unknown("राज्य पात्रता")
            } else {
                val ok = rules.acceptedStates.any { it.equals(state, ignoreCase = true) }
                checks += Check("राज्य पात्रता", if (ok) Decision.ELIGIBLE else Decision.NOT_ELIGIBLE,
                    if (ok) "राज्य सूची में है।" else "दिया गया राज्य अधिसूचना की राज्य सूची में नहीं मिला।")
            }
        }

        val decision = when {
            checks.any { it.decision == Decision.NOT_ELIGIBLE } -> Decision.NOT_ELIGIBLE
            checks.any { it.decision == Decision.UNKNOWN } -> Decision.UNKNOWN
            else -> Decision.ELIGIBLE
        }
        return Report(decision, rules.noticeTitle, rules.officialSourceUrl, checks,
            rules.requiredDocuments.distinct(), missing.distinct())
    }

    private fun unknown(name: String) = Check(name, Decision.UNKNOWN, "विश्वसनीय जानकारी उपलब्ध नहीं; अनुमान नहीं लगाया गया।")

    private fun completedYears(dobMillis: Long, cutoffMillis: Long): Int {
        val dob = Calendar.getInstance().apply { timeInMillis = dobMillis }
        val cut = Calendar.getInstance().apply { timeInMillis = cutoffMillis }
        var years = cut.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
        if (cut.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) years--
        return years
    }
}
