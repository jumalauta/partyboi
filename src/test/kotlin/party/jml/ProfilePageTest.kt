package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import it.skrape.selects.html5.h1
import it.skrape.core.htmlDocument
import party.jml.partyboi.email.EmailMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProfilePageTest : PartyboiTester {
    @Test
    fun testProfilePageRequiresLogin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.get("/profile", HttpStatusCode.OK) {
            findFirst("h1") { text.toBe("Log in") }
        }
    }

    @Test
    fun testProfilePageLoads() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/profile", HttpStatusCode.OK) {
            h1 { findFirst { text.toBe("Profile") } }
            // The rule for a new password, and that an empty field keeps the current one
            findFirst("#password-hint") { text.toBe("At least 8 characters. Leave empty to keep your current password.") }
        }
    }

    // Until the address is confirmed the profile says so in a note, with a way to have the link sent again. The note
    // goes once the link is opened.
    @Test
    fun testUnconfirmedEmailNote() = test {
        it.post(
            "/register",
            formData {
                append("name", "Sanna")
                append("password", "password")
                append("password2", "password")
                append("email", "sanna@example.com")
                append("isUpdate", "")
            }
        ) {
            it.redirectsTo("/")
        }
        it.get("/") {
            findFirst("main > [role=note]:first-child") {
                text.toBe("Welcome, Sanna. Your account is ready to use. We sent a link to sanna@example.com to confirm the address is yours.")
            }
        }
        it.get("/profile") {
            findFirst("#account-title + [role=note] p") {
                text.toBe("Mail goes to sanna@example.com. Open the link we sent there to confirm it’s yours.")
            }
            findFirst("[role=note] form[action='/profile/send-verification'] button") { text.toBe("Send the link again") }
        }

        val mailsBefore = it.getJson<List<EmailMessage>, _>("/test/mock-emails") { emails -> emails.size }
        val resend = it.client.submitForm("/profile/send-verification", parameters {})
        assertEquals(HttpStatusCode.Found, resend.status)
        assertEquals("/profile", resend.headers[HttpHeaders.Location])
        val link = it.getJson<List<EmailMessage>, _>("/test/mock-emails") { emails ->
            assertEquals(mailsBefore + 1, emails.size, "the link went again")
            assertEquals("sanna@example.com", emails.last().recipient)
            htmlDocument(emails.last().content) { findFirst("a") { attribute("href").replace("localhost", "") } }
        }
        it.get("/profile") {
            findFirst("main > [role=note]:first-child") { text.toBe("We sent a new link to sanna@example.com.") }
        }

        it.get(link) {}
        val profile = it.client.get("/profile").bodyAsText()
        assertFalse("to confirm it’s yours" in profile, "the note goes once the address is confirmed")
        assertFalse("/profile/send-verification" in profile)
    }

    // With scripting off the theme switch posts. The answer keeps the theme in the design system's ds-theme cookie,
    // and every page is then sent in it.
    @Test
    fun testThemeSwitchWithoutScripts() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        val dark = it.client.submitForm("/profile/theme", parameters { append("theme", "dark") })
        assertEquals(HttpStatusCode.Found, dark.status)
        assertEquals("/profile", dark.headers[HttpHeaders.Location])
        assertTrue(dark.setCookie().any { c -> c.name == "ds-theme" && c.value == "dark" && c.path == "/" })
        val page = it.client.get("/profile").bodyAsText()
        assertTrue("data-theme=\"dark\"" in page, "the page is sent in the dark theme")
        assertTrue(Regex("""<input[^>]*value="dark"[^>]*checked""").containsMatchIn(page), "Dark is the checked theme")

        val device = it.client.submitForm("/profile/theme", parameters { append("theme", "device") })
        assertTrue(device.setCookie().any { c -> c.name == "ds-theme" && c.maxAge == 0 })
        assertTrue("data-theme=\"device\"" in it.client.get("/profile").bodyAsText(), "the page follows the device again")
    }

    // The address is checked as the browser's own email field checks it: a long ending, a + or an apostrophe is
    // fine, and a refusal points at the mistake.
    @Test
    fun testEmailAddressCheck() = test {
        setupServices { either { } }
        it.post(
            "/register",
            formData {
                append("name", "Kim")
                append("password", "password")
                append("password2", "password")
                append("email", "kim@kernelpanic .example")
                append("isUpdate", "")
            }
        ) {
            findFirst("[data-ds-error-summary] li") { text.toBe("An email address can’t have spaces") }
        }
        it.post(
            "/register",
            formData {
                append("name", "Kim")
                append("password", "password")
                append("password2", "password")
                append("email", "kim+party@harbourlights.party")
                append("isUpdate", "")
            }
        ) {
            it.redirectsTo("/")
        }
        it.get("/profile") {
            findFirst("input[name=email]") { attribute("value").toBe("kim+party@harbourlights.party") }
        }
        // A new address is in use at once: the save says it saved, and the Account section's note says where mail goes
        it.post(
            "/profile",
            formData {
                append("name", "Kim")
                append("password", "")
                append("password2", "")
                append("email", "kim@kernelpanic.studio")
                append("isUpdate", "true")
            }
        ) {
            it.redirectsTo("/profile")
        }
        it.get("/profile") {
            findFirst("main > [role=note]:first-child") { text.toBe("Profile saved.") }
            findFirst("#account-title + [role=note] p") {
                text.toBe("Mail goes to kim@kernelpanic.studio. Open the link we sent there to confirm it’s yours.")
            }
        }
        it.get("/profile") {
            findFirst("input[name=email]") { attribute("value").toBe("kim@kernelpanic.studio") }
        }
    }
}
