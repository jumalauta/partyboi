package party.jml.partyboi.system.admin

import io.ktor.server.application.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.data.parameterUUID
import party.jml.partyboi.templates.respondEither

fun Application.configureAdminErrorLogRouting(app: AppServices) {
    adminRouting {
        get("/admin/errors") {
            call.respondEither {
                val errors = app.errors.getErrors(100, 0).bind()
                val tz = app.time.timeZone.get().bind()
                AdminErrorLogPage.renderList(errors, tz)
            }
        }

        get("/admin/errors/{id}") {
            call.respondEither {
                val errorId = call.parameterUUID("id").bind()
                val error = app.errors.getError(errorId).bind()
                AdminErrorLogPage.renderStackTrace(error, app.time.timeZone.get().bind())
            }
        }

        get("/admin/test") {
            throw Error("Hupsista")
        }
    }
}