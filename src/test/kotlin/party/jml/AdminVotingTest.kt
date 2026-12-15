package party.jml

import arrow.core.raise.either
import io.ktor.http.*
import io.ktor.client.request.forms.*
import it.skrape.matchers.toBe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdminVotingTest : PartyboiTester {
    @Test
    fun testAdminVotingPageRequiresAdmin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/admin/voting", HttpStatusCode.Forbidden) {
            findFirst("h1") { text.toBe("This page isn’t open to you") }
        }
    }

    @Test
    fun testAdminVotingPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/admin/voting", HttpStatusCode.OK) {
            relaxed = true
            findFirst("#settings-title") { text.toBe("Settings") }
        }
    }

    @Test
    fun testGenerateVoteKeysPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/admin/voting/generate", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Generate tickets") }
        }
    }

    @Test
    fun testTicketsPrintOnAPageOfTheirOwn() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        val sheet = it.post("/admin/voting/generate", formData { append("numberOfKeys", "8") }) { headers ->
            headers["Location"] ?: error("generating tickets should open their sheet")
        }
        assertTrue(sheet.startsWith("/admin/voting/print/"), sheet)
        it.get(sheet) {
            findFirst("h1") { text.toBe("Vote keys") }
            assertEquals(8, findAll("ul > li").size)
            // Paper has its own typography: the sheet's own stylesheet, not the design system's
            val styles = findAll("link[rel=stylesheet]").map { link -> link.attribute("href") }
            assertEquals(1, styles.size, styles.toString())
            assertTrue(styles.single().startsWith("/assets/votekeys.css"), styles.toString())
        }
    }
}
