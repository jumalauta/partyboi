package party.jml

import arrow.core.raise.either
import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.core.htmlDocument
import it.skrape.matchers.toBe
import kotlinx.coroutines.delay
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.users.UserEditPage
import java.util.UUID
import party.jml.partyboi.email.EmailMessage
import party.jml.partyboi.form.Form
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.settings.VoteSettings
import party.jml.partyboi.voting.VotingRules
import party.jml.partyboi.voting.admin.AdminVotingPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How the party gives voting rights: printed tickets on or off, and the rules that work by email. */
class VotingRightsTest : PartyboiTester {
    private val john = UserCredentials(name = "john", password = "password", password2 = "password", email = "john@doe.com")
    private val jane = UserCredentials(name = "jane", password = "password", password2 = "password", email = "jane@doe.com")

    private fun settings(rule: AutomaticVoteKeys, tickets: Boolean = true, list: String = "", verifiedOnly: Boolean = true) =
        VoteSettings(tickets = tickets, automaticVoteKeys = rule, listOfEmails = list, verifiedEmailsOnly = verifiedOnly)

    /** Opens the link of the verification email that went to [address], as its recipient would. */
    private suspend fun TestHtmlClient.confirm(address: String) {
        val mail = getJson<List<EmailMessage>, _>("/test/mock-emails") { it }.last { it.recipient == address }
        val link = htmlDocument(mail.content) { findFirst("a") { attribute("href").replace("localhost", "") } }
        get(link) {}
    }

    private suspend fun TestHtmlClient.canVote(): Boolean =
        get("/") { relaxed = true; findAll("a[href='/vote']").isNotEmpty() }

    /** Saving a rule answers before the rights are given: VoteService gives them in the background, on a signal. */
    private suspend fun TestHtmlClient.canVoteSoon(): Boolean {
        repeat(100) {
            if (canVote()) return true
            delay(50)
        }
        return false
    }

    @Test
    fun `without tickets, their pages and the vote key form are gone`() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.post("/admin/voting/settings", settings(AutomaticVoteKeys.DISABLED, tickets = false)) {
            it.redirectsTo("/admin/voting")
        }
        it.get("/admin/voting") {
            relaxed = true
            findFirst("h1") { text.toBe("Voting rights") }
            assertTrue(findAll("a[href='/admin/voting/generate']").isEmpty(), "no Generate tickets")
        }
        assertEquals(HttpStatusCode.NotFound, it.client.submitForm("/admin/voting/generate").status)
        it.get("/admin/voting/generate", HttpStatusCode.NotFound) {}
        it.get("/admin/voting/print/2026-12-16T10:00:00", HttpStatusCode.NotFound) {}

        // A user who can't vote is told how, with no form for a key
        it.login("user")
        it.get("/vote/register") {
            relaxed = true
            findFirst("h1") { text.toBe("Voting") }
            findFirst("main") { assertTrue(text.contains("The organizers give voting rights. Ask them at the party."), text) }
            assertTrue(findAll("form[action='/vote/register']").isEmpty(), "no vote key form")
        }
        assertEquals(
            HttpStatusCode.NotFound,
            it.client.submitForm("/vote/register", parameters { append("code", "ABCDEFGH") }).status,
        )
        it.get("/profile") {
            relaxed = true
            assertTrue(findAll("main a[href='/vote/register']").isEmpty(), "no link to register a vote key")
        }
    }

    @Test
    fun `confirming an email address gives voting rights under the confirmed-email rule`() = test {
        setupServices {
            either {
                settings.saveSettings(settings(AutomaticVoteKeys.PER_VERIFIED_EMAIL)).bind()
                users.addUser(john, "127.0.0.1").bind()
            }
        }
        it.login(john.name)
        assertFalse(it.canVote())
        it.get("/vote/register") {
            findFirst("main") {
                assertTrue(text.contains("Confirm your email address with the link we sent to john@doe.com."), text)
            }
        }

        it.confirm(john.email)
        assertTrue(it.canVote())
    }

    @Test
    fun `choosing the confirmed-email rule gives the right to those already confirmed`() = test {
        setupServices {
            either {
                addTestAdmin(this@setupServices).bind()
                users.addUser(john, "127.0.0.1").bind()
                users.addUser(jane, "127.0.0.1").bind()
            }
        }
        it.login(john.name)
        it.confirm(john.email)
        assertFalse(it.canVote(), "no rule gives the right yet")

        it.login("admin")
        it.post("/admin/voting/settings", settings(AutomaticVoteKeys.PER_VERIFIED_EMAIL)) {
            it.redirectsTo("/admin/voting")
        }

        it.login(john.name)
        assertTrue(it.canVoteSoon(), "a confirmed address")
        it.login(jane.name)
        assertFalse(it.canVote(), "an address not confirmed")
    }

    @Test
    fun `the list with verified only gives nothing to an unconfirmed address`() = test {
        setupServices {
            either {
                addTestAdmin(this@setupServices).bind()
                settings.saveSettings(settings(AutomaticVoteKeys.PER_EMAIL, verifiedOnly = true)).bind()
                users.addUser(john, "127.0.0.1").bind()
                users.addUser(jane, "127.0.0.1").bind()
            }
        }
        it.login(jane.name)
        it.confirm(jane.email)

        // Both addresses go on the list in one save, so one grant looks at both
        it.login("admin")
        it.post("/admin/voting/settings", settings(AutomaticVoteKeys.PER_EMAIL, list = "${john.email}\n${jane.email}")) {
            it.redirectsTo("/admin/voting")
        }

        it.login(jane.name)
        assertTrue(it.canVoteSoon(), "a listed, confirmed address")
        it.login(john.name)
        assertFalse(it.canVote(), "a listed address not confirmed")
    }

    @Test
    fun `an email rule can't be chosen without an email service`() {
        val refusal = settings(AutomaticVoteKeys.PER_VERIFIED_EMAIL).refusalWithoutEmail(emailServiceConfigured = false)
        assertEquals(VoteSettings.NEEDS_EMAIL_SERVICE, refusal?.errors?.head?.message)
        assertEquals(null, settings(AutomaticVoteKeys.PER_VERIFIED_EMAIL).refusalWithoutEmail(emailServiceConfigured = true))
        assertEquals(null, settings(AutomaticVoteKeys.PER_USER).refusalWithoutEmail(emailServiceConfigured = false))
    }

    @Test
    fun `without an email service the email options are disabled and say why`() = test {
        setupServices { either { } }
        it.get("/") {}
        // The tests' email service is always there, so the page is drawn as it would be without one
        run {
            val rules = VotingRules(
                automatic = AutomaticVoteKeys.PER_EMAIL,
                verifiedEmailsOnly = true,
                tickets = true,
                emailServiceConfigured = false,
            )
            val form = Form(VoteSettings::class, settings(AutomaticVoteKeys.PER_EMAIL), initial = true)
            val html = AdminVotingPage.render(emptyList(), emptyList(), form, rules).getContent(null, "/admin/voting")
            htmlDocument(html) {
                findFirst("[role=note][data-tone=warning]") {
                    assertTrue(text.contains("gives no one voting rights: this party has no email service"), text)
                }
                listOf("PER_VERIFIED_EMAIL", "PER_EMAIL").forEach { rule ->
                    findFirst("input[name=automaticVoteKeys][value=$rule]") { attribute("disabled").toBe("disabled") }
                }
                findFirst("input[name=automaticVoteKeys][value=PER_USER]") { attribute("disabled").toBe("") }
                findFirst("textarea[name=listOfEmails]") { attribute("disabled").toBe("disabled") }
                findFirst("input[name=verifiedEmailsOnly]") { attribute("disabled").toBe("disabled") }
                assertTrue(findAll("small").any { it.text == VoteSettings.NEEDS_EMAIL_SERVICE }, "the reason is said")
            }
        }
    }

    @Test
    fun `without an email service the verification button says it can't send`() = test {
        setupServices { either { } }
        it.get("/") {}
        val user = User(UUID.randomUUID(), "john", "", isAdmin = false, votingEnabled = false, email = john.email, emailVerified = false)
        val form = Form(UserCredentials::class, UserCredentials.fromUser(user), initial = true)
        val html = UserEditPage.render(user, user, form, emptyList(), emailServiceConfigured = false).getContent(null, "/admin/users")
        htmlDocument(html) {
            findFirst("form[action$='/send-verification'] button") {
                attribute("aria-disabled").toBe("true")
                attribute("aria-describedby").toBe("send-verification-reason")
            }
            findFirst("#send-verification-reason") { text.toBe(UserEditPage.NO_EMAIL_SERVICE) }
        }
    }
}
