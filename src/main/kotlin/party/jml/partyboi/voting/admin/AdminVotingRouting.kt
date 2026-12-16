package party.jml.partyboi.voting.admin

import arrow.core.raise.Raise
import io.ktor.server.application.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.data.parameterString
import party.jml.partyboi.data.processForm
import party.jml.partyboi.form.Form
import party.jml.partyboi.settings.VoteSettings
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage

fun Application.configureAdminVotingRouting(app: AppServices) {
    suspend fun Raise<AppError>.renderPage(settings: Form<VoteSettings>) = AdminVotingPage.render(
        voteKeys = app.voteKeys.getAllVoteKeys().bind(),
        users = app.users.getUsers().bind(),
        settings = settings,
        rules = app.settings.getVotingRules().bind(),
    )

    // While the party prints no tickets, their pages are not there
    suspend fun ticketsInUse(): Boolean = app.settings.voteKeyTickets.get().getOrNull() ?: true

    adminRouting {
        get("/admin/voting") {
            call.respondEither {
                renderPage(Form(VoteSettings::class, app.settings.getVoteSettings().bind(), initial = true))
            }
        }

        post("/admin/voting/settings") {
            call.processForm<VoteSettings>(
                {
                    app.settings.saveSettings(it).bind()
                    app.messages.sendMessage(call.userSession(app).bind().id, MessageType.SUCCESS, "Settings saved").bind()
                    Redirection("/admin/voting")
                },
                { settings -> renderPage(settings) }
            )
        }

        get("/admin/voting/generate") {
            if (!ticketsInUse()) return@get call.respondPage(NotFound())
            val form = Form(
                GenerateVoteKeysPage.GenerateVoteKeySettings::class,
                GenerateVoteKeysPage.GenerateVoteKeySettings.Empty,
                initial = true,
            )
            call.respondPage(GenerateVoteKeysPage.renderForm(form))
        }

        post("/admin/voting/generate") {
            if (!ticketsInUse()) return@post call.respondPage(NotFound())
            call.processForm<GenerateVoteKeysPage.GenerateVoteKeySettings>(
                {
                    val keySet = app.time.isoLocalTime()
                    app.voteKeys.createTickets(it.numberOfKeys, keySet).bind()
                    Redirection("/admin/voting/print/$keySet")
                },
                { GenerateVoteKeysPage.renderForm(it) }
            )
        }

        get("/admin/voting/print/{set}") {
            if (!ticketsInUse()) return@get call.respondPage(NotFound())
            call.respondEither {
                val keySet = call.parameterString("set").bind()
                val tickets = app.voteKeys.getVoteKeySet(keySet).bind()
                GenerateVoteKeysPage.renderTickets(tickets)
            }
        }
    }
}