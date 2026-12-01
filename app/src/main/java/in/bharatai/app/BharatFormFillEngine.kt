package `in`.bharatai.app

import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Conservative, user-triggered form filler for visible Chrome forms.
 * It only sets uniquely matched editable text fields. It never clicks,
 * selects dropdowns, uploads files, accepts declarations, or submits.
 */
internal object BharatFormFillEngine {
    private data class Field(val label: String, val value: String)
    private data class Candidate(val node: AccessibilityNodeInfo, val labels: Set<String>)

    fun fill(root: AccessibilityNodeInfo, fieldsJson: String): String {
        val requested = runCatching {
            val array = JSONArray(fieldsJson)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val label = item.optString("label").trim().take(100)
                val value = item.optString("value").trim().take(500)
                if (label.isBlank() || value.isBlank()) null else Field(label, value)
            }.take(40)
        }.getOrElse {
            return JSONObject().put("ok", false).put("error", "invalid_fields_json").toString()
        }
        if (requested.isEmpty()) {
            return JSONObject().put("ok", false).put("error", "no_fields").toString()
        }

        val candidates = mutableListOf<Candidate>()
        collect(root, candidates)
        val used = mutableSetOf<Int>()
        val results = JSONArray()
        var filled = 0
        var verified = 0

        requested.forEach { field ->
            if (isSensitiveGate(field.label)) {
                results.put(result(field.label, "manual_only"))
                return@forEach
            }
            val wanted = normalize(field.label)
            val matches = candidates.withIndex().filter { (index, candidate) ->
                index !in used && candidate.labels.any { label ->
                    val normalized = normalize(label)
                    normalized == wanted
                }
            }
            if (matches.size != 1) {
                results.put(result(field.label, if (matches.isEmpty()) "not_found" else "ambiguous"))
                return@forEach
            }
            val (index, candidate) = matches.single()
            // Refresh immediately before inspecting the current value. A stale
            // AccessibilityNodeInfo must never be treated as verified.
            val currentValue = runCatching {
                candidate.node.refresh()
                candidate.node.text?.toString()?.trim().orEmpty()
            }.getOrDefault("")
            if (currentValue == field.value) {
                used += index
                filled++
                verified++
                results.put(result(field.label, "filled"))
                return@forEach
            }
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    field.value
                )
            }
            if (field.value == "__CHECKED__" || field.value == "__UNCHECKED__") {
                if (!candidate.node.isCheckable) {
                    results.put(result(field.label, "not_a_checkbox"))
                    return@forEach
                }
                val desired = field.value == "__CHECKED__"
                val success = runCatching {
                    candidate.node.refresh()
                    if (candidate.node.isChecked == desired) true
                    else candidate.node.performAction(AccessibilityNodeInfo.ACTION_CLICK) &&
                        candidate.node.isChecked == desired
                }.getOrDefault(false)
                val readBackMatches = runCatching {
                    candidate.node.refresh()
                    candidate.node.isChecked == desired
                }.getOrDefault(false)
                if (success && readBackMatches) {
                    used += index
                    filled++
                    verified++
                    results.put(result(field.label, "filled"))
                } else results.put(result(field.label, "verification_failed"))
                return@forEach
            }
            val success = runCatching {
                candidate.node.refresh()
                candidate.node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }.getOrDefault(false)
            val readBackMatches = if (success) runCatching {
                candidate.node.refresh()
                candidate.node.text?.toString()?.trim() == field.value
            }.getOrDefault(false) else false
            if (success && readBackMatches) {
                used += index
                filled++
                verified++
                results.put(result(field.label, "filled"))
            } else {
                results.put(result(field.label, "verification_failed"))
            }
        }

        candidates.forEach { runCatching { it.node.recycle() } }
        return JSONObject()
            .put("ok", true)
            .put("filled", filled)
            .put("verified", verified)
            .put("requested", requested.size)
            .put("results", results)
            .put("submit_performed", false)
            .toString()
    }

    private fun collect(node: AccessibilityNodeInfo, out: MutableList<Candidate>) {
        if (!node.isVisibleToUser) return
        val editable = runCatching { node.isEditable }.getOrDefault(false) ||
            node.className?.toString()?.contains("EditText", ignoreCase = true) == true
        val checkable = runCatching { node.isCheckable }.getOrDefault(false)
        if ((editable && !node.isPassword) || checkable) {
            val labels = linkedSetOf<String>()
            node.text?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
            if (Build.VERSION.SDK_INT >= 26) {
                node.hintText?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
            }
            node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
            node.viewIdResourceName?.substringAfterLast('/')?.replace('_', ' ')
                ?.takeIf { it.isNotBlank() }?.let(labels::add)
            val parent = runCatching { node.parent }.getOrNull()
            if (parent != null) {
                try {
                    parent.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
                    for (i in 0 until parent.childCount) {
                        val sibling = parent.getChild(i) ?: continue
                        try {
                            val siblingEditable = runCatching { sibling.isEditable }.getOrDefault(false)
                            if (!siblingEditable && sibling.isVisibleToUser) {
                                sibling.text?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
                                sibling.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(labels::add)
                            }
                        } finally { sibling.recycle() }
                    }
                } finally { parent.recycle() }
            }
            if (labels.isNotEmpty() && (checkable || (editable && !node.isPassword))) {
                out += Candidate(AccessibilityNodeInfo.obtain(node), labels)
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            try { collect(child, out) } finally { child.recycle() }
        }
    }

    private fun isSensitiveGate(label: String): Boolean =
        Regex("(?i)otp|one.?time.?password|captcha|password|passcode|pin|upi|cvv|card.?number|bank.?account|declaration|undertaking|consent|terms|i.?agree|accept|self.?certif|eligibility|confirm|submit|pay|payment|biometric")
            .containsMatchIn(label)

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun result(label: String, status: String) =
        JSONObject().put("label", label).put("status", status)
}
