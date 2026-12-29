package com.example

import com.example.engine.ParentRequestEngine
import com.example.engine.ParentRequestStatus
import com.example.engine.ParentRequestStore
import com.example.engine.ParentRequestType
import com.example.engine.RequestSubmitResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentRequestEngineTest {

    @Test
    fun normalizeRequestedDomain_stripsSchemePathAndWwwAndRejectsWildcards() {
        assertEquals(
            "khanacademy.org",
            ParentRequestEngine.normalizeRequestedDomain("https://www.KhanAcademy.org/math/algebra?x=1")
        )
        assertEquals(
            "docs.python.org",
            ParentRequestEngine.normalizeRequestedDomain("docs.python.org")
        )
        assertNull(ParentRequestEngine.normalizeRequestedDomain("*.example.com"))
        assertNull(ParentRequestEngine.normalizeRequestedDomain("example..com"))
        assertNull(ParentRequestEngine.normalizeRequestedDomain("notadomain"))
        assertNull(ParentRequestEngine.normalizeRequestedDomain(""))
    }

    @Test
    fun submitExtraTimeRequest_clampsMinutesSanitizesNoteAndEnforcesPendingCap() {
        var store = ParentRequestStore()

        val first = ParentRequestEngine.submitExtraTimeRequest(
            store = store,
            childId = "c1",
            minutes = 999,
            rawNote = "   Finish   reading\nchapter   3   ",
            nowMs = 1000L,
            idProvider = { "r1" }
        )
        assertTrue(first is RequestSubmitResult.Success)
        val ok = first as RequestSubmitResult.Success
        assertEquals(ParentRequestEngine.MAX_EXTRA_MINUTES, ok.item.minutesRequested)
        assertEquals("Finish reading chapter 3", ok.item.note)
        store = ok.store

        val low = ParentRequestEngine.submitExtraTimeRequest(
            store = store,
            childId = "c1",
            minutes = 1,
            nowMs = 1001L,
            idProvider = { "r2" }
        ) as RequestSubmitResult.Success
        assertEquals(ParentRequestEngine.MIN_EXTRA_MINUTES, low.item.minutesRequested)
        store = low.store

        for (i in 3..ParentRequestEngine.MAX_PENDING_PER_CHILD) {
            store = (ParentRequestEngine.submitExtraTimeRequest(
                store = store,
                childId = "c1",
                minutes = 15,
                nowMs = 1000L + i,
                idProvider = { "r$i" }
            ) as RequestSubmitResult.Success).store
        }

        val capped = ParentRequestEngine.submitExtraTimeRequest(
            store = store,
            childId = "c1",
            minutes = 15,
            nowMs = 2000L,
            idProvider = { "r_extra" }
        )
        assertTrue(capped is RequestSubmitResult.PendingLimitReached)

        val invalidChild = ParentRequestEngine.submitExtraTimeRequest(store, "   ", 15)
        assertTrue(invalidChild is RequestSubmitResult.InvalidChild)
    }

    @Test
    fun submitSiteUnblockRequest_validatesDomainAndBlocksDuplicatePending() {
        var store = ParentRequestStore()

        val invalid = ParentRequestEngine.submitSiteUnblockRequest(
            store = store,
            childId = "c1",
            rawDomain = "*.school.edu"
        )
        assertTrue(invalid is RequestSubmitResult.InvalidDomain)

        val first = ParentRequestEngine.submitSiteUnblockRequest(
            store = store,
            childId = "c1",
            rawDomain = "https://www.khanacademy.org/math",
            rawNote = "School site",
            nowMs = 100L,
            idProvider = { "s1" }
        ) as RequestSubmitResult.Success
        assertEquals("khanacademy.org", first.item.domain)
        assertEquals(ParentRequestType.SITE_UNBLOCK, first.item.type)
        store = first.store

        val dup = ParentRequestEngine.submitSiteUnblockRequest(
            store = store,
            childId = "c1",
            rawDomain = "KHANACADEMY.ORG",
            nowMs = 200L,
            idProvider = { "s2" }
        )
        assertTrue(dup is RequestSubmitResult.DuplicatePending)

        // Different child can still request the same site
        val otherChild = ParentRequestEngine.submitSiteUnblockRequest(
            store = store,
            childId = "c2",
            rawDomain = "khanacademy.org",
            nowMs = 201L,
            idProvider = { "s3" }
        )
        assertTrue(otherChild is RequestSubmitResult.Success)
    }

    @Test
    fun approveAndDeny_resolveOnceAndReturnExpectedPayloads() {
        var store = ParentRequestStore()
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c1", 30, "Homework", nowMs = 10L, idProvider = { "t1" }
        ) as RequestSubmitResult.Success).store
        store = (ParentRequestEngine.submitSiteUnblockRequest(
            store, "c1", "wikipedia.org", "Reading", nowMs = 20L, idProvider = { "s1" }
        ) as RequestSubmitResult.Success).store

        val approveTime = ParentRequestEngine.approveRequest(store, "t1", nowMs = 50L)
        assertNotNull(approveTime.resolvedItem)
        assertEquals(30, approveTime.grantedMinutes)
        assertEquals("", approveTime.allowedDomain)
        assertEquals(ParentRequestStatus.APPROVED, approveTime.resolvedItem?.status)
        store = approveTime.store

        // Double approval is ignored
        val secondApprove = ParentRequestEngine.approveRequest(store, "t1", nowMs = 60L)
        assertNull(secondApprove.resolvedItem)
        assertEquals(0, secondApprove.grantedMinutes)

        val approveSite = ParentRequestEngine.approveRequest(store, "s1", nowMs = 70L)
        assertEquals("wikipedia.org", approveSite.allowedDomain)
        assertEquals(0, approveSite.grantedMinutes)
        store = approveSite.store

        // Add another and deny
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c1", 15, "Finish game", nowMs = 80L, idProvider = { "t2" }
        ) as RequestSubmitResult.Success).store
        val denied = ParentRequestEngine.denyRequest(store, "t2", nowMs = 90L)
        assertEquals(ParentRequestStatus.DENIED, denied.resolvedItem?.status)
        assertEquals(0, denied.grantedMinutes)
        store = denied.store

        val secondDeny = ParentRequestEngine.denyRequest(store, "t2", nowMs = 100L)
        assertNull(secondDeny.resolvedItem)

        val snapshot = ParentRequestEngine.snapshotForChild(store, "c1")
        assertEquals(0, snapshot.pendingCount)
        assertEquals(2, snapshot.approvedCount)
        assertEquals(1, snapshot.deniedCount)
    }

    @Test
    fun snapshotOrdering_dismissClearResolvedAndRemoveChildData() {
        var store = ParentRequestStore()
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c1", 15, nowMs = 10L, idProvider = { "old_pending" }
        ) as RequestSubmitResult.Success).store
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c1", 30, nowMs = 20L, idProvider = { "approved_item" }
        ) as RequestSubmitResult.Success).store
        store = ParentRequestEngine.approveRequest(store, "approved_item", nowMs = 30L).store
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c1", 45, nowMs = 40L, idProvider = { "new_pending" }
        ) as RequestSubmitResult.Success).store
        store = (ParentRequestEngine.submitSiteUnblockRequest(
            store, "c1", "pbskids.org", nowMs = 50L, idProvider = { "denied_item" }
        ) as RequestSubmitResult.Success).store
        store = ParentRequestEngine.denyRequest(store, "denied_item", nowMs = 60L).store
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store, "c2", 15, nowMs = 70L, idProvider = { "other_child" }
        ) as RequestSubmitResult.Success).store

        val snap = ParentRequestEngine.snapshotForChild(store, "c1")
        assertEquals(
            listOf("new_pending", "old_pending", "approved_item", "denied_item"),
            snap.items.map { it.id }
        )
        assertEquals(3, ParentRequestEngine.totalPendingCount(store))

        val cleared = ParentRequestEngine.clearResolvedForChild(store, "c1")
        assertEquals(
            listOf("new_pending", "old_pending"),
            ParentRequestEngine.snapshotForChild(cleared, "c1").items.map { it.id }
        )
        assertEquals(1, ParentRequestEngine.snapshotForChild(cleared, "c2").items.size)

        val dismissed = ParentRequestEngine.dismissRequest(cleared, "old_pending")
        assertEquals(
            listOf("new_pending"),
            ParentRequestEngine.snapshotForChild(dismissed, "c1").items.map { it.id }
        )

        val removedChild = ParentRequestEngine.removeChildData(dismissed, "c1")
        assertTrue(ParentRequestEngine.snapshotForChild(removedChild, "c1").items.isEmpty())
        assertEquals(1, ParentRequestEngine.snapshotForChild(removedChild, "c2").items.size)
    }

    @Test
    fun pruning_keepsPendingAndMostRecentResolvedUpToMaxRetained() {
        var store = ParentRequestStore()
        for (i in 1..15) {
            val id = "req_$i"
            store = (ParentRequestEngine.submitExtraTimeRequest(
                store, "c1", 15, nowMs = i * 10L, idProvider = { id }
            ) as RequestSubmitResult.Success).store
            store = ParentRequestEngine.approveRequest(store, id, nowMs = i * 10L + 5L).store
        }
        val snap = ParentRequestEngine.snapshotForChild(store, "c1")
        assertEquals(ParentRequestEngine.MAX_RETAINED_PER_CHILD, snap.items.size)
        assertTrue(snap.items.any { it.id == "req_15" })
        assertTrue(snap.items.none { it.id == "req_1" })
    }

    @Test
    fun encodeAndDecode_roundTripsSpecialCharactersAndHandlesCorruptInput() {
        var store = ParentRequestStore()
        store = (ParentRequestEngine.submitSiteUnblockRequest(
            store = store,
            childId = "child|1;a%b",
            rawDomain = "khanacademy.org",
            rawNote = "Math 100% | quiz; today",
            nowMs = 123456L,
            idProvider = { "id|;%" }
        ) as RequestSubmitResult.Success).store
        store = (ParentRequestEngine.submitExtraTimeRequest(
            store = store,
            childId = "child2",
            minutes = 30,
            rawNote = "Finish book",
            nowMs = 234567L,
            idProvider = { "t2" }
        ) as RequestSubmitResult.Success).store
        store = ParentRequestEngine.approveRequest(store, "t2", nowMs = 345678L).store

        val encoded = ParentRequestEngine.encodeStore(store)
        val decoded = ParentRequestEngine.decodeStore(encoded)
        assertEquals(store, decoded)

        assertEquals(ParentRequestStore(), ParentRequestEngine.decodeStore(null))
        assertEquals(ParentRequestStore(), ParentRequestEngine.decodeStore(""))
        assertEquals(ParentRequestStore(), ParentRequestEngine.decodeStore("v0\nbad"))
    }
}
