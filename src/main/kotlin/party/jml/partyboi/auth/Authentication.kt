package party.jml.partyboi.auth

import arrow.core.left
import arrow.core.right
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.util.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.AppServicesImpl
import party.jml.partyboi.data.Forbidden
import party.jml.partyboi.data.RedirectInterruption
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.isTrue
import party.jml.partyboi.templates.respondPage
import kotlin.time.Duration.Companion.days

val UpdatedUser = AttributeKey<User>("UpdatedUser")

fun Application.configureAuthentication(app: AppServices) {
    install(Authentication) {
        session<User>("user") {
            validate { it }
            challenge { call.forwardToLogin() }
        }
        session<User>("userApi") {
            validate { it }
            challenge { call.respond(HttpStatusCode.Unauthorized) }
        }
        session<User>("voting") {
            validate { if (it.votingEnabled) it else null }
            challenge { call.respondRedirect("/") }
        }
        session<User>("admin") {
            validate { if (it.isAdmin) it else null }
            // Signed in without admin rights: the page says it isn't open to them. Logging in again wouldn't help.
            // (The challenge's argument is the validated principal, so always null here: read the session itself,
            // and hand it to the page, which would otherwise be drawn for a guest.)
            challenge {
                val session = call.sessions.get<User>()
                if (session != null) {
                    call.attributes.put(UpdatedUser, session)
                    call.respondPage(Forbidden())
                } else {
                    call.forwardToLogin()
                }
            }
        }
        session<User>("adminApi") {
            validate { if (it.isAdmin) it else null }
            challenge { call.respond(HttpStatusCode.Unauthorized) }
        }
        bearer("sync") {
            authenticate { tokenCredential ->
                if (app.sync.isValidToken(tokenCredential.token).isTrue()) {
                    UserIdPrincipal("sync")
                } else {
                    null
                }
            }
        }
    }

    val isDev = developmentMode
    install(Sessions) {
        val secretSignKey = app.config.secretSignKey
        cookie<User>("user_session", app.sessions) {
            cookie.path = "/"
            cookie.maxAgeInSeconds = 7.days.inWholeSeconds
            cookie.httpOnly = true
            cookie.secure = !isDev
            cookie.extensions["SameSite"] = "Lax"
            transform(SessionTransportTransformerMessageAuthentication(secretSignKey))
        }
    }
}

suspend fun ApplicationCall.forwardToLogin() {
    response.cookies.append("afterLogin", request.path())
    respondRedirect("/login")
}

suspend fun ApplicationCall.optionalUserSession(app: AppServices?): User? {
    val user = attributes.getOrNull(UpdatedUser) ?: principal<User>() ?: return null
    val refreshed = app?.users?.consumeUserSessionReloadRequest(user.id)
    if (refreshed != null) {
        attributes.put(UpdatedUser, refreshed)
        sessions.set(refreshed)
        return refreshed
    }
    return user
}

suspend fun ApplicationCall.userSession(app: AppServices?): AppResult<User> =
    optionalUserSession(app)?.right() ?: RedirectInterruption("/login").left()

fun Application.publicRouting(block: Route.() -> Unit) {
    routing {
        authenticate("user", optional = true) { block() }
    }
}

fun Application.userRouting(block: Route.() -> Unit) {
    routing {
        authenticate("user") { block() }
    }
}

fun Application.userApiRouting(block: Route.() -> Unit) {
    routing {
        authenticate("userApi") { block() }
    }
}

fun Application.votingRouting(block: Route.() -> Unit) {
    routing {
        authenticate("voting") { block() }
    }
}

fun Application.adminRouting(block: Route.() -> Unit) {
    routing {
        authenticate("admin") {
            intercept(ApplicationCallPipeline.Plugins) {
                val app = AppServicesImpl.globalInstance ?: return@intercept
                val path = call.request.path()
                if (path.startsWith("/wizard")) return@intercept
                val completed = app.settings.wizardCompleted.getOrNull() ?: false
                if (!completed) {
                    call.respondRedirect("/wizard")
                    finish()
                }
            }
            block()
        }
    }
}

fun Application.adminApiRouting(block: Route.() -> Unit) {
    routing {
        authenticate("adminApi") { block() }
    }
}

fun Application.syncRouting(block: Route.() -> Unit) {
    routing {
        authenticate("sync") { block() }
    }
}