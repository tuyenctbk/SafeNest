package com.example

import com.example.data.LocalFilterSnapshot
import com.example.engine.DailySchedulePlan
import com.example.engine.DayScheduleKind
import com.example.engine.DnsVerdict
import com.example.engine.FocusPreset
import com.example.engine.FocusScheduleEngine
import com.example.engine.InMemoryDomainBlocklist
import com.example.engine.LocalDnsFilterEngine
import com.example.service.SafeNestDnsVpnService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FocusScheduleEngineTest {

    @Test
    fun homeworkFocusBlocksGamesAndVideoWhileAllowingEducationSites() {
        val now = 1_700_000_000_000L
        val session = FocusScheduleEngine.startSession(
            preset = FocusPreset.HOMEWORK,
            durationMinutes = 45,
            childId = "child-1",
            nowMs = now
        )
        assertTrue(session.isActiveAt(now + 10_000L))
        assertEquals(45, session.remainingMinutesCeil(now))

        val patterns = FocusScheduleEngine.focusBlockedPatterns(session, now + 10_000L)
        assertTrue(patterns.isNotEmpty())
        val focusBlocklist = InMemoryDomainBlocklist(patterns)
        val rules = LocalFilterSnapshot(
            blockAdult = false,
            blockGambling = false,
            blockMalware = false,
            blockSocial = false
        )

        val robloxEval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.roblox.com",
            rules = rules,
            focusBlocklist = focusBlocklist
        )
        assertEquals(DnsVerdict.BLOCKED_FOCUS_MODE, robloxEval.verdict)
        assertTrue(robloxEval.blocked)

        val youtubeEval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "m.youtube.com",
            rules = rules,
            focusBlocklist = focusBlocklist
        )
        assertEquals(DnsVerdict.BLOCKED_FOCUS_MODE, youtubeEval.verdict)

        val khanEval = LocalDnsFilterEngine.evaluateDomain(
            rawDomain = "www.khanacademy.org",
            rules = rules,
            focusBlocklist = focusBlocklist
        )
        assertEquals(DnsVerdict.ALLOWED, khanEval.verdict)
        assertFalse(khanEval.blocked)
    }

    @Test
    fun focusSessionExpiresAndExtendCapsAtMax() {
        val now = 1_700_000_000_000L
        val session = FocusScheduleEngine.startSession(
            preset = FocusPreset.DEEP_STUDY,
            durationMinutes = 30,
            childId = "child-2",
            nowMs = now
        )
        val afterExpiry = now + 31 * 60_000L
        assertFalse(session.isActiveAt(afterExpiry))
        assertTrue(FocusScheduleEngine.focusBlockedPatterns(session, afterExpiry).isEmpty())

        val extended = FocusScheduleEngine.extendSession(session, extraMinutes = 500, nowMs = now)
        assertEquals(FocusScheduleEngine.MAX_FOCUS_MINUTES, extended.remainingMinutesCeil(now))
    }

    @Test
    fun dailyScheduleResolvesWeekdayAndWeekendSeparately() {
        val plan = DailySchedulePlan(
            enabled = true,
            weekdayLimitMin = 90,
            weekdayBedtimeStart = "20:30",
            weekdayBedtimeEnd = "06:30",
            weekendLimitMin = 180,
            weekendBedtimeStart = "22:30",
            weekendBedtimeEnd = "07:30"
        )

        val wednesday = FocusScheduleEngine.resolveTodaySchedule(
            plan = plan,
            currentLimitMin = 90L,
            currentBedtimeStart = "20:30",
            currentBedtimeEnd = "06:30",
            dayOfWeek = Calendar.WEDNESDAY
        )
        assertEquals(DayScheduleKind.WEEKDAY, wednesday.dayKind)
        assertEquals(90, wednesday.targetLimitMin)
        assertTrue(wednesday.isAppliedToChild)

        val saturday = FocusScheduleEngine.resolveTodaySchedule(
            plan = plan,
            currentLimitMin = 90L,
            currentBedtimeStart = "20:30",
            currentBedtimeEnd = "06:30",
            dayOfWeek = Calendar.SATURDAY
        )
        assertEquals(DayScheduleKind.WEEKEND, saturday.dayKind)
        assertEquals(180, saturday.targetLimitMin)
        assertEquals("22:30", saturday.targetBedtimeStart)
        assertFalse(saturday.isAppliedToChild)
    }

    @Test
    fun encodeAndDecodeRoundTripPreservesFocusAndScheduleState() {
        val now = 1_700_000_000_000L
        val originalSession = FocusScheduleEngine.startSession(
            preset = FocusPreset.FAMILY_TIME,
            durationMinutes = 60,
            childId = "child_abc",
            nowMs = now
        )
        val decodedSession = FocusScheduleEngine.decodeFocusSession(
            FocusScheduleEngine.encodeFocusSession(originalSession)
        )
        assertEquals(originalSession, decodedSession)

        val originalPlan = DailySchedulePlan(
            enabled = true,
            weekdayLimitMin = 120,
            weekdayBedtimeStart = "21:00",
            weekdayBedtimeEnd = "06:30",
            weekendLimitMin = 240,
            weekendBedtimeStart = "22:30",
            weekendBedtimeEnd = "07:30"
        )
        val decodedPlan = FocusScheduleEngine.decodeDailySchedule(
            FocusScheduleEngine.encodeDailySchedule(originalPlan)
        )
        assertEquals(originalPlan, decodedPlan)
    }

    @Test
    fun formatCountdownHandlesMinutesAndHoursCleanly() {
        assertEquals("00:00", FocusScheduleEngine.formatCountdown(0L))
        assertEquals("05:00", FocusScheduleEngine.formatCountdown(5 * 60_000L))
        assertEquals("1:05:00", FocusScheduleEngine.formatCountdown(65 * 60_000L))
    }

    @Test
    fun liveVpnServiceAppliesAndClearsFocusModeEnforcement() {
        val now = 1_700_000_000_000L
        val session = FocusScheduleEngine.startSession(
            preset = FocusPreset.HOMEWORK,
            durationMinutes = 30,
            childId = "c1",
            nowMs = now
        )
        val patterns = FocusScheduleEngine.focusBlockedPatterns(session, now)
        try {
            SafeNestDnsVpnService.updateFocusModeEnforcement(active = true, patterns = patterns)
            assertTrue(SafeNestDnsVpnService.runtimeState.value.focusModeEnforced)
            assertTrue(SafeNestDnsVpnService.testDomainAgainstInMemoryBlocklist("www.roblox.com").blocked)

            SafeNestDnsVpnService.updateFocusModeEnforcement(active = false, patterns = emptySet())
            assertFalse(SafeNestDnsVpnService.runtimeState.value.focusModeEnforced)
            assertFalse(SafeNestDnsVpnService.testDomainAgainstInMemoryBlocklist("www.roblox.com").blocked)
        } finally {
            SafeNestDnsVpnService.updateFocusModeEnforcement(active = false, patterns = emptySet())
        }
    }
}
