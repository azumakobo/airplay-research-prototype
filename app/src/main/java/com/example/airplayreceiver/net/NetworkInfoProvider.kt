package com.example.airplayreceiver.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities

/**
 * IP アドレス / 通信種別を取得するユーティリティ。
 *
 * Android TV / Google TV ではエミュレータで Wi-Fi 風の仮想 NIC が見えることが多い。
 * 実機 (Chromecast 等) では Wi-Fi、有線対応端末では Ethernet を選ぶ。
 */
object NetworkInfoProvider {

    data class Snapshot(
        val transport: String,
        val ipv4: String?,
        val ipv6: String?,
    ) {
        fun display(): String = buildString {
            append(transport)
            append(" / ")
            append(ipv4 ?: "—")
            if (ipv6 != null) {
                append(" (v6: ")
                append(ipv6)
                append(")")
            }
        }
    }

    fun current(context: Context): Snapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return Snapshot("Unknown", null, null)

        val active: Network = cm.activeNetwork ?: return Snapshot("None", null, null)
        val caps: NetworkCapabilities = cm.getNetworkCapabilities(active)
            ?: return Snapshot("Unknown", null, null)

        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            else -> "Other"
        }

        val link: LinkProperties = cm.getLinkProperties(active)
            ?: return Snapshot(transport, null, null)

        var ipv4: String? = null
        var ipv6: String? = null
        for (la: LinkAddress in link.linkAddresses) {
            val host = la.address.hostAddress ?: continue
            if (host.contains(':')) {
                if (ipv6 == null && !host.startsWith("fe80")) ipv6 = host
            } else {
                if (ipv4 == null) ipv4 = host
            }
        }
        return Snapshot(transport, ipv4, ipv6)
    }
}
