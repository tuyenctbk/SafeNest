package com.example.engine

/**
 * Curated, zero-account public IPv4 family & security DNS resolvers selectable by parents
 * for forwarding allowed queries out of SafeNest's local DNS proxy VPN.
 */
enum class UpstreamDnsProvider(
    val id: String,
    val primaryIp: String,
    val secondaryIp: String,
    val blocksAdultUpstream: Boolean,
    val blocksMalwareUpstream: Boolean
) {
    CLOUDFLARE_FAMILY(
        id = "cloudflare_family",
        primaryIp = "1.1.1.3",
        secondaryIp = "1.0.0.3",
        blocksAdultUpstream = true,
        blocksMalwareUpstream = true
    ),
    CLEANBROWSING_FAMILY(
        id = "cleanbrowsing_family",
        primaryIp = "185.228.168.168",
        secondaryIp = "185.228.169.168",
        blocksAdultUpstream = true,
        blocksMalwareUpstream = true
    ),
    OPENDNS_FAMILY(
        id = "opendns_family",
        primaryIp = "208.67.222.123",
        secondaryIp = "208.67.220.123",
        blocksAdultUpstream = true,
        blocksMalwareUpstream = true
    ),
    QUAD9_SECURITY(
        id = "quad9_security",
        primaryIp = "9.9.9.9",
        secondaryIp = "149.112.112.112",
        blocksAdultUpstream = false,
        blocksMalwareUpstream = true
    );

    val servers: List<String>
        get() = listOf(primaryIp, secondaryIp)

    val endpointsLabel: String
        get() = "$primaryIp · $secondaryIp"

    companion object {
        const val MAX_ALLOWLIST_ENTRIES = 50

        val DEFAULT_ALLOWLIST_PRESETS: List<String> = listOf(
            "khanacademy.org",
            "wikipedia.org",
            "classroom.google.com",
            "scratch.mit.edu",
            "duolingo.com"
        )

        fun fromId(rawId: String?): UpstreamDnsProvider {
            if (rawId.isNullOrBlank()) return CLOUDFLARE_FAMILY
            return entries.firstOrNull { it.id.equals(rawId.trim(), ignoreCase = true) }
                ?: CLOUDFLARE_FAMILY
        }
    }
}
