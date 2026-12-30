package com.example

import com.example.data.LocalFilterSnapshot
import com.example.engine.BlockedWebsiteSource
import com.example.engine.DnsVerdict
import com.example.engine.DowntimeEnforcementEngine
import com.example.engine.DowntimeEnforcementReason
import com.example.engine.InMemoryDomainBlocklist
import com.example.engine.LocalDnsFilterEngine
import com.example.service.SafeNestDnsVpnService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DowntimeEnforcementEngineTest {

    @Test
    fun overnightBedtimeWindowHandlesBoundaryAndMidnight() {
        val startMin = 21 * 60 + 30 // 21:30
        val endMin = 6 * 60 + 30    // 06:30

        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", startMin - 1))
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", startMin))
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", 23 * 60 + 59))
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", 0))
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", endMin - 1))
        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", endMin))
        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "06:30", 14 * 60))

        // Remaining minutes from 23:30 to 06:30 = 30m + 390m = 420m
        assertEquals(420, DowntimeEnforcementEngine.minutesUntilWindowEnds("21:30", "06:30", 23 * 60 + 30))
        assertEquals(0, DowntimeEnforcementEngine.minutesUntilWindowEnds("21:30", "06:30", 12 * 60))
    }

    @Test
    fun daytimeAndEqualBedtimeWindowsBehaveCorrectly() {
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("13:00", "15:00", 13 * 60))
        assertTrue(DowntimeEnforcementEngine.isWithinBedtimeWindow("13:00", "15:00", 14 * 60 + 59))
        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("13:00", "15:00", 12 * 60 + 59))
        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("13:00", "15:00", 15 * 60))
        assertFalse(DowntimeEnforcementEngine.isWithinBedtimeWindow("21:30", "21:30", 21 * 60 + 30))
    }

    @Test
    fun manualPauseAndBedtimeTogglePriorityEvaluateAccurately() {
        val pausedDuringBedtime = LocalFilterSnapshot(
            downtimePaused = true,
            bedtimeStart = "21:30",
            bedtimeEnd = "06:30",
            bedtimeEnforcementEnabled = true
        )
        val pausedStatus = DowntimeEnforcementEngine.evaluate(pausedDuringBedtime, minuteOfDay = 22 * 60)
        assertTrue(pausedStatus.isDowntimeActive)
        assertEquals(DowntimeEnforcementReason.MANUAL_PAUSE, pausedStatus.reason)

        val bedtimeOnly = pausedDuringBedtime.copy(downtimePaused = false)
        val bedtimeStatus = DowntimeEnforcementEngine.evaluate(bedtimeOnly, minuteOfDay = 22 * 60)
        assertTrue(bedtimeStatus.isDowntimeActive)
        assertEquals(DowntimeEnforcementReason.BEDTIME, bedtimeStatus.reason)
        assertEquals(510, bedtimeStatus.minutesUntilEnd)

        val bedtimeDisabled = bedtimeOnly.copy(bedtimeEnforcementEnabled = false)
        val disabledStatus = DowntimeEnforcementEngine.evaluate(bedtimeDisabled, minuteOfDay = 22 * 60)
        assertFalse(disabledStatus.isDowntimeActive)
        assertEquals(DowntimeEnforcementReason.NONE, disabledStatus.reason)
    }

    @Test
    fun downtimeBlocksAllInternetExceptAlwaysAllowExceptions() {
        val rules = LocalFilterSnapshot(
            blockAdult = false,
            blockGambling = false,
            blockMalware = false,
            blockSocial = false,
            downtimePaused = true,
            allowedDomains = setOf("khanacademy.org", "*.edu.example")
        )
        val allowlist = InMemoryDomainBlocklist(rules.allowedDomains)

        val normalSite = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.wikipedia.org",
            rules = rules,
            allowlist = allowlist,
            downtimeActive = true,
            downtimeReason = DowntimeEnforcementReason.MANUAL_PAUSE
        )
        assertEquals(DnsVerdict.BLOCKED_DOWNTIME, normalSite.verdict)
        assertTrue(normalSite.blocked)

        val youtube = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "m.youtube.com",
            rules = rules,
            allowlist = allowlist,
            downtimeActive = true,
            downtimeReason = DowntimeEnforcementReason.BEDTIME
        )
        assertEquals(DnsVerdict.BLOCKED_DOWNTIME, youtube.verdict)
        assertTrue(youtube.blocked)

        val allowedSchool = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.khanacademy.org",
            rules = rules,
            allowlist = allowlist,
            downtimeActive = true,
            downtimeReason = DowntimeEnforcementReason.BEDTIME
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, allowedSchool.verdict)
        assertFalse(allowedSchool.blocked)

        val allowedSubdomain = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "portal.edu.example",
            rules = rules,
            allowlist = allowlist,
            downtimeActive = true,
            downtimeReason = DowntimeEnforcementReason.MANUAL_PAUSE
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, allowedSubdomain.verdict)
        assertFalse(allowedSubdomain.blocked)
    }

    @Test
    fun blockedAppPackagesEnforceDnsRulesUnlessAllowlisted() {
        assertTrue(DowntimeEnforcementEngine.hasDnsMappingForPackage("com.zhiliaoapp.musically"))
        assertFalse(DowntimeEnforcementEngine.hasDnsMappingForPackage("com.android.calculator2"))

        val rules = LocalFilterSnapshot(
            blockAdult = false,
            blockGambling = false,
            blockMalware = false,
            blockSocial = false,
            blockedAppPackages = setOf("com.zhiliaoapp.musically", "com.google.android.youtube"),
            allowedDomains = setOf("youtube.com")
        )
        val patterns = DowntimeEnforcementEngine.patternsForBlockedPackages(rules.blockedAppPackages)
        assertTrue(patterns.contains("*.tiktok.com"))
        assertTrue(patterns.contains("*.youtube.com"))

        val appBlocklist = InMemoryDomainBlocklist(patterns)
        val allowlist = InMemoryDomainBlocklist(rules.allowedDomains)

        val tiktokEval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "v16.tiktokv.com",
            rules = rules,
            allowlist = allowlist,
            blockedAppBlocklist = appBlocklist,
            downtimeActive = false
        )
        assertEquals(DnsVerdict.BLOCKED_BLOCKED_APP, tiktokEval.verdict)
        assertTrue(tiktokEval.blocked)

        val youtubeEval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.youtube.com",
            rules = rules,
            allowlist = allowlist,
            blockedAppBlocklist = appBlocklist,
            downtimeActive = false
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, youtubeEval.verdict)
        assertFalse(youtubeEval.blocked)

        val activeEntries = LocalDnsFilterEngine.getActiveBlockedWebsites(
            rules = rules,
            blockedAppBlocklist = appBlocklist
        )
        assertTrue(
            activeEntries.any {
                it.source == BlockedWebsiteSource.BLOCKED_APP && it.domain == "*.tiktok.com" && !it.removable
            }
        )
    }

    @Test
    fun vpnInMemoryTesterRespectsActiveDowntimeAndAllowlist() {
        SafeNestDnsVpnService.updateAllowlist(setOf("khanacademy.org"))
        val rules = LocalFilterSnapshot(
            downtimePaused = true,
            allowedDomains = setOf("khanacademy.org"),
            blockedAppPackages = setOf("com.roblox.client")
        )
        val status = DowntimeEnforcementEngine.evaluate(rules, minuteOfDay = 12 * 60)
        SafeNestDnsVpnService.updateDowntimeEnforcement(status)
        SafeNestDnsVpnService.updateBlockedAppEnforcement(status.blockedAppPatterns)

        val allowedRes = SafeNestDnsVpnService.testDomainAgainstInMemoryBlocklist("www.khanacademy.org")
        assertTrue(allowedRes.allowlisted)
        assertFalse(allowedRes.blocked)

        val blockedRes = SafeNestDnsVpnService.testDomainAgainstInMemoryBlocklist("www.example.com")
        assertTrue(blockedRes.blocked)
        assertEquals("pause:active", blockedRes.matchedPattern)

        // Clean up static state after test
        SafeNestDnsVpnService.updateDowntimeEnforcement(DowntimeEnforcementEngine.evaluate(LocalFilterSnapshot(), 12 * 60))
        SafeNestDnsVpnService.updateBlockedAppEnforcement(emptySet())
        SafeNestDnsVpnService.updateAllowlist(emptySet())
    }
}
