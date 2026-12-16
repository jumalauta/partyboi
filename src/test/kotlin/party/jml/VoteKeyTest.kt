package party.jml

import arrow.core.raise.either
import io.ktor.client.request.get
import it.skrape.matchers.toBe
import it.skrape.matchers.toBePresent
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.settings.VoteSettings
import party.jml.partyboi.voting.VOTE_KEY_UNKNOWN
import party.jml.partyboi.voting.VoteKeyForm
import party.jml.partyboi.voting.VoteKeyRow
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals


class VoteKeyTest : PartyboiTester {
    @Test
    fun testVoteKeyRegistration() = test {
        var voteKey: VoteKeyRow? = null
        setupServices {
            either {
                val keySet = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                voteKeys.createTickets(1, keySet).bind()
                voteKey = voteKeys.getVoteKeySet(keySet).bind().first()
            }
        }

        // Redirect anonymous user to login
        it.get("/vote/register") {
            findFirst("h1") { text.toBe("Log in") }
        }

        // Show vote key registartion for logged-in user
        it.login("user")
        it.get("/vote/register") {
            findFirst("h1") { text.toBe("Register vote key") }
        }

        // Registration with too short key fails
        it.post("/vote/register", VoteKeyForm("hunter2")) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Vote key needs at least 8 characters") }
        }

        // Registration with too long key fails
        it.post("/vote/register", VoteKeyForm("don't you know who i am")) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Vote key can have at most 8 characters") }
        }

        // Registration with invalid key fails
        it.post("/vote/register", VoteKeyForm("--------")) {
            findFirst("[data-ds-error-summary] li") { text.toBe(VOTE_KEY_UNKNOWN) }
        }

        // Registration with correct key works
        it.post("/vote/register", VoteKeyForm(voteKey!!.key.id!!)) {
            it.redirectsTo("/vote")
        }

        // Someone who can vote already is sent to the voting page, by the form and by the page
        it.post("/vote/register", VoteKeyForm(voteKey.key.id!!)) {
            it.redirectsTo("/vote")
        }
        // (The client follows a GET's redirect)
        assertEquals("/vote", it.client.get("/vote/register").call.request.url.encodedPath)

        // Registration by another user with the same key again fails
        it.login("otherUser")
        it.post("/vote/register", VoteKeyForm(voteKey.key.id!!)) {
            findFirst("[data-ds-error-summary] li") { text.toBe(VOTE_KEY_UNKNOWN) }
        }
    }

    @Test
    fun `user is granted with voting rights when their email address is added to the vote key list`() = test {
        val user = UserCredentials(
            name = "john",
            password = "password",
            password2 = "password",
            email = "john@doe.com",
        )

        val voteSettings = VoteSettings(
            tickets = true,
            automaticVoteKeys = AutomaticVoteKeys.PER_EMAIL,
            listOfEmails = "",
            verifiedEmailsOnly = false
        )

        setupServices {
            val app = this
            either {
                addTestAdmin(app).bind()
                users.addUser(user, "127.0.0.1").bind()
                settings.saveSettings(voteSettings).bind()
            }
        }

        // Expect that user does not have voting rights yet
        it.login(user.name)
        it.get("/") {
            // The navigation's Voting opens the page that registers a vote key until the user can vote
            findFirst("a[href='/vote/register']") {
                text.toBe("Voting")
            }
        }

        // Add their email address to automatic vote key receivers
        val newSettings = voteSettings.copy(listOfEmails = user.email)
        it.login("admin")
        it.post("/admin/voting/settings", newSettings) {
            it.redirectsTo("/admin/voting")
        }

        // Expect that user has voting rights now
        it.login(user.name)
        it.get("/") {
            findFirst("a[href='/vote']") {
                text.toBe("Voting")
            }
            findFirst("[data-ds-status] [role=status]") {
                text.toBe("You have been granted rights to vote.")
            }
        }
    }
}