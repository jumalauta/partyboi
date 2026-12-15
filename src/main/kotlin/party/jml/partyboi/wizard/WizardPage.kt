package party.jml.partyboi.wizard

import arrow.core.Option
import kotlinx.datetime.LocalDate
import kotlinx.html.*
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Description
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.settings.AdminSettingsPage
import party.jml.partyboi.settings.GeneralSettings
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.validation.Validateable

// The wizard's template import form: the party start date is asked here because
// the imported schedule is stored relative to it.
data class WizardImport(
    @Label("Party start date")
    @Description("The imported schedule is placed on the party’s days from this date on.")
    val partyStartDate: LocalDate,
    @Field(label = "Template file", description = "A party template exported from Partyboi")
    val file: FileUpload,
) : Validateable<WizardImport> {
    override fun validationErrors(): List<Option<ValidationError.Message>> = listOf(
        cond("file", file.name, !file.isDefined, "Choose a template file")
    )
}

/** The setup wizard: two short steps on their own, before the first party is set up. */
object WizardPage {
    fun renderImportStep(form: Form<WizardImport>) = DsPage("Welcome to Partyboi", error = form.hasErrors, task = true) {
        h1 { +"Welcome to Partyboi" }
        p { small { +"Step 1 of 2" } }
        p {
            +"A party template from an earlier party brings back its compos, general rules, settings and schedule. "
            +"Without one, skip this step and set things up by hand."
        }
        dsForm(
            url = "/wizard/import",
            form = form,
            submitLabel = "Preview the import",
            errorSummary = "The template wasn’t read",
            actions = { a(href = "/wizard/skip") { +"Skip this step" } },
        )
    }

    fun renderSettingsStep(settings: Form<GeneralSettings>, autofillTimeZone: Boolean) =
        DsPage("Welcome to Partyboi", error = settings.hasErrors, task = true) {
            h1 { +"Welcome to Partyboi" }
            p { small { +"Step 2 of 2" } }
            p {
                +"Check the party’s time zone, dates and color. What came from a template is already filled in. "
                +"You can change these later in Settings."
            }
            dsForm(
                url = "/wizard/settings",
                form = settings,
                submitLabel = "Save and finish",
                errorSummary = "The settings weren’t saved",
                options = AdminSettingsPage.options,
            )
            if (autofillTimeZone) {
                // The browser knows the time zone the admin is in: the likeliest answer, until one is stored.
                script {
                    unsafe {
                        +"""
                        (function () {
                          try {
                            var tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
                            var sel = document.querySelector('select[name="timeZone"]');
                            if (!tz || !sel) return;
                            if (Array.prototype.some.call(sel.options, function (o) { return o.value === tz; })) sel.value = tz;
                          } catch (e) {}
                        })();
                        """.trimIndent()
                    }
                }
            }
        }
}
