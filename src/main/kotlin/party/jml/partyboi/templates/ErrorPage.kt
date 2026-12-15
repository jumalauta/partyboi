package party.jml.partyboi.templates

import io.ktor.http.*
import io.ktor.util.logging.*
import kotlinx.html.*
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.Forbidden
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.data.Unauthorized
import party.jml.partyboi.data.UserError
import party.jml.partyboi.data.randomShortId

/**
 * Error pages on the design system (its components/README.md, "App shell": an error page). Each is the shell with
 * its navigation and a column in the middle: a heading that says what happened, what to do, and a way on. The
 * status code is the HTTP answer's, never the page's words.
 */
object ErrorPage {
    /** The page for an error a route raised. An error's own words head the page where it has any. */
    fun of(error: AppError): DsPage {
        val status = error.statusCode
        return when {
            error is NotFound -> page("Page not found", status) {
                if (error.message == DEFAULT_NOT_FOUND) {
                    h1 { +"Page not found" }
                    p { +"There’s nothing at this address. It may have been removed, or the address may have a typo." }
                } else {
                    h1 { +error.message }
                }
                frontPageLink()
            }

            error is Unauthorized && error.message == DEFAULT_UNAUTHORIZED -> page("Log in to see this page", status) {
                h1 { +"Log in to see this page" }
                p { a(href = "/login", classes = "button primary") { +"Log in" } }
            }

            error is Forbidden -> page("Not open to you", status) {
                h1 { +"This page isn’t open to you" }
                p { +"Your account doesn’t have access to it. If you need it, ask the organizers." }
                frontPageLink()
            }

            error is UserError -> page("That couldn’t be done", status) {
                h1 { +"That couldn’t be done" }
                p { +error.message }
                frontPageLink()
            }

            else -> {
                val id = randomShortId()
                KtorSimpleLogger("ErrorPage").error("Error {}: {} {}", id, error.javaClass.simpleName, error.message)
                serverError(id, status)
            }
        }
    }

    /** The page for a failure the server didn't expect. [errorId] is the error log's id for it, when it was saved. */
    fun serverError(errorId: String?, status: HttpStatusCode = HttpStatusCode.InternalServerError) =
        page("Something went wrong", status) {
            h1 { +"Something went wrong" }
            p { +"The server couldn’t finish this. Try again in a moment, and if it happens again, tell the organizers." }
            frontPageLink()
            errorId?.let { p { small { +"Error id for the organizers: $it" } } }
        }

    private fun page(title: String, status: HttpStatusCode, children: MAIN.() -> Unit) =
        DsPage(title, status = status, task = true, children = children)

    private fun MAIN.frontPageLink() {
        p { a(href = "/") { +"Go to the front page" } }
    }

    private const val DEFAULT_NOT_FOUND = "Not found"
    private const val DEFAULT_UNAUTHORIZED = "Unauthorized"
}
