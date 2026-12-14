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
 * signing in: its column sits in the middle of the window (the design system's main.task).
 */
data class DsPage(
    val title: String,
    val error: Boolean = false,
    val status: HttpStatusCode = HttpStatusCode.OK,
    val task: Boolean = false,
    val children: MAIN.() -> Unit,
) : Renderable, Themeable, Messaging {
    override fun statusCode(): HttpStatusCode = status

    private var theme = Theme.Default
    private var messages: List<Message> = emptyList()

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
            // Follows the device's light or dark setting (the owner's decision of 2026-12-14)
            attributes["data-theme"] = "device"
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
                header {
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
                main(classes = if (task) "task" else null) {
                    id = "main"
                    tabIndex = "-1"
                    children()
                }
                statusRegion(messages.firstOrNull())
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
 * The page's one live region and status line, present from page load (the design system's "Status region"). A
 * message the server queued for this user, such as one after a redirect, is in it from the start.
 */
private fun FlowContent.statusRegion(message: Message?) {
    div {
        div {
            attributes["data-ds-status"] = ""
            message?.let { attributes["data-tone"] = it.type.tone }
            listOf("info" to "info-circle", "success" to "circle-check", "warning" to "alert-triangle", "danger" to "alert-circle")
                .forEach { (tone, icon) ->
                    svg(classes = "icon") {
                        attributes["data-tone"] = tone
                        attributes["aria-hidden"] = "true"
                        unsafe { +"""<use href="${BuildInfo.ds("dist/icons.svg")}#$icon"/>""" }
                    }
                }
            p {
                role = "status"
                if (message != null && message.type != MessageType.ERROR) +message.text
            }
            p {
                role = "alert"
                if (message != null && message.type == MessageType.ERROR) +message.text
            }
        }
    }
}

private val MessageType.tone: String
    get() = when (this) {
        MessageType.INFO -> "info"
        MessageType.SUCCESS -> "success"
        MessageType.WARNING -> "warning"
        MessageType.ERROR -> "danger"
    }
