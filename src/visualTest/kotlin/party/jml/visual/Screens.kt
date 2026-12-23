package party.jml.visual

import com.microsoft.playwright.Page
import com.microsoft.playwright.options.LoadState
import com.microsoft.playwright.options.WaitForSelectorState
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import party.jml.partyboi.AppServices
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.queryOf
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.timer.TimerPhase
import party.jml.fixture.Who
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One thing the design system's audit (designsystem/audit/audit.js), or the suite itself, found on a page. */
@Serializable
data class Finding(
    val check: String = "", val id: String = "", val rule: String = "", val element: String = "",
    val message: String = "", val reason: String? = null,
)

@Serializable
data class AuditResult(val ok: Boolean = false, val findings: List<Finding> = emptyList(), val allowed: List<Finding> = emptyList())

/**
 * A screen to audit: a page as one person sees it, in one state.
 *
 * [enforced]: a finding fails the suite. A screen is enforced once its page has moved to the design system; until then
 * it is only reported, so the report shows how far there is to go. [before] puts the server in the state the screen
 * shows and [after] puts it back, at every width, so no picture depends on the screens that ran before it. [prepare]
 * brings the page into its state in the browser: a form sent with a mistake, a menu or a dialog open. [path] may be
 * given as [pathOf] when it is known only after [before]. [errorPage]: the screen shows one of the app's error pages on
 * purpose, so an error page is no finding there.
 */
class Screen(
    val name: String,
    val who: Who,
    val path: String = "",
    val enforced: Boolean = false,
    val widths: List<Int> = VisualTest.WIDTHS,
    val scheme: String = "light",
    val before: (suspend AppServices.() -> Unit)? = null,
    val after: (suspend AppServices.() -> Unit)? = null,
    val pathOf: (() -> String)? = null,
    val errorPage: Boolean = false,
    val prepare: Prep.() -> Unit = {},
) {
    fun dark(widths: List<Int> = VisualTest.DARK_WIDTHS) =
        Screen("$name-dark", who, path, enforced, widths, "dark", before, after, pathOf, errorPage, prepare)
}

/** The page of a screen while it is brought into its state, with what the suite itself notices on the way. */
class Prep(val page: Page, val touch: Boolean, val notes: MutableList<Finding>) {
    /** A click, or a tap on a touch screen, on the first element that matches and is shown at this width. */
    fun press(selector: String) {
        val target = page.locator(selector).locator("visible=true").first()
        if (touch) {
            target.tap()
            // After a tap Chrome keeps :active for a moment, so the press shows. The audit reads the page after it.
            runCatching { page.waitForFunction("() => !document.querySelector(':active')", null, Page.WaitForFunctionOptions().setTimeout(1_500.0)) }
        } else {
            target.click()
        }
    }

    fun fill(selector: String, value: String) = page.locator(selector).first().fill(value)

    /**
     * Sends the form (the first that matches [form]) with its own submit button and waits for the next page. The
     * browser's own checks are off, so the server's answer to a mistake is what shows.
     */
    fun send(form: String = "main form") {
        val f = page.locator(form).first()
        f.evaluate("f => { f.noValidate = true }")
        page.waitForNavigation { f.locator(":is(button, input)[type=submit], button:not([type])").first().click() }
        page.waitForLoadState(LoadState.LOAD)
    }

    /** Sends a form that answers in place (data-ajax), and waits for [answer] to show. */
    fun sendInPlace(form: String, answer: String) {
        val f = page.locator(form).first()
        f.evaluate("f => { f.noValidate = true }")
        f.locator(":is(button, input)[type=submit]").first().click()
        page.waitForSelector(answer)
    }

    /** Opens the account menu: a popover in the design system's shell, a dropdown in the old one. */
    /** Picks a theme in the profile's theme switch, which applies it without a post. */
    fun pickTheme(theme: String) {
        press("form[data-ds-theme] input[value=$theme]")
        val applied = page.evaluate("document.documentElement.dataset.theme") as String?
        val kept = page.context().cookies().any { it.name == "ds-theme" && it.value == theme }
        if (applied != theme || !kept) {
            notes += Finding("screen", message = "picking $theme gave data-theme=$applied, ${if (kept) "and" else "but no"} ds-theme cookie")
        }
    }

    fun openAccountMenu() {
        if (page.locator("button[aria-controls=account-menu]").count() > 0) {
            press("button[aria-controls=account-menu]")
            page.waitForSelector("#account-menu:popover-open")
        } else {
            press("header details.dropdown > summary")
            page.waitForSelector("header details.dropdown[open]")
        }
    }

    /** Opens the navigation of a narrow window. */
    fun openNavigation() {
        val menu = page.locator("header > button[popovertarget=nav]")
        val old = page.locator(".mobile-nav-button")
        if (menu.count() > 0 && menu.first().isVisible) {
            press("header > button[popovertarget=nav]")
            page.waitForSelector("#nav:popover-open")
        } else if (old.count() > 0 && old.first().isVisible) {
            press(".mobile-nav-button")
            page.waitForSelector("#main-nav-drawer.open")
        } else {
            notes += Finding("screen", message = "the page has no button that opens its navigation in a narrow window")
        }
    }

    /** Opens the preview of the first entry that has one. */
    fun openPreview() {
        val preview = "a[data-ds-preview], [data-preview-url]" // the old pages keep their own until they move
        if (page.locator(preview).locator("visible=true").count() == 0) {
            notes += Finding("screen", message = "no preview can be opened at this width: every entry's preview is hidden")
            return
        }
        press(preview)
        page.waitForSelector("dialog[open] :is(img, video)")
        page.waitForFunction("() => [...document.querySelectorAll('dialog[open] img')].every(i => i.complete)")
    }

    /**
     * Presses a delete button and records the question it asks. Today that is the browser's own confirm(), which no
     * screenshot or audit can see; once the page has moved, the design system's dialog opens instead and stays open.
     */
    fun askToDelete(selector: String) {
        var question: String? = null
        page.onceDialog { dialog -> question = dialog.message(); dialog.dismiss() }
        press(selector)
        if (question != null) {
            notes += Finding("dialog", message = "the question is the browser's own confirm(), not the design system's dialog: “$question”")
        } else {
            page.waitForSelector("dialog[open]", Page.WaitForSelectorOptions().setState(WaitForSelectorState.VISIBLE))
        }
    }
}

/** Every screen of the app a person can reach, in the states that matter. */
object Screens {
    private val c get() = Fixture.content
    private fun <T> AppResult<T>.get(): T = fold({ throw it.throwable ?: RuntimeException(it.message) }, { it })
    private fun entry(title: String) = "/entries/${c.entry(title).id}"
    private fun compo(name: String) = "/admin/compos/${c.compo(name).id}"

    fun all(): List<Screen> {
        val screens = buildList {
            // ------------------------------------------------------------------ signing in: moved, enforced
            add(Screen("login", Who.NOBODY, "/login", enforced = true))
            add(Screen("login-refused", Who.NOBODY, "/login", enforced = true) {
                fill("input[name=name]", "Pixelmancer"); fill("input[name=password]", "not the password"); send()
            })
            add(Screen("register", Who.NOBODY, "/register", enforced = true))
            add(Screen("register-refused", Who.NOBODY, "/register", enforced = true) {
                fill("input[name=name]", "Seagull"); fill("input[name=password]", "short"); fill("input[name=password2]", "shorter")
                fill("input[name=email]", "seagull at the harbour"); send()
            })
            add(Screen("register-taken", Who.NOBODY, "/register", enforced = true) {
                fill("input[name=name]", "Pixelmancer"); fill("input[name=password]", Fixture.PASSWORD); fill("input[name=password2]", Fixture.PASSWORD); send()
            })
            // Signed up: the welcome arrives with the next page, as a note at its top (ux/logbook.md, I8). Each width
            // signs up anew, so each needs a name of its own.
            var newcomers = 0
            add(Screen("register-done", Who.NOBODY, "/register", enforced = true) {
                newcomers++
                fill("input[name=name]", "Seagull $newcomers"); fill("input[name=password]", Fixture.PASSWORD); fill("input[name=password2]", Fixture.PASSWORD)
                fill("input[name=email]", "seagull$newcomers@example.com"); send()
            })
            add(Screen("reset-password", Who.NOBODY, "/reset-password", enforced = true))
            add(Screen("reset-password-expired", Who.NOBODY, "/reset-password/not-a-valid-code", enforced = true))
            add(Screen("reset-password-sent", Who.NOBODY, "/reset-password-sent", enforced = true))
            var resetCode = ""
            val newCode: suspend AppServices.() -> Unit = { resetCode = users.generatePasswordResetCode("pixelmancer@example.com").get() }
            add(Screen("new-password", Who.NOBODY, enforced = true, before = newCode, pathOf = { "/reset-password/$resetCode" }))
            add(Screen("new-password-refused", Who.NOBODY, enforced = true, before = newCode, pathOf = { "/reset-password/$resetCode" }) {
                fill("input[name=password]", "short"); fill("input[name=password2]", "different"); send()
            })

            // ------------------------------------------------------------------ the public pages and the shell
            add(Screen("home", Who.NOBODY, "/", enforced = true))
            add(Screen("home-entrant", Who.ENTRANT, "/", enforced = true))
            add(Screen("home-live-vote", Who.ENTRANT, "/", enforced = true, before = { liveVote("Combined intro", 2) }, after = { votes.closeLiveVoting() }))
            add(Screen("home-empty", Who.NOBODY, "/", enforced = true, before = { publish(false) }, after = { publish(true) }))
            // Late on the first evening, what's coming up runs into the next day, of which it shows only the start
            add(Screen("home-late", Who.ENTRANT, "/", enforced = true,
                before = { VisualApp.ahead = -(22.hours) },
                after = { VisualApp.ahead = kotlin.time.Duration.ZERO }))
            add(Screen("profile-saved", Who.ENTRANT, "/profile", enforced = true) { send("form[action='/profile']") })
            add(Screen("account-menu", Who.ENTRANT, "/profile", enforced = true) { openAccountMenu() })
            add(Screen("account-menu-admin", Who.ADMIN, "/profile", enforced = true) { openAccountMenu() })
            // An entrant's five destinations fit the bar. An admin's groups open from the header's menu button below 840 px.
            add(Screen("navigation-open-admin", Who.ADMIN, "/profile", enforced = true, widths = listOf(500, 700)) { openNavigation() })
            add(Screen("compos", Who.NOBODY, "/compos", enforced = true))
            add(Screen("results", Who.NOBODY, "/results", enforced = true))
            add(Screen("results-admin", Who.ADMIN, "/results", enforced = true))
            add(Screen("results-preview", Who.NOBODY, "/results", enforced = true) { openPreview() })
            add(Screen("results-votes", Who.NOBODY, enforced = true, pathOf = { "/results/${c.compo("Pixel graphics").id}/votes" }))
            add(Screen("results-votes-admin", Who.ADMIN, enforced = true, pathOf = { "/results/${c.compo("Tracked music").id}/votes" }))
            add(Screen("schedule", Who.NOBODY, "/schedule", enforced = true))
            add(Screen("not-found", Who.ENTRANT, "/entries/0190f000-0000-7000-8000-000000000000", enforced = true, errorPage = true))
            add(Screen("no-page", Who.NOBODY, "/no-such-page", enforced = true, errorPage = true))
            add(Screen("not-allowed", Who.ENTRANT, "/admin/compos", enforced = true, errorPage = true))
            add(Screen("server-error", Who.ADMIN, "/admin/test", enforced = true, errorPage = true, after = { forgetNewErrors() }))

            // ------------------------------------------------------------------ an entrant's own pages
            add(Screen("entries", Who.ENTRANT, "/entries", enforced = true))
            add(Screen("entries-empty", Who.NEWCOMER, "/entries", enforced = true))
            add(Screen("entries-submit", Who.ENTRANT, pathOf = { "/entries/submit/${c.compo("Wild").id}" }, enforced = true))
            add(Screen("entries-refused", Who.ENTRANT, "/entries/submit", enforced = true) { send("form[action='/entries']") })
            add(Screen("entries-refused-file", Who.ENTRANT, pathOf = { "/entries/submit/${c.compo("Wild").id}" }, enforced = true) {
                fill("form[action='/entries'] input[name=title]", "Harbour Crane Karaoke")
                fill("form[action='/entries'] input[name=author]", "Pixelmancer")
                send("form[action='/entries']")
            })
            add(Screen("entries-delete", Who.ENTRANT, "/entries", enforced = true) { askToDelete("main a[data-ds-dialog^='delete-']") })
            add(Screen("entries-delete-page", Who.ENTRANT, pathOf = { entry("Beyond the Breakwater") + "/delete" }, enforced = true))
            add(Screen("entry-edit", Who.ENTRANT, pathOf = { entry("Beyond the Breakwater") }, enforced = true))
            add(Screen("entry-saved", Who.ENTRANT, pathOf = { entry("Beyond the Breakwater") }, enforced = true) { send("form[action^='/entries/']:not([action$='/preview'])") })
            add(Screen("entry-refused", Who.ENTRANT, pathOf = { entry("Beyond the Breakwater") }, enforced = true) {
                fill("form[action^='/entries/']:not([action$='/preview']) input[name=title]", "")
                send("form[action^='/entries/']:not([action$='/preview'])")
            })
            add(Screen("entry-preview-refused", Who.ENTRANT, pathOf = { entry("Beyond the Breakwater") }, enforced = true) {
                page.setInputFiles("form[action$='/preview'] input[type=file]", com.microsoft.playwright.options.FilePayload(
                    "preview.png", "image/png", "this is not a picture".toByteArray()))
                send("form[action$='/preview']")
            })
            add(Screen("entry-view", Who.ENTRANT, pathOf = { entry("Sunset at Pier 4") }, enforced = true))
            add(Screen("entry-admin", Who.ADMIN, pathOf = { entry("Beyond the Breakwater") }, enforced = true))
            add(Screen("entry-regenerate-refused", Who.ADMIN, pathOf = { entry("Sunset at Pier 4") }, enforced = true) {
                page.waitForNavigation { press("button[formaction$='/regenerate-preview']") }
            })

            // ------------------------------------------------------------------ voting
            add(Screen("vote", Who.ENTRANT, "/vote", enforced = true))
            add(Screen("vote-closed", Who.ENTRANT, "/vote", enforced = true, before = { voting(false) }, after = { voting(true) }))
            add(Screen("vote-live", Who.ENTRANT, "/vote", enforced = true, before = { liveVote("PC demo", 3) }, after = { votes.closeLiveVoting() }))
            add(Screen("vote-live-soon", Who.ENTRANT, "/vote", enforced = true, before = { liveVote("PC demo", 0) }, after = { votes.closeLiveVoting() }))
            add(Screen("vote-preview", Who.ENTRANT, "/vote", enforced = true) { openPreview() })
            // A vote saved by choosing points: another value, then the one the entrant had, so the fixture stays as it was.
            // The second vote's words stay in the status line for the picture.
            add(Screen("vote-saved", Who.ENTRANT, "/vote", enforced = true) {
                val row = page.locator(".sheet > section:has(input:checked)").first()
                val had = row.locator("input:checked").getAttribute("value")
                val other = if (had == "1") "2" else "1"
                for (points in listOf(other, had)) {
                    val option = "#${row.getAttribute("id")} input[value='$points']"
                    // Each vote names its points and entry, so the second doesn't read as the first
                    val said = page.locator(option).getAttribute("data-ds-autosave-saved") ?: ""
                    if (!said.startsWith("$points point")) notes += Finding("screen", message = "the option for $points points would say “$said”")
                    page.evaluate("() => { const s = document.querySelector('[data-ds-status] [role=status]'); if (s) s.textContent = '' }")
                    press(option)
                    runCatching { page.waitForFunction("(said) => document.querySelector('[data-ds-status] [role=status]')?.textContent.trim() === said", said, Page.WaitForFunctionOptions().setTimeout(5_000.0)) }
                        .onFailure { notes += Finding("screen", message = "choosing $points points didn’t say “$said”") }
                }
            })
            // A live vote that shows its next entry while the page is open: the page refreshes itself, and focus stays.
            add(Screen("vote-live-new", Who.ENTRANT, "/vote", enforced = true, before = { liveVote("PC demo", 1) }, after = { votes.closeLiveVoting() }) {
                // The live compo comes first: its sheet is the page's first.
                val radio = page.locator(".sheet").first().locator("input[type=radio][value='3']").first()
                radio.focus()
                val focused = radio.getAttribute("id")
                runOn {
                    val compo = c.compo("PC demo")
                    votes.addEntryToLiveVoting(entries.getEntriesForCompo(compo.id).get().sortedBy { it.runOrder }[1])
                }
                runCatching { page.waitForFunction("() => document.querySelector('.sheet').querySelectorAll('h3').length === 2", null, Page.WaitForFunctionOptions().setTimeout(10_000.0)) }
                    .onFailure { notes += Finding("screen", message = "the page didn’t show the live vote’s next entry by itself") }
                val now = page.evaluate("document.activeElement?.id") as String?
                if (now != focused) notes += Finding("screen", message = "focus moved from $focused to $now when the page refreshed")
                // The status line clears, then writes a moment later, so a screen reader hears the message again.
                runCatching { page.waitForFunction("() => document.querySelector('[data-ds-status] [role=status]')?.textContent.trim() === 'The entries to vote on changed.'", null, Page.WaitForFunctionOptions().setTimeout(2_000.0)) }
                    .onFailure { notes += Finding("screen", message = "the status line didn’t say the entries changed") }
            })
            add(Screen("vote-register", Who.NEWCOMER, "/vote/register", enforced = true))
            add(Screen("vote-register-refused", Who.NEWCOMER, "/vote/register", enforced = true) { fill("input[name=code]", "HARBOUR1"); send("form[action='/vote/register']") })
            // Without printed tickets, Voting only says how this party gives the right
            add(Screen("vote-register-no-tickets", Who.NEWCOMER, "/vote/register", enforced = true, before = { tickets(false) }, after = { tickets(true) }))
            add(Screen("vote-register-confirm-email", Who.NEWCOMER, "/vote/register", enforced = true,
                before = { settings.automaticVoteKeys.set(AutomaticVoteKeys.PER_VERIFIED_EMAIL).get() },
                after = { settings.automaticVoteKeys.set(AutomaticVoteKeys.DISABLED).get() }))

            // ------------------------------------------------------------------ profile
            add(Screen("profile", Who.ENTRANT, "/profile", enforced = true))
            add(Screen("profile-newcomer", Who.NEWCOMER, "/profile", enforced = true))
            // The note that mail goes to an address not confirmed yet, with the way to have its link sent again
            add(Screen("profile-unconfirmed", Who.UNCONFIRMED, "/profile", enforced = true))
            add(Screen("profile-admin", Who.ADMIN, "/profile", enforced = true))
            // Dark picked on a light device: the theme switch applies it at once and keeps it
            add(Screen("profile-theme-dark", Who.ENTRANT, "/profile", enforced = true) { pickTheme("dark") })
            add(Screen("profile-refused", Who.ENTRANT, "/profile", enforced = true) {
                fill("input[name=password]", "short"); fill("input[name=password2]", "different"); send("form[action='/profile']")
            })

            // ------------------------------------------------------------------ admin: settings and setup
            add(Screen("admin-settings", Who.ADMIN, "/admin/settings", enforced = true))
            add(Screen("admin-settings-refused", Who.ADMIN, "/admin/settings", enforced = true) {
                fill("form[action='/admin/settings'] input[name=partyDays]", "0"); send("form[action='/admin/settings']")
            })
            add(Screen("admin-template-export", Who.ADMIN, "/admin/settings/export", enforced = true))
            add(Screen("admin-template-import", Who.ADMIN, "/admin/settings", enforced = true) {
                page.setInputFiles("form[action='/admin/settings/import'] input[type=file]", Fixture.templateFile)
                send("form[action='/admin/settings/import']")
            })
            add(Screen("admin-template-import-refused", Who.ADMIN, "/admin/settings", enforced = true) {
                page.setInputFiles("form[action='/admin/settings/import'] input[type=file]", com.microsoft.playwright.options.FilePayload(
                    "party.json", "application/json", "{ \"partyboiTemplate\": 99 }".toByteArray()))
                send("form[action='/admin/settings/import']")
            })
            add(Screen("admin-template-imported", Who.ADMIN, "/admin/settings", enforced = true) {
                page.setInputFiles("form[action='/admin/settings/import'] input[type=file]", Fixture.templateFile)
                send("form[action='/admin/settings/import']")
                send("form[action='/admin/settings/import/confirm']")
            })
            add(Screen("wizard", Who.ADMIN, "/wizard", enforced = true))
            add(Screen("home-setup-pending", Who.ADMIN, "/", enforced = true, before = { setUp(false) }, after = { setUp(true) }))
            add(Screen("wizard-settings", Who.ADMIN, "/wizard/settings", enforced = true))

            // ------------------------------------------------------------------ admin: people and vote keys
            add(Screen("admin-users", Who.ADMIN, "/admin/users", enforced = true))
            add(Screen("admin-users-selected", Who.ADMIN, "/admin/users", enforced = true) {
                press("input[aria-label='Select Jaakko Korhonen']"); press("input[aria-label='Select aurora_borealis']")
            })
            add(Screen("admin-users-delete", Who.ADMIN, pathOf = { "/admin/users/delete?user=${c.users.getValue("Kernel Panic Kim").id}" }, enforced = true))
            add(Screen("admin-users-delete-several", Who.ADMIN, enforced = true, pathOf = {
                "/admin/users/delete?" + listOf("Kernel Panic Kim", "Lumikki", "Pixelmancer").joinToString("&") { "user=${c.users.getValue(it).id}" } + "&user=${c.user(Who.ADMIN).id}"
            }))
            add(Screen("admin-user", Who.ADMIN, pathOf = { "/admin/users/${c.users.getValue("Kernel Panic Kim").id}" }, enforced = true))
            add(Screen("admin-user-self", Who.ADMIN, pathOf = { "/admin/users/${c.user(Who.ADMIN).id}" }, enforced = true))
            add(Screen("admin-user-refused", Who.ADMIN, pathOf = { "/admin/users/${c.users.getValue("Kernel Panic Kim").id}" }, enforced = true) {
                fill("input[name=password]", "short"); fill("input[name=password2]", "different"); send("main form[action^='/admin/users/']")
            })
            add(Screen("admin-user-verification-sent", Who.ADMIN, pathOf = { "/admin/users/${c.users.getValue("Kernel Panic Kim").id}" }, enforced = true) {
                send("form[action$='/send-verification']")
            })
            add(Screen("admin-voting", Who.ADMIN, "/admin/voting", enforced = true))
            add(Screen("admin-voting-no-tickets", Who.ADMIN, "/admin/voting", enforced = true, before = { tickets(false) }, after = { tickets(true) }))
            add(Screen("admin-voting-generate", Who.ADMIN, "/admin/voting/generate", enforced = true))
            add(Screen("admin-user-rights-saved", Who.ADMIN, pathOf = { "/admin/users/${c.users.getValue("Kernel Panic Kim").id}" }, enforced = true,
                after = { users.makeAdmin(c.users.getValue("Kernel Panic Kim").id, false) }) {
                press("#right-admin")
                page.waitForSelector("[data-ds-status] [role=status]:has-text('Saved')")
            })
            add(Screen("admin-voting-generate-refused", Who.ADMIN, "/admin/voting/generate", enforced = true) {
                fill("input[name=numberOfKeys]", "0"); send("form[action='/admin/voting/generate']")
            })

            // ------------------------------------------------------------------ admin: compos
            add(Screen("admin-compos", Who.ADMIN, "/admin/compos", enforced = true))
            add(Screen("admin-compos-refused", Who.ADMIN, "/admin/compos", enforced = true) { send("form[action='/admin/compos']") })
            add(Screen("admin-compo", Who.ADMIN, enforced = true, pathOf = { compo("PC demo") }))
            add(Screen("admin-compo-refused", Who.ADMIN, enforced = true, pathOf = { compo("PC demo") }) {
                fill("form[action^='/admin/compos/'] input[name=name]", "")
                fill("form[action^='/admin/compos/'] input[name=changeoverSec]", "2o")
                send("form[action^='/admin/compos/']")
            })
            add(Screen("admin-compo-entries", Who.ADMIN, enforced = true, pathOf = { compo("Tracked music") + "/entries" }))
            add(Screen("admin-compo-entries-results", Who.ADMIN, enforced = true, pathOf = { compo("Pixel graphics") + "/entries" }))
            add(Screen("admin-compo-entries-open", Who.ADMIN, enforced = true, pathOf = { compo("PC demo") + "/entries" }))
            add(Screen("admin-compo-move", Who.ADMIN, enforced = true, pathOf = { compo("Tracked music") + "/entries" }) {
                press("main [data-ds-reorder-handle]")
            })
            add(Screen("admin-compo-preview", Who.ADMIN, enforced = true, pathOf = { compo("Pixel graphics") + "/entries" }) { openPreview() })
            add(Screen("admin-compo-delete-entry", Who.ADMIN, enforced = true, pathOf = { compo("PC demo") + "/entries" }) {
                askToDelete("main a[data-ds-dialog^='delete-entry']")
            })
            add(Screen("admin-compo-empty", Who.ADMIN, enforced = true, pathOf = { compo("Shader showdown") + "/results" }))
            // A compo only organisers see: the note at the top with the way to show it, and "Seen by" in its state
            add(Screen("admin-compo-hidden", Who.ADMIN, enforced = true, pathOf = { compo("Shader showdown") }))
            add(Screen("admin-compo-manual", Who.ADMIN, enforced = true, pathOf = { compo("Fast music") + "/results" }))
            add(Screen("admin-compo-manual-edit", Who.ADMIN, enforced = true, pathOf = { compo("Fast music") + "/manual-results/${c.manualResults[1]}" }))
            add(Screen("admin-compo-delete-result", Who.ADMIN, enforced = true, pathOf = { compo("Fast music") + "/results" }) {
                askToDelete("main a[data-ds-dialog^='delete-result']")
            })
            // The pages that run a compo on the big screen move with the screen's own admin, which shares their preview
            add(Screen("admin-compo-run", Who.ADMIN, enforced = true, pathOf = { compo("Combined intro") + "/run" }))
            add(Screen("admin-compo-run-results", Who.ADMIN, enforced = true, pathOf = { compo("Pixel graphics") + "/run-results" }))

            // ------------------------------------------------------------------ admin: schedule
            add(Screen("admin-schedule", Who.ADMIN, "/admin/schedule", enforced = true))
            add(Screen("admin-schedule-refused", Who.ADMIN, "/admin/schedule", enforced = true) {
                fill("form[action='/admin/schedule/events'] input[name=name]", "")
                send("form[action='/admin/schedule/events']")
            })
            add(Screen("admin-schedule-menu", Who.ADMIN, "/admin/schedule", enforced = true) {
                press("main button[aria-controls^='event-menu-']")
            })
            add(Screen("admin-schedule-shift", Who.ADMIN, "/admin/schedule", enforced = true) {
                press("main button[aria-controls^='event-menu-']")
                press("[role=menu]:popover-open a[data-ds-dialog^='shift-event']")
            })
            add(Screen("admin-schedule-delete", Who.ADMIN, "/admin/schedule", enforced = true) {
                press("main button[aria-controls^='event-menu-']")
                askToDelete("[role=menu]:popover-open a[data-ds-dialog^='delete-event']")
            })
            // A day at sea in another time zone: each day says its own, and so does the note
            val abroad: suspend AppServices.() -> Unit = {
                time.timeZoneOverrides.set(mapOf(kotlinx.datetime.LocalDate(2026, 7, 25) to kotlinx.datetime.TimeZone.of("Europe/Stockholm"))).get()
            }
            val home: suspend AppServices.() -> Unit = { time.timeZoneOverrides.set(emptyMap()).get() }
            add(Screen("time-zones-home", Who.NOBODY, "/", enforced = true, before = abroad, after = home))
            add(Screen("time-zones-home-admin", Who.ADMIN, "/", enforced = true, before = abroad, after = home))
            add(Screen("time-zones-schedule", Who.NOBODY, "/schedule", enforced = true, before = abroad, after = home))
            add(Screen("time-zones-admin-schedule", Who.ADMIN, "/admin/schedule", enforced = true, before = abroad, after = home))
            add(Screen("time-zones-admin", Who.ADMIN, "/admin/schedule/time-zones", enforced = true, before = abroad, after = home))
            add(Screen("time-zones-admin-refused", Who.ADMIN, "/admin/schedule/time-zones", enforced = true) {
                // A zone the list doesn't have, as from a page left open since before an update
                page.locator("main select").first().evaluate("s => { s.selectedOptions[0].value = 'Europe/Atlantis' }")
                send("form[action='/admin/schedule/time-zones']")
            })
            add(Screen("admin-event", Who.ADMIN, enforced = true, pathOf = { "/admin/schedule/events/${c.events.getValue("Pixel graphics compo")}" }))
            add(Screen("admin-event-failed-trigger", Who.ADMIN, enforced = true, pathOf = { "/admin/schedule/events/${c.events.getValue("Pixel graphics voting closes")}" }))
            add(Screen("admin-event-pending-trigger", Who.ADMIN, enforced = true, pathOf = { "/admin/schedule/events/${c.events.getValue("Voting closes")}" }))

            // ------------------------------------------------------------------ admin: info screen
            add(Screen("admin-screen", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true))
            add(Screen("admin-screen-running", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true,
                before = { screen.startSlideSet(SlideSetRow.DEFAULT).get() }, after = { resetScreen() }))
            add(Screen("admin-screen-add-menu", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true) {
                press("main button[aria-controls='add-slide']")
            })
            add(Screen("admin-screen-move-menu", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true) {
                press("main [data-ds-reorder-handle]")
            })
            add(Screen("admin-screen-slide-menu", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true) {
                press("main tbody tr:nth-child(2) button[aria-controls^='slide-menu']")
            })
            add(Screen("admin-screen-delete-slide", Who.ADMIN, "/admin/screen/${SlideSetRow.DEFAULT}", enforced = true) {
                press("main tbody tr:nth-child(2) button[aria-controls^='slide-menu']")
                askToDelete("[role=menu]:popover-open a[data-ds-dialog^='delete-slide']")
            })
            add(Screen("admin-screen-sponsors", Who.ADMIN, "/admin/screen/sponsors", enforced = true))
            add(Screen("admin-screen-set-menu", Who.ADMIN, "/admin/screen/sponsors", enforced = true) {
                press("main button[aria-controls='set-menu']")
            })
            add(Screen("admin-screen-delete-set", Who.ADMIN, "/admin/screen/sponsors", enforced = true) {
                press("main button[aria-controls='set-menu']")
                askToDelete("[role=menu]:popover-open a[data-ds-dialog='delete-set']")
            })
            add(Screen("admin-screen-adhoc", Who.ADMIN, "/admin/screen/adhoc", enforced = true))
            add(Screen("admin-screen-compos", Who.ADMIN, "/admin/screen/compos", enforced = true))
            add(Screen("admin-screen-new-set", Who.ADMIN, "/admin/screen/new", enforced = true))
            add(Screen("admin-screen-new-set-refused", Who.ADMIN, "/admin/screen/new", enforced = true) { send("form[action='/admin/screen/new']") })
            add(Screen("admin-slide-text", Who.ADMIN, enforced = true, pathOf = { "/admin/screen/default/${c.slides.getValue("Welcome to Harbour Lights 2026")}" }))
            add(Screen("admin-slide-qr", Who.ADMIN, enforced = true, pathOf = { "/admin/screen/default/${c.slides.getValue("Vote from your phone")}" }))
            add(Screen("admin-slide-image", Who.ADMIN, enforced = true, pathOf = {
                "/admin/screen/sponsors/${c.slides.entries.first { it.key.contains("byte-bakery", ignoreCase = true) || it.key.contains("Byte bakery", ignoreCase = true) }.value}"
            }))
            add(Screen("admin-slide-new-text", Who.ADMIN, "/admin/screen/default/new/textslide", enforced = true))
            add(Screen("admin-slide-new-text-refused", Who.ADMIN, "/admin/screen/default/new/textslide", enforced = true) {
                fill("form[action$='/new/textslide'] input[name=title]", "Lost and found")
                fill("form[action$='/new/textslide'] textarea[name=content]", (1..9).joinToString("\n") { "- Blue backpack $it" })
                send("form[action$='/new/textslide']")
            })
            var slidesBefore = emptySet<java.util.UUID>()
            add(Screen("admin-slide-added", Who.ADMIN, "/admin/screen/default/new/textslide", enforced = true,
                before = { slidesBefore = screen.getAllSlides().get().map { it.id }.toSet() },
                after = { screen.getAllSlides().get().filter { it.id !in slidesBefore }.forEach { screen.delete(it.id).get() } }) {
                fill("form[action$='/new/textslide'] input[name=title]", "Lost and found")
                fill("form[action$='/new/textslide'] textarea[name=content]", "A blue backpack with a Commodore sticker was found by the sauna. Ask at the info desk.")
                send("form[action$='/new/textslide']")
            })
            add(Screen("admin-slide-new-qr", Who.ADMIN, "/admin/screen/default/new/qrcodeslide", enforced = true))
            add(Screen("admin-slide-new-qr-refused", Who.ADMIN, "/admin/screen/default/new/qrcodeslide", enforced = true) {
                send("form[action$='/new/qrcodeslide']")
            })
            add(Screen("admin-slide-new-wifi", Who.ADMIN, "/admin/screen/default/new/wifislide", enforced = true))
            add(Screen("admin-slide-new-wifi-refused", Who.ADMIN, "/admin/screen/default/new/wifislide", enforced = true) {
                fill("form[action$='/new/wifislide'] input[name=password]", "short")
                send("form[action$='/new/wifislide']")
            })
            add(Screen("admin-slide-new-images", Who.ADMIN, "/admin/screen/default/new/imageslide", enforced = true))
            add(Screen("admin-slide-new-images-picked", Who.ADMIN, "/admin/screen/default/new/imageslide", enforced = true) {
                press("main tbody input[name=assetImage]")
            })
            add(Screen("admin-timer", Who.ADMIN, "/admin/screen/timer", enforced = true))
            add(Screen("admin-timer-refused", Who.ADMIN, "/admin/screen/timer", enforced = true) {
                fill("form[action='/admin/screen/timer'] input[name=minutes]", "0"); send("form[action='/admin/screen/timer']")
            })
            add(Screen("admin-timer-running", Who.ADMIN, "/admin/screen/timer", enforced = true,
                before = { countdown.start(25.minutes, "The PC demo compo starts soon. Find a seat in the hall.", emptyList()).get() },
                after = { stopTimer() }))
            add(Screen("admin-timer-stop", Who.ADMIN, "/admin/screen/timer", enforced = true,
                before = { countdown.start(25.minutes, "The PC demo compo starts soon.", emptyList()).get() },
                after = { stopTimer() }) {
                askToDelete("main a[data-ds-dialog='stop-timer']")
            })
            add(Screen("admin-timer-paused", Who.ADMIN, "/admin/screen/timer", enforced = true,
                before = { countdown.start(25.minutes, "The PC demo compo starts soon.", emptyList()).get(); countdown.pause().get() },
                after = { stopTimer() }))
            add(Screen("admin-timer-finished", Who.ADMIN, "/admin/screen/timer", enforced = true,
                before = {
                    countdown.start(1.seconds, "Voting for the intro compo closes now.", emptyList()).get()
                    // The clock stands still: it moves past the end, and the timer ends when it looks next
                    VisualApp.ahead = 2.seconds
                    repeat(100) { if (countdown.currentState().phase != TimerPhase.FINISHED) kotlinx.coroutines.delay(100) }
                },
                after = { VisualApp.ahead = kotlin.time.Duration.ZERO; stopTimer() }))

            // ------------------------------------------------------------------ admin: files, logs, sync
            add(Screen("admin-assets", Who.ADMIN, "/admin/assets", enforced = true))
            add(Screen("admin-assets-hidden", Who.ADMIN, "/admin/assets?hidden", enforced = true))
            add(Screen("admin-assets-refused", Who.ADMIN, "/admin/assets", enforced = true) { send("form[action='/admin/assets']") })
            add(Screen("admin-assets-delete", Who.ADMIN, "/admin/assets", enforced = true) {
                press("a[href$='/admin/assets/delete/sponsors/byte-bakery.png']")
                page.waitForSelector("dialog[open]")
            })
            add(Screen("admin-assets-delete-folder", Who.ADMIN, "/admin/assets/delete-folder/sponsors", enforced = true))
            add(Screen("admin-errors", Who.ADMIN, "/admin/errors", enforced = true, before = { forgetNewErrors() }))
            add(Screen("admin-error", Who.ADMIN, pathOf = { "/admin/errors/${c.errors.first()}" }, enforced = true))
            add(Screen("admin-tasks", Who.ADMIN, "/admin/tasks", enforced = true))
            add(Screen("admin-task", Who.ADMIN, pathOf = { "/admin/tasks/${c.tasks.first()}" }, enforced = true))
            add(Screen("sync", Who.ADMIN, "/sync", enforced = true))
            add(Screen("sync-refused", Who.ADMIN, "/sync", enforced = true) {
                fill("form[action='/sync/remote'] input[name=address]", "fallback instance"); send("form[action='/sync/remote']")
            })
            add(Screen("sync-new-token", Who.ADMIN, "/sync", enforced = true, after = { Fixture.forgetSyncToken() }) { send("form[action='/sync/new-token']") })
            add(Screen("sync-reconcile", Who.ADMIN, "/sync/reconcile", enforced = true))
        }
        // The dark device: the screens that show the most of the app
        val dark = listOf(
            "login-refused", "register", "home-entrant", "compos", "results", "results-votes", "entries", "entry-edit", "vote", "profile",
            "admin-compos", "admin-compo-entries", "admin-screen",
        )
        return screens + dark.map { name -> screens.first { it.name == name }.dark() }
    }

    val NARROW = listOf(500)

    // ---------------------------------------------------------------------------------------------- server states

    private suspend fun AppServices.liveVote(compoName: String, entryCount: Int) {
        val compo = c.compo(compoName)
        votes.startLiveVoting(compo.id)
        entries.getEntriesForCompo(compo.id).get().sortedBy { it.runOrder }.take(entryCount).forEach { votes.addEntryToLiveVoting(it) }
    }

    /** Whether the party has been set up: until it has, an admin's pages offer the setup wizard. */
    private suspend fun AppServices.setUp(done: Boolean) {
        settings.wizardCompleted.set(done).get()
    }

    /** Turns the party's printed tickets on or off. */
    private suspend fun AppServices.tickets(inUse: Boolean) {
        settings.voteKeyTickets.set(inUse).get()
    }

    private suspend fun AppServices.voting(open: Boolean) {
        listOf("Tracked music", "Combined intro").forEach { compos.allowVoting(c.compo(it).id, open).get() }
    }

    /** Everything public hidden, as before a party's first announcement, or shown again. */
    private suspend fun AppServices.publish(shown: Boolean) {
        val hidden = setOf("Organisers set up the hall and the network", "Pixel graphics voting closes")
        events.getAll().get().filter { it.name !in hidden }.forEach { events.setVisible(it.id, shown).get() }
        listOf("Welcome to Harbour Lights 2026", "Wi-Fi and wired network in the hall and the sleeping area", "Vote from your phone", "Code of conduct")
            .forEach { screen.showOnInfo(c.slides.getValue(it), shown).get() }
    }

    private suspend fun AppServices.resetScreen() {
        screen.stopSlideSet()
        screen.showStoredSlide(c.slides.getValue("Welcome to Harbour Lights 2026")).get()
    }

    private suspend fun AppServices.stopTimer() {
        when (countdown.currentState().phase) {
            TimerPhase.FINISHED -> countdown.dismiss().get()
            TimerPhase.IDLE -> {}
            else -> countdown.stop().get()
        }
        resetScreen()
    }

    /** The error log as the fixture left it: a screen that failed on the way leaves its error there too. */
    private suspend fun AppServices.forgetNewErrors() {
        val keep = c.errors
        errors.getErrors(1000, 0).get().filter { it.id !in keep }.forEach { row ->
            db.use { exec(queryOf("DELETE FROM error WHERE id = ?", row.id)) }.get()
        }
    }

    fun <T> runOn(block: suspend AppServices.() -> T): T = runBlocking { VisualApp.app.block() }
}
