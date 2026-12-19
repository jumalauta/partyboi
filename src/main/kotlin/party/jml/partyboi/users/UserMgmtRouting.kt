package party.jml.partyboi.users

import arrow.core.getOrElse
import arrow.core.raise.either
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.util.date.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.*
import party.jml.partyboi.data.Notice
import party.jml.partyboi.data.parameterString
import party.jml.partyboi.data.parameterUUID
import party.jml.partyboi.data.processForm
import party.jml.partyboi.data.switchApiUuid
import party.jml.partyboi.form.Form
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondAndCatchEither
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondToForm
import party.jml.partyboi.voting.VoteKey
import java.util.*

/** The design system's cookie for the theme this device keeps (its components/README.md, "Theme switch"). */
const val THEME_COOKIE = "ds-theme"

fun Application.configureUserMgmtRouting(app: AppServices) {
    suspend fun renderUsersPage() = either {
        val users = app.users.getUsers().bind().sortedBy { it.name.lowercase() }
        UserListPage.render(users, users.associate { it.id to app.jmlCaptcha.getScore(it) })
    }

    suspend fun renderEditPage(
        session: AppResult<User>,
        id: AppResult<UUID>,
        currentForm: Form<UserCredentials>? = null,
    ) = either {
        val self = session.bind()
        val user = app.users.getById(id.bind()).bind()
        // A fresh form: nothing was sent, so nothing is refused (as on the profile)
        val form = currentForm ?: Form(
            UserCredentials::class,
            UserCredentials.fromUser(user),
            initial = true
        )
        val voteKeys = app.voteKeys.getUserVoteKeys(user.id).bind()
        UserEditPage.render(
            session = self,
            user = user,
            credentials = form.withFieldDescription(UserCredentials::password.name, "$PASSWORD_RULE Leave empty to keep the current password."),
            voteKeys = voteKeys,
            emailServiceConfigured = app.email.isConfigured(),
        )
    }

    suspend fun renderProfile(user: User, theme: String?, prevForm: Form<UserCredentials>? = null) = either {
        // A fresh form: nothing was sent, so nothing is refused. A stored value the form wouldn't take shows its
        // error when the user saves.
        val form = prevForm ?: Form(
            UserCredentials::class,
            UserCredentials.fromUser(user),
            initial = true
        )
        val emailHint = UserCredentials.emailFieldDescription(
            emailServiceConfigured = app.email.isConfigured(),
            automaticVoteKeys = app.settings.automaticVoteKeys.get().getOrElse { AutomaticVoteKeys.DISABLED },
            verifiedEmailsOnly = app.settings.verifiedEmailsOnly.get().getOrElse { true },
        )
        val voteKeys = app.voteKeys.getUserVoteKeys(user.id).bind()
        // From the database, not the session: the address may have been confirmed since the user signed in
        val current = app.users.getById(user.id).bind()
        val unconfirmed = current.email?.takeIf { !current.emailVerified && app.email.isConfigured() }

        ProfilePage.render(
            user = user,
            credentials = form
                .withFieldDescription(UserCredentials::password.name, "$PASSWORD_RULE Leave empty to keep your current password.")
                .withFieldDescription(UserCredentials::email.name, emailHint),
            voteKeys = voteKeys,
            unconfirmedEmail = unconfirmed,
            confirmingGivesVote = unconfirmed != null && app.users.confirmingGivesVote(current),
            theme = ProfilePage.THEMES.map { it.first }.firstOrNull { it == theme } ?: "device",
            rules = app.settings.getVotingRules().bind(),
        )
    }

    userRouting {
        get("/profile") {
            call.respondEither {
                val user = call.userSession(app).bind()
                renderProfile(user, call.request.cookies[THEME_COOKIE]).bind()
            }
        }

        // The theme switch's answer with scripts off. With them on, the design system's theme.js sets the same
        // cookie when a theme is picked, and nothing is posted.
        post("/profile/theme") {
            val theme = call.receiveParameters()["theme"]
            if (theme == "light" || theme == "dark") {
                call.response.cookies.append(
                    Cookie(THEME_COOKIE, theme, maxAge = 365 * 24 * 60 * 60, path = "/", extensions = mapOf("SameSite" to "Lax"))
                )
            } else {
                call.response.cookies.append(Cookie(THEME_COOKIE, "", maxAge = 0, expires = GMTDate.START, path = "/"))
            }
            call.userSession(app).onRight { user ->
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "Theme saved")
            }
            call.respondRedirect("/profile")
        }

        // The user's own way to have the link that confirms their email address sent again, from the profile's note
        post("/profile/send-verification") {
            call.respondEither {
                val user = app.users.getById(call.userSession(app).bind().id).bind()
                if (user.email != null && !user.emailVerified) {
                    if (app.users.sendVerificationEmail(user)?.getOrNull() == true) {
                        app.messages.sendMessage(user.id, MessageType.SUCCESS, "We sent a new link to ${user.email}.").bind()
                    } else {
                        app.messages.sendMessage(
                            user.id, MessageType.WARNING, "The link couldn’t be sent. Try again later, or ask the organizers."
                        ).bind()
                    }
                }
                Redirection("/profile")
            }
        }

        post("/profile") {
            call.processForm<UserCredentials>({ data ->
                val user = call.userSession(app).bind()
                app.users.updateUser(user.id, data).bind()
                app.users.requestUserSessionReload(user.id)
                // A new address is told once, by the Account section's note: that mail goes there, and to open the link
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "Profile saved.").bind()
                Redirection("/profile")
            }, { form ->
                val user = call.userSession(app).bind()
                renderProfile(user, call.request.cookies[THEME_COOKIE], form).bind()
            })
        }
    }

    adminRouting {
        get("/admin/users") {
            call.respondEither { renderUsersPage().bind() }
        }

        // The users ticked on the list. Each one who can't vote yet gets a vote key of their own.
        post("/admin/users/voting") {
            val ids = selectedUsers(call.receiveParameters())
            val result = either {
                if (ids.isEmpty()) raise(Notice("Select users first"))
                val users = ids.map { app.users.getById(it).bind() }
                val given = users.filter { !it.votingEnabled }
                given.forEach {
                    app.voteKeys.insertVoteKey(it.id, VoteKey.manual(it.id), null).bind()
                    app.users.requestUserSessionReload(it.id)
                }
                votingMessage(users, given)
            }
            call.respondToForm(app, result, "/admin/users", refused = "No voting rights given")
        }

        // The question before the ticked users are deleted. The signed-in organiser's own account is left out.
        get("/admin/users/delete") {
            call.respondEither {
                val session = call.userSession(app).bind()
                val users = selectedUsers(call.request.queryParameters).map { app.users.getById(it).bind() }
                val kept = users.find { it.id == session.id }
                val deleted = users.filter { it.id != session.id }
                if (deleted.isEmpty()) {
                    val why = if (kept != null) "You can’t delete your own account" else "Not deleted: Select users first"
                    app.messages.sendMessage(session.id, MessageType.ERROR, why).bind()
                    Redirection("/admin/users")
                } else {
                    UserListPage.renderDelete(deleted, kept, app.users.deletionImpact(deleted.map { it.id }).bind())
                }
            }
        }

        post("/admin/users/delete") {
            val ids = selectedUsers(call.receiveParameters())
            val result = either {
                val session = call.userSession(app).bind()
                val users = ids.filter { it != session.id }.map { app.users.getById(it).bind() }
                if (users.isEmpty()) raise(Notice("Select users first"))
                app.users.deleteUsers(users.map { it.id }).bind()
                if (users.size == 1) "${users.first().name} deleted" else "${users.size} users deleted"
            }
            call.respondToForm(app, result, "/admin/users", refused = "Not deleted")
        }

        get("/admin/users/{id}") {
            call.respondEither {
                renderEditPage(
                    call.userSession(app),
                    call.parameterUUID("id"),
                ).bind()
            }
        }

        post("/admin/users/{id}/send-verification") {
            call.respondAndCatchEither({
                val userId = call.parameterUUID("id").bind()
                val user = app.users.getById(userId).bind()
                // Without an email service nothing is sent, and the admin is told so rather than that it went
                val sent = app.users.sendVerificationEmail(user)?.bind() ?: false

                app.messages.sendMessage(
                    userId = call.userSession(app).bind().id,
                    type = if (sent) MessageType.SUCCESS else MessageType.ERROR,
                    text = when {
                        sent -> "A verification email went to ${user.email}"
                        !app.email.isConfigured() -> "There’s no email service, so no email was sent."
                        else -> "The user has no email address, so no email was sent."
                    }
                ).bind()
                Redirection("/admin/users/$userId")
            }, {
                val userId = call.parameterString("id")
                app.messages.sendMessage(
                    userId = call.userSession(app).bind().id,
                    type = MessageType.ERROR,
                    text = "The verification email wasn’t sent. Its error is in the error log."
                ).bind()
                Redirection("/admin/users/$userId")
            })
        }

        post("/admin/users/{id}") {
            call.processForm<UserCredentials>(
                { credentials ->
                    val userId = call.parameterUUID("id").bind()
                    app.users.updateUser(userId, credentials).bind()?.let { email ->
                        // The person whose address an organiser changed hears of the link on their next page
                        app.messages.sendMessage(userId, MessageType.INFO, "We sent a link to $email to confirm your new address.").bind()
                    }
                    app.users.requestUserSessionReload(userId)
                    app.messages.sendMessage(call.userSession(app).bind().id, MessageType.SUCCESS, "${credentials.name} saved").bind()
                    Redirection("/admin/users/$userId")
                },
                {
                    renderEditPage(
                        session = call.userSession(app),
                        id = call.parameterUUID("id"),
                        currentForm = it
                    ).bind()
                }
            )
        }
    }

    adminRouting {
        // The rights boxes on a user's page. The design system's autosave sends the form as soon as a box changes,
        // and is answered with no content or the reason it was refused. Without scripts, the Save button sends it.
        // An admin's own admin box is disabled, so it isn't sent, and their own rights are left as they are.
        post("/admin/users/{id}/rights") {
            val byScript = call.request.headers["DS-Autosave"] == "true"
            val userId = call.parameterUUID("id")
            val result = either {
                val session = call.userSession(app).bind()
                val id = userId.bind()
                val user = app.users.getById(id).bind()
                val params = call.receiveParameters()
                val voting = params["voting"] != null
                if (voting != user.votingEnabled) {
                    if (voting) app.voteKeys.insertVoteKey(id, VoteKey.manual(id), null).bind()
                    else app.voteKeys.revokeUserVoteKeys(id).bind()
                    app.users.requestUserSessionReload(id)
                }
                if (id != session.id) {
                    val admin = params["admin"] != null
                    if (admin != user.isAdmin) app.users.makeAdmin(id, admin).bind()
                }
            }
            if (byScript) {
                result.fold({ call.respondText(it.message, status = it.statusCode) }, { call.respond(HttpStatusCode.NoContent) })
            } else {
                call.userSession(app).getOrNull()?.let { session ->
                    result.fold(
                        { app.messages.sendMessage(session.id, MessageType.ERROR, "Not saved: ${it.message}") },
                        { app.messages.sendMessage(session.id, MessageType.SUCCESS, "Rights saved") },
                    )
                }
                call.respondRedirect(userId.fold({ "/admin/users" }, { "/admin/users/$it" }))
            }
        }
    }

    adminApiRouting {
        put("/admin/users/{id}/voting/{state}") {
            call.switchApiUuid { id, state ->
                (if (state) {
                    app.voteKeys.insertVoteKey(id, VoteKey.manual(id), null)
                } else {
                    app.voteKeys.revokeUserVoteKeys(id)
                }).onRight {
                    app.users.requestUserSessionReload(id)
                }
            }
        }

        put("/admin/users/{id}/admin/{state}") {
            call.switchApiUuid { id, state ->
                // makeAdmin itself reloads on grant and invalidates the user's sessions on revoke.
                app.users.makeAdmin(id, state)
            }
        }
    }
}

/** The users ticked on the list, sent as `user` once for each. */
private fun selectedUsers(params: Parameters): List<UUID> =
    params.getAll("user").orEmpty().mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }.distinct()

private fun votingMessage(users: List<User>, given: List<User>): String {
    val already = users.size - given.size
    return when {
        users.size == 1 && given.size == 1 -> "${users.first().name} can vote now."
        users.size == 1 -> "${users.first().name} could already vote."
        given.isEmpty() -> "All ${users.size} could already vote."
        already == 0 -> "${given.size} users can vote now."
        else -> "${UserListPage.count(given.size, "user", "users")} can vote now. $already could already."
    }
}
