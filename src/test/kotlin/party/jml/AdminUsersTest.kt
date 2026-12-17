package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.User
import kotlin.test.Test
import kotlin.test.assertEquals

class AdminUsersTest : PartyboiTester {
    @Test
    fun testAdminUsersPageRequiresAdmin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/admin/users", HttpStatusCode.Forbidden) {
            findFirst("h1") { text.toBe("This page isn’t open to you") }
        }
    }

    @Test
    fun testAdminUsersPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/admin/users", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Users") }
        }
    }

    @Test
    fun testRightsSaveByScriptAndByForm() = test {
        var app: AppServices? = null
        var admin: User? = null
        var kim: User? = null
        setupServices {
            app = this
            either {
                admin = addTestAdmin(this@setupServices).bind()
                kim = addTestUser(this@setupServices, "kim").bind()
            }
        }
        it.login("admin")
        val kimId = kim!!.id

        // The page's rights form: the design system's autosave sends it and wants only how it went
        it.client.post("/admin/users/$kimId/rights") {
            header("DS-Autosave", "true")
            setBody(FormDataContent(parameters { append("voting", "on"); append("admin", "on") }))
        }.apply { assertEquals(HttpStatusCode.NoContent, status) }
        val granted = app!!.users.getById(kimId).getOrNull()!!
        assertEquals(true, granted.isAdmin)
        assertEquals(true, app!!.voteKeys.getUserVoteKeys(kimId).getOrNull()!!.isNotEmpty())

        // With scripts off the Save button posts it, and the page comes back
        it.client.post("/admin/users/$kimId/rights") {
            setBody(FormDataContent(parameters { }))
        }.apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/users/$kimId", headers[HttpHeaders.Location])
        }
        assertEquals(false, app!!.users.getById(kimId).getOrNull()!!.isAdmin)
        assertEquals(true, app!!.voteKeys.getUserVoteKeys(kimId).getOrNull()!!.isEmpty())

        // An admin's own admin box is disabled and never sent: their own rights stay
        it.client.post("/admin/users/${admin!!.id}/rights") {
            header("DS-Autosave", "true")
            setBody(FormDataContent(parameters { }))
        }.apply { assertEquals(HttpStatusCode.NoContent, status) }
        assertEquals(true, app!!.users.getById(admin!!.id).getOrNull()!!.isAdmin)

        it.get("/admin/users/${admin!!.id}") {
            findFirst("#right-admin") { attribute("disabled").toBe("disabled") }
            findFirst("#password-hint") { text.toBe("At least 8 characters. Leave empty to keep the current password.") }
        }
    }
}
