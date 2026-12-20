package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.plugins.IpRange
import party.jml.partyboi.plugins.clientAddress
import party.jml.partyboi.plugins.ipLiteral
import party.jml.partyboi.settings.AutomaticVoteKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrustedProxiesTest : PartyboiTester {
    private val proxies = IpRange.parseList("127.0.0.1, 172.16.0.0/12 fd00::/8")

    @Test
    fun `without a trusted proxy in between, the header is not believed`() {
        assertEquals("203.0.113.9", clientAddress("203.0.113.9", listOf("192.168.20.35"), proxies))
        assertEquals("203.0.113.9", clientAddress("203.0.113.9", listOf("192.168.20.35"), emptyList()))
    }

    @Test
    fun `behind a trusted proxy, the address it saw is the visitor's`() {
        assertEquals("192.168.20.35", clientAddress("172.18.0.4", listOf("192.168.20.35"), proxies))
    }

    @Test
    fun `what the visitor wrote into the header themselves is not believed`() {
        assertEquals("192.168.20.35", clientAddress("172.18.0.4", listOf("6.6.6.6", "192.168.20.35"), proxies))
    }

    @Test
    fun `a chain of trusted proxies is followed back to the visitor`() {
        assertEquals("192.168.20.35", clientAddress("127.0.0.1", listOf("192.168.20.35", "172.18.0.4"), proxies))
    }

    @Test
    fun `a header that names no address leaves the proxy's own`() {
        assertEquals("172.18.0.4", clientAddress("172.18.0.4", listOf("unknown"), proxies))
        assertEquals("172.18.0.4", clientAddress("172.18.0.4", listOf("party.boi"), proxies))
    }

    @Test
    fun `addresses come with or without a port, and IPv6 in its long form`() {
        assertEquals("192.168.20.35", clientAddress("172.18.0.4", listOf("192.168.20.35:51234"), proxies))
        assertEquals("2001:db8:0:0:0:0:0:1", clientAddress("172.18.0.4", listOf("[2001:db8::1]:443"), proxies))
        assertEquals("2001:db8:0:0:0:0:0:1", clientAddress("fd00::7", listOf("2001:db8::1"), proxies))
    }

    @Test
    fun `ranges hold the addresses inside them`() {
        val docker = IpRange.parse("172.16.0.0/12")
        assertTrue(ipLiteral("172.31.255.255")!! in docker)
        assertFalse(ipLiteral("172.32.0.1")!! in docker)
        assertFalse(ipLiteral("fd00::1")!! in docker)
        assertTrue(ipLiteral("fd12:3456::1")!! in IpRange.parse("fd00::/8"))
        assertTrue(ipLiteral("10.0.0.1")!! in IpRange.parse("0.0.0.0/0"))
        assertTrue(ipLiteral("localhost")!! in IpRange.parse("127.0.0.1"))
    }

    @Test
    fun `only addresses are read, never names to look up`() {
        assertNull(ipLiteral("party.boi"))
        assertNull(ipLiteral("256.1.1.1"))
        assertNull(ipLiteral("1::2::3"))
        assertFailsWith<IllegalArgumentException> { IpRange.parse("caddy") }
        assertFailsWith<IllegalArgumentException> { IpRange.parse("10.0.0.0/33") }
    }

    @Test
    fun `one guest's failed logins don't lock out another behind the same proxy`() = test {
        setupServices { addTestUser(this, "zorro", "password") }

        suspend fun login(from: String, password: String): HttpResponse =
            it.client.submitFormWithBinaryData("/login", formData {
                append("name", "zorro")
                append("password", password)
            }) { header("X-Forwarded-For", from) }

        repeat(10) { login("192.168.20.10", "wrongpassword") }
        assertEquals(HttpStatusCode.TooManyRequests, login("192.168.20.10", "wrongpassword").status)

        login("192.168.20.11", "password").apply {
            assertEquals(HttpStatusCode.Found, status)
            headers.redirectsTo("/")
        }
    }

    @Test
    fun `the network address rule gives a vote key to each guest behind the proxy`() = test {
        var app: AppServices? = null
        setupServices {
            either {
                app = this@setupServices
                settings.automaticVoteKeys.set(AutomaticVoteKeys.PER_IP_ADDRESS).bind()
            }
        }

        suspend fun register(name: String, from: String) =
            it.client.submitFormWithBinaryData("/register", formData {
                append("name", name)
                append("password", "password")
                append("password2", "password")
                append("email", "")
                append("isUpdate", "")
            }) { header("X-Forwarded-For", from) }

        register("alice", "192.168.20.10")
        register("bob", "192.168.20.11")
        register("carol", "192.168.20.10")

        suspend fun canVote(name: String) =app!!.users.getUserByName(name).getOrNull()!!.votingEnabled
        assertTrue(canVote("alice"))
        assertTrue(canVote("bob"))
        assertFalse(canVote("carol"), "carol registered from alice's address")
    }
}
