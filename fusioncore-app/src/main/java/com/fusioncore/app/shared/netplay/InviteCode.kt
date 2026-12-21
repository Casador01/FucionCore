package com.fusioncore.app.shared.netplay

import java.net.Inet4Address
import java.net.NetworkInterface

/** Room invitation: IPv4 (4 bytes) + port (2) + token (3) packed into a 15-character Base32 code. */
object InviteCode {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    data class Target(val host: String, val port: Int, val token: Int)

    fun encode(ipv4: ByteArray, port: Int, token: Int): String {
        val bytes = ipv4 + byteArrayOf((port shr 8).toByte(), port.toByte()) +
            byteArrayOf((token shr 16).toByte(), (token shr 8).toByte(), token.toByte())
        var acc = java.math.BigInteger(1, bytes)
        val sb = StringBuilder()
        repeat(15) {
            sb.append(ALPHABET[acc.and(java.math.BigInteger.valueOf(31)).toInt()])
            acc = acc.shiftRight(5)
        }
        return sb.reverse().chunked(5).joinToString("-")
    }

    fun decode(code: String): Target? {
        val clean = code.uppercase().filter { it != '-' && !it.isWhitespace() }
        if (clean.length != 15 || clean.any { it !in ALPHABET }) return null
        var acc = java.math.BigInteger.ZERO
        clean.forEach { acc = acc.shiftLeft(5).or(java.math.BigInteger.valueOf(ALPHABET.indexOf(it).toLong())) }
        val raw = acc.toByteArray().let { b -> ByteArray(9).also { out -> b.takeLast(9).toByteArray().copyInto(out, 9 - minOf(9, b.size)) } }
        val host = raw.take(4).joinToString(".") { (it.toInt() and 0xFF).toString() }
        val port = ((raw[4].toInt() and 0xFF) shl 8) or (raw[5].toInt() and 0xFF)
        val token = ((raw[6].toInt() and 0xFF) shl 16) or ((raw[7].toInt() and 0xFF) shl 8) or (raw[8].toInt() and 0xFF)
        return Target(host, port, token)
    }

    /**
     * Best local IPv4 address: Wi-Fi / hotspot / Ethernet first, then any other non-loopback address
     * (e.g. a VPN such as Tailscale/ZeroTier, which also makes online play possible).
     */
    fun localIPv4(): ByteArray? {
        val all =
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { ni -> ni.inetAddresses.toList().filterIsInstance<Inet4Address>().map { ni.name to it } }
                .filter { !it.second.isLinkLocalAddress }
        val lan = all.filter { it.second.isSiteLocalAddress }
        return (
            lan.firstOrNull { (n, _) -> n.startsWith("wlan") || n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("eth") }
                ?: lan.firstOrNull()
                ?: all.firstOrNull()
        )?.second?.address
    }
}
