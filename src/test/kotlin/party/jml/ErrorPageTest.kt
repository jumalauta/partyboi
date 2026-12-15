package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ErrorPageTest : PartyboiTester {
    // An address with no page answers a browser with the not-found page, in the design system's shell
    @Test
    fun testUnknownAddressGivesNotFoundPage() = test {
        val response = it.client.get("/no-such-page") { header(HttpHeaders.Accept, "text/html,application/xhtml+xml") }
        assertEquals(HttpStatusCode.NotFound, response.status)
        val page = response.bodyAsText()
        assertTrue("<h1>Page not found</h1>" in page, page.take(400))
        assertTrue("body class=\"shell\"" in page)
    }

    // A guest asking for an admin page is asked to log in. A signed-in user without admin rights is told it isn't
    // open to them, on a page drawn for them (the admin tests check that one)
    @Test
    fun testAdminPageAsksGuestToLogIn() = test {
        it.get("/admin/settings") {
            findFirst("h1") { text.toBe("Log in") }
        }
    }

    @Test
    fun testNotAllowedPageIsDrawnForTheUser() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        val page = it.client.get("/admin/settings") { header(HttpHeaders.Accept, "text/html") }.bodyAsText()
        assertTrue("This page isn’t open to you" in page)
        assertTrue("href=\"/logout\"" in page || "action=\"/logout\"" in page, "the account menu is there")
    }

    // A script or a file request keeps its bare 404
    @Test
    fun testUnknownAddressWithoutHtmlIsBare() = test {
        val response = it.client.get("/no-such-file.js") { header(HttpHeaders.Accept, "*/*") }
        assertEquals(HttpStatusCode.NotFound, response.status)
        assertEquals("", response.bodyAsText())
    }
}
