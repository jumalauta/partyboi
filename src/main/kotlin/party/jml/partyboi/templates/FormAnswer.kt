package party.jml.partyboi.templates

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.system.AppResult

/**
 * Answers a form that a design system script may send for the user, as autosave and reorder do. A script says so
 * with its header (DS-Autosave or DS-Reorder) and wants only how it went: no content, or the reason as text. A plain
 * post, with scripts off, wants a page: it goes [back], and the message says what happened, [refused] and the
 * reason when it didn't.
 */
suspend fun ApplicationCall.respondToForm(
    app: AppServices,
    result: AppResult<String>,
    back: String,
    refused: String = "Not saved",
) {
    val byScript = request.headers["DS-Autosave"] == "true" || request.headers["DS-Reorder"] == "true"
    if (byScript) {
        result.fold({ respondText(it.message, status = it.statusCode) }, { respond(HttpStatusCode.NoContent) })
    } else {
        userSession(app).getOrNull()?.let { user ->
            result.fold(
                { app.messages.sendMessage(user.id, MessageType.ERROR, "$refused: ${it.message}") },
                { app.messages.sendMessage(user.id, MessageType.SUCCESS, it) },
            )
        }
        respondRedirect(back)
    }
}
