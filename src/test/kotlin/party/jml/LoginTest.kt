package party.jml

import kotlin.test.assertEquals
import party.jml.partyboi.auth.LoginPage
import io.ktor.client.statement.*
import arrow.core.right
import party.jml.partyboi.auth.LOGIN_FAILED

import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.core.htmlDocument
import it.skrape.matchers.toBe
import it.skrape.selects.html5.li
import it.skrape.selects.text
import party.jml.partyboi.email.EmailMessage
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.settings.VoteSettings
import kotlin.test.Test

class LoginTest : PartyboiTester {
    @Test
    fun testFrontPage() = test {
        it.get("/", HttpStatusCode.OK) {
            findFirst("body > header > a") { text.toBe("Partyboi (test)") }
            findFirst("body > header > div > a") { text.toBe("Log in") }
            findSecond("body > header > div > a") { text.toBe("Register") }
            findFirst("nav[aria-label=Main]") { text.toBe("Info Compos Results") }
        }
    }

    @Test
    fun testRegistration() = test {
        val userName = "foobar"

        // User cannot see the entry page before registration
        it.get("/entries") {
            findFirst("h1") { text.toBe("Log in") }
        }

        // Check that registration page loads and the email hint reflects the current settings
        // (mock email service is configured, automatic vote keys are disabled)
        it.get("/register") {
            findFirst("small#email-hint") {
                text.toBe(
                    "Optional but recommended: with an email address you can reset a forgotten password, " +
                            "and the organizers can contact you about your entries. " +
                            "Emails given to Partyboi are never used for any other purpose."
                )
            }
        }

        // Register with invalid data -> shows errors
        it.post(
            "/register",
            formData {
                append("name", "")
                append("password", "hunter2")
                append("password2", "password")
                append("isUpdate", "")
            }
        ) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Enter user name") }
            findSecond("[data-ds-error-summary] li") { text.toBe("Password needs at least 8 characters") }
            findThird("[data-ds-error-summary] li") { text.toBe("Enter the same password again") }
        }

        // The password's rule is stated at its field before anything is sent (P10.1)
        it.get("/register") {
            findFirst("#password-hint") { text.toBe("At least 8 characters.") }
            findFirst("#password") { attribute("aria-describedby").toBe("password-hint") }
        }

        // An empty password is refused, and named with the other fields' errors. It used to make an account that
        // could never sign in again.
        it.post(
            "/register",
            formData {
                append("name", "")
                append("password", "")
                append("password2", "")
                append("isUpdate", "")
            }
        ) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Enter user name") }
            findSecond("[data-ds-error-summary] li") { text.toBe("Enter a password") }
        }
        it.post(
            "/register",
            formData {
                append("name", userName)
                append("password", "")
                append("password2", "")
                append("isUpdate", "")
            }
        ) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Enter a password") }
            findFirst("#password-error") { text.toBe("Error: Enter a password") }
        }

        // Register with good data -> redirects to entry page. The name is free: the refused form made no account.
        it.post(
            "/register",
            formData {
                append("name", userName)
                append("password", "password")
                append("password2", "password")
                append("isUpdate", "")
            }
        ) {
            it.redirectsTo("/")
        }

        // User can see the entry page now, and is told the account is ready. With no address given, no link is spoken of.
        it.get("/entries") {
            findFirst("h1") { text.toBe("Entries") }
            // The result of signing up arrives with the page, at its top before the heading, not in the status line (I8)
            findFirst("main > [role=note]:first-child") { text.toBe("Welcome, foobar. Your account is ready to use.") }
            findFirst("main > [role=note]:first-child") { attribute("data-tone").toBe("success") }
            findFirst("[data-ds-status] [role=status]") { text.toBe("") }
        }

        // Register with same username again -> shows an error
        it.post(
            "/register",
            formData {
                append("name", userName)
                append("password", "password")
                append("password2", "password")
                append("isUpdate", "")
            }
        ) {
            findFirst("[data-ds-error-summary] li") { text.toBe("An account with that user name or email address already exists. Log in, or choose another user name.") }
        }
    }

    @Test
    fun `a rate-limited login gets the login page and how long to wait`() = test {
        setupServices { Unit.right() }
        // The limit allows 10 tries in 5 minutes from one address
        val client = it
        repeat(10) {
            client.post("/login", formData {
                append("name", "zorro")
                append("password", "xyzzyfoo")
            }) {}
        }
        val response = client.client.submitFormWithBinaryData("/login", formData {
            append("name", "zorro")
            append("password", "xyzzyfoo")
        })
        assertEquals(HttpStatusCode.TooManyRequests, response.status)
        htmlDocument(response.bodyAsText()) {
            findFirst("h1") { text.toBe("Log in") }
            findFirst("[data-ds-error-summary] li") {
                text.toBe(LoginPage.tooManyTriesMessage("5 minutes"))
            }
        }
    }

    @Test
    fun loginTest() = test {
        val username = "zorro"
        val password = "password"

        setupServices {
            addTestUser(this, username, password)
        }

        // Check that login page loads
        it.get("/login") {}

        // Login with invalid credentials fails and error is shown
        it.post("/login", formData {
            append("name", username)
            append("password", "xyzzyfoo")
        }) {
            findFirst("[data-ds-error-summary] li") { text.toBe(LOGIN_FAILED) }
        }

        // Login with good credentials works and redirects user to front page
        it.post("/login", formData {
            append("name", username)
            append("password", password)
        }) {
            it.redirectsTo("/")
        }
    }

    @Test
    fun `register with email which has been preregistered for automatic vote key`() = test {
        val userName = "zorro"
        val emailAddr = "zorro@email.com"

        setupServices {
            settings.saveSettings(
                VoteSettings(
                    tickets = true,
                    automaticVoteKeys = AutomaticVoteKeys.PER_EMAIL,
                    listOfEmails = emailAddr,
                    verifiedEmailsOnly = true
                )
            )
        }

        // The email hint mentions email-based voting rights
        it.get("/register") {
            findFirst("small#email-hint") {
                text.toBe(
                    "Optional but recommended: with an email address you can reset a forgotten password, " +
                            "and the organizers can contact you about your entries. " +
                            "It also gives you voting rights: use the email address you registered to the party with, " +
                            "and confirm it with the link we send you. " +
                            "Emails given to Partyboi are never used for any other purpose."
                )
            }
        }

        // Register with email
        it.post(
            "/register",
            formData {
                append("name", userName)
                append("password", "password")
                append("password2", "password")
                append("email", emailAddr)
                append("isUpdate", "")
            }
        ) {
            it.redirectsTo("/")
        }

        // Expect that we cannot vote yet, and are told the account is ready, that a link went to the address and
        // what confirming it gives
        it.get("/") {
            findFirst("main > [role=note]:first-child") {
                text.toBe(
                    "Welcome, zorro. Your account is ready to use. We sent a link to zorro@email.com to confirm the address is yours. " +
                            "Confirming it gives you the right to vote."
                )
            }
            // The navigation's Voting opens the page that registers a vote key until the user can vote
            findFirst("a[href='/vote/register']") {
                text.toBe("Voting")
            }
        }

        // Expect that we got mail
        val verificationLink = it.getJson<List<EmailMessage>, _>("/test/mock-emails") { emails ->
            emails.last().let {
                it.recipient.toBe(emailAddr)
                it.subject.toBe("Confirm your Partyboi (test) email address")
                // Scrape the verification link
                htmlDocument(it.content) {
                    findFirst("a") {
                        attribute("href").replace("localhost", "")
                    }
                }
            }
        }

        // Verificate email
        it.get(verificationLink) {
            // Two results of one action are one message in the status line
            findFirst("main > [role=note]:first-child") {
                text.toBe("Your email address is confirmed. You have been granted rights to vote.")
            }
            findFirst("a[href='/vote']") {
                text.toBe("Voting")
            }
        }
    }
}

