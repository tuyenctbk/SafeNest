package com.example.engine

import java.util.UUID

enum class ParentRequestType {
    EXTRA_TIME,
    SITE_UNBLOCK;

    companion object {
        fun fromRaw(raw: String?): ParentRequestType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EXTRA_TIME
    }
}

enum class ParentRequestStatus {
    PENDING,
    APPROVED,
    DENIED;

    companion object {
        fun fromRaw(raw: String?): ParentRequestStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class ParentRequestItem(
    val id: String,
    val childId: String,
    val type: ParentRequestType,
    val minutesRequested: Int = 0,
    val domain: String = "",
    val note: String = "",
    val status: ParentRequestStatus = ParentRequestStatus.PENDING,
    val createdAtMillis: Long = 0L,
    val resolvedAtMillis: Long = 0L
)

data class ParentRequestStore(
    val items: List<ParentRequestItem> = emptyList()
)

data class ChildRequestsSnapshot(
    val childId: String,
    val items: List<ParentRequestItem> = emptyList(),
    val pendingCount: Int = 0,
    val approvedCount: Int = 0,
    val deniedCount: Int = 0
)

sealed class RequestSubmitResult {
    data class Success(val store: ParentRequestStore, val item: ParentRequestItem) : RequestSubmitResult()
    data object InvalidDomain : RequestSubmitResult()
    data object DuplicatePending : RequestSubmitResult()
    data object PendingLimitReached : RequestSubmitResult()
    data object InvalidChild : RequestSubmitResult()
}

data class RequestResolutionResult(
    val store: ParentRequestStore,
    val resolvedItem: ParentRequestItem?,
    val grantedMinutes: Int = 0,
    val allowedDomain: String = ""
)

/**
 * Pure-Kotlin engine for child-initiated extra screen-time and website unblock requests,
 * with parent approval/denial workflows and delimiter-safe persistence.
 */
object ParentRequestEngine {

    const val MAX_NOTE_LENGTH = 60
    const val MAX_PENDING_PER_CHILD = 5
    const val MAX_RETAINED_PER_CHILD = 12
    const val MIN_EXTRA_MINUTES = 15
    const val MAX_EXTRA_MINUTES = 45

    val EXTRA_TIME_PRESETS: List<Int> = listOf(15, 30, 45)

    private val HOSTNAME_REGEX = Regex(
        "^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}$"
    )

    fun sanitizeNote(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").take(MAX_NOTE_LENGTH)

    /**
     * Normalizes a specific domain for child unblock requests.
     * Wildcards are intentionally rejected so children can only request exact sites.
     */
    fun normalizeRequestedDomain(raw: String): String? {
        val cleaned = InMemoryDomainBlocklist.normalizeQueryDomain(raw)
        if (cleaned.length !in 4..120) return null
        if (cleaned.contains('*') || cleaned.contains("..")) return null
        if (!HOSTNAME_REGEX.matches(cleaned)) return null
        return cleaned.removePrefix("www.")
    }

    fun submitExtraTimeRequest(
        store: ParentRequestStore,
        childId: String,
        minutes: Int,
        rawNote: String = "",
        nowMs: Long = System.currentTimeMillis(),
        idProvider: () -> String = { UUID.randomUUID().toString().take(12) }
    ): RequestSubmitResult {
        if (childId.isBlank()) return RequestSubmitResult.InvalidChild
        val pendingCount = store.items.count {
            it.childId == childId && it.status == ParentRequestStatus.PENDING
        }
        if (pendingCount >= MAX_PENDING_PER_CHILD) return RequestSubmitResult.PendingLimitReached

        val safeMinutes = minutes.coerceIn(MIN_EXTRA_MINUTES, MAX_EXTRA_MINUTES)
        val item = ParentRequestItem(
            id = idProvider(),
            childId = childId,
            type = ParentRequestType.EXTRA_TIME,
            minutesRequested = safeMinutes,
            note = sanitizeNote(rawNote),
            status = ParentRequestStatus.PENDING,
            createdAtMillis = nowMs
        )
        return RequestSubmitResult.Success(
            store = pruneForChild(store.copy(items = listOf(item) + store.items), childId),
            item = item
        )
    }

    fun submitSiteUnblockRequest(
        store: ParentRequestStore,
        childId: String,
        rawDomain: String,
        rawNote: String = "",
        nowMs: Long = System.currentTimeMillis(),
        idProvider: () -> String = { UUID.randomUUID().toString().take(12) }
    ): RequestSubmitResult {
        if (childId.isBlank()) return RequestSubmitResult.InvalidChild
        val domain = normalizeRequestedDomain(rawDomain) ?: return RequestSubmitResult.InvalidDomain
        val hasDuplicate = store.items.any {
            it.childId == childId &&
                it.type == ParentRequestType.SITE_UNBLOCK &&
                it.status == ParentRequestStatus.PENDING &&
                it.domain.equals(domain, ignoreCase = true)
        }
        if (hasDuplicate) return RequestSubmitResult.DuplicatePending

        val pendingCount = store.items.count {
            it.childId == childId && it.status == ParentRequestStatus.PENDING
        }
        if (pendingCount >= MAX_PENDING_PER_CHILD) return RequestSubmitResult.PendingLimitReached

        val item = ParentRequestItem(
            id = idProvider(),
            childId = childId,
            type = ParentRequestType.SITE_UNBLOCK,
            domain = domain,
            note = sanitizeNote(rawNote),
            status = ParentRequestStatus.PENDING,
            createdAtMillis = nowMs
        )
        return RequestSubmitResult.Success(
            store = pruneForChild(store.copy(items = listOf(item) + store.items), childId),
            item = item
        )
    }

    fun approveRequest(
        store: ParentRequestStore,
        requestId: String,
        nowMs: Long = System.currentTimeMillis()
    ): RequestResolutionResult {
        val target = store.items.firstOrNull { it.id == requestId }
            ?: return RequestResolutionResult(store, resolvedItem = null)
        if (target.status != ParentRequestStatus.PENDING) {
            return RequestResolutionResult(store, resolvedItem = null)
        }
        val approved = target.copy(
            status = ParentRequestStatus.APPROVED,
            resolvedAtMillis = nowMs
        )
        val updated = store.items.map { if (it.id == requestId) approved else it }
        return RequestResolutionResult(
            store = ParentRequestStore(updated),
            resolvedItem = approved,
            grantedMinutes = if (approved.type == ParentRequestType.EXTRA_TIME) approved.minutesRequested else 0,
            allowedDomain = if (approved.type == ParentRequestType.SITE_UNBLOCK) approved.domain else ""
        )
    }

    fun denyRequest(
        store: ParentRequestStore,
        requestId: String,
        nowMs: Long = System.currentTimeMillis()
    ): RequestResolutionResult {
        val target = store.items.firstOrNull { it.id == requestId }
            ?: return RequestResolutionResult(store, resolvedItem = null)
        if (target.status != ParentRequestStatus.PENDING) {
            return RequestResolutionResult(store, resolvedItem = null)
        }
        val denied = target.copy(
            status = ParentRequestStatus.DENIED,
            resolvedAtMillis = nowMs
        )
        val updated = store.items.map { if (it.id == requestId) denied else it }
        return RequestResolutionResult(
            store = ParentRequestStore(updated),
            resolvedItem = denied
        )
    }

    fun dismissRequest(store: ParentRequestStore, requestId: String): ParentRequestStore =
        store.copy(items = store.items.filterNot { it.id == requestId })

    fun clearResolvedForChild(store: ParentRequestStore, childId: String): ParentRequestStore =
        store.copy(
            items = store.items.filterNot {
                it.childId == childId && it.status != ParentRequestStatus.PENDING
            }
        )

    fun removeChildData(store: ParentRequestStore, childId: String): ParentRequestStore =
        store.copy(items = store.items.filterNot { it.childId == childId })

    fun snapshotForChild(
        store: ParentRequestStore,
        childId: String
    ): ChildRequestsSnapshot {
        val filtered = store.items
            .filter { it.childId == childId }
            .sortedWith(
                compareBy<ParentRequestItem> { item ->
                    when (item.status) {
                        ParentRequestStatus.PENDING -> 0
                        ParentRequestStatus.APPROVED -> 1
                        ParentRequestStatus.DENIED -> 2
                    }
                }.thenByDescending { it.createdAtMillis }
            )
        return ChildRequestsSnapshot(
            childId = childId,
            items = filtered,
            pendingCount = filtered.count { it.status == ParentRequestStatus.PENDING },
            approvedCount = filtered.count { it.status == ParentRequestStatus.APPROVED },
            deniedCount = filtered.count { it.status == ParentRequestStatus.DENIED }
        )
    }

    fun totalPendingCount(store: ParentRequestStore): Int =
        store.items.count { it.status == ParentRequestStatus.PENDING }

    private fun pruneForChild(store: ParentRequestStore, childId: String): ParentRequestStore {
        val childItems = store.items.filter { it.childId == childId }
        if (childItems.size <= MAX_RETAINED_PER_CHILD) return store
        val keepPending = childItems.filter { it.status == ParentRequestStatus.PENDING }
        val remainingBudget = (MAX_RETAINED_PER_CHILD - keepPending.size).coerceAtLeast(0)
        val keepResolved = childItems
            .filter { it.status != ParentRequestStatus.PENDING }
            .sortedByDescending { it.resolvedAtMillis.coerceAtLeast(it.createdAtMillis) }
            .take(remainingBudget)
        val keptIds = (keepPending + keepResolved).map { it.id }.toSet()
        return store.copy(
            items = store.items.filter { it.childId != childId || it.id in keptIds }
        )
    }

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

    fun encodeStore(store: ParentRequestStore): String {
        val rows = store.items.joinToString(";") { item ->
            listOf(
                escape(item.id),
                escape(item.childId),
                item.type.name,
                item.minutesRequested.toString(),
                escape(item.domain),
                escape(item.note),
                item.status.name,
                item.createdAtMillis.toString(),
                item.resolvedAtMillis.toString()
            ).joinToString("|")
        }
        return "v1\n$rows"
    }

    fun decodeStore(raw: String?): ParentRequestStore {
        if (raw.isNullOrBlank()) return ParentRequestStore()
        val lines = raw.split("\n")
        if (lines.size < 2 || lines[0] != "v1") return ParentRequestStore()
        val items = lines[1]
            .split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { row ->
                val p = row.split("|")
                if (p.size < 9) return@mapNotNull null
                ParentRequestItem(
                    id = unescape(p[0]),
                    childId = unescape(p[1]),
                    type = ParentRequestType.fromRaw(p[2]),
                    minutesRequested = (p[3].toIntOrNull() ?: 0).coerceIn(0, MAX_EXTRA_MINUTES),
                    domain = unescape(p[4]),
                    note = unescape(p[5]),
                    status = ParentRequestStatus.fromRaw(p[6]),
                    createdAtMillis = (p[7].toLongOrNull() ?: 0L).coerceAtLeast(0L),
                    resolvedAtMillis = (p[8].toLongOrNull() ?: 0L).coerceAtLeast(0L)
                )
            }
        return ParentRequestStore(items)
    }
}
