package com.example.engine

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ChoreStatus {
    PENDING,
    AWAITING_APPROVAL,
    APPROVED;

    companion object {
        fun fromRaw(raw: String?): ChoreStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class ChoreIconKey {
    BOOK,
    HOME,
    SCHOOL,
    DINING,
    MOON,
    STAR;

    companion object {
        fun fromRaw(raw: String?): ChoreIconKey =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: STAR
    }
}

data class DailyChoreItem(
    val id: String,
    val childId: String,
    val title: String,
    val rewardMinutes: Int,
    val iconKey: ChoreIconKey = ChoreIconKey.STAR,
    val status: ChoreStatus = ChoreStatus.PENDING,
    val lastUpdatedDateKey: String = ""
)

data class ChildStreakState(
    val childId: String,
    val currentStreakDays: Int = 0,
    val lastCompletedDateKey: String = "",
    val bonusEarnedTodayMin: Int = 0,
    val bonusDateKey: String = ""
)

data class DailyChoresStore(
    val items: List<DailyChoreItem> = emptyList(),
    val streaks: Map<String, ChildStreakState> = emptyMap()
)

data class ChildChoresSnapshot(
    val childId: String,
    val chores: List<DailyChoreItem> = emptyList(),
    val totalCount: Int = 0,
    val approvedCount: Int = 0,
    val awaitingCount: Int = 0,
    val pendingCount: Int = 0,
    val streakDays: Int = 0,
    val bonusMinutesEarnedToday: Int = 0
) {
    val progressFraction: Float
        get() = if (totalCount <= 0) 0f else (approvedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    val allDoneToday: Boolean
        get() = totalCount > 0 && approvedCount == totalCount
}

data class ChoreApprovalResult(
    val store: DailyChoresStore,
    val grantedMinutes: Int,
    val approvedItem: DailyChoreItem?
)

/**
 * Pure-Kotlin engine for daily habit chores, child-initiated completion requests,
 * parent-approved bonus screen time, daily rollover, and completion streaks.
 */
object DailyChoresEngine {

    const val MIN_REWARD_MINUTES = 5
    const val MAX_REWARD_MINUTES = 60
    const val MAX_TITLE_LENGTH = 48
    const val MAX_CHORES_PER_CHILD = 20

    val REWARD_MINUTE_PRESETS: List<Int> = listOf(5, 10, 15, 20, 30)

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(nowMs))
    }

    fun yesterdayDateKey(todayKey: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(todayKey) }.getOrNull() ?: return ""
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return sdf.format(cal.time)
    }

    fun sanitizeTitle(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_TITLE_LENGTH)

    fun rolloverForDate(
        store: DailyChoresStore,
        todayKey: String = todayDateKey()
    ): DailyChoresStore {
        val yesterdayKey = yesterdayDateKey(todayKey)
        val rolledItems = store.items.map { item ->
            if (item.lastUpdatedDateKey == todayKey) {
                item
            } else {
                item.copy(
                    status = ChoreStatus.PENDING,
                    lastUpdatedDateKey = todayKey
                )
            }
        }
        val rolledStreaks = store.streaks.mapValues { (_, st) ->
            val validStreak = st.lastCompletedDateKey == todayKey || st.lastCompletedDateKey == yesterdayKey
            val keptBonus = st.bonusDateKey == todayKey
            st.copy(
                currentStreakDays = if (validStreak) st.currentStreakDays else 0,
                bonusEarnedTodayMin = if (keptBonus) st.bonusEarnedTodayMin else 0,
                bonusDateKey = if (keptBonus) todayKey else st.bonusDateKey
            )
        }
        return DailyChoresStore(items = rolledItems, streaks = rolledStreaks)
    }

    fun addChore(
        store: DailyChoresStore,
        childId: String,
        rawTitle: String,
        rewardMinutes: Int,
        iconKey: ChoreIconKey = ChoreIconKey.STAR,
        todayKey: String = todayDateKey(),
        idProvider: () -> String = { UUID.randomUUID().toString().take(12) }
    ): DailyChoresStore {
        val title = sanitizeTitle(rawTitle)
        if (childId.isBlank() || title.isEmpty()) return store
        val childCount = store.items.count { it.childId == childId }
        if (childCount >= MAX_CHORES_PER_CHILD) return store
        val safeReward = rewardMinutes.coerceIn(MIN_REWARD_MINUTES, MAX_REWARD_MINUTES)
        val newItem = DailyChoreItem(
            id = idProvider(),
            childId = childId,
            title = title,
            rewardMinutes = safeReward,
            iconKey = iconKey,
            status = ChoreStatus.PENDING,
            lastUpdatedDateKey = todayKey
        )
        val rolled = rolloverForDate(store, todayKey)
        return rolled.copy(
            items = rolled.items + newItem
        )
    }

    fun deleteChore(store: DailyChoresStore, choreId: String): DailyChoresStore =
        store.copy(items = store.items.filterNot { it.id == choreId })

    fun removeChildData(store: DailyChoresStore, childId: String): DailyChoresStore =
        store.copy(
            items = store.items.filterNot { it.childId == childId },
            streaks = store.streaks - childId
        )

    /**
     * Child-safe action: flags a pending chore as awaiting parent approval.
     * Cannot auto-grant screen time or alter already approved chores.
     */
    fun requestApproval(
        store: DailyChoresStore,
        choreId: String,
        todayKey: String = todayDateKey()
    ): DailyChoresStore {
        val rolled = rolloverForDate(store, todayKey)
        val updated = rolled.items.map { item ->
            if (item.id == choreId && item.status == ChoreStatus.PENDING) {
                item.copy(status = ChoreStatus.AWAITING_APPROVAL, lastUpdatedDateKey = todayKey)
            } else {
                item
            }
        }
        return rolled.copy(items = updated)
    }

    /**
     * Parent sends a requested chore back to pending (e.g., task not finished yet).
     */
    fun sendBack(
        store: DailyChoresStore,
        choreId: String,
        todayKey: String = todayDateKey()
    ): DailyChoresStore {
        val rolled = rolloverForDate(store, todayKey)
        val updated = rolled.items.map { item ->
            if (item.id == choreId && item.status == ChoreStatus.AWAITING_APPROVAL) {
                item.copy(status = ChoreStatus.PENDING, lastUpdatedDateKey = todayKey)
            } else {
                item
            }
        }
        return rolled.copy(items = updated)
    }

    /**
     * Parent approves a chore (from either PENDING or AWAITING_APPROVAL),
     * granting its bonus screen time minutes and updating the child's daily streak.
     */
    fun approveChore(
        store: DailyChoresStore,
        choreId: String,
        todayKey: String = todayDateKey()
    ): ChoreApprovalResult {
        val rolled = rolloverForDate(store, todayKey)
        val target = rolled.items.firstOrNull { it.id == choreId }
            ?: return ChoreApprovalResult(rolled, grantedMinutes = 0, approvedItem = null)
        if (target.status == ChoreStatus.APPROVED) {
            return ChoreApprovalResult(rolled, grantedMinutes = 0, approvedItem = target)
        }

        val approvedItem = target.copy(
            status = ChoreStatus.APPROVED,
            lastUpdatedDateKey = todayKey
        )
        val updatedItems = rolled.items.map { if (it.id == choreId) approvedItem else it }

        val yesterdayKey = yesterdayDateKey(todayKey)
        val currentStreak = rolled.streaks[target.childId] ?: ChildStreakState(childId = target.childId)
        val nextStreakDays = when (currentStreak.lastCompletedDateKey) {
            todayKey -> currentStreak.currentStreakDays.coerceAtLeast(1)
            yesterdayKey -> currentStreak.currentStreakDays + 1
            else -> 1
        }
        val nextBonus = (if (currentStreak.bonusDateKey == todayKey) currentStreak.bonusEarnedTodayMin else 0) +
            target.rewardMinutes

        val updatedStreaks = rolled.streaks + (
            target.childId to currentStreak.copy(
                currentStreakDays = nextStreakDays,
                lastCompletedDateKey = todayKey,
                bonusEarnedTodayMin = nextBonus,
                bonusDateKey = todayKey
            )
        )

        return ChoreApprovalResult(
            store = DailyChoresStore(items = updatedItems, streaks = updatedStreaks),
            grantedMinutes = target.rewardMinutes,
            approvedItem = approvedItem
        )
    }

    fun snapshotForChild(
        store: DailyChoresStore,
        childId: String,
        todayKey: String = todayDateKey()
    ): ChildChoresSnapshot {
        val rolled = rolloverForDate(store, todayKey)
        val sorted = rolled.items
            .filter { it.childId == childId }
            .sortedWith(
                compareBy<DailyChoreItem> { item ->
                    when (item.status) {
                        ChoreStatus.AWAITING_APPROVAL -> 0
                        ChoreStatus.PENDING -> 1
                        ChoreStatus.APPROVED -> 2
                    }
                }.thenBy { it.title.lowercase(Locale.ROOT) }
            )
        val streak = rolled.streaks[childId]
        return ChildChoresSnapshot(
            childId = childId,
            chores = sorted,
            totalCount = sorted.size,
            approvedCount = sorted.count { it.status == ChoreStatus.APPROVED },
            awaitingCount = sorted.count { it.status == ChoreStatus.AWAITING_APPROVAL },
            pendingCount = sorted.count { it.status == ChoreStatus.PENDING },
            streakDays = streak?.currentStreakDays ?: 0,
            bonusMinutesEarnedToday = if (streak?.bonusDateKey == todayKey) streak.bonusEarnedTodayMin else 0
        )
    }

    fun totalAwaitingApproval(
        store: DailyChoresStore,
        todayKey: String = todayDateKey()
    ): Int = rolloverForDate(store, todayKey).items.count { it.status == ChoreStatus.AWAITING_APPROVAL }

    // Pure-Kotlin delimiter-safe serialization (safe for DataStore & JVM unit tests without android.util.Base64)
    private fun escape(raw: String): String =
        raw.replace("%", "%25")
            .replace("|", "%7C")
            .replace(";", "%3B")
            .replace("\n", "%0A")

    private fun unescape(raw: String): String =
        raw.replace("%0A", "\n")
            .replace("%3B", ";")
            .replace("%7C", "|")
            .replace("%25", "%")

    fun encodeStore(store: DailyChoresStore): String {
        val itemsPart = store.items.joinToString(";") { item ->
            listOf(
                escape(item.id),
                escape(item.childId),
                escape(item.title),
                item.rewardMinutes.toString(),
                item.iconKey.name,
                item.status.name,
                escape(item.lastUpdatedDateKey)
            ).joinToString("|")
        }
        val streaksPart = store.streaks.values.joinToString(";") { st ->
            listOf(
                escape(st.childId),
                st.currentStreakDays.toString(),
                escape(st.lastCompletedDateKey),
                st.bonusEarnedTodayMin.toString(),
                escape(st.bonusDateKey)
            ).joinToString("|")
        }
        return "v1\n$itemsPart\n$streaksPart"
    }

    fun decodeStore(raw: String?): DailyChoresStore {
        if (raw.isNullOrBlank()) return DailyChoresStore()
        val lines = raw.split("\n")
        if (lines.size < 3 || lines[0] != "v1") return DailyChoresStore()

        val items = lines[1]
            .split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { row ->
                val p = row.split("|")
                if (p.size < 7) return@mapNotNull null
                val reward = p[3].toIntOrNull()?.coerceIn(MIN_REWARD_MINUTES, MAX_REWARD_MINUTES) ?: return@mapNotNull null
                DailyChoreItem(
                    id = unescape(p[0]),
                    childId = unescape(p[1]),
                    title = unescape(p[2]),
                    rewardMinutes = reward,
                    iconKey = ChoreIconKey.fromRaw(p[4]),
                    status = ChoreStatus.fromRaw(p[5]),
                    lastUpdatedDateKey = unescape(p[6])
                )
            }

        val streaks = lines[2]
            .split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { row ->
                val p = row.split("|")
                if (p.size < 5) return@mapNotNull null
                val childId = unescape(p[0])
                childId to ChildStreakState(
                    childId = childId,
                    currentStreakDays = (p[1].toIntOrNull() ?: 0).coerceAtLeast(0),
                    lastCompletedDateKey = unescape(p[2]),
                    bonusEarnedTodayMin = (p[3].toIntOrNull() ?: 0).coerceAtLeast(0),
                    bonusDateKey = unescape(p[4])
                )
            }.toMap()

        return DailyChoresStore(items = items, streaks = streaks)
    }
}
