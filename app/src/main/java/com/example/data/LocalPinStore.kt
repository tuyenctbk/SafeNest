package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.analytics.AppUsageCategory
import com.example.engine.CategoryLimitRule
import com.example.engine.CategoryTimeLimitEngine
import com.example.engine.DailyChoresEngine
import com.example.engine.DailyChoresStore
import com.example.engine.DailySchedulePlan
import com.example.engine.FocusScheduleEngine
import com.example.engine.FocusSessionState
import com.example.engine.ParentRequestEngine
import com.example.engine.ParentRequestStore
import com.example.engine.UpstreamDnsProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.safeNestDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "safenest_local_prefs"
)

data class LocalFilterSnapshot(
    val blockAdult: Boolean = true,
    val blockGambling: Boolean = true,
    val blockMalware: Boolean = true,
    val blockSocial: Boolean = false,
    val safeSearchEnabled: Boolean = true,
    val aiProtectionEnabled: Boolean = true,
    val customBlockedDomains: Set<String> = emptySet(),
    val allowedDomains: Set<String> = emptySet(),
    val upstreamDnsProvider: UpstreamDnsProvider = UpstreamDnsProvider.CLOUDFLARE_FAMILY,
    val categoryLimitRules: Map<AppUsageCategory, CategoryLimitRule> = CategoryTimeLimitEngine.defaultRuleMap(),
    val focusSession: FocusSessionState = FocusSessionState(),
    val dailySchedulePlan: DailySchedulePlan = DailySchedulePlan(),
    val dailyChoresStore: DailyChoresStore = DailyChoresStore(),
    val parentRequestsStore: ParentRequestStore = ParentRequestStore(),
    val activeChildId: String = "",
    val activeChildName: String = "",
    val weeklySummaryNotifyEnabled: Boolean = true,
    val lastWeeklySummaryWeekKey: String = "",
    val lastAutoAppliedScheduleKey: String = "",
    val autoAppliedScheduleKeys: Set<String> = emptySet(),
    val downtimePaused: Boolean = false,
    val bedtimeStart: String = "21:30",
    val bedtimeEnd: String = "06:30",
    val bedtimeEnforcementEnabled: Boolean = true,
    val blockedAppPackages: Set<String> = emptySet()
)

class LocalPinStore(private val context: Context) {

    private val pinHashKey = stringPreferencesKey("parent_pin_hash")
    private val blockAdultKey = booleanPreferencesKey("dns_block_adult")
    private val blockGamblingKey = booleanPreferencesKey("dns_block_gambling")
    private val blockMalwareKey = booleanPreferencesKey("dns_block_malware")
    private val blockSocialKey = booleanPreferencesKey("dns_block_social")
    private val safeSearchKey = booleanPreferencesKey("dns_safe_search")
    private val aiProtectionKey = booleanPreferencesKey("edge_ai_enabled")
    private val customDomainsKey = stringSetPreferencesKey("dns_custom_domains")
    private val allowedDomainsKey = stringSetPreferencesKey("dns_allowed_domains")
    private val upstreamDnsProviderKey = stringPreferencesKey("dns_upstream_provider_v1")
    private val categoryLimitsKey = stringPreferencesKey("category_hard_limits_v1")
    private val focusSessionKey = stringPreferencesKey("focus_session_v1")
    private val dailyScheduleKey = stringPreferencesKey("daily_schedule_plan_v1")
    private val dailyChoresKey = stringPreferencesKey("daily_chores_v1")
    private val parentRequestsKey = stringPreferencesKey("parent_requests_v1")
    private val activeChildIdKey = stringPreferencesKey("active_child_id")
    private val activeChildNameKey = stringPreferencesKey("active_child_name")
    private val weeklySummaryNotifyEnabledKey = booleanPreferencesKey("weekly_summary_notify_enabled")
    private val weeklySummaryLastSentWeekKey = stringPreferencesKey("weekly_summary_last_sent_week")
    private val lastAutoAppliedScheduleKey = stringPreferencesKey("last_auto_applied_schedule_key")
    private val autoAppliedScheduleKeysKey = stringSetPreferencesKey("last_auto_applied_schedule_keys_v1")
    private val localPrivateModeKey = booleanPreferencesKey("local_private_mode_enabled")
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed_v1")
    private val downtimePausedKey = booleanPreferencesKey("downtime_paused_v1")
    private val bedtimeStartKey = stringPreferencesKey("bedtime_start_v1")
    private val bedtimeEndKey = stringPreferencesKey("bedtime_end_v1")
    private val bedtimeEnforcementEnabledKey = booleanPreferencesKey("bedtime_enforcement_enabled_v1")
    private val blockedAppPackagesKey = stringSetPreferencesKey("blocked_app_packages_v1")

    val localPrivateModeFlow: Flow<Boolean> = context.safeNestDataStore.data.map { prefs ->
        prefs[localPrivateModeKey] ?: false
    }

    val onboardingCompletedFlow: Flow<Boolean> = context.safeNestDataStore.data.map { prefs ->
        prefs[onboardingCompletedKey] ?: false
    }

    suspend fun setLocalPrivateMode(enabled: Boolean) {
        context.safeNestDataStore.edit { prefs ->
            prefs[localPrivateModeKey] = enabled
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.safeNestDataStore.edit { prefs ->
            prefs[onboardingCompletedKey] = completed
        }
    }

    val pinHashFlow: Flow<String> = context.safeNestDataStore.data.map { prefs ->
        prefs[pinHashKey] ?: ""
    }

    val filterSnapshotFlow: Flow<LocalFilterSnapshot> = context.safeNestDataStore.data.map { prefs ->
        LocalFilterSnapshot(
            blockAdult = prefs[blockAdultKey] ?: true,
            blockGambling = prefs[blockGamblingKey] ?: true,
            blockMalware = prefs[blockMalwareKey] ?: true,
            blockSocial = prefs[blockSocialKey] ?: false,
            safeSearchEnabled = prefs[safeSearchKey] ?: true,
            aiProtectionEnabled = prefs[aiProtectionKey] ?: true,
            customBlockedDomains = prefs[customDomainsKey] ?: emptySet(),
            allowedDomains = prefs[allowedDomainsKey] ?: emptySet(),
            upstreamDnsProvider = UpstreamDnsProvider.fromId(prefs[upstreamDnsProviderKey]),
            categoryLimitRules = CategoryTimeLimitEngine.decodeRules(prefs[categoryLimitsKey]),
            focusSession = FocusScheduleEngine.decodeFocusSession(prefs[focusSessionKey]),
            dailySchedulePlan = FocusScheduleEngine.decodeDailySchedule(prefs[dailyScheduleKey]),
            dailyChoresStore = DailyChoresEngine.decodeStore(prefs[dailyChoresKey]),
            parentRequestsStore = ParentRequestEngine.decodeStore(prefs[parentRequestsKey]),
            activeChildId = prefs[activeChildIdKey] ?: "",
            activeChildName = prefs[activeChildNameKey] ?: "",
            weeklySummaryNotifyEnabled = prefs[weeklySummaryNotifyEnabledKey] ?: true,
            lastWeeklySummaryWeekKey = prefs[weeklySummaryLastSentWeekKey] ?: "",
            lastAutoAppliedScheduleKey = prefs[lastAutoAppliedScheduleKey] ?: "",
            autoAppliedScheduleKeys = (prefs[autoAppliedScheduleKeysKey] ?: emptySet()) +
                setOfNotNull(prefs[lastAutoAppliedScheduleKey]?.takeIf { it.isNotBlank() }),
            downtimePaused = prefs[downtimePausedKey] ?: false,
            bedtimeStart = prefs[bedtimeStartKey] ?: "21:30",
            bedtimeEnd = prefs[bedtimeEndKey] ?: "06:30",
            bedtimeEnforcementEnabled = prefs[bedtimeEnforcementEnabledKey] ?: true,
            blockedAppPackages = prefs[blockedAppPackagesKey] ?: emptySet()
        )
    }

    suspend fun getFilterSnapshot(): LocalFilterSnapshot = filterSnapshotFlow.first()

    suspend fun savePinHash(hash: String) {
        context.safeNestDataStore.edit { prefs ->
            prefs[pinHashKey] = hash
        }
    }

    suspend fun saveCustomBlockedDomains(domains: Set<String>) {
        context.safeNestDataStore.edit { prefs ->
            prefs[customDomainsKey] = domains
                .map { it.trim().lowercase().trimEnd('.') }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    }

    suspend fun saveAllowedDomains(domains: Set<String>) {
        context.safeNestDataStore.edit { prefs ->
            prefs[allowedDomainsKey] = domains
                .map { it.trim().lowercase().trimEnd('.') }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    }

    suspend fun saveUpstreamDnsProvider(provider: UpstreamDnsProvider) {
        context.safeNestDataStore.edit { prefs ->
            prefs[upstreamDnsProviderKey] = provider.id
        }
    }

    suspend fun saveCategoryLimitRules(rules: Map<AppUsageCategory, CategoryLimitRule>) {
        context.safeNestDataStore.edit { prefs ->
            prefs[categoryLimitsKey] = CategoryTimeLimitEngine.encodeRules(rules)
        }
    }

    suspend fun saveFocusSession(session: FocusSessionState) {
        context.safeNestDataStore.edit { prefs ->
            prefs[focusSessionKey] = FocusScheduleEngine.encodeFocusSession(session)
        }
    }

    suspend fun clearFocusSession() {
        context.safeNestDataStore.edit { prefs ->
            prefs.remove(focusSessionKey)
        }
    }

    suspend fun saveDailySchedulePlan(plan: DailySchedulePlan) {
        context.safeNestDataStore.edit { prefs ->
            prefs[dailyScheduleKey] = FocusScheduleEngine.encodeDailySchedule(plan)
        }
    }

    suspend fun saveDailyChoresStore(store: DailyChoresStore) {
        context.safeNestDataStore.edit { prefs ->
            prefs[dailyChoresKey] = DailyChoresEngine.encodeStore(store)
        }
    }

    suspend fun updateDailyChoresStore(
        transform: (DailyChoresStore) -> DailyChoresStore
    ): DailyChoresStore {
        var result = DailyChoresStore()
        context.safeNestDataStore.edit { prefs ->
            val current = DailyChoresEngine.decodeStore(prefs[dailyChoresKey])
            val updated = transform(current)
            prefs[dailyChoresKey] = DailyChoresEngine.encodeStore(updated)
            result = updated
        }
        return result
    }

    suspend fun saveParentRequestsStore(store: ParentRequestStore) {
        context.safeNestDataStore.edit { prefs ->
            prefs[parentRequestsKey] = ParentRequestEngine.encodeStore(store)
        }
    }

    suspend fun updateParentRequestsStore(
        transform: (ParentRequestStore) -> ParentRequestStore
    ): ParentRequestStore {
        var result = ParentRequestStore()
        context.safeNestDataStore.edit { prefs ->
            val current = ParentRequestEngine.decodeStore(prefs[parentRequestsKey])
            val updated = transform(current)
            prefs[parentRequestsKey] = ParentRequestEngine.encodeStore(updated)
            result = updated
        }
        return result
    }

    suspend fun setWeeklySummaryNotifyEnabled(enabled: Boolean) {
        context.safeNestDataStore.edit { prefs ->
            prefs[weeklySummaryNotifyEnabledKey] = enabled
        }
    }

    suspend fun recordWeeklySummaryNotified(isoWeekKey: String) {
        if (isoWeekKey.isBlank()) return
        context.safeNestDataStore.edit { prefs ->
            prefs[weeklySummaryLastSentWeekKey] = isoWeekKey
        }
    }

    suspend fun recordAutoAppliedScheduleKey(key: String) {
        if (key.isBlank()) return
        val dateSuffix = key.substringAfterLast('_', "")
        val hasDateSuffix = Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(dateSuffix)
        context.safeNestDataStore.edit { prefs ->
            val existing = prefs[autoAppliedScheduleKeysKey] ?: emptySet()
            val kept = if (hasDateSuffix) {
                existing.filter { it.endsWith("_$dateSuffix") }.toSet()
            } else {
                existing
            }
            prefs[autoAppliedScheduleKeysKey] = kept + key
            prefs[lastAutoAppliedScheduleKey] = key
        }
    }

    suspend fun setDnsShieldToggle(field: String, enabled: Boolean) {
        val key = when (field) {
            "blockAdult" -> blockAdultKey
            "blockGambling" -> blockGamblingKey
            "blockMalware" -> blockMalwareKey
            "blockSocial" -> blockSocialKey
            "safeSearchEnabled" -> safeSearchKey
            else -> return
        }
        context.safeNestDataStore.edit { prefs ->
            prefs[key] = enabled
        }
    }

    suspend fun setDowntimePaused(paused: Boolean) {
        context.safeNestDataStore.edit { prefs ->
            prefs[downtimePausedKey] = paused
        }
    }

    suspend fun setBedtimeWindow(start: String, end: String) {
        context.safeNestDataStore.edit { prefs ->
            prefs[bedtimeStartKey] = start
            prefs[bedtimeEndKey] = end
        }
    }

    suspend fun setBedtimeEnforcementEnabled(enabled: Boolean) {
        context.safeNestDataStore.edit { prefs ->
            prefs[bedtimeEnforcementEnabledKey] = enabled
        }
    }

    suspend fun saveBlockedAppPackages(packages: Set<String>) {
        context.safeNestDataStore.edit { prefs ->
            prefs[blockedAppPackagesKey] = packages
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        }
    }

    suspend fun syncLocalRulesFromChild(child: ChildProfile) {
        context.safeNestDataStore.edit { prefs ->
            prefs[blockAdultKey] = child.blockAdult
            prefs[blockGamblingKey] = child.blockGambling
            prefs[blockMalwareKey] = child.blockMalware
            prefs[blockSocialKey] = child.blockSocial
            prefs[safeSearchKey] = child.safeSearchEnabled
            prefs[aiProtectionKey] = child.aiProtectionEnabled
            prefs[customDomainsKey] = child.customBlockedDomains
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            prefs[downtimePausedKey] = child.downtimePaused
            prefs[bedtimeStartKey] = child.bedtimeStart
            prefs[bedtimeEndKey] = child.bedtimeEnd
            prefs[blockedAppPackagesKey] = child.blockedAppPackages
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            prefs[activeChildIdKey] = child.id
            prefs[activeChildNameKey] = child.name
        }
    }

    suspend fun clearActiveChildRules() {
        context.safeNestDataStore.edit { prefs ->
            prefs[downtimePausedKey] = false
            prefs.remove(blockedAppPackagesKey)
            prefs.remove(activeChildIdKey)
            prefs.remove(activeChildNameKey)
        }
    }

    suspend fun clearSessionState() {
        context.safeNestDataStore.edit { prefs ->
            prefs.remove(pinHashKey)
            prefs.remove(customDomainsKey)
            prefs.remove(allowedDomainsKey)
            prefs.remove(upstreamDnsProviderKey)
            prefs.remove(categoryLimitsKey)
            prefs.remove(focusSessionKey)
            prefs.remove(dailyScheduleKey)
            prefs.remove(dailyChoresKey)
            prefs.remove(parentRequestsKey)
            prefs.remove(activeChildIdKey)
            prefs.remove(activeChildNameKey)
            prefs.remove(weeklySummaryLastSentWeekKey)
            prefs.remove(lastAutoAppliedScheduleKey)
            prefs.remove(autoAppliedScheduleKeysKey)
            prefs.remove(downtimePausedKey)
            prefs.remove(bedtimeStartKey)
            prefs.remove(bedtimeEndKey)
            prefs.remove(bedtimeEnforcementEnabledKey)
            prefs.remove(blockedAppPackagesKey)
            prefs[localPrivateModeKey] = false
        }
    }

    companion object {
        private const val PIN_SALT = "SafeNest_EdgeGuard_v1_"

        fun hashPin(pin: String): String {
            val bytes = MessageDigest.getInstance("SHA-256")
                .digest((PIN_SALT + pin).toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
