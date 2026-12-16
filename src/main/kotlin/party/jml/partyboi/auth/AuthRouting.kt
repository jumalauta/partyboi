package party.jml.partyboi.auth

import arrow.core.getOrElse
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sessions.*
import io.ktor.util.date.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.data.*
import party.jml.partyboi.email.EmailTemplates
import party.jml.partyboi.form.Form
import party.jml.partyboi.plugins.ErrorContext
import party.jml.partyboi.plugins.LoginRateLimit
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondAndCatchEither
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage

fun Application.configureLoginRouting(app: AppServices) {
    suspend fun emailHint(): String = UserCredentials.emailFieldDescription(
        emailServiceConfigured = app.email.isConfigured(),
        automaticVoteKeys = app.settings.automaticVoteKeys.get().getOrElse { AutomaticVoteKeys.DISABLED },
        verifiedEmailsOnly = app.settings.verifiedEmailsOnly.get().getOrElse { true },
    )

    routing {
        get("/login") {
            call.respondPage(
                LoginPage.render(emailServiceConfigured = app.email.isConfigured())
            )
        }

        rateLimit(LoginRateLimit) {
            post("/login") {
                call.sessions.clear<User>()

                call.processForm<LoginPage.UserLogin>(
                    { login ->
                        val user = app.users.getUserByName(login.name).bind()
                        val session = user.authenticate(login.password).bind()
                        call.sessions.set(session)
                        val redirect = call.request.cookies["afterLogin"]
                            ?.takeIf { it.startsWith("/") && !it.startsWith("//") }
                            ?: "/"
                        call.response.cookies.append("afterLogin", "", expires = GMTDate.START)
                        Redirection(redirect)
                    },
                    { form ->
                        LoginPage.render(
                            formData = form.mapError {
                                when (it) {
                                    is NotFound -> Notice(LOGIN_FAILED)
                                    else -> it
                                }
                            },
                            emailServiceConfigured = app.email.isConfigured(),
                        )
                    }
                )
            }
        }

        get("/register") {
            call.respondPage(
                RegistrationPage.render(
                    formData = Form(UserCredentials::class, UserCredentials.Empty, initial = true)
                        .withFieldDescription(UserCredentials::email.name, emailHint()),
                    recaptcha = app.config.recaptcha,
                )
            )
        }

        post("/register") {
            val emailHint = emailHint()
            val passwordMissing = ValidationError(UserCredentials::password.name, "Enter a password", "")
            call.processForm<UserCredentials>(
                { newUser ->
                    // The form allows an empty password, which keeps the current one on the profile. A new account
                    // needs one: an empty password made an account that could never sign in again.
                    if (newUser.password.isEmpty()) raise(passwordMissing)
                    app.jmlCaptcha.verify(newUser).bind()
                    app.recaptcha.verify("register", newUser.recaptchaResponse).bind()
                    val session = app.users.addUser(newUser, call.request.origin.remoteAddress).bind()
                    call.sessions.set(session)
                    Redirection("/")
                },
                { form ->
                    // Refused for other fields, an empty password is named with them, so all are fixed at once (P10.2)
                    val refused = if (form.data.password.isEmpty()) form.with(passwordMissing) else form
                    RegistrationPage.render(
                        refused.mapError {
                            if (it.message.contains("duplicate key value")) {
                                Notice("An account with that user name or email address already exists. Log in, or choose another user name.")
                            } else {
                                it
                            }
                        }.withFieldDescription(UserCredentials::email.name, emailHint),
                        recaptcha = app.config.recaptcha
                    )
                }
            )
        }

        get("/verify/{userId}/{verificationCode}") {
            call.respondEither {
                val userId = call.parameterUUID("userId").bind()
                val verificationCode = call.parameterString("verificationCode").bind()
                app.users.verifyEmail(userId, verificationCode)
                Redirection("/")
            }
        }

        if (app.email.isConfigured()) {
            get("/reset-password") {
                val form = Form(PasswordResetForm::class, PasswordResetForm.Empty, true)
                call.respondPage(PasswordResetPage.render(form))
            }

            post("/reset-password") {
                call.processForm<PasswordResetForm>(
                    { form ->
                        val resetCode = app.users.generatePasswordResetCode(form.email).bind()
                        app.email.sendMail(
                            EmailTemplates.passwordReset(
                                recipient = form.email,
                                resetCode = resetCode,
                                instanceName = app.config.instanceName,
                                hostName = app.config.hostName
                            )
                        ).bind()
                        Redirection("/reset-password-sent")
                    }, { form ->
                        // Always answer "sent" so the form cannot be used to probe which emails are
                        // registered, but record real failures (database, email provider) so they
                        // show up in the admin error log instead of vanishing.
                        form.error?.takeIf { it !is UserError }?.let { error ->
                            app.errors.saveSafely(
                                error = error.throwable ?: Error(error.message),
                                context = ErrorContext.of(call),
                            )
                        }
                        Redirection("/reset-password-sent")
                    }
                )
            }

            get("/reset-password-sent") {
                call.respondPage(PasswordResetPage.emailSent())
            }

            get("/reset-password/{resetCode}") {
                call.respondAndCatchEither(
                    {
                        val code = call.parameterString("resetCode").bind()
                        app.users.verifyPasswordResetCode(code).bind()
                        val form = Form(NewPasswordForm::class, NewPasswordForm.empty(code), true)
                        PasswordResetPage.passwordReset(form)
                    }, {
                        val form = Form(PasswordResetForm::class, PasswordResetForm.Empty, true)
                        PasswordResetPage.render(form = form, expired = true)
                    }
                )
            }

            post("/reset-password/change") {
                call.processForm<NewPasswordForm>(
                    {
                        val userId = app.users.resetPassword(it.code, it.password).bind()
                        if (call.sessions.get<User>() == null) {
                            val user = app.users.getById(userId).bind()
                            call.sessions.set(user)
                        }
                        Redirection("/")
                    },
                    {
                        PasswordResetPage.passwordReset(it)
                    }
                )
            }
        }

        get("/logout") {
            call.sessions.clear<User>()
            call.respondRedirect("/")
        }
    }
}

