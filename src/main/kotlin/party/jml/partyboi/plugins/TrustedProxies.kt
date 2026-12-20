package party.jml.partyboi.plugins

import io.ktor.server.application.*
import io.ktor.server.plugins.*
import java.net.InetAddress
import java.net.UnknownHostException

/**
 * The visitor's own address when Partyboi sits behind a reverse proxy, as it does behind Caddy.
 *
 * The proxy connects on the visitor's behalf and names them in the X-Forwarded-For header. Anyone can
 * write that header, so it's believed only from the proxies in `proxy.trusted` (TRUSTED_PROXIES), and
 * ignored when there are none. The address goes to `call.request.origin`, which the login rate limit and
 * the "first to register from each network address" voting rule read: without it, everyone behind the
 * proxy is one visitor to both.
 */
fun Application.configureTrustedProxies(trusted: List<IpRange>) {
    if (trusted.isEmpty()) return
    install(createApplicationPlugin("TrustedProxies") {
        onCall { call ->
            val forwardedFor = call.request.headers.getAll("X-Forwarded-For").orEmpty()
                .flatMap { it.split(',') }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (forwardedFor.isNotEmpty()) {
                val client = clientAddress(call.request.local.remoteAddress, forwardedFor, trusted)
                call.mutableOriginConnectionPoint.remoteAddress = client
                call.mutableOriginConnectionPoint.remoteHost = client
            }
        }
    })
}

/**
 * Who a request is from. [peer] is the address that connected, [forwardedFor] the X-Forwarded-For
 * addresses oldest first, as each proxy appends the one it saw. Walks back from the connection while the
 * address at hand is a trusted proxy: the first one that isn't is the visitor. Whatever is before it in
 * the header the visitor could have written themselves, so it isn't read.
 */
fun clientAddress(peer: String, forwardedFor: List<String>, trusted: List<IpRange>): String {
    var client = peer
    for (hop in forwardedFor.asReversed()) {
        val address = ipLiteral(client) ?: break
        if (trusted.none { address in it }) break
        client = ipLiteral(hop)?.hostAddress ?: break
    }
    return client
}

/** An address, or a range of them such as `172.16.0.0/12` or `fd00::/8`. */
class IpRange private constructor(private val network: ByteArray, private val prefixLength: Int) {
    operator fun contains(address: InetAddress): Boolean {
        val bytes = address.address
        if (bytes.size != network.size) return false
        val wholeBytes = prefixLength / 8
        for (i in 0 until wholeBytes) {
            if (bytes[i] != network[i]) return false
        }
        val bits = prefixLength % 8
        if (bits == 0) return true
        val mask = (0xFF shl (8 - bits)) and 0xFF
        return (bytes[wholeBytes].toInt() and mask) == (network[wholeBytes].toInt() and mask)
    }

    companion object {
        fun parse(text: String): IpRange {
            val address = ipLiteral(text.substringBefore('/'))
                ?: throw IllegalArgumentException("Trusted proxy \"$text\" is not an IP address or range")
            val maxLength = address.address.size * 8
            val length = if ('/' in text) {
                text.substringAfter('/').toIntOrNull()?.takeIf { it in 0..maxLength }
                    ?: throw IllegalArgumentException("Trusted proxy \"$text\" has no prefix length from 0 to $maxLength")
            } else {
                maxLength
            }
            return IpRange(address.address, length)
        }

        /** Addresses and ranges separated by commas or spaces. */
        fun parseList(text: String): List<IpRange> =
            text.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }.map(::parse)
    }
}

private const val OCTET = "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)"
private val ipv4 = Regex("$OCTET(\\.$OCTET){3}")
private val ipv6 = Regex("[0-9a-fA-F.]*:[0-9a-fA-F:.]*")

/**
 * [text] as an IP address, or null if it isn't one; never a DNS lookup. A port (`1.2.3.4:5678`,
 * `[::1]:443`) and an IPv6 zone are dropped. "localhost", as the test engine calls its client, is the
 * loopback address.
 */
fun ipLiteral(text: String): InetAddress? {
    var s = text.trim()
    if (s == "localhost") return InetAddress.getLoopbackAddress()
    if (s.startsWith('[')) {
        s = s.substringAfter('[').substringBefore(']')
    } else if (s.count { it == ':' } == 1) {
        s = s.substringBefore(':')
    }
    s = s.substringBefore('%')
    // getByName looks up anything that isn't an address. Only a valid IPv4 address reaches it as such, and
    // IPv6 goes in brackets, which makes it refuse an invalid one instead of looking it up.
    val literal = when {
        ipv4.matches(s) -> s
        ipv6.matches(s) -> "[$s]"
        else -> return null
    }
    return try {
        InetAddress.getByName(literal)
    } catch (e: UnknownHostException) {
        null
    }
}
