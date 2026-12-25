package com.example

import com.example.engine.AgeSafetyTier
import com.example.engine.ProtectionReadinessEngine
import com.example.engine.ProtectionSetupStepId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionReadinessEngineTest {

    @Test
    fun ageTierBoundariesMapCorrectly() {
        assertEquals(AgeSafetyTier.EARLY_EXPLORER, ProtectionReadinessEngine.tierForAge(3))
        assertEquals(AgeSafetyTier.EARLY_EXPLORER, ProtectionReadinessEngine.tierForAge(8))
        assertEquals(AgeSafetyTier.GROWING_LEARNER, ProtectionReadinessEngine.tierForAge(9))
        assertEquals(AgeSafetyTier.GROWING_LEARNER, ProtectionReadinessEngine.tierForAge(12))
        assertEquals(AgeSafetyTier.RESPONSIBLE_TEEN, ProtectionReadinessEngine.tierForAge(13))
        assertEquals(AgeSafetyTier.RESPONSIBLE_TEEN, ProtectionReadinessEngine.tierForAge(18))
    }

    @Test
    fun recommendedPresetsScaleByAgeBand() {
        val early = ProtectionReadinessEngine.recommendedPresetForAge(6)
        assertEquals(90L, early.dailyLimitMin)
        assertEquals("20:00", early.bedtimeStart)
        assertTrue(early.blockSocial)
        assertTrue(early.safeSearchEnabled)

        val learner = ProtectionReadinessEngine.recommendedPresetForAge(11)
        assertEquals(120L, learner.dailyLimitMin)
        assertEquals("21:00", learner.bedtimeStart)
        assertTrue(learner.blockSocial)

        val teen = ProtectionReadinessEngine.recommendedPresetForAge(15)
        assertEquals(180L, teen.dailyLimitMin)
        assertEquals("22:30", teen.bedtimeStart)
        assertFalse(teen.blockSocial)
        assertTrue(teen.blockAdult)
        assertTrue(teen.blockGambling)
        assertTrue(teen.blockMalware)
    }

    @Test
    fun matchesAgePresetDetectsExactMatchAndDeviations() {
        assertTrue(
            ProtectionReadinessEngine.matchesAgePreset(
                age = 10,
                dailyLimitMin = 120L,
                bedtimeStart = "21:00",
                bedtimeEnd = "06:30",
                blockAdult = true,
                blockGambling = true,
                blockMalware = true,
                blockSocial = true,
                safeSearchEnabled = true
            )
        )
        assertFalse(
            ProtectionReadinessEngine.matchesAgePreset(
                age = 10,
                dailyLimitMin = 180L,
                bedtimeStart = "21:00",
                bedtimeEnd = "06:30",
                blockAdult = true,
                blockGambling = true,
                blockMalware = true,
                blockSocial = true,
                safeSearchEnabled = true
            )
        )
    }

    @Test
    fun buildProfileUpdateMapSanitizesAndOptionallyIncludesAgePreset() {
        val basic = ProtectionReadinessEngine.buildProfileUpdateMap(
            name = "  Mia  ",
            age = 25L,
            deviceModel = "   ",
            avatarColor = "CORAL",
            applyAgePreset = false,
            fallbackDeviceModel = "Pixel"
        )
        assertEquals("Mia", basic["name"])
        assertEquals(18L, basic["age"])
        assertEquals("Pixel", basic["deviceModel"])
        assertEquals("CORAL", basic["avatarColor"])
        assertFalse(basic.containsKey("dailyLimitMin"))

        val withPreset = ProtectionReadinessEngine.buildProfileUpdateMap(
            name = "Leo",
            age = 7L,
            deviceModel = "Galaxy Tab",
            avatarColor = "INDIGO",
            applyAgePreset = true
        )
        assertEquals(90L, withPreset["dailyLimitMin"])
        assertEquals("20:00", withPreset["bedtimeStart"])
        assertEquals(true, withPreset["blockSocial"])
    }

    @Test
    fun evaluateReadinessOrdersPriorityStepsAndDetectsFullProtection() {
        val empty = ProtectionReadinessEngine.evaluateReadiness(
            vpnRunning = false,
            usageAccessGranted = false,
            notificationAccessGranted = false,
            batteryOptimizationIgnored = false,
            hasParentPin = false
        )
        assertEquals(0, empty.completedCount)
        assertEquals(5, empty.totalCount)
        assertEquals(ProtectionSetupStepId.LOCAL_DNS_VPN, empty.nextStep)
        assertFalse(empty.isFullyProtected)

        val partial = ProtectionReadinessEngine.evaluateReadiness(
            vpnRunning = true,
            usageAccessGranted = true,
            notificationAccessGranted = false,
            batteryOptimizationIgnored = true,
            hasParentPin = false
        )
        assertEquals(3, partial.completedCount)
        assertEquals(0.6f, partial.progressFraction, 0.001f)
        assertEquals(ProtectionSetupStepId.PARENT_PIN, partial.nextStep)
        assertFalse(partial.isFullyProtected)

        val full = ProtectionReadinessEngine.evaluateReadiness(
            vpnRunning = true,
            usageAccessGranted = true,
            notificationAccessGranted = true,
            batteryOptimizationIgnored = true,
            hasParentPin = true
        )
        assertEquals(5, full.completedCount)
        assertEquals(1f, full.progressFraction, 0.001f)
        assertNull(full.nextStep)
        assertTrue(full.isFullyProtected)
    }
}
