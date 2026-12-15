package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import it.skrape.selects.html5.h1
import kotlin.test.Test
import kotlin.test.assertEquals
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
        }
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
}
