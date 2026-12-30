package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.analytics.AppUsageCategory
import com.example.data.LocalFilterSnapshot
import com.example.data.LocalPinStore
import com.example.engine.CategoryTimeLimitEngine
import com.example.engine.DnsVerdict
import com.example.engine.DomainPatternMatch
import com.example.engine.DowntimeEnforcementEngine
import com.example.engine.DowntimeEnforcementReason
import com.example.engine.DowntimeStatus
import com.example.engine.FocusScheduleEngine
import com.example.engine.InMemoryDomainBlocklist
import com.example.engine.Ipv4UdpPacket
import com.example.engine.Ipv4UdpPacketCodec
import com.example.engine.LocalDnsFilterEngine
import com.example.engine.UpstreamDnsProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicLong

data class DnsLogEntry(
    val domain: String,
    val verdict: DnsVerdict,
    val timestampMs: Long = System.currentTimeMillis(),
    val matchedPattern: String? = null,
    val id: Long = nextLogId.incrementAndGet()
) {
    private companion object {
        val nextLogId = AtomicLong(0L)
    }
}

data class VpnRuntimeState(
    val running: Boolean = false,
    val queriesInspected: Int = 0,
    val queriesBlocked: Int = 0,
    val recentLogs: List<DnsLogEntry> = emptyList(),
    val activeInMemoryPatterns: List<String> = emptyList(),
    val allowedInMemoryPatterns: List<String> = emptyList(),
    val upstreamProvider: UpstreamDnsProvider = UpstreamDnsProvider.CLOUDFLARE_FAMILY,
    val lastBlocklistSyncMs: Long = 0L,
    val enforcedCategories: Set<AppUsageCategory> = emptySet(),
    val categoryBlockedPatterns: List<String> = emptyList(),
    val lastCategoryCheckMs: Long = 0L,
    val focusModeEnforced: Boolean = false,
    val focusBlockedPatterns: List<String> = emptyList(),
    val downtimeActive: Boolean = false,
    val downtimeReason: DowntimeEnforcementReason = DowntimeEnforcementReason.NONE,
    val downtimeBedtimeStart: String = "21:30",
    val downtimeBedtimeEnd: String = "06:30",
    val blockedAppDomainsCount: Int = 0
)

/**
 * Local DNS Proxy VpnService in pure Kotlin:
 * - Intercepts ONLY UDP port 53 traffic routed to virtual DNS 10.0.0.1/32 (zero bandwidth overhead).
 * - Checks queried domains against an O(labels) thread-safe in-memory blocklist.
 * - Replies locally with 0.0.0.0 (A) / :: (AAAA) sinkhole responses for blocked domains.
 * - Forwards allowed queries concurrently over protected UDP sockets with automatic upstream failover.
 */
class SafeNestDnsVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val upstreamConcurrency = Semaphore(permits = 32)
    private val tunWriteLock = Any()

    @Volatile
    private var vpnInterface: ParcelFileDescriptor? = null

    private var packetLoopJob: Job? = null

    private var categoryMonitorJob: Job? = null

    private lateinit var pinStore: LocalPinStore

    private val recentBlockedAlertTimes = java.util.concurrent.ConcurrentHashMap<String, Long>()

    @Volatile
    private var activeRules: LocalFilterSnapshot = LocalFilterSnapshot()

    private lateinit var usageChecker: DeviceProtectionChecker

    override fun onCreate() {
        super.onCreate()
        pinStore = LocalPinStore(applicationContext)
        usageChecker = DeviceProtectionChecker(applicationContext)
        serviceScope.launch {
            pinStore.filterSnapshotFlow.collect { snapshot ->
                activeRules = snapshot
                updateInMemoryBlocklist(snapshot.customBlockedDomains)
                updateAllowlist(snapshot.allowedDomains)
                updateUpstreamProvider(snapshot.upstreamDnsProvider)
                evaluateAndApplyCategoryLimits(usageChecker, snapshot)
                applyFocusModeFromSnapshot(snapshot)
                applyDowntimeAndBlockedApps(snapshot)
            }
        }
    }

    private fun applyDowntimeAndBlockedApps(rules: LocalFilterSnapshot) {
        val status = DowntimeEnforcementEngine.evaluate(rules)
        updateDowntimeEnforcement(status)
        updateBlockedAppEnforcement(status.blockedAppPatterns)
    }

    private fun applyFocusModeFromSnapshot(rules: LocalFilterSnapshot) {
        val nowMs = System.currentTimeMillis()
        val active = rules.focusSession.isActiveAt(nowMs)
        val patterns = if (active) {
            FocusScheduleEngine.focusBlockedPatterns(rules.focusSession, nowMs)
        } else {
            emptySet()
        }
        updateFocusModeEnforcement(active = active, patterns = patterns)
    }

    private fun evaluateAndApplyCategoryLimits(
        usageChecker: DeviceProtectionChecker,
        rules: LocalFilterSnapshot
    ) {
        val hasEnabledLimits = rules.categoryLimitRules.values.any { it.enabled }
        if (!hasEnabledLimits) {
            updateCategoryLimitEnforcement(emptySet(), emptySet())
            return
        }
        val todayUsage = runCatching { usageChecker.readTodayCategoryUsage() }.getOrNull()
        val evaluation = CategoryTimeLimitEngine.evaluate(
            rules = rules.categoryLimitRules,
            todayUsage = todayUsage
        )
        updateCategoryLimitEnforcement(
            exceededCategories = evaluation.exceededCategories,
            patterns = evaluation.autoBlockedPatterns
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }
        startVpn()
        return START_STICKY
    }

    private fun startVpn() {
        if (vpnInterface != null) return
        try {
            startForegroundCompat()
            val builder = Builder()
                .setSession(getString(R.string.vpn_session_name))
                .addAddress(VPN_CLIENT_IP, 32)
                .addDnsServer(VIRTUAL_DNS_IP)
                // Route ONLY virtual DNS 10.0.0.1/32 so non-DNS traffic bypasses TUN at full speed
                .addRoute(VIRTUAL_DNS_IP, 32)
                .setMtu(1500)
                .apply {
                    runCatching { addDisallowedApplication(packageName) }
                }

            val established = builder.establish()
            if (established == null) {
                Log.w(TAG, "VpnService.Builder.establish() returned null — VPN consent not granted.")
                stopVpn()
                return
            }

            vpnInterface = established
            _runtimeState.update { it.copy(running = true) }
            packetLoopJob = serviceScope.launch {
                val initial = runCatching { pinStore.getFilterSnapshot() }.getOrNull()
                if (initial != null) {
                    applyFilterSnapshot(initial)
                } else {
                    evaluateAndApplyCategoryLimits(usageChecker, activeRules)
                    applyFocusModeFromSnapshot(activeRules)
                    applyDowntimeAndBlockedApps(activeRules)
                }
                runLocalDnsProxyLoop(established)
            }
            categoryMonitorJob?.cancel()
            categoryMonitorJob = serviceScope.launch {
                while (isActive) {
                    delay(CATEGORY_LIMIT_POLL_MS)
                    evaluateAndApplyCategoryLimits(usageChecker, activeRules)
                    applyFocusModeFromSnapshot(activeRules)
                    applyDowntimeAndBlockedApps(activeRules)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Local DNS Proxy VPN", e)
            stopVpn()
        }
    }

    private fun applyFilterSnapshot(snapshot: LocalFilterSnapshot) {
        activeRules = snapshot
        updateInMemoryBlocklist(snapshot.customBlockedDomains)
        updateAllowlist(snapshot.allowedDomains)
        updateUpstreamProvider(snapshot.upstreamDnsProvider)
        evaluateAndApplyCategoryLimits(usageChecker, snapshot)
        applyFocusModeFromSnapshot(snapshot)
        applyDowntimeAndBlockedApps(snapshot)
    }

    private fun shouldEmitBlockedAlert(domain: String, verdict: DnsVerdict, nowMs: Long): Boolean {
        if (recentBlockedAlertTimes.size > 256) {
            val cutoff = nowMs - BLOCKED_ALERT_COOLDOWN_MS
            recentBlockedAlertTimes.entries.removeIf { it.value < cutoff }
        }
        val key = "$domain|${verdict.name}"
        val lastEmit = recentBlockedAlertTimes[key]
        if (lastEmit != null && (nowMs - lastEmit) < BLOCKED_ALERT_COOLDOWN_MS) {
            return false
        }
        recentBlockedAlertTimes[key] = nowMs
        return true
    }

    private fun runLocalDnsProxyLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val packetBuffer = ByteArray(32767)
        var cachedProvider = activeUpstreamProvider
        var upstreamServers = cachedProvider.servers.map { InetAddress.getByName(it) }

        try {
            while (serviceScope.isActive && vpnInterface === pfd) {
                val length = try {
                    input.read(packetBuffer)
                } catch (_: Exception) {
                    break
                }
                if (length <= 0) continue

                val desiredProvider = activeUpstreamProvider
                if (desiredProvider != cachedProvider) {
                    cachedProvider = desiredProvider
                    upstreamServers = desiredProvider.servers.map { InetAddress.getByName(it) }
                }

                // Filter strictly for IPv4 UDP packets destined for port 53
                val udpPacket = Ipv4UdpPacketCodec.parseUdpPacket(
                    buffer = packetBuffer,
                    length = length,
                    expectedDestPort = Ipv4UdpPacketCodec.DNS_PORT
                ) ?: continue

                val question = LocalDnsFilterEngine.parseDnsQuestion(udpPacket.payload) ?: continue
                val nowMs = System.currentTimeMillis()
                if (focusBlocklist.size() > 0 && !activeRules.focusSession.isActiveAt(nowMs)) {
                    updateFocusModeEnforcement(active = false, patterns = emptySet())
                }
                val liveDowntime = DowntimeEnforcementEngine.evaluate(activeRules)
                if (liveDowntime.isDowntimeActive != downtimeStatus.isDowntimeActive ||
                    liveDowntime.reason != downtimeStatus.reason
                ) {
                    updateDowntimeEnforcement(liveDowntime)
                }
                val evaluation = LocalDnsFilterEngine.evaluateDomain(
                    rawDomain = question.domain,
                    rules = activeRules,
                    customBlocklist = runtimeBlocklist,
                    categoryLimitBlocklist = categoryLimitBlocklist,
                    focusBlocklist = focusBlocklist,
                    allowlist = runtimeAllowlist,
                    blockedAppBlocklist = blockedAppBlocklist,
                    downtimeActive = liveDowntime.isDowntimeActive,
                    downtimeReason = liveDowntime.reason
                )

                val logEntry = DnsLogEntry(
                    domain = question.domain,
                    verdict = evaluation.verdict,
                    matchedPattern = evaluation.matchedPattern
                )
                _runtimeState.update { state ->
                    val updatedLogs = (listOf(logEntry) + state.recentLogs).take(25)
                    state.copy(
                        queriesInspected = state.queriesInspected + 1,
                        queriesBlocked = state.queriesBlocked + if (evaluation.blocked) 1 else 0,
                        recentLogs = updatedLogs
                    )
                }

                if (evaluation.blocked) {
                    if (shouldEmitBlockedAlert(question.domain, evaluation.verdict, nowMs)) {
                        _blockedEvents.tryEmit(logEntry)
                    }
                    val sinkholePayload = LocalDnsFilterEngine.buildSinkholeResponse(udpPacket.payload, question)
                    writeReplyToTun(pfd, output, udpPacket, sinkholePayload)
                } else {
                    val serversForQuery = upstreamServers
                    // Non-blocking concurrent upstream forwarding with failover
                    serviceScope.launch {
                        upstreamConcurrency.withPermit {
                            val upstreamResponse = forwardDnsWithFailover(udpPacket.payload, serversForQuery)
                            if (upstreamResponse != null && vpnInterface === pfd) {
                                writeReplyToTun(pfd, output, udpPacket, upstreamResponse)
                            }
                        }
                    }
                }
            }
        } finally {
            if (vpnInterface === pfd) {
                stopVpn()
            }
        }
    }

    private fun writeReplyToTun(
        pfd: ParcelFileDescriptor,
        output: FileOutputStream,
        request: Ipv4UdpPacket,
        dnsPayload: ByteArray
    ) {
        val replyPacket = Ipv4UdpPacketCodec.buildUdpReply(request, dnsPayload)
        synchronized(tunWriteLock) {
            if (vpnInterface !== pfd) return
            try {
                output.write(replyPacket)
            } catch (e: Exception) {
                Log.w(TAG, "Failed writing DNS reply to TUN: ${e.message}")
            }
        }
    }

    private fun forwardDnsWithFailover(
        query: ByteArray,
        upstreams: List<InetAddress>
    ): ByteArray? {
        for (upstream in upstreams) {
            val response = try {
                DatagramSocket().use { socket ->
                    if (!protect(socket)) {
                        Log.w(TAG, "Failed to protect upstream UDP socket")
                        return null
                    }
                    socket.soTimeout = UPSTREAM_TIMEOUT_MS
                    socket.send(DatagramPacket(query, query.size, upstream, Ipv4UdpPacketCodec.DNS_PORT))
                    val respBuf = ByteArray(4096)
                    val respPacket = DatagramPacket(respBuf, respBuf.size)
                    socket.receive(respPacket)
                    respBuf.copyOf(respPacket.length)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Upstream DNS ${upstream.hostAddress} failed: ${e.message}")
                null
            }
            if (response != null) return response
        }
        return null
    }

    private fun startForegroundCompat() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_safenest_shield)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopVpn() {
        packetLoopJob?.cancel()
        packetLoopJob = null
        categoryMonitorJob?.cancel()
        categoryMonitorJob = null
        synchronized(tunWriteLock) {
            val pfd = vpnInterface
            vpnInterface = null
            try {
                pfd?.close()
            } catch (_: Exception) {
            }
        }
        _runtimeState.update { it.copy(running = false) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        super.onRevoke()
        stopVpn()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopVpn()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "SafeNestDnsVpn"
        private const val CHANNEL_ID = "safenest_dns_vpn"
        private const val NOTIFICATION_ID = 4101
        private const val VPN_CLIENT_IP = "10.0.0.2"
        private const val VIRTUAL_DNS_IP = "10.0.0.1"
        private const val UPSTREAM_TIMEOUT_MS = 2000
        private const val CATEGORY_LIMIT_POLL_MS = 30_000L
        private const val BLOCKED_ALERT_COOLDOWN_MS = 60_000L

        const val ACTION_START = "com.example.action.START_DNS_VPN"
        const val ACTION_STOP = "com.example.action.STOP_DNS_VPN"

        private val runtimeBlocklist = InMemoryDomainBlocklist()
        private val runtimeAllowlist = InMemoryDomainBlocklist()
        private val categoryLimitBlocklist = InMemoryDomainBlocklist()
        private val focusBlocklist = InMemoryDomainBlocklist()
        private val blockedAppBlocklist = InMemoryDomainBlocklist()

        @Volatile
        private var downtimeStatus: DowntimeStatus = DowntimeStatus()

        @Volatile
        private var activeUpstreamProvider: UpstreamDnsProvider = UpstreamDnsProvider.CLOUDFLARE_FAMILY

        private val _runtimeState = MutableStateFlow(VpnRuntimeState())
        val runtimeState: StateFlow<VpnRuntimeState> = _runtimeState.asStateFlow()

        private val _blockedEvents = MutableSharedFlow<DnsLogEntry>(extraBufferCapacity = 32)
        val blockedEvents: SharedFlow<DnsLogEntry> = _blockedEvents.asSharedFlow()

        /**
         * Replaces the in-memory custom domain pattern blocklist atomically at runtime
         * and publishes the updated snapshot to observers immediately.
         */
        fun updateInMemoryBlocklist(domains: Set<String>) {
            runtimeBlocklist.replaceAll(domains)
            publishBlocklistSnapshot()
        }

        /**
         * Replaces the in-memory Always-Allow exception list atomically at runtime.
         */
        fun updateAllowlist(domains: Set<String>) {
            runtimeAllowlist.replaceAll(domains)
            val snapshot = runtimeAllowlist.snapshotPatterns()
            _runtimeState.update { state ->
                state.copy(
                    allowedInMemoryPatterns = snapshot,
                    lastBlocklistSyncMs = System.currentTimeMillis()
                )
            }
        }

        /**
         * Updates the active upstream family DNS resolver dynamically without restarting the VPN.
         */
        fun updateUpstreamProvider(provider: UpstreamDnsProvider) {
            activeUpstreamProvider = provider
            _runtimeState.update { state ->
                state.copy(upstreamProvider = provider)
            }
        }

        /**
         * Atomically updates the automatic category time-limit DNS blocklist enforced by VpnService
         * when UsageStats reports that one or more app categories reached their daily limit.
         */
        fun updateCategoryLimitEnforcement(
            exceededCategories: Set<AppUsageCategory>,
            patterns: Set<String>
        ) {
            categoryLimitBlocklist.replaceAll(patterns)
            val snapshotPatterns = categoryLimitBlocklist.snapshotPatterns()
            _runtimeState.update { state ->
                state.copy(
                    enforcedCategories = exceededCategories,
                    categoryBlockedPatterns = snapshotPatterns,
                    lastCategoryCheckMs = System.currentTimeMillis()
                )
            }
        }

        /**
         * Atomically updates the Timed Focus / Homework Mode DNS blocklist enforced by VpnService.
         */
        fun updateFocusModeEnforcement(
            active: Boolean,
            patterns: Set<String>
        ) {
            focusBlocklist.replaceAll(if (active) patterns else emptySet())
            val snapshotPatterns = focusBlocklist.snapshotPatterns()
            _runtimeState.update { state ->
                state.copy(
                    focusModeEnforced = active && snapshotPatterns.isNotEmpty(),
                    focusBlockedPatterns = snapshotPatterns
                )
            }
        }

        /**
         * Atomically updates manual Pause & scheduled Bedtime Downtime enforcement in VpnService.
         */
        fun updateDowntimeEnforcement(status: DowntimeStatus) {
            downtimeStatus = status
            _runtimeState.update { state ->
                state.copy(
                    downtimeActive = status.isDowntimeActive,
                    downtimeReason = status.reason,
                    downtimeBedtimeStart = status.bedtimeStart,
                    downtimeBedtimeEnd = status.bedtimeEnd
                )
            }
        }

        /**
         * Atomically updates DNS domain patterns derived from toggled Blocked Apps.
         */
        fun updateBlockedAppEnforcement(patterns: Set<String>) {
            blockedAppBlocklist.replaceAll(patterns)
            val count = blockedAppBlocklist.size()
            _runtimeState.update { state ->
                state.copy(blockedAppDomainsCount = count)
            }
        }

        /**
         * Adds a single domain pattern directly into the live in-memory blocklist.
         */
        fun addInMemoryPattern(rawPattern: String): String? {
            val added = runtimeBlocklist.addPattern(rawPattern) ?: return null
            publishBlocklistSnapshot()
            return added
        }

        /**
         * Removes a single domain pattern directly from the live in-memory blocklist.
         */
        fun removeInMemoryPattern(pattern: String): Boolean {
            val removed = runtimeBlocklist.removePattern(pattern)
            if (removed) {
                publishBlocklistSnapshot()
            }
            return removed
        }

        /**
         * Evaluates a test domain directly against the running VpnService's live in-memory lists
         * (Always-Allow exceptions first, then Pause/Bedtime downtime, custom, category-limit, focus-mode, and blocked-app auto-blocks).
         */
        fun testDomainAgainstInMemoryBlocklist(rawDomain: String): DomainPatternMatch {
            val allow = runtimeAllowlist.match(rawDomain)
            if (allow.blocked) {
                return DomainPatternMatch(
                    blocked = false,
                    matchedPattern = allow.matchedPattern,
                    patternType = allow.patternType,
                    allowlisted = true
                )
            }
            if (downtimeStatus.isDowntimeActive) {
                val patternLabel = if (downtimeStatus.reason == DowntimeEnforcementReason.BEDTIME) {
                    "bedtime:${downtimeStatus.bedtimeStart}-${downtimeStatus.bedtimeEnd}"
                } else {
                    "pause:active"
                }
                return DomainPatternMatch(
                    blocked = true,
                    matchedPattern = patternLabel
                )
            }
            val custom = runtimeBlocklist.match(rawDomain)
            if (custom.blocked) return custom
            val category = categoryLimitBlocklist.match(rawDomain)
            if (category.blocked) return category
            val focus = focusBlocklist.match(rawDomain)
            if (focus.blocked) return focus
            return blockedAppBlocklist.match(rawDomain)
        }

        fun getCustomBlocklist(): InMemoryDomainBlocklist = runtimeBlocklist

        fun getAllowlist(): InMemoryDomainBlocklist = runtimeAllowlist

        fun getCategoryLimitBlocklist(): InMemoryDomainBlocklist = categoryLimitBlocklist

        fun getFocusBlocklist(): InMemoryDomainBlocklist = focusBlocklist

        fun getBlockedAppBlocklist(): InMemoryDomainBlocklist = blockedAppBlocklist

        private fun publishBlocklistSnapshot() {
            val snapshot = runtimeBlocklist.snapshotPatterns()
            _runtimeState.update { state ->
                state.copy(
                    activeInMemoryPatterns = snapshot,
                    lastBlocklistSyncMs = System.currentTimeMillis()
                )
            }
        }

        fun startService(context: Context) {
            val intent = Intent(context, SafeNestDnsVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            if (!_runtimeState.value.running) return
            val intent = Intent(context, SafeNestDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }
}
