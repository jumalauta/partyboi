package party.jml.partyboi.templates

import io.ktor.http.*
import kotlinx.html.*
import kotlinx.html.stream.createHTML
import party.jml.partyboi.BuildInfo
import party.jml.partyboi.Config
import party.jml.partyboi.auth.User
import party.jml.partyboi.messages.Message
import party.jml.partyboi.messages.MessageType

/**
 * The page layout on the design system (the designsystem/ submodule; its components/README.md, "App shell").
 * It loads only the design system and the app's own stylesheet, assets/app.css. A page moves to it from the
 * Pico layout, Page, by returning a DsPage. Nothing of the old stylesheet or script reaches it.
 *
 * [error] starts the document title with "Error: ", for a page that shows a form's errors, so a screen reader
 * says so first. [status] is the HTTP status the page is sent with. [task] is for a page of one short task, such as
 * signing in: its column sits in the middle of the window (the design system's main.task). [mainAttributes] go on the
 * page's main, such as the design system's data-ds-refresh. A page sets them here and never on main in [children]:
 * the result of the action that led to the page is written into main first, and after that main can't change.
 *
 * The theme follows the device unless this device keeps another in the design system's ds-theme cookie, which
 * the profile page's theme switch sets. respondPage passes the cookie in, so the page is sent in its theme.
 */
data class DsPage(
    val title: String,
    val error: Boolean = false,
    val status: HttpStatusCode = HttpStatusCode.OK,
    val task: Boolean = false,
    val mainAttributes: Map<String, String> = emptyMap(),
    val children: MAIN.() -> Unit,
) : Renderable, Themeable, Messaging {
    override fun statusCode(): HttpStatusCode = status

    private var theme = Theme.Default
    private var messages: List<Message> = emptyList()
    private var deviceTheme = "device"
    private var screenViews: List<NavItem> = emptyList()
    private var setupPending = false

    /** Whether to offer an admin the setup wizard: until the party is set up, every page but the wizard's does. */
    fun setSetupPending(pending: Boolean) {
        setupPending = pending
    }

    /** The info screen's views for an admin's navigation, from the slide sets there are now. */
    fun setScreenViews(views: List<NavItem>) {
        screenViews = views
    }

    /** The theme this device keeps, from the ds-theme cookie: "light", "dark", or anything else for the device's. */
    fun setDeviceTheme(value: String?) {
        deviceTheme = if (value == "light" || value == "dark") value else "device"
    }

    override fun setTheme(theme: Theme) {
        this.theme = theme
    }

    override fun setMessages(messages: List<Message>) {
        this.messages = messages
    }

    override fun getContent(user: User?, path: String): String {
        val instanceName = Config.get().instanceName
        // Read before the builder: inside title { } the name title is the tag's own attribute
        val documentTitle = "${if (error) "Error: " else ""}$title - $instanceName"
        return "<!DOCTYPE html>\n" + createHTML().html {
            lang = "en"
            // Follows the device's light or dark setting unless the user fixed one (the owner's decision of 2026-12-14)
            attributes["data-theme"] = deviceTheme
            attributes["data-density"] = "comfortable"
            head {
                meta { charset = "utf-8" }
                meta(name = "viewport", content = "width=device-width, initial-scale=1, viewport-fit=cover")
                title { +documentTitle }
                faviconLinks()
                link(rel = "stylesheet", href = BuildInfo.ds("dist/tokens.css"))
                link(rel = "stylesheet", href = BuildInfo.ds("dist/${theme.accent.stylesheet}"))
                link(rel = "stylesheet", href = BuildInfo.ds("fonts/fonts.css"))
                link(rel = "stylesheet", href = BuildInfo.ds("dist/components.css"))
                link(rel = "stylesheet", href = BuildInfo.asset("/assets/app.css"))
                script(type = "module", src = BuildInfo.ds("components/all.js")) {}
            }
            body(classes = "shell") {
                a(href = "#main") { +"Skip to content" }
                val groups = if (user?.isAdmin == true) Navigation.adminGroups(screenViews) else emptyList()
                header {
                    if (groups.isNotEmpty()) {
                        // More than five destinations: below 840 px this opens the whole navigation as a panel
                        button(type = ButtonType.button) {
                            attributes["popovertarget"] = "nav"
                            attributes["aria-label"] = "Menu"
                            dsIcon("menu-2")
                        }
                    }
                    a(href = "/") {
                        img(src = "/logo.svg", alt = "", classes = "icon large")
                        +instanceName
                    }
                    div {
                        if (user == null) {
                            a(href = "/login") {
                                if (path == "/login") attributes["aria-current"] = "page"
                                +"Log in"
                            }
                            a(href = "/register", classes = "button") {
                                if (path == "/register") attributes["aria-current"] = "page"
                                +"Register"
                            }
                        } else {
                            accountMenu(user)
                        }
                    }
                }
                navigation(user, path, groups)
                main(classes = if (task) "task" else null) {
                    id = "main"
                    tabIndex = "-1"
                    attributes.putAll(mainAttributes)
                    arrivalNote(messages)
                    if (setupPending) setupNote()
                    children()
                }
                statusRegion()
            }
        }
    }
}

/** An icon from the design system's sprite. Decorative: the words beside it carry the meaning. */
fun FlowOrPhrasingContent.dsIcon(name: String, vararg classes: String) {
    svg(classes = (listOf("icon") + classes).joinToString(" ")) {
        attributes["aria-hidden"] = "true"
        unsafe { +"""<use href="${BuildInfo.ds("dist/icons.svg")}#$name"/>""" }
    }
}

/**
 * The navigation (the design system's App shell). The party's own destinations come first, up to five. An admin
 * also has the Admin and Debug groups, each a list named by its heading, and the navigation is then a popover that
 * the header's menu button opens on a narrow window.
 */
private fun FlowContent.navigation(user: User?, path: String, groups: List<Pair<String, List<NavItem>>>) {
    val items = Navigation.publicItems + (user?.let { Navigation.userItems(it) } ?: emptyList())
    val current = Navigation.current(path, items + groups.flatMap { it.second })
    nav {
        attributes["aria-label"] = "Main"
        if (groups.isNotEmpty()) {
            id = "nav"
            attributes["popover"] = ""
        }
        navList(items, current)
        groups.forEach { (label, groupItems) ->
            val headingId = "nav-" + label.lowercase().replace(Regex("[^a-z0-9]+"), "-")
            h2 {
                id = headingId
                +label
            }
            navList(groupItems, current, labelledBy = headingId)
        }
    }
}

private fun FlowContent.navList(items: List<NavItem>, current: NavItem?, labelledBy: String? = null) {
    ul {
        labelledBy?.let { attributes["aria-labelledby"] = it }
        items.forEach { item ->
            li {
                a(href = item.url) {
                    if (item == current) attributes["aria-current"] = "page"
                    dsIcon(item.icon)
                    span { +item.label }
                    item.state?.let { +" "; small { +it } }
                }
            }
        }
    }
}

private fun FlowContent.accountMenu(user: User) {
    button(type = ButtonType.button) {
        attributes["aria-haspopup"] = "menu"
        attributes["aria-controls"] = "account-menu"
        attributes["popovertarget"] = "account-menu"
        +user.name
        +" "
        dsIcon("chevron-down")
    }
    div {
        id = "account-menu"
        role = "menu"
        attributes["aria-label"] = "Account"
        attributes["popover"] = "manual"
        a(href = "/profile") {
            role = "menuitem"
            +"Profile"
        }
        a(href = "/logout") {
            role = "menuitem"
            +"Log out"
        }
    }
}

/**
 * The result of the action that led to this page, which the server queued for the user before a redirect, such as
 * "Welcome, Sanna. Your account is ready to use.": a note at the very top of the page, before its heading (the design
 * system's Note). After a page change the eyes start at the top, and on a phone the status line at the foot was missed
 * (ux/logbook.md, I8). Several results of one action are said as one: "Your email has been verified. You have been
 * granted rights to vote." An error leads, and gives the tone. It is gone on the next page.
 */
private fun FlowContent.arrivalNote(messages: List<Message>) {
    if (messages.isEmpty()) return
    val (errors, others) = messages.partition { it.type == MessageType.ERROR }
    val said = errors + others
    val tone = said.first().type.tone
    div {
        attributes["role"] = "note"
        attributes["data-tone"] = tone
        dsIcon(TONE_ICONS.getValue(tone))
        div { p { +said.joinToString(" ") { it.text } } }
    }
}

/**
 * The offer to set the party up, on every page an admin opens until it is: a standing condition, so a note and not
 * a passing message (P11.8). The pages work without it, so it offers and doesn't stand in the way (I10).
 */
private fun FlowContent.setupNote() {
    div {
        attributes["role"] = "note"
        attributes["data-tone"] = "info"
        dsIcon(TONE_ICONS.getValue("info"))
        div {
            p {
                +"This party isn’t set up yet. "
                a(href = "/wizard") { +"Set it up" }
                +" to bring back an earlier party’s compos and schedule, or to check its dates and time zone."
            }
        }
    }
}

/**
 * The page's one live region and status line, present and empty from page load (the design system's "Status region").
 * It says what happens on the page the user is on, such as an autosave. What arrives with a page is its arrival note.
 */
private fun FlowContent.statusRegion() {
    div {
        div {
            attributes["data-ds-status"] = ""
            TONE_ICONS.forEach { (tone, icon) ->
                svg(classes = "icon") {
                    attributes["data-tone"] = tone
                    attributes["aria-hidden"] = "true"
                    unsafe { +"""<use href="${BuildInfo.ds("dist/icons.svg")}#$icon"/>""" }
                }
            }
            p { role = "status" }
            p { role = "alert" }
        }
    }
}

/** Each tone's icon, as the design system's status line and note have them. */
private val TONE_ICONS = linkedMapOf(
    "info" to "info-circle",
    "success" to "circle-check",
    "warning" to "alert-triangle",
    "danger" to "alert-circle",
)

private val MessageType.tone: String
    get() = when (this) {
        MessageType.INFO -> "info"
        MessageType.SUCCESS -> "success"
        MessageType.WARNING -> "warning"
        MessageType.ERROR -> "danger"
    }
