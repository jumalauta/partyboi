package party.jml.partyboi.auth

import kotlinx.html.a
import kotlinx.html.h1
import kotlinx.html.p
import party.jml.partyboi.form.*
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.validation.MinLength
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable

/** The answer to a wrong user name or a wrong password: the same for both, so it doesn't say which was right. */
const val LOGIN_FAILED = "The user name and password don’t match an account. Check both and try again."

object LoginPage {
    fun render(
        formData: Form<UserLogin> = Form(UserLogin::class, UserLogin.Empty, true),
        emailServiceConfigured: Boolean
    ) =
        DsPage("Log in", error = formData.hasErrors) {
            h1 { +"Log in" }
            dsForm(
                url = "/login",
                form = formData,
                submitLabel = "Log in",
                errorSummary = "You weren’t logged in",
                autocomplete = mapOf("name" to "username", "password" to "current-password"),
            )
            if (emailServiceConfigured) {
                p { a(href = "/reset-password") { +"Forgot your password?" } }
            }
            p { +"No account yet? "; a(href = "/register") { +"Register" } }
        }

    data class UserLogin(
        @Label("User name")
        @NotEmpty
        val name: String,
        @Label("Password")
        @Presentation(FieldPresentation.secret)
        @MinLength(8)
        val password: String
    ) : Validateable<UserLogin> {
        companion object {
            val Empty = UserLogin("", "")
        }
    }
}
