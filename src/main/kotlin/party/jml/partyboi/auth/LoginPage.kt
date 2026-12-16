package party.jml.partyboi.auth

import party.jml.partyboi.data.Notice
import io.ktor.http.*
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
        emailServiceConfigured: Boolean,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) =
        DsPage("Log in", error = formData.hasErrors, status = status, task = true) {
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

    /**
     * The answer when the login rate limit has stopped this address: the same page, with the wait in its
     * error summary. [retryAfterSeconds] is the limiter's Retry-After header, when it gave one.
     */
    fun tooManyTries(retryAfterSeconds: Long?, emailServiceConfigured: Boolean): DsPage {
        val minutes = ((retryAfterSeconds ?: 300L) + 59) / 60
        val wait = if (minutes <= 1) "a minute" else "$minutes minutes"
        return render(
            formData = Form(UserLogin::class, UserLogin.Empty, true).with(Notice(tooManyTriesMessage(wait))),
            emailServiceConfigured = emailServiceConfigured,
            status = HttpStatusCode.TooManyRequests,
        )
    }

    fun tooManyTriesMessage(wait: String) = "Too many tries to log in from this network. Try again in $wait."

    data class UserLogin(
        @Label("User name")
        @NotEmpty
        val name: String,
        @Label("Password")
        @Presentation(FieldPresentation.secret)
        @MinLength(PASSWORD_MIN_LENGTH)
        val password: String
    ) : Validateable<UserLogin> {
        companion object {
            val Empty = UserLogin("", "")
        }
    }
}
