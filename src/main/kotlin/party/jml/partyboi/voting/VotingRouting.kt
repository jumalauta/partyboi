package party.jml.partyboi.voting

import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.userApiRouting
import party.jml.partyboi.auth.userRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.auth.votingRouting
import party.jml.partyboi.data.*
import party.jml.partyboi.form.Form
import io.ktor.http.*
import io.ktor.server.request.*
import arrow.core.raise.either
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage

fun Application.configureVotingRouting(app: AppServices) {
    votingRouting {
        get("/vote") {
            val user = call.userSession(app)
            call.respondEither {
                val entries = app.votes.getVotableEntries(user.bind().id).bind()
                UserVotingPage.render(
                    entries = entries,
                    previews = app.previews.getEntryPreviews(entries),
                    liveVote = app.votes.getLiveVoteState(),
                )
            }
        }
    }

    // A vote from the voting page: sent by the design system's autosave (DS-Autosave), which wants only how
    // it went, or posted by the Save vote button with scripts off, which wants the page back.
    userRouting {
        post("/vote/{entry}") {
            val byScript = call.request.headers["DS-Autosave"] == "true"
            val entryId = call.parameterUUID("entry")
            val result = either {
                val user = call.userSession(app).bind()
                val points = call.receiveParameters()["points"]?.toIntOrNull()
                    ?: raise(Notice("Choose the points"))
                app.votes.castVote(user, entryId.bind(), points).bind()
                VoteService.saved(points, app.entries.getById(entryId.bind()).bind().title)
            }
            val back = entryId.fold({ "/vote" }, { "/vote#entry-$it" })
            when {
                byScript -> result.fold(
                    { call.respondText(it.message, status = it.statusCode) },
                    { call.respond(HttpStatusCode.NoContent) },
                )

                else -> {
                    call.userSession(app).getOrNull()?.let { user ->
                        result.fold(
                            { app.messages.sendMessage(user.id, MessageType.ERROR, "Not saved: ${it.message}") },
                            { saved -> app.messages.sendMessage(user.id, MessageType.SUCCESS, saved) },
                        )
                    }
                    call.respondRedirect(back)
                }
            }
        }

        get("/vote/register") {
            // Someone who can vote already has nothing to register: the voting page is where they were going
            if (call.userSession(app).getOrNull()?.votingEnabled == true) {
                call.respondRedirect("/vote")
                return@get
            }
            call.respondEither {
                RegisterVoteKeyPage.render(
                    Form(VoteKeyForm::class, VoteKeyForm.Empty, initial = true),
                    call.userSession(app).bind(),
                    app.settings.getVotingRules().bind(),
                )
            }
        }

        post("/vote/register") {
            // Without printed tickets there is no vote key to enter
            if (app.settings.voteKeyTickets.get().getOrNull() == false) return@post call.respondPage(NotFound())
            call.processForm<VoteKeyForm>(
                { data ->
                    val user = call.userSession(app).bind()
                    if (user.votingEnabled) return@processForm Redirection("/vote")

                    app.voteKeys
                        .registerTicket(user.id, data.code)
                        .mapLeft {
                            when (it) {
                                is NotFound -> ValidationError(
                                    "code",
                                    VOTE_KEY_UNKNOWN,
                                    data.code
                                )

                                else -> it
                            }
                        }.bind()

                    call.sessions.set(user.copy(votingEnabled = true))

                    Redirection("/vote")
                },
                { RegisterVoteKeyPage.render(it, call.userSession(app).bind(), app.settings.getVotingRules().bind()) }
            )
        }
    }

    userApiRouting {
        put("/vote/{entry}/{points}") {
            call.apiRespond {
                val user = call.userSession(app).bind()
                val entryId = call.parameterUUID("entry").bind()
                val points = call.parameterInt("points").bind()

                app.votes.castVote(user, entryId, points).bind()
            }
        }
    }
}