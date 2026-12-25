package com.example

import com.example.data.AlertSeverity
import com.example.data.AlertType
import com.example.data.SafetyAlert
import com.example.engine.AlertFilterMode
import com.example.engine.AlertTriageEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertTriageEngineTest {

    private val sampleAlerts = listOf(
        SafetyAlert(
            id = "1",
            childId = "c1",
            childName = "Mia",
            alertType = AlertType.WEB_BLOCKED.name,
            severity = AlertSeverity.MEDIUM.name,
            appSource = "Local DNS Shield",
            redactedSnippet = "Blocked khanacademy.org (Focus Mode active)",
            confidence = 1.0,
            acknowledged = false
        ),
        SafetyAlert(
            id = "2",
            childId = "c1",
            childName = "Mia",
            alertType = AlertType.CYBERBULLYING.name,
            severity = AlertSeverity.HIGH.name,
            appSource = "Messages",
            redactedSnippet = "Suspicious message from unknown handle",
            confidence = 0.88,
            acknowledged = false
        ),
        SafetyAlert(
            id = "3",
            childId = "c2",
            childName = "Leo",
            alertType = AlertType.ANOMALY.name,
            severity = AlertSeverity.LOW.name,
            appSource = "Category Limit Guard",
            redactedSnippet = "Gaming reached 60m daily cap",
            confidence = 1.0,
            acknowledged = true
        ),
        SafetyAlert(
            id = "4",
            childId = "c2",
            childName = "Leo",
            alertType = AlertType.SCAM_GAMBLING.name,
            severity = AlertSeverity.HIGH.name,
            appSource = "Browser",
            redactedSnippet = "Flagged link https://www.free-coins.bet/win",
            confidence = 0.94,
            acknowledged = true
        )
    )

    @Test
    fun extractDomainHandlesUrlsPlainHostnamesAndRejectsNoise() {
        assertEquals(
            "khanacademy.org",
            AlertTriageEngine.extractDomainFromSnippet("Blocked khanacademy.org (Focus Mode active)")
        )
        assertEquals(
            "free-coins.bet",
            AlertTriageEngine.extractDomainFromSnippet("Flagged link https://www.free-coins.bet/win")
        )
        assertNull(AlertTriageEngine.extractDomainFromSnippet("Gaming reached 60m daily cap"))
        assertNull(AlertTriageEngine.extractDomainFromSnippet("Updated app v1.24 screenshot.png"))
        assertNull(AlertTriageEngine.extractDomainFromSnippet("Score dropped from 12.50 to 4.10"))
    }

    @Test
    fun computeSummaryCountsStatusesAndCategoriesCorrectly() {
        val summary = AlertTriageEngine.computeSummary(sampleAlerts)
        assertEquals(4, summary.totalCount)
        assertEquals(2, summary.unreviewedCount)
        assertEquals(2, summary.highCount)
        assertEquals(1, summary.webBlockedCount)
        assertEquals(2, summary.reviewedCount)
    }

    @Test
    fun filterAndSearchSupportsModeChildAndQuery() {
        assertEquals(2, AlertTriageEngine.filterAndSearch(sampleAlerts, AlertFilterMode.UNREVIEWED).size)
        assertEquals(2, AlertTriageEngine.filterAndSearch(sampleAlerts, AlertFilterMode.HIGH).size)
        assertEquals(1, AlertTriageEngine.filterAndSearch(sampleAlerts, AlertFilterMode.WEB_BLOCKED).size)
        assertEquals(2, AlertTriageEngine.filterAndSearch(sampleAlerts, AlertFilterMode.RISKS).size)
        assertEquals(1, AlertTriageEngine.filterAndSearch(sampleAlerts, AlertFilterMode.LIMITS).size)

        val leoHigh = AlertTriageEngine.filterAndSearch(
            alerts = sampleAlerts,
            filterMode = AlertFilterMode.HIGH,
            selectedChildId = "c2"
        )
        assertEquals(listOf("4"), leoHigh.map { it.id })

        val byQuery = AlertTriageEngine.filterAndSearch(
            alerts = sampleAlerts,
            filterMode = AlertFilterMode.ALL,
            query = "khanacademy"
        )
        assertEquals(listOf("1"), byQuery.map { it.id })
    }

    @Test
    fun isDomainInSetMatchesExactAndWildcardRules() {
        val set = setOf("khanacademy.org", "*.edu.org", "youtube.com")
        assertTrue(AlertTriageEngine.isDomainInSet("www.khanacademy.org", set))
        assertTrue(AlertTriageEngine.isDomainInSet("math.edu.org", set))
        assertTrue(AlertTriageEngine.isDomainInSet("m.youtube.com", set))
        assertFalse(AlertTriageEngine.isDomainInSet("notyoutube.com", set))
        assertFalse(AlertTriageEngine.isDomainInSet("example.com", set))
    }
}
