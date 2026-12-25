package com.example.engine

import com.example.data.AlertSeverity
import com.example.data.AlertType
import com.example.data.SafetyAlert
import java.util.Locale

enum class AlertFilterMode {
    ALL,
    UNREVIEWED,
    HIGH,
    WEB_BLOCKED,
    RISKS,
    LIMITS
}

data class AlertTriageSummary(
    val totalCount: Int,
    val unreviewedCount: Int,
    val highCount: Int,
    val webBlockedCount: Int,
    val reviewedCount: Int
)

/**
 * Pure-Kotlin triage, search, and domain extraction engine for Safety Alerts.
 * Enables fast inline filtering, batch cleanup, and one-tap Block / Always-Allow actions.
 */
object AlertTriageEngine {

    private val DOMAIN_CANDIDATE_REGEX = Regex(
        """(?:https?://)?(?:www\.)?([a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+)(?:[/:?#)\s,;]|$)"""
    )

    private val VALID_TLD_REGEX = Regex("^[a-z]{2,24}$")

    private val IGNORED_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "gif", "webp", "svg", "pdf", "txt", "apk", "zip",
        "json", "xml", "log", "mp4", "mp3", "doc", "docx", "csv"
    )

    fun extractDomainFromSnippet(snippet: String): String? {
        if (snippet.isBlank()) return null
        val matches = DOMAIN_CANDIDATE_REGEX.findAll(snippet)
        for (match in matches) {
            val candidate = match.groupValues[1].lowercase(Locale.ROOT).trim('.')
            if (candidate.length < 4 || candidate.length > 253) continue
            val tld = candidate.substringAfterLast('.')
            if (!VALID_TLD_REGEX.matches(tld)) continue
            if (tld in IGNORED_EXTENSIONS) continue
            // Skip version-like tokens such as v1.2 or 12.34
            val firstLabel = candidate.substringBefore('.')
            if (firstLabel.all { it.isDigit() }) continue
            return candidate
        }
        return null
    }

    fun computeSummary(alerts: List<SafetyAlert>): AlertTriageSummary {
        var unreviewed = 0
        var high = 0
        var webBlocked = 0
        var reviewed = 0
        for (alert in alerts) {
            if (alert.acknowledged) {
                reviewed++
            } else {
                unreviewed++
            }
            if (alert.parsedSeverity() == AlertSeverity.HIGH) {
                high++
            }
            if (alert.parsedType() == AlertType.WEB_BLOCKED) {
                webBlocked++
            }
        }
        return AlertTriageSummary(
            totalCount = alerts.size,
            unreviewedCount = unreviewed,
            highCount = high,
            webBlockedCount = webBlocked,
            reviewedCount = reviewed
        )
    }

    fun filterAndSearch(
        alerts: List<SafetyAlert>,
        filterMode: AlertFilterMode,
        selectedChildId: String? = null,
        query: String = ""
    ): List<SafetyAlert> {
        val trimmedQuery = query.trim().lowercase(Locale.ROOT)
        return alerts.filter { alert ->
            if (!selectedChildId.isNullOrBlank() && alert.childId != selectedChildId) {
                return@filter false
            }
            val matchesMode = when (filterMode) {
                AlertFilterMode.ALL -> true
                AlertFilterMode.UNREVIEWED -> !alert.acknowledged
                AlertFilterMode.HIGH -> alert.parsedSeverity() == AlertSeverity.HIGH
                AlertFilterMode.WEB_BLOCKED -> alert.parsedType() == AlertType.WEB_BLOCKED
                AlertFilterMode.RISKS -> when (alert.parsedType()) {
                    AlertType.CYBERBULLYING,
                    AlertType.SELF_HARM,
                    AlertType.GROOMING_EXPLICIT,
                    AlertType.SCAM_GAMBLING -> true
                    else -> false
                }
                AlertFilterMode.LIMITS -> alert.parsedType() == AlertType.ANOMALY
            }
            if (!matchesMode) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            alert.childName.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                alert.appSource.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                alert.redactedSnippet.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                alert.alertType.lowercase(Locale.ROOT).contains(trimmedQuery)
        }
    }

    fun isDomainInSet(domain: String, domainSet: Set<String>): Boolean {
        val clean = domain.lowercase(Locale.ROOT).removePrefix("www.").trim('.')
        return domainSet.any { raw ->
            val rule = raw.lowercase(Locale.ROOT).removePrefix("*.").removePrefix("www.").trim('.')
            clean == rule || (raw.startsWith("*.") && clean.endsWith(".$rule"))
        }
    }
}
