package party.jml

import arrow.core.raise.either
import io.ktor.http.*
import it.skrape.matchers.toBe
import kotlin.test.Test

class SyncPageTest : PartyboiTester {
    @Test
    fun testSyncPageRequiresAdmin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/sync", HttpStatusCode.Forbidden) {
            findFirst("h1") { text.toBe("This page isn’t open to you") }
        }
    }

    @Test
    fun testSyncPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/sync", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Remote sync") }
        }
    }
}