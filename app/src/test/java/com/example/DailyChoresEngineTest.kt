package com.example

import com.example.engine.ChoreIconKey
import com.example.engine.ChoreStatus
import com.example.engine.DailyChoresEngine
import com.example.engine.DailyChoresStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChoresEngineTest {

    @Test
    fun addRequestApproveAndStreakFlow() {
        var store = DailyChoresStore()
        store = DailyChoresEngine.addChore(
            store = store,
            childId = "c1",
            rawTitle = "  Read   20 min  ",
            rewardMinutes = 15,
            iconKey = ChoreIconKey.BOOK,
            todayKey = "2026-12-28",
            idProvider = { "chore_1" }
        )
        assertEquals(1, store.items.size)
        assertEquals("Read 20 min", store.items.first().title)

        // Child flags chore as done -> awaits parent approval
        store = DailyChoresEngine.requestApproval(store, "chore_1", todayKey = "2026-12-28")
        assertEquals(ChoreStatus.AWAITING_APPROVAL, store.items.first().status)
        assertEquals(1, DailyChoresEngine.totalAwaitingApproval(store, "2026-12-28"))

        // Parent approves -> grants 15 min & starts 1-day streak
        val approval1 = DailyChoresEngine.approveChore(store, "chore_1", todayKey = "2026-12-28")
        assertEquals(15, approval1.grantedMinutes)
        assertEquals(ChoreStatus.APPROVED, approval1.approvedItem?.status)

        val snapDay1 = DailyChoresEngine.snapshotForChild(approval1.store, "c1", todayKey = "2026-12-28")
        assertEquals(1, snapDay1.streakDays)
        assertEquals(15, snapDay1.bonusMinutesEarnedToday)
        assertTrue(snapDay1.allDoneToday)

        // Double-approve on same day grants 0 extra minutes
        val duplicateApproval = DailyChoresEngine.approveChore(approval1.store, "chore_1", todayKey = "2026-12-28")
        assertEquals(0, duplicateApproval.grantedMinutes)

        // Next day rollover resets chore status & daily bonus while preserving streak
        val rolledDay2 = DailyChoresEngine.rolloverForDate(approval1.store, todayKey = "2026-12-29")
        val snapDay2Start = DailyChoresEngine.snapshotForChild(rolledDay2, "c1", todayKey = "2026-12-29")
        assertEquals(ChoreStatus.PENDING, snapDay2Start.chores.first().status)
        assertEquals(1, snapDay2Start.streakDays)
        assertEquals(0, snapDay2Start.bonusMinutesEarnedToday)

        // Approving on consecutive day increments streak to 2
        val approval2 = DailyChoresEngine.approveChore(rolledDay2, "chore_1", todayKey = "2026-12-29")
        val snapDay2End = DailyChoresEngine.snapshotForChild(approval2.store, "c1", todayKey = "2026-12-29")
        assertEquals(2, snapDay2End.streakDays)
        assertEquals(15, snapDay2End.bonusMinutesEarnedToday)

        // Missing a full day resets streak back to 0
        val snapAfterGap = DailyChoresEngine.snapshotForChild(approval2.store, "c1", todayKey = "2026-12-31")
        assertEquals(0, snapAfterGap.streakDays)
    }

    @Test
    fun sendBackAndSortingPrioritizesAwaitingApproval() {
        var store = DailyChoresStore()
        store = DailyChoresEngine.addChore(store, "c1", "Tidy room", 10, ChoreIconKey.HOME, "2026-12-29") { "a" }
        store = DailyChoresEngine.addChore(store, "c1", "Homework", 20, ChoreIconKey.SCHOOL, "2026-12-29") { "b" }
        store = DailyChoresEngine.addChore(store, "c1", "Dishes", 10, ChoreIconKey.DINING, "2026-12-29") { "c" }

        store = DailyChoresEngine.approveChore(store, "a", "2026-12-29").store
        store = DailyChoresEngine.requestApproval(store, "c", "2026-12-29")

        val snap = DailyChoresEngine.snapshotForChild(store, "c1", "2026-12-29")
        assertEquals(listOf("c", "b", "a"), snap.chores.map { it.id })

        store = DailyChoresEngine.sendBack(store, "c", "2026-12-29")
        assertEquals(ChoreStatus.PENDING, store.items.first { it.id == "c" }.status)
    }

    @Test
    fun encodeDecodeRoundTripPreservesSpecialCharacters() {
        var store = DailyChoresStore()
        store = DailyChoresEngine.addChore(
            store = store,
            childId = "kid|1",
            rawTitle = "Clean desk; put books away 100%",
            rewardMinutes = 25,
            iconKey = ChoreIconKey.SCHOOL,
            todayKey = "2026-12-29",
            idProvider = { "id;1|a" }
        )
        store = DailyChoresEngine.approveChore(store, "id;1|a", "2026-12-29").store

        val encoded = DailyChoresEngine.encodeStore(store)
        val decoded = DailyChoresEngine.decodeStore(encoded)

        assertEquals(store.items, decoded.items)
        assertEquals(store.streaks, decoded.streaks)
    }

    @Test
    fun clampingAndDeleteChildData() {
        var store = DailyChoresStore()
        store = DailyChoresEngine.addChore(store, "c1", "Big task", 999, ChoreIconKey.STAR, "2026-12-29") { "x" }
        store = DailyChoresEngine.addChore(store, "c2", "Other task", 1, ChoreIconKey.MOON, "2026-12-29") { "y" }

        assertEquals(DailyChoresEngine.MAX_REWARD_MINUTES, store.items.first { it.id == "x" }.rewardMinutes)
        assertEquals(DailyChoresEngine.MIN_REWARD_MINUTES, store.items.first { it.id == "y" }.rewardMinutes)

        store = DailyChoresEngine.removeChildData(store, "c1")
        assertEquals(1, store.items.size)
        assertEquals("c2", store.items.first().childId)
    }
}
