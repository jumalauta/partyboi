package party.jml.partyboi.frontpage

import io.ktor.server.application.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.optionalUserSession
import party.jml.partyboi.auth.publicRouting
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.schedule.CompoTimes
import party.jml.partyboi.templates.respondEither

fun Application.configureFrontPageRouting(app: AppServices) {
    publicRouting {
        get("/") {
            // Picks up a change to the user's rights for the navigation, such as voting rights from confirming
            // their email address, whose link leads here
            val user = call.optionalUserSession(app)
            call.respondEither {
                val events = app.events.getAll().bind().filter { it.visible }
                val infoScreen = app.screen
                    .getSlideSet(SlideSetRow.DEFAULT).bind()
                    .filter { it.showOnInfoPage }
                val liveVote = app.votes.getLiveVoteState()
                FrontPage.render(events, infoScreen, liveVote, app.time.now(), CompoTimes.load(app).bind(), user?.isAdmin == true)
            }
        }
    }
}