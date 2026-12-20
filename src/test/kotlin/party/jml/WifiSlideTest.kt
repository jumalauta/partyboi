package party.jml

import party.jml.partyboi.infoscreen.slides.WifiSlide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WifiSlideTest {
    private fun slide(network: String = "Partynet", password: String = "", hidden: Boolean = false) =
        WifiSlide(title = "Wi-Fi", network = network, password = password, hidden = hidden)

    private fun errorsOf(slide: WifiSlide): List<String?> =
        slide.validate(WifiSlide::class).fold({ e -> e.errors.map { it.target } }, { emptyList() })

    @Test
    fun `an open network has no password in its code`() {
        assertEquals("WIFI:T:nopass;S:Winterfarjan;;", slide("Winterfarjan").code())
    }

    @Test
    fun `a network with a password is WPA`() {
        assertEquals("WIFI:T:WPA;S:Partynet;P:secret123;;", slide(password = "secret123").code())
    }

    @Test
    fun `a hidden network says so`() {
        assertEquals("WIFI:T:WPA;S:Partynet;P:secret123;H:true;;", slide(password = "secret123", hidden = true).code())
        assertEquals("WIFI:T:nopass;S:Partynet;H:true;;", slide(hidden = true).code())
    }

    @Test
    fun `the characters the format uses are escaped`() {
        assertEquals(
            """WIFI:T:WPA;S:a\;b\,c\:d;P:\"q\\u\"ote;;""",
            slide(network = "a;b,c:d", password = "\"q\\u\"ote").code(),
        )
    }

    @Test
    fun `letters outside ASCII stay as they are`() {
        assertEquals("WIFI:T:nopass;S:Winterfärjan;;", slide("Winterfärjan").code())
    }

    @Test
    fun `a network name is at most 32 bytes`() {
        assertEquals(emptyList(), errorsOf(slide("a".repeat(32))))
        assertEquals(listOf("network"), errorsOf(slide("a".repeat(33))))
        // ä takes two bytes in UTF-8
        assertEquals(listOf("network"), errorsOf(slide("ä".repeat(17))))
        assertEquals(listOf("network"), errorsOf(slide("")))
    }

    @Test
    fun `a password is none, 8 to 63 characters, or 64 hex digits`() {
        assertEquals(emptyList(), errorsOf(slide(password = "")))
        assertEquals(listOf("password"), errorsOf(slide(password = "1234567")))
        assertEquals(emptyList(), errorsOf(slide(password = "12345678")))
        assertEquals(emptyList(), errorsOf(slide(password = "x".repeat(63))))
        assertEquals(listOf("password"), errorsOf(slide(password = "x".repeat(64))))
        assertEquals(emptyList(), errorsOf(slide(password = "0123456789abcdefABCDEF".repeat(3).take(64))))
        assertTrue(!WifiSlide.isValidPassword("g".repeat(64)))
    }
}
