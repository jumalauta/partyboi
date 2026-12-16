package party.jml.partyboi.auth

import kotlinx.html.h1
import party.jml.partyboi.RecaptchaConfig
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage

object RegistrationPage {
    fun render(
        formData: Form<UserCredentials> = Form(UserCredentials::class, UserCredentials.Empty, true),
        recaptcha: RecaptchaConfig?,
    ) =
        DsPage("Register", error = formData.hasErrors, task = true) {
            h1 { +"Register" }
            dsForm(
                url = "/register",
                form = formData,
                submitLabel = "Create account",
                errorSummary = "The account wasn’t created",
                autocomplete = mapOf("name" to "username", "password" to "new-password", "password2" to "new-password", "email" to "email"),
                formId = "register",
                submitButton = recaptcha?.let { config -> { dsRecaptchaSubmitButton("register", "Create account", config) } },
            )
        }
}
