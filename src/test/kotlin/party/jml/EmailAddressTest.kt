package party.jml

import party.jml.partyboi.data.emailAddressProblem
import party.jml.partyboi.data.isValidEmailAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// The server's check of an email address is the browser's own for `type="email"`: it refuses no address the field
// takes, whatever the domain's ending, and only what the field would refuse too.
class EmailAddressTest {
    @Test
    fun takesWhatTheBrowserTakes() {
        listOf(
            "pixelmancer@example.com",
            "x@polarpixel.fi",
            "crew@harbourlights.party",
            "info@polarpixel.studio",
            "demo@group.online",
            "pixelmancer@polarpixel.example",
            "name+party@gmail.com",
            "o'brien@example.com",
            "first.last@sub.domain.example.org",
            "a@b",
        ).forEach { assertTrue(it.isValidEmailAddress(), it) }
    }

    @Test
    fun refusesWhatTheBrowserRefuses() {
        listOf(
            "",
            "pixelmancer",
            "pixelmancer@",
            "@example.com",
            "two@at@example.com",
            "pixel mancer@example.com",
            "pixelmancer@example .com",
            "pixelmancer@-example.com",
            "pixelmancer@example..com",
            "pixelmancer@example.com.",
        ).forEach { assertFalse(it.isValidEmailAddress(), it) }
    }

    // A refusal points at the mistake.
    @Test
    fun aRefusalSaysWhatIsWrong() {
        assertNull("crew@harbourlights.party".emailAddressProblem())
        mapOf(
            "pixel mancer@example.com" to "An email address can’t have spaces",
            "pixelmancer@example.com " to "An email address can’t have spaces",
            "pixelmancer.example.com" to "An email address needs an @, like name@example.com",
            "two@at@example.com" to "An email address has only one @",
            "@example.com" to "Add the part before the @, like name@example.com",
            "pixelmancer@" to "Add the part after the @, like name@example.com",
            "pixel(mancer)@example.com" to "An email address can’t have “(”",
            "pixelmancer@example_party.com" to "An email address can’t have “_”",
            "jääkarhu@example.com" to "An email address can’t have “ä”",
            "pixelmancer@example..com" to "After the @, dots and hyphens go only between letters or digits, like name@mail.example.com",
            "pixelmancer@-example.com" to "After the @, dots and hyphens go only between letters or digits, like name@mail.example.com",
        ).forEach { (address, problem) -> assertEquals(problem, address.emailAddressProblem(), address) }
    }
}
