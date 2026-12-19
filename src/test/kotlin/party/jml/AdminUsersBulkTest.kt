package party.jml

import arrow.core.raise.either
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.User
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.voting.VoteKey
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdminUsersBulkTest : PartyboiTester {
    @Test
    fun testTheListLetsUsersBeSelected() = test {
        var kim: User? = null
        setupServices {
            either {
                addTestAdmin(this@setupServices).bind()
                kim = addTestUser(this@setupServices, "kim").bind()
            }
        }
        it.login("admin")
        it.get("/admin/users") {
            findFirst("table[data-ds-table][data-ds-key=users] thead input[data-ds-select-all]") {
                attribute("aria-label").toBe("Select all users")
            }
            findFirst("input[name=user][value='${kim!!.id}']") {
                attribute("form").toBe("selected-users")
                attribute("aria-label").toBe("Select kim")
            }
            findFirst("#selected-users [data-ds-selection-summary=users]") { attribute("data-ds-many").toBe("{n} users selected") }
            findAll("#selected-users button[data-ds-needs-selection=users]") {
                assertEquals(listOf("Give voting rights", "Delete"), map { it.text })
            }
        }
    }

    @Test
    fun testSelectedUsersGetVotingRights() = test {
        var app: AppServices? = null
        var kim: User? = null
        var lee: User? = null
        var max: User? = null
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                kim = addTestUser(this@setupServices, "kim").bind()
                lee = addTestUser(this@setupServices, "lee").bind()
                max = addTestUser(this@setupServices, "max").bind()
            }
        }
        it.login("admin")
        val a = app!!
        a.voteKeys.insertVoteKey(lee!!.id, VoteKey.manual(lee!!.id), null)
        suspend fun canVote(user: User?) = a.voteKeys.getUserVoteKeys(user!!.id).getOrNull()!!.isNotEmpty()

        // Without scripts: the page comes back and says who can vote now, and who already could
        it.client.submitForm("/admin/users/voting", parameters {
            append("user", kim!!.id.toString()); append("user", lee!!.id.toString())
        }).apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/users", headers[HttpHeaders.Location])
        }
        assertTrue(canVote(kim))
        assertTrue(canVote(lee))
        assertEquals(false, canVote(max))
        it.get("/admin/users") {
            findAll("[role=note] p") { assertTrue(any { it.text.endsWith("1 user can vote now. 1 could already.") }, map { it.text }.toString()) }
        }

        // By script: no content when it worked, and the reason when nothing was selected
        it.client.submitForm("/admin/users/voting", parameters { append("user", max!!.id.toString()) }) {
            headers.append("DS-Autosave", "true")
        }.apply { assertEquals(HttpStatusCode.NoContent, status) }
        assertTrue(canVote(max))
        it.client.submitForm("/admin/users/voting", parameters { }) { headers.append("DS-Autosave", "true") }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertEquals("Select users first", bodyAsText())
        }
    }

    @Test
    fun testSelectedUsersAreDeletedAfterAQuestion() = test {
        var app: AppServices? = null
        var admin: User? = null
        var kim: User? = null
        var lee: User? = null
        var entryId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                admin = addTestAdmin(this@setupServices).bind()
                kim = addTestUser(this@setupServices, "kim").bind().copy(votingEnabled = true)
                lee = addTestUser(this@setupServices, "lee").bind()
                val compo = compos.add(NewCompo("Demo", "")).bind()
                entryId = entries.add(
                    NewEntry(
                        title = "Neon Cathedral",
                        author = "Fairlight",
                        file = FileUpload.createTestData("neon.dat", 256),
                        compoId = compo.id,
                        screenComment = "",
                        orgComment = "",
                        userId = kim!!.id,
                    )
                ).bind().id
                val other = entries.add(
                    NewEntry(
                        title = "Glass Harbour",
                        author = "Lee",
                        file = FileUpload.createTestData("glass.dat", 256),
                        compoId = compo.id,
                        screenComment = "",
                        orgComment = "",
                        userId = lee!!.id,
                    )
                ).bind()
                compos.allowSubmit(compo.id, false).bind()
                compos.allowVoting(compo.id, true).bind()
                votes.castVote(kim!!, other.id, 4).bind()
            }
        }
        it.login("admin")
        val a = app!!

        // Kim, signed in elsewhere, loses the session with the account
        val kimsClient = TestHtmlClient(createClient { install(HttpCookies) })
        kimsClient.login("kim")

        // The question names who goes and what goes with them, and leaves out the organiser's own account
        val selection = "user=${kim!!.id}&user=${admin!!.id}"
        it.get("/admin/users/delete?$selection") {
            findFirst("h1") { text.toBe("Delete kim?") }
            findAll("main p:not([role=note] p)") {
                assertEquals(
                    listOf(
                        "You can’t delete your own account, so admin stays.",
                        "Their 1 entry, with their files, and the 1 vote they gave are deleted with them. This can’t be undone.",
                    ),
                    map { it.text },
                )
            }
            findAll("form[action='/admin/users/delete'] input[name=user]") {
                assertEquals(listOf(kim!!.id.toString()), map { it.attribute("value") })
            }
            findFirst("button.destructive") { text.toBe("Delete user") }
        }

        // Only the organiser's own account selected: nothing to ask
        it.get("/admin/users/delete?user=${admin!!.id}") {
            findFirst("h1") { text.toBe("Users") }
            findAll("[role=note] p") { assertTrue(any { it.text.endsWith("You can’t delete your own account") }, map { it.text }.toString()) }
        }

        // Deleting: the user goes with their entry and their vote, the organiser stays
        it.client.submitForm("/admin/users/delete", parameters {
            append("user", kim!!.id.toString()); append("user", admin!!.id.toString())
        }).apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/users", headers[HttpHeaders.Location])
        }
        assertTrue(a.users.getById(kim!!.id).isLeft())
        assertTrue(a.users.getById(admin!!.id).isRight())
        assertTrue(a.users.getById(lee!!.id).isRight())
        assertTrue(a.entries.getById(entryId).isLeft())
        it.get("/admin/users") {
            findAll("[role=note] p") { assertTrue(any { it.text.endsWith("kim deleted") }, map { it.text }.toString()) }
            findAll("tbody th") { assertEquals(listOf("admin", "lee"), map { it.text }) }
        }
        kimsClient.get("/entries") {
            findFirst("h1") { text.toBe("Log in") }
        }
    }
}
