package party.jml.partyboi.settings

import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.form.DropdownOption
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.partytemplate.TemplateUpload
import party.jml.partyboi.templates.Accents
import party.jml.partyboi.templates.DsPage

object AdminSettingsPage {
    /** The choices of the settings forms that have them, shared with the setup wizard. */
    val options = mapOf(
        "colorScheme" to Accents.all.map { DropdownOption(it.name, it.label) },
        "timeZone" to TimeZone.availableZoneIds.toList().sorted().map(DropdownOption.fromString),
    )

    fun render(
        settings: Form<GeneralSettings>,
        templateUpload: Form<TemplateUpload> = Form.of(TemplateUpload.Empty),
    ) = DsPage("Settings", error = settings.hasErrors || templateUpload.hasErrors) {
        h1 { +"Settings" }
        div(classes = "split form") {
            section {
                attributes["aria-labelledby"] = "general-title"
                h2 { id = "general-title"; +"General" }
                dsForm(
                    url = "/admin/settings",
                    form = settings,
                    submitLabel = "Save",
                    errorSummary = "The settings weren’t saved",
                    options = options,
                )
            }
            aside {
                attributes["aria-labelledby"] = "template-title"
                section {
                    attributes["aria-labelledby"] = "template-title"
                    h2 { id = "template-title"; +"Party template" }
                    p {
                        +"A template keeps the compos, the general rules, the schedule and the info screen’s slides, "
                        +"so next year’s party can start from them."
                    }
                    p { a(href = "/admin/settings/export", classes = "button") { +"Export a template" } }
                    dsForm(
                        url = "/admin/settings/import",
                        form = templateUpload,
                        submitLabel = "Preview the import",
                        errorSummary = "The template wasn’t read",
                        idPrefix = "import-",
                        submitButton = { button(type = ButtonType.submit) { +"Preview the import" } },
                    )
                }
            }
        }
    }
}
