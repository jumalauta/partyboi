package party.jml.partyboi.settings

import arrow.core.raise.either
import io.ktor.server.application.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.data.processForm
import party.jml.partyboi.form.Form
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither

fun Application.configureSettingsRouting(app: AppServices) {
    suspend fun renderSettings(settingsForm: Form<GeneralSettings>? = null): AppResult<DsPage> = either {
        AdminSettingsPage.render(
            settings = settingsForm ?: Form(
                GeneralSettings::class,
                app.settings.getGeneralSettings().bind(),
                initial = true
            )
        )
    }

    adminRouting {
        get("/admin/settings") {
            call.respondEither { renderSettings().bind() }
        }

        post("/admin/settings") {
            call.processForm<GeneralSettings>(
                {
                    app.settings.saveSettings(it).bind()
                    // The wizard's last step is this same form: saving it here sets the party up too
                    app.settings.wizardCompleted.set(true).bind()
                    app.messages.sendMessage(call.userSession(app).bind().id, MessageType.SUCCESS, "Settings saved").bind()
                    Redirection("/admin/settings")
                },
                { renderSettings(it).bind() }
            )
        }
    }
}