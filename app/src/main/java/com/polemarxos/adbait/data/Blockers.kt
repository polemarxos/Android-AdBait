package com.polemarxos.adbait.data

import android.content.Context

/**
 * Known ad blockers, so the user can say which one was tested.
 * Android doesn't tell other apps which app runs the VPN, so the name comes from the user's pick
 * or from the certificate of HTTPS filtering. Every package here is also in the manifest's <queries>.
 */
object Blockers {
    data class Known(val name: String, val packages: List<String>, val caWords: List<String> = emptyList())

    val KNOWN = listOf(
        Known("AdGuard", listOf("com.adguard.android", "com.adguard.android.contentblocker"), listOf("adguard")),
        Known("AdGuard VPN", listOf("com.adguard.vpn")),
        Known("Aspida", listOf("com.polemarxos.aspida"), listOf("aspida")),
        Known("Blokada", listOf("org.blokada.fem.fourteen", "org.blokada.alarm.dnschanger", "org.blokada.origin.alarm")),
        Known("RethinkDNS", listOf("com.celzero.bravedns")),
        Known("NetGuard", listOf("eu.faircode.netguard")),
        Known("NextDNS", listOf("io.nextdns.NextDNS")),
        Known("DNS66", listOf("org.jak_linux.dns66")),
        Known("personalDNSfilter", listOf("dnsfilter.android")),
        Known("TrackerControl", listOf("net.kollnig.missioncontrol", "net.kollnig.missioncontrol.fdroid")),
        Known("InviZible Pro", listOf("pan.alexander.tordnscrypt", "pan.alexander.tordnscrypt.gp", "pan.alexander.tordnscrypt.stable")),
        Known("DuckDuckGo", listOf("com.duckduckgo.mobile.android")),
        Known("1.1.1.1 / WARP", listOf("com.cloudflare.onedotonedotone")),
        Known("Intra", listOf("app.intra")),
        Known("AdAway", listOf("org.adaway")),
        Known("Mullvad VPN", listOf("net.mullvad.mullvadvpn")),
        Known("Proton VPN", listOf("ch.protonvpn.android")),
    )

    /** Package names for the manifest test. */
    val packages get() = KNOWN.flatMap { it.packages }

    /** Names of the known blockers installed on this phone, in list order. */
    fun installed(context: Context): List<String> {
        val pm = context.packageManager
        return KNOWN.filter { k -> k.packages.any { p -> runCatching { pm.getPackageInfo(p, 0) }.isSuccess } }.map { it.name }
    }

    /** The blocker whose certificate did the HTTPS filtering, if its name says so. */
    fun fromCertificate(cn: String?): String? {
        val c = cn?.lowercase() ?: return null
        return KNOWN.firstOrNull { k -> k.caWords.any { it in c } }?.name
    }

    /** What a run records: the user's pick, else the certificate's blocker. "" = the user said "none". */
    fun resolve(picked: String?, certificate: String?): String? = when {
        picked == NONE -> null
        !picked.isNullOrBlank() -> picked.trim()
        else -> fromCertificate(certificate)
    }

    const val NONE = "\u0000none"
}
