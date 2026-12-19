package party.jml.partyboi.templates

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.InternalServerError
import party.jml.partyboi.data.getAny
import party.jml.partyboi.messages.Message
import party.jml.partyboi.services
import party.jml.partyboi.system.AppResult

interface Renderable {
    fun getContentType(): ContentType = ContentType.Text.Html.withCharset(Charsets.UTF_8)
    fun getContent(user: User?, path: String): String
    fun statusCode(): HttpStatusCode = HttpStatusCode.OK
    fun headers(): Map<String, String> = mapOf()
}

interface Themeable {
    fun setTheme(theme: Theme)
}

interface Messaging {
    fun setMessages(messages: List<Message>)
}


private suspend fun safely(block: suspend () -> AppResult<Renderable>) =
    try {
        block()
    } catch (err: Error) {
        Either.Left(InternalServerError(err))
    }

suspend fun ApplicationCall.respondEither(
    block: suspend Raise<AppError>.() -> Renderable,
) {
    val result = safely { either { block() } }
    respondPage(result.getAny())
}

suspend fun ApplicationCall.respondAndCatchEither(
    block: suspend Raise<AppError>.() -> Renderable,
    vararg retries: suspend Raise<AppError>.(AppError) -> Renderable
) {
    var result = safely {
        either { block() }
    }
    for (retry in retries) {
        if (result.isRight()) break
        result = safely {
            either {
                retry(result.leftOrNull() ?: throw Error("Unexpected"))
            }
        }
    }
    respondPage(result.getAny())
}

suspend fun ApplicationCall.respondPage(answer: Renderable) {
    val user = userSession(null).getOrNull()
    // An error answers with its page on the design system. A redirect is an error too, and keeps its empty body.
    val renderable = if (answer is AppError && answer.statusCode.value >= 400) ErrorPage.of(answer) else answer

    if (renderable is DsPage) renderable.setDeviceTheme(request.cookies[party.jml.partyboi.users.THEME_COOKIE])

    // Until the party is set up, an admin's pages offer the setup wizard, except the wizard's own
    if (renderable is DsPage && user?.isAdmin == true && !request.path().startsWith("/wizard")) {
        renderable.setSetupPending(application.services().settings.wizardCompleted.getOrNull() != true)
    }

    // An admin's navigation lists the info screen's slide sets
    if (renderable is DsPage && user?.isAdmin == true) {
        either {
            val screen = application.services().screen
            renderable.setScreenViews(Navigation.screenViews(screen.getSlideSets().bind(), Navigation.onScreen(screen.currentState().first)))
        }
    }

    if (renderable is Themeable) {
        either {
            val theme = application.services().settings.getTheme().bind()
            renderable.setTheme(theme)
        }
    }

    // A design system region fetching itself again (DS-Refresh) shows only its own part of the page: the
    // messages waiting for the user stay for the next page they open.
    if (renderable is Messaging && request.headers["DS-Refresh"] != "true") {
        user?.id?.let { userId ->
            either {
                val messages = application.services().messages.consumeUnreadMessages(userId).bind()
                renderable.setMessages(messages)
            }
        }
    }

    renderable.headers().map { (k, v) ->
        response.headers.append(k, v)
    }

    respond(
        TextContent(
            text = renderable.getContent(user, request.path()),
            contentType = renderable.getContentType(),
            status = renderable.statusCode()
        )
    )
}
