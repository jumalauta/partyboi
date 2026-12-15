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

    userRouting {
        get("/vote/register") {
            // Someone who can vote already has nothing to register: the voting page is where they were going
            if (call.userSession(app).getOrNull()?.votingEnabled == true) {
                call.respondRedirect("/vote")
                return@get
            }
            call.respondPage(
                RegisterVoteKeyPage.render(Form(VoteKeyForm::class, VoteKeyForm.Empty, initial = true))
            )
        }

        post("/vote/register") {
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
                { RegisterVoteKeyPage.render(it) }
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