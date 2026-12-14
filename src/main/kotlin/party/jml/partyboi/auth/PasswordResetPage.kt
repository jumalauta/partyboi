package party.jml.partyboi.auth

import kotlinx.html.a
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.p
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon

object PasswordResetPage {
    /** [expired]: the user came from a reset link that no longer works. */
    fun render(form: Form<PasswordResetForm>, expired: Boolean = false) =
        DsPage("Reset your password", error = form.hasErrors, task = true) {
            h1 { +"Reset your password" }
            if (expired) {
                div {
                    attributes["data-tone"] = "warning"
                    attributes["role"] = "note"
                    dsIcon("alert-triangle")
                    div { p { +"That reset link has expired or was already used. Ask for a new one." } }
                }
            }
            p { +"Enter the email address of your account, and we’ll send you a link to set a new password." }
            dsForm(
                url = "/reset-password",
                form = form,
                submitLabel = "Send reset link",
                errorSummary = "No reset link was sent",
                autocomplete = mapOf("email" to "email"),
            )
        }

    fun emailSent() = DsPage("Reset your password", task = true) {
        h1 { +"Check your email" }
        p { +"If an account has that address, a link to reset its password is on its way. It works once." }
        p { a(href = "/login") { +"Back to log in" } }
    }

    fun passwordReset(form: Form<NewPasswordForm>) = DsPage("Set a new password", error = form.hasErrors, task = true) {
        h1 { +"Set a new password" }
        dsForm(
            url = "/reset-password/change",
            form = form,
            submitLabel = "Change password",
            errorSummary = "The password wasn’t changed",
            autocomplete = mapOf("password" to "new-password", "password2" to "new-password"),
        )
    }
}
