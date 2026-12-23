package com.flixvora.cast

import android.content.Context
import android.net.ConnectivityManager
import java.net.Inet4Address

/**
 * The phone's own LAN address, which is what the receiver has to call to reach
 * the on-device proxy. A loopback URL is meaningless to another device, so the
 * cast path needs a real interface address.
 */
object LanAddress {

    // allNetworks is deprecated, but the active network may be a VPN while the
    // receiver is reachable on Wi-Fi, and that is exactly the case to get right.
    @Suppress("DEPRECATION")
    fun currentIp(context: Context): String? {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        val networks = runCatching { manager.allNetworks }.getOrDefault(emptyArray())
        for (network in networks) {
            val properties = runCatching { manager.getLinkProperties(network) }.getOrNull() ?: continue
            for (address in properties.linkAddresses) {
                val ip = address.address
                if (ip is Inet4Address && !ip.isLoopbackAddress && ip.isSiteLocalAddress) {
                    return ip.hostAddress
                }
            }
        }
        return null
    }
}
