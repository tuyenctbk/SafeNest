package com.example.engine

import com.example.analytics.AppUsageCategory
import java.util.Calendar
import kotlin.math.ceil

enum class FocusPreset(
    val defaultMinutes: Int,
    val blockedCategories: Set<AppUsageCategory>
) {
    HOMEWORK(
        defaultMinutes = 45,
        blockedCategories = setOf(
            AppUsageCategory.GAMES,
            AppUsageCategory.SOCIAL,
            AppUsageCategory.VIDEO
        )
    ),
    DEEP_STUDY(
        defaultMinutes = 60,
        blockedCategories = setOf(
            AppUsageCategory.GAMES,
            AppUsageCategory.SOCIAL,
            AppUsageCategory.VIDEO,
            AppUsageCategory.OTHER
        )
    ),
    FAMILY_TIME(
        defaultMinutes = 30,
        blockedCategories = setOf(
            AppUsageCategory.GAMES,
            AppUsageCategory.SOCIAL,
            AppUsageCategory.VIDEO,
            AppUsageCategory.BROWSING,
            AppUsageCategory.OTHER
        )
    );

    companion object {
        fun fromRaw(raw: String?): FocusPreset =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: HOMEWORK
    }
}

data class FocusSessionState(
    val active: Boolean = false,
    val preset: FocusPreset = FocusPreset.HOMEWORK,
    val startedAtMs: Long = 0L,
    val endsAtMs: Long = 0L,
    val childId: String = ""
) {
    fun isActiveAt(nowMs: Long = System.currentTimeMillis()): Boolean =
        active && endsAtMs > nowMs

    fun remainingMs(nowMs: Long = System.currentTimeMillis()): Long =
        if (isActiveAt(nowMs)) (endsAtMs - nowMs).coerceAtLeast(0L) else 0L

    fun remainingMinutesCeil(nowMs: Long = System.currentTimeMillis()): Int {
        val rem = remainingMs(nowMs)
        if (rem <= 0L) return 0
        return ceil(rem / 60_000.0).toInt().coerceAtLeast(1)
    }

    fun progressFraction(nowMs: Long = System.currentTimeMillis()): Float {
        if (!isActiveAt(nowMs)) return 0f
        val total = (endsAtMs - startedAtMs).coerceAtLeast(1L)
        val elapsed = (nowMs - startedAtMs).coerceIn(0L, total)
        return (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

enum class DayScheduleKind {
    WEEKDAY,
    WEEKEND
}

data class DailySchedulePlan(
    val enabled: Boolean = false,
    val weekdayLimitMin: Int = 120,
    val weekdayBedtimeStart: String = "21:00",
    val weekdayBedtimeEnd: String = "06:30",
    val weekendLimitMin: Int = 180,
    val weekendBedtimeStart: String = "22:30",
    val weekendBedtimeEnd: String = "07:30"
)

data class ActiveScheduleResolution(
    val dayKind: DayScheduleKind,
    val targetLimitMin: Int,
    val targetBedtimeStart: String,
    val targetBedtimeEnd: String,
    val isAppliedToChild: Boolean
)

/**
 * Pure-Kotlin engine for Timed Focus / Homework Mode and Weekday vs. Weekend Daily Schedules.
 * Maps active focus sessions to DNS domain block patterns and resolves today's active schedule.
 */
object FocusScheduleEngine {

    const val MIN_FOCUS_MINUTES = 10
    const val MAX_FOCUS_MINUTES = 240
    const val MIN_SCHEDULE_LIMIT_MIN = 30
    const val MAX_SCHEDULE_LIMIT_MIN = 480

    val DURATION_PRESETS_MIN: List<Int> = listOf(15, 30, 45, 60, 90)
    val SCHEDULE_LIMIT_PRESETS_MIN: List<Int> = listOf(60, 90, 120, 150, 180, 240)

    fun startSession(
        preset: FocusPreset,
        durationMinutes: Int,
        childId: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): FocusSessionState {
        val safeMinutes = durationMinutes.coerceIn(MIN_FOCUS_MINUTES, MAX_FOCUS_MINUTES)
        return FocusSessionState(
            active = true,
            preset = preset,
            startedAtMs = nowMs,
            endsAtMs = nowMs + safeMinutes * 60_000L,
            childId = childId
        )
    }

    fun extendSession(
        current: FocusSessionState,
        extraMinutes: Int,
        nowMs: Long = System.currentTimeMillis()
    ): FocusSessionState {
        if (!current.isActiveAt(nowMs)) {
            return startSession(
                preset = current.preset,
                durationMinutes = extraMinutes.coerceAtLeast(MIN_FOCUS_MINUTES),
                childId = current.childId,
                nowMs = nowMs
            )
        }
        val maxEndsAt = nowMs + MAX_FOCUS_MINUTES * 60_000L
        val extendedEnd = (current.endsAtMs + extraMinutes.coerceAtLeast(1) * 60_000L)
            .coerceAtMost(maxEndsAt)
        return current.copy(
            active = true,
            endsAtMs = extendedEnd
        )
    }

    fun focusBlockedPatterns(
        session: FocusSessionState,
        nowMs: Long = System.currentTimeMillis()
    ): Set<String> {
        if (!session.isActiveAt(nowMs)) return emptySet()
        val patterns = linkedSetOf<String>()
        session.preset.blockedCategories.forEach { category ->
            patterns.addAll(CategoryTimeLimitEngine.domainPatternsForCategory(category))
        }
        return patterns
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun isWeekendDay(dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)): Boolean =
        dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

    fun todayScheduleKind(dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)): DayScheduleKind =
        if (isWeekendDay(dayOfWeek)) DayScheduleKind.WEEKEND else DayScheduleKind.WEEKDAY

    fun resolveTodaySchedule(
        plan: DailySchedulePlan,
        currentLimitMin: Long,
        currentBedtimeStart: String,
        currentBedtimeEnd: String,
        dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    ): ActiveScheduleResolution {
        val kind = todayScheduleKind(dayOfWeek)
        val targetLimit = (if (kind == DayScheduleKind.WEEKEND) plan.weekendLimitMin else plan.weekdayLimitMin)
            .coerceIn(MIN_SCHEDULE_LIMIT_MIN, MAX_SCHEDULE_LIMIT_MIN)
        val targetStart = if (kind == DayScheduleKind.WEEKEND) plan.weekendBedtimeStart else plan.weekdayBedtimeStart
        val targetEnd = if (kind == DayScheduleKind.WEEKEND) plan.weekendBedtimeEnd else plan.weekdayBedtimeEnd
        val applied = currentLimitMin == targetLimit.toLong() &&
            currentBedtimeStart == targetStart &&
            currentBedtimeEnd == targetEnd
        return ActiveScheduleResolution(
            dayKind = kind,
            targetLimitMin = targetLimit,
            targetBedtimeStart = targetStart,
            targetBedtimeEnd = targetEnd,
            isAppliedToChild = applied
        )
    }

    fun encodeFocusSession(session: FocusSessionState): String {
        val activeFlag = if (session.active) 1 else 0
        val cleanChildId = session.childId.replace("|", "")
        return "$activeFlag|${session.preset.name}|${session.startedAtMs}|${session.endsAtMs}|$cleanChildId"
    }

    fun decodeFocusSession(raw: String?): FocusSessionState {
        if (raw.isNullOrBlank()) return FocusSessionState()
        val parts = raw.split("|")
        if (parts.size < 4) return FocusSessionState()
        val active = parts[0] == "1"
        val preset = FocusPreset.fromRaw(parts[1])
        val startedAt = parts[2].toLongOrNull() ?: 0L
        val endsAt = parts[3].toLongOrNull() ?: 0L
        val childId = parts.getOrNull(4).orEmpty()
        return FocusSessionState(
            active = active && endsAt > 0L,
            preset = preset,
            startedAtMs = startedAt,
            endsAtMs = endsAt,
            childId = childId
        )
    }

    fun encodeDailySchedule(plan: DailySchedulePlan): String {
        val flag = if (plan.enabled) 1 else 0
        val wdLim = plan.weekdayLimitMin.coerceIn(MIN_SCHEDULE_LIMIT_MIN, MAX_SCHEDULE_LIMIT_MIN)
        val weLim = plan.weekendLimitMin.coerceIn(MIN_SCHEDULE_LIMIT_MIN, MAX_SCHEDULE_LIMIT_MIN)
        return "$flag|$wdLim|${plan.weekdayBedtimeStart}|${plan.weekdayBedtimeEnd}|$weLim|${plan.weekendBedtimeStart}|${plan.weekendBedtimeEnd}"
    }

    fun decodeDailySchedule(raw: String?): DailySchedulePlan {
        if (raw.isNullOrBlank()) return DailySchedulePlan()
        val parts = raw.split("|")
        if (parts.size < 7) return DailySchedulePlan()
        val defaults = DailySchedulePlan()
        return DailySchedulePlan(
            enabled = parts[0] == "1",
            weekdayLimitMin = parts[1].toIntOrNull()
                ?.coerceIn(MIN_SCHEDULE_LIMIT_MIN, MAX_SCHEDULE_LIMIT_MIN)
                ?: defaults.weekdayLimitMin,
            weekdayBedtimeStart = parts[2].ifBlank { defaults.weekdayBedtimeStart },
            weekdayBedtimeEnd = parts[3].ifBlank { defaults.weekdayBedtimeEnd },
            weekendLimitMin = parts[4].toIntOrNull()
                ?.coerceIn(MIN_SCHEDULE_LIMIT_MIN, MAX_SCHEDULE_LIMIT_MIN)
                ?: defaults.weekendLimitMin,
            weekendBedtimeStart = parts[5].ifBlank { defaults.weekendBedtimeStart },
            weekendBedtimeEnd = parts[6].ifBlank { defaults.weekendBedtimeEnd }
        )
    }
}
