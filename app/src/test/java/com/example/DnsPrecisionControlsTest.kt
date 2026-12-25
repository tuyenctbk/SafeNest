package com.example

import com.example.data.LocalFilterSnapshot
import com.example.engine.DnsVerdict
import com.example.engine.FocusPreset
import com.example.engine.FocusScheduleEngine
import com.example.engine.InMemoryDomainBlocklist
import com.example.engine.LocalDnsFilterEngine
import com.example.engine.UpstreamDnsProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPrecisionControlsTest {

    @Test
    fun allowlistOverridesCustomBlocklistShieldsAndFocusMode() {
        val rules = LocalFilterSnapshot(
            blockAdult = true,
            blockGambling = true,
            blockMalware = true,
            blockSocial = true,
            customBlockedDomains = setOf("youtube.com", "*.tiktok.com"),
            allowedDomains = setOf("edu.youtube.com", "reddit.com")
        )
        val allowlist = InMemoryDomainBlocklist(rules.allowedDomains)
        val customBlocklist = InMemoryDomainBlocklist(rules.customBlockedDomains)
        val nowMs = 1_700_000_000_000L
        val focusSession = FocusScheduleEngine.startSession(FocusPreset.HOMEWORK, 45, "c1", nowMs)
        val focusBlocklist = InMemoryDomainBlocklist(FocusScheduleEngine.focusBlockedPatterns(focusSession, nowMs))

        // Allowed subdomain overrides parent custom block + focus mode
        val allowedSubdomain = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "edu.youtube.com",
            rules = rules,
            customBlocklist = customBlocklist,
            focusBlocklist = focusBlocklist,
            allowlist = allowlist
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, allowedSubdomain.verdict)
        assertFalse(allowedSubdomain.blocked)
        assertEquals("edu.youtube.com", allowedSubdomain.matchedPattern)

        // Root youtube.com remains blocked
        val blockedRoot = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.youtube.com",
            rules = rules,
            customBlocklist = customBlocklist,
            focusBlocklist = focusBlocklist,
            allowlist = allowlist
        )
        assertTrue(blockedRoot.blocked)

        // Allowed social domain overrides built-in social shield and focus mode
        val allowedSocial = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "old.reddit.com",
            rules = rules,
            customBlocklist = customBlocklist,
            focusBlocklist = focusBlocklist,
            allowlist = allowlist
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, allowedSocial.verdict)
        assertFalse(allowedSocial.blocked)
        assertEquals("reddit.com", allowedSocial.matchedPattern)
    }

    @Test
    fun allowlistMatchesSubdomainWildcards() {
        val rules = LocalFilterSnapshot(
            customBlockedDomains = setOf("*.school-portal.org"),
            allowedDomains = setOf("*.math.school-portal.org")
        )
        val eval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "quiz.math.school-portal.org",
            rules = rules
        )
        assertEquals(DnsVerdict.ALLOWED_WHITELIST, eval.verdict)
        assertFalse(eval.blocked)
        assertEquals("*.math.school-portal.org", eval.matchedPattern)
    }

    @Test
    fun upstreamProviderParsingAndEndpointsAreValid() {
        assertEquals(UpstreamDnsProvider.CLOUDFLARE_FAMILY, UpstreamDnsProvider.fromId(null))
        assertEquals(UpstreamDnsProvider.CLOUDFLARE_FAMILY, UpstreamDnsProvider.fromId("unknown_id"))
        assertEquals(UpstreamDnsProvider.CLEANBROWSING_FAMILY, UpstreamDnsProvider.fromId("cleanbrowsing_family"))
        assertEquals(UpstreamDnsProvider.OPENDNS_FAMILY, UpstreamDnsProvider.fromId("OPENDNS_FAMILY"))
        assertEquals(UpstreamDnsProvider.QUAD9_SECURITY, UpstreamDnsProvider.fromId("quad9_security"))

        UpstreamDnsProvider.entries.forEach { provider ->
            assertEquals(2, provider.servers.size)
            assertTrue(provider.primaryIp.split('.').size == 4)
            assertTrue(provider.secondaryIp.split('.').size == 4)
        }
    }

    @Test
    fun cleanDomainReasonReflectsSelectedUpstreamProvider() {
        val rules = LocalFilterSnapshot(
            upstreamDnsProvider = UpstreamDnsProvider.CLEANBROWSING_FAMILY
        )
        val eval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "khanacademy.org",
            rules = rules
        )
        assertEquals(DnsVerdict.ALLOWED, eval.verdict)
        assertFalse(eval.blocked)
        assertTrue(eval.reason.contains("185.228.168.168"))
    }
}
