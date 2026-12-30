package com.example.engine

import com.example.data.LocalFilterSnapshot
import java.util.Calendar

enum class DowntimeEnforcementReason {
    NONE,
    MANUAL_PAUSE,
    BEDTIME
}

data class DowntimeStatus(
    val manualPaused: Boolean = false,
    val bedtimeEnabled: Boolean = true,
    val bedtimeActive: Boolean = false,
    val bedtimeStart: String = "21:30",
    val bedtimeEnd: String = "06:30",
    val minutesUntilEnd: Int = 0,
    val allowlistCount: Int = 0,
    val blockedAppPackages: Set<String> = emptySet(),
    val blockedAppPatterns: Set<String> = emptySet()
) {
    val isDowntimeActive: Boolean
        get() = manualPaused || (bedtimeEnabled && bedtimeActive)

    val reason: DowntimeEnforcementReason
        get() = when {
            manualPaused -> DowntimeEnforcementReason.MANUAL_PAUSE
            bedtimeEnabled && bedtimeActive -> DowntimeEnforcementReason.BEDTIME
            else -> DowntimeEnforcementReason.NONE
        }
}

/**
 * Pure-Kotlin enforcement policy engine for:
 * - Instant Manual Pause & scheduled Bedtime Downtime internet locking (keeping Always-Allow sites open)
 * - Mapping toggled blocked app packages to known DNS domain patterns enforced by VpnService
 */
object DowntimeEnforcementEngine {

    private const val MINUTES_PER_DAY = 24 * 60

    private val packageToDomainPatterns: Map<String, List<String>> = mapOf(
        "com.google.android.youtube" to listOf("*.youtube.com", "*.googlevideo.com", "*.ytimg.com"),
        "com.google.android.apps.youtube.kids" to listOf("*.youtube.com", "*.googlevideo.com", "*.ytimg.com"),
        "com.zhiliaoapp.musically" to listOf("*.tiktok.com", "*.tiktokv.com", "*.musical.ly"),
        "com.ss.android.ugc.trill" to listOf("*.tiktok.com", "*.tiktokv.com", "*.musical.ly"),
        "com.instagram.android" to listOf("*.instagram.com", "*.cdninstagram.com"),
        "com.facebook.katana" to listOf("*.facebook.com", "*.fbcdn.net"),
        "com.facebook.orca" to listOf("*.messenger.com", "*.facebook.com", "*.fbcdn.net"),
        "com.snapchat.android" to listOf("*.snapchat.com", "*.sc-cdn.net"),
        "com.twitter.android" to listOf("*.x.com", "*.twitter.com", "*.twimg.com"),
        "com.reddit.frontpage" to listOf("*.reddit.com", "*.redd.it"),
        "com.discord" to listOf("*.discord.com", "*.discordapp.com", "*.discord.gg"),
        "com.pinterest" to listOf("*.pinterest.com", "*.pinimg.com"),
        "com.roblox.client" to listOf("*.roblox.com", "*.rbxcdn.com"),
        "com.mojang.minecraftpe" to listOf("*.minecraft.net", "*.mojang.com"),
        "com.supercell.brawlstars" to listOf("*.supercell.com"),
        "com.supercell.clashroyale" to listOf("*.supercell.com"),
        "com.supercell.clashofclans" to listOf("*.supercell.com"),
        "com.dts.freefireth" to listOf("*.garena.com", "*.freefiremobile.com"),
        "com.garena.game.kgvn" to listOf("*.garena.com"),
        "com.tencent.ig" to listOf("*.pubgmobile.com", "*.igamecj.com"),
        "com.epicgames.fortnite" to listOf("*.epicgames.com"),
        "com.netflix.mediaclient" to listOf("*.netflix.com", "*.nflxvideo.net"),
        "tv.twitch.android.app" to listOf("*.twitch.tv", "*.ttvnw.net"),
        "com.disney.disneyplus" to listOf("*.disneyplus.com", "*.bamgrid.com"),
        "com.spotify.music" to listOf("*.spotify.com", "*.scdn.co"),
        "com.whatsapp" to listOf("*.whatsapp.net", "*.whatsapp.com"),
        "org.telegram.messenger" to listOf("*.telegram.org", "*.t.me"),
        "tv.danmaku.bili" to listOf("*.bilibili.com", "*.hdslb.com")
    )

    fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun parseMinuteOfDay(hhMm: String): Int? {
        val trimmed = hhMm.trim()
        val parts = trimmed.split(':')
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun isWithinBedtimeWindow(
        startHHmm: String,
        endHHmm: String,
        minuteOfDay: Int = currentMinuteOfDay()
    ): Boolean {
        val start = parseMinuteOfDay(startHHmm) ?: return false
        val end = parseMinuteOfDay(endHHmm) ?: return false
        val current = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        if (start == end) return false
        return if (start < end) {
            current in start until end
        } else {
            current >= start || current < end
        }
    }

    fun minutesUntilWindowEnds(
        startHHmm: String,
        endHHmm: String,
        minuteOfDay: Int = currentMinuteOfDay()
    ): Int {
        if (!isWithinBedtimeWindow(startHHmm, endHHmm, minuteOfDay)) return 0
        val end = parseMinuteOfDay(endHHmm) ?: return 0
        val current = ((minuteOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        return if (current < end) {
            end - current
        } else {
            (MINUTES_PER_DAY - current) + end
        }
    }

    fun hasDnsMappingForPackage(packageName: String): Boolean =
        packageToDomainPatterns.containsKey(packageName.trim().lowercase())

    fun patternsForBlockedPackages(packages: Collection<String>): Set<String> {
        if (packages.isEmpty()) return emptySet()
        val result = linkedSetOf<String>()
        packages.forEach { rawPkg ->
            val pkg = rawPkg.trim().lowercase()
            packageToDomainPatterns[pkg]?.let { result.addAll(it) }
        }
        return result
    }

    fun evaluate(
        rules: LocalFilterSnapshot,
        minuteOfDay: Int = currentMinuteOfDay()
    ): DowntimeStatus {
        val bedtimeInWindow = isWithinBedtimeWindow(
            startHHmm = rules.bedtimeStart,
            endHHmm = rules.bedtimeEnd,
            minuteOfDay = minuteOfDay
        )
        val remaining = if (rules.bedtimeEnforcementEnabled && bedtimeInWindow) {
            minutesUntilWindowEnds(
                startHHmm = rules.bedtimeStart,
                endHHmm = rules.bedtimeEnd,
                minuteOfDay = minuteOfDay
            )
        } else {
            0
        }
        val appPatterns = patternsForBlockedPackages(rules.blockedAppPackages)
        return DowntimeStatus(
            manualPaused = rules.downtimePaused,
            bedtimeEnabled = rules.bedtimeEnforcementEnabled,
            bedtimeActive = bedtimeInWindow,
            bedtimeStart = rules.bedtimeStart,
            bedtimeEnd = rules.bedtimeEnd,
            minutesUntilEnd = remaining,
            allowlistCount = rules.allowedDomains.size,
            blockedAppPackages = rules.blockedAppPackages,
            blockedAppPatterns = appPatterns
        )
    }
}
