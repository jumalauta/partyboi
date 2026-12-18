package party.jml

import arrow.core.raise.either
import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import party.jml.partyboi.AppServices
import kotlin.test.Test
import kotlin.test.assertEquals

class WizardTest : PartyboiTester {
    @Test
    fun testSetupOfferedToAdminWhenIncomplete() = test {
        setupServices {
            either {
                addTestAdmin(this@setupServices).bind()
                settings.wizardCompleted.set(false).bind()
            }
        }
        it.login("admin")
        // The welcome from creating the account is the first page's note: use it up
        it.get("/profile", HttpStatusCode.OK) {}

        // The admin pages open before the party is set up, each with a note that offers the wizard (I10)
        it.get("/admin/voting", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Voting rights") }
            findFirst("main > [role=note]") { text.toBe(SETUP_NOTE) }
            findFirst("main > [role=note] a") { attribute("href").toBe("/wizard") }
        }

        // So does the front page, which no longer sends the admin to the wizard
        it.get("/", HttpStatusCode.OK) {
            relaxed = true
            findFirst("main > [role=note]") { text.toBe(SETUP_NOTE) }
        }

        // The wizard starts with the template import step, and doesn't offer itself
        it.get("/wizard", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Welcome to Partyboi") }
            findFirst("input[name=partyStartDate]") { attribute("type").toBe("date") }
            findFirst("input[name=file]") { attribute("type").toBe("file") }
            assertEquals(false, findAll("main > [role=note]").any { it.text == SETUP_NOTE })
        }
    }

    @Test
    fun testSavingSettingsFinishesSetup() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                settings.wizardCompleted.set(false).bind()
            }
        }
        it.login("admin")
        // The welcome from creating the account is the first page's note: use it up
        it.get("/profile", HttpStatusCode.OK) {}

        // The wizard's last step is the settings form: saving it on the settings page sets the party up too
        it.post("/admin/settings", formData {
            append("resultsFileHeader", "")
            append("colorScheme", "Blue")
            append("timeZone", "Europe/Helsinki")
            append("partyStartDate", "2027-02-12")
            append("partyDays", "3")
        }) {
            it.redirectsTo("/admin/settings")
        }
        assertEquals(true, app!!.settings.wizardCompleted.get().getOrNull())
        it.get("/admin/settings", HttpStatusCode.OK) {
            relaxed = true
            findFirst("main > [role=note]") { text.toBe("Settings saved") }
            assertEquals(false, findAll("main > [role=note]").any { it.text == SETUP_NOTE })
        }
    }

    @Test
    fun testWizardNotShownForNonAdmin() = test {
        setupServices {
            either {
                addTestUser(this@setupServices).bind()
                settings.wizardCompleted.set(false).bind()
            }
        }
        it.login()
        it.get("/profile", HttpStatusCode.OK) {}

        // Non-admin users on the front page do not get the wizard, nor its offer.
        it.get("/", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") {
                // Front page heading is the configured instance name, definitely not the wizard.
                assertEquals(false, text.contains("Welcome to Partyboi"))
            }
            assertEquals(false, findAll("main > [role=note]").any { it.text == SETUP_NOTE })
        }
    }

    @Test
    fun testWizardSkipGoesToSettingsAndSaveCompletes() = test {
        setupServices {
            either {
                addTestAdmin(this@setupServices).bind()
                settings.wizardCompleted.set(false).bind()
            }
        }
        it.login("admin")
        // The welcome from creating the account is the first page's note: use it up
        it.get("/profile", HttpStatusCode.OK) {}

        // Step 1 is the template import; skipping it leads to the settings step
        // (the client follows the redirect).
        it.get("/wizard/skip", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Welcome to Partyboi") }
            findFirst("input[name=partyDays]") { attribute("value").toBe("3") }
        }

        // Saving the settings step completes the wizard.
        it.post("/wizard/settings", formData {
            append("resultsFileHeader", "")
            append("colorScheme", "Blue")
            append("timeZone", "Europe/Helsinki")
            append("partyStartDate", "2026-07-15")
            append("partyDays", "3")
        }) {
            it.redirectsTo("/admin/voting")
        }

        // After completing the wizard, the admin pages no longer offer it.
        it.get("/admin/settings", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Settings") }
            assertEquals(false, findAll("main > [role=note]").any { it.text == SETUP_NOTE })
        }
    }

    companion object {
        const val SETUP_NOTE = "This party isn’t set up yet. Set it up to bring back an earlier party’s compos and " +
                "schedule, or to check its dates and time zone."
    }
}
