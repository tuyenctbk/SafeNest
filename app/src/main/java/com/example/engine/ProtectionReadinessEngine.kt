package com.example.engine

/**
 * Age-band classification used to suggest balanced screen-time, bedtime,
 * and Local DNS shield defaults when editing or configuring a child profile.
 */
enum class AgeSafetyTier {
    EARLY_EXPLORER,   // Ages 3..8
    GROWING_LEARNER,  // Ages 9..12
    RESPONSIBLE_TEEN  // Ages 13..18
}

data class AgeSafetyPreset(
    val tier: AgeSafetyTier,
    val dailyLimitMin: Long,
    val bedtimeStart: String,
    val bedtimeEnd: String,
    val blockAdult: Boolean,
    val blockGambling: Boolean,
    val blockMalware: Boolean,
    val blockSocial: Boolean,
    val safeSearchEnabled: Boolean
)

/**
 * Ordered steps for the Guided Protection Readiness Checklist on Dashboard.
 * Priority order puts core real-time protection and anti-tamper PIN first.
 */
enum class ProtectionSetupStepId {
    LOCAL_DNS_VPN,
    USAGE_ACCESS,
    PARENT_PIN,
    NOTIFICATION_ACCESS,
    BATTERY_KEEP_ALIVE
}

data class ProtectionStepState(
    val id: ProtectionSetupStepId,
    val completed: Boolean
)

data class ProtectionReadinessSummary(
    val steps: List<ProtectionStepState>,
    val completedCount: Int,
    val totalCount: Int,
    val nextStep: ProtectionSetupStepId?,
    val progressFraction: Float,
    val isFullyProtected: Boolean
)

object ProtectionReadinessEngine {

    const val MIN_CHILD_AGE = 3L
    const val MAX_CHILD_AGE = 18L

    fun tierForAge(age: Long): AgeSafetyTier {
        val clamped = age.coerceIn(MIN_CHILD_AGE, MAX_CHILD_AGE)
        return when {
            clamped <= 8L -> AgeSafetyTier.EARLY_EXPLORER
            clamped <= 12L -> AgeSafetyTier.GROWING_LEARNER
            else -> AgeSafetyTier.RESPONSIBLE_TEEN
        }
    }

    fun recommendedPresetForAge(age: Long): AgeSafetyPreset {
        return when (tierForAge(age)) {
            AgeSafetyTier.EARLY_EXPLORER -> AgeSafetyPreset(
                tier = AgeSafetyTier.EARLY_EXPLORER,
                dailyLimitMin = 90L,
                bedtimeStart = "20:00",
                bedtimeEnd = "07:00",
                blockAdult = true,
                blockGambling = true,
                blockMalware = true,
                blockSocial = true,
                safeSearchEnabled = true
            )

            AgeSafetyTier.GROWING_LEARNER -> AgeSafetyPreset(
                tier = AgeSafetyTier.GROWING_LEARNER,
                dailyLimitMin = 120L,
                bedtimeStart = "21:00",
                bedtimeEnd = "06:30",
                blockAdult = true,
                blockGambling = true,
                blockMalware = true,
                blockSocial = true,
                safeSearchEnabled = true
            )

            AgeSafetyTier.RESPONSIBLE_TEEN -> AgeSafetyPreset(
                tier = AgeSafetyTier.RESPONSIBLE_TEEN,
                dailyLimitMin = 180L,
                bedtimeStart = "22:30",
                bedtimeEnd = "06:30",
                blockAdult = true,
                blockGambling = true,
                blockMalware = true,
                blockSocial = false,
                safeSearchEnabled = true
            )
        }
    }

    fun matchesAgePreset(
        age: Long,
        dailyLimitMin: Long,
        bedtimeStart: String,
        bedtimeEnd: String,
        blockAdult: Boolean,
        blockGambling: Boolean,
        blockMalware: Boolean,
        blockSocial: Boolean,
        safeSearchEnabled: Boolean
    ): Boolean {
        val preset = recommendedPresetForAge(age)
        return dailyLimitMin == preset.dailyLimitMin &&
            bedtimeStart == preset.bedtimeStart &&
            bedtimeEnd == preset.bedtimeEnd &&
            blockAdult == preset.blockAdult &&
            blockGambling == preset.blockGambling &&
            blockMalware == preset.blockMalware &&
            blockSocial == preset.blockSocial &&
            safeSearchEnabled == preset.safeSearchEnabled
    }

    fun presetUpdateMap(age: Long): Map<String, Any> {
        val preset = recommendedPresetForAge(age)
        return mapOf(
            "dailyLimitMin" to preset.dailyLimitMin,
            "bedtimeStart" to preset.bedtimeStart,
            "bedtimeEnd" to preset.bedtimeEnd,
            "blockAdult" to preset.blockAdult,
            "blockGambling" to preset.blockGambling,
            "blockMalware" to preset.blockMalware,
            "blockSocial" to preset.blockSocial,
            "safeSearchEnabled" to preset.safeSearchEnabled
        )
    }

    fun buildProfileUpdateMap(
        name: String,
        age: Long,
        deviceModel: String,
        avatarColor: String,
        applyAgePreset: Boolean,
        fallbackDeviceModel: String = "Android Device"
    ): Map<String, Any> {
        val cleanName = name.trim().take(40)
        val clampedAge = age.coerceIn(MIN_CHILD_AGE, MAX_CHILD_AGE)
        val cleanDevice = deviceModel.trim().ifEmpty { fallbackDeviceModel }.take(60)
        val updates = linkedMapOf<String, Any>(
            "name" to cleanName,
            "age" to clampedAge,
            "deviceModel" to cleanDevice,
            "avatarColor" to avatarColor
        )
        if (applyAgePreset) {
            updates.putAll(presetUpdateMap(clampedAge))
        }
        return updates
    }

    fun evaluateReadiness(
        vpnRunning: Boolean,
        usageAccessGranted: Boolean,
        notificationAccessGranted: Boolean,
        batteryOptimizationIgnored: Boolean,
        hasParentPin: Boolean
    ): ProtectionReadinessSummary {
        val steps = listOf(
            ProtectionStepState(ProtectionSetupStepId.LOCAL_DNS_VPN, vpnRunning),
            ProtectionStepState(ProtectionSetupStepId.USAGE_ACCESS, usageAccessGranted),
            ProtectionStepState(ProtectionSetupStepId.PARENT_PIN, hasParentPin),
            ProtectionStepState(ProtectionSetupStepId.NOTIFICATION_ACCESS, notificationAccessGranted),
            ProtectionStepState(ProtectionSetupStepId.BATTERY_KEEP_ALIVE, batteryOptimizationIgnored)
        )
        val completedCount = steps.count { it.completed }
        val totalCount = steps.size
        val nextStep = steps.firstOrNull { !it.completed }?.id
        return ProtectionReadinessSummary(
            steps = steps,
            completedCount = completedCount,
            totalCount = totalCount,
            nextStep = nextStep,
            progressFraction = if (totalCount == 0) 1f else completedCount.toFloat() / totalCount.toFloat(),
            isFullyProtected = completedCount == totalCount
        )
    }
}
