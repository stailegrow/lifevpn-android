package com.stailegrow.lifevpn.pairing

/** Pairing only targets a different RFC1918 IPv4 host on a currently attached LAN.
 * No hostnames, IPv6, loopback, gateway discovery, or arbitrary route fallback. */
internal object LanTargetPolicy {
    fun privateIPv4(host: String): ByteArray? {
        if (!PairingProtocol.isPrivateIPv4(host)) return null
        return host.split('.').map { it.toInt().toByte() }.toByteArray()
    }

    fun sameSubnetHost(target: String, local: String, prefixLength: Int): Boolean {
        if (prefixLength !in 8..30) return false
        val targetBytes = privateIPv4(target) ?: return false
        val localBytes = privateIPv4(local) ?: return false
        val t = asInt(targetBytes)
        val l = asInt(localBytes)
        if (t == l) return false
        val mask = -1 shl (32 - prefixLength)
        val network = l and mask
        val broadcast = network or mask.inv()
        return (t and mask) == network && t != network && t != broadcast &&
            l != network && l != broadcast
    }

    private fun asInt(address: ByteArray): Int = address.fold(0) { n, b ->
        (n shl 8) or (b.toInt() and 0xff)
    }
}
