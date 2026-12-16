package party.jml.partyboi.auth

import party.jml.partyboi.validation.MinLength
import arrow.core.Either
import arrow.core.Option
import arrow.core.raise.either
import kotlinx.coroutines.runBlocking
import party.jml.partyboi.AppServices
import party.jml.partyboi.Logging
import party.jml.partyboi.auth.UserCredentials.Companion.hashPassword
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.InvalidInput
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.data.throwOnError
import party.jml.partyboi.email.EmailTemplates
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.FieldPresentation
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.Presentation
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.validation.EmailAddress
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable
import party.jml.partyboi.voting.VoteKey
import java.util.*

class UserService(private val app: AppServices) : Logging() {
    private val userRepository = UserRepository(app)
    private val passwordResetRepository = PasswordResetRepository(app)
    private val userSessionReloadRequests = mutableSetOf<UUID>()

    init {
        runBlocking {
            if (!app.devMode && app.config.adminPassword == DEFAULT_ADMIN_PASSWORD) {
                log.error(
                    "Refusing to create the admin account: ADMIN_PASSWORD is unset or still the " +
                            "default. Set the ADMIN_PASSWORD environment variable and restart."
                )
            } else {
                userRepository.createAdminUser().throwOnError()
            }
        }
    }

    suspend fun getById(userId: UUID): AppResult<User> = userRepository.getUser(userId)
    suspend fun getUserByName(username: String): AppResult<User> = userRepository.getUser(username)
    suspend fun getUsers(): AppResult<List<User>> = userRepository.getUsers()

    suspend fun updateUser(userId: UUID, user: UserCredentials): AppResult<Unit> = either {
        val oldUser = userRepository.getUser(userId).bind()
        userRepository.updateUser(userId, user)
            .mapLeft {
                if (it.message.contains("duplicate key value")) {
                    ValidationError("email", "An account with that email address already exists. Use another address.", user.email)
                } else it
            }
            .bind()

        if (oldUser.email != user.email) {
            userRepository.setEmailVerified(userId, false)
            val updatedUser = userRepository.getUser(userId).bind()
            if (sendVerificationEmail(updatedUser)?.bind() == true) {
                app.messages.sendMessage(
                    userId, MessageType.INFO,
                    "To finish updating your email, verify it using the instructions sent to ${updatedUser.email}"
                )
            }
        }

        // A password change must not leave older sessions (e.g. on a lost or compromised device)
        // usable, so evict all of this user's sessions; they re-authenticate with the new password.
        if (user.password.isNotEmpty()) {
            app.sessions.invalidateUserSessions(userId).bind()
        }
    }

    suspend fun makeAdmin(userId: UUID, isAdmin: Boolean): AppResult<Unit> = either {
        userRepository.makeAdmin(userId, isAdmin).bind()
        // Revoking admin must take effect immediately and irreversibly. Trusting the stored session's
        // isAdmin flag would let a just-demoted admin keep using — and re-grant themselves — admin
        // rights until their session happened to be reloaded, so drop their sessions and force a fresh
        // login that reads the current privileges from the database.
        if (!isAdmin) {
            app.sessions.invalidateUserSessions(userId).bind()
        } else {
            requestUserSessionReload(userId)
        }
    }
    suspend fun deleteAll() = userRepository.deleteAll()

    suspend fun addUser(user: UserCredentials, ip: String): AppResult<User> =
        either {
            val createdUser = userRepository.createUser(user).bind()

            suspend fun registerVoteKey(voteKey: VoteKey) = createdUser.copy(
                votingEnabled = app.voteKeys.insertVoteKey(createdUser.id, voteKey, null).isRight()
            )

            val assignedUser = when (app.settings.automaticVoteKeys.get().bind()) {
                AutomaticVoteKeys.PER_USER -> {
                    registerVoteKey(VoteKey.user(createdUser.id))
                }

                AutomaticVoteKeys.PER_IP_ADDRESS -> {
                    registerVoteKey(VoteKey.ipAddr(ip))
                }

                AutomaticVoteKeys.PER_EMAIL, AutomaticVoteKeys.PER_VERIFIED_EMAIL -> {
                    createdUser.copy(votingEnabled = processAutomaticVoteKeyByEmail(createdUser.id).bind())
                }

                else -> createdUser
            }

            sendVerificationEmail(assignedUser)?.let { result ->
                if (result.isRight()) {
                    app.messages.sendMessage(
                        assignedUser.id, MessageType.INFO,
                        "To finish creating your account, verify your email using the instructions sent to ${assignedUser.email}"
                    )
                } else {
                    app.messages.sendMessage(
                        assignedUser.id, MessageType.WARNING,
                        "Sending verification email failed. Some features may not be enabled. Contact the organizers."
                    )
                }
            }

            assignedUser
        }

    suspend fun sendVerificationEmail(user: User): Either<AppError, Boolean>? =
        user.email?.let { email ->
            either {
                if (app.email.isConfigured()) {
                    app.email.sendMail(
                        EmailTemplates.emailVerification(
                            recipient = user,
                            verificationCode = userRepository.generateVerificationCode(user.id).bind(),
                            instanceName = app.config.instanceName,
                            hostName = app.config.hostName
                        )
                    ).bind()
                    true
                } else false
            }
        }?.onLeft { error ->
            app.errors.saveSafely(
                error = error.throwable ?: Error("Sending verification email failed due to an unexpected error"),
                context = user
            )
        }

    suspend fun verifyEmail(userId: UUID, verificationCode: String): Either<AppError, Unit> = either {
        val expectedCode = userRepository.getEmailVerificationCode(userId).onLeft {
            app.messages.sendMessage(
                userId,
                MessageType.ERROR,
                "Invalid verification."
            )
        }.bind()

        if (verificationCode == expectedCode) {
            userRepository.setEmailVerified(userId).bind()
            app.messages.sendMessage(
                userId,
                MessageType.SUCCESS,
                "Your email has been verified."
            )
            processAutomaticVoteKeyByEmail(userId).bind()
        } else {
            app.messages.sendMessage(
                userId,
                MessageType.ERROR,
                "Invalid verification."
            )
            InvalidInput("Invalid verification code")
        }
    }

    /**
     * Gives the user voting rights by their email address, if the party's rule does so: any confirmed address, or
     * one on the list (confirmed, if the list asks for it). True when the user got them.
     */
    suspend fun processAutomaticVoteKeyByEmail(userId: UUID): Either<AppError, Boolean> = either {
        val automaticVoteKeys = app.settings.automaticVoteKeys.get().bind()
        if (automaticVoteKeys.needsEmail) {
            val user = userRepository.getUser(userId).bind()

            val eligible = when (automaticVoteKeys) {
                AutomaticVoteKeys.PER_VERIFIED_EMAIL -> user.emailVerified
                else -> {
                    val emails = app.settings.voteKeyEmailList.get().bind()
                    val verifiedEmailsOnly = app.settings.verifiedEmailsOnly.get().bind()
                    emails.contains(user.email) && (user.emailVerified || !verifiedEmailsOnly)
                }
            }

            // Someone who can vote already needs no second key, and a second one by the same address would clash
            if (user.email != null && eligible && !user.votingEnabled) {
                app.voteKeys.insertVoteKey(userId, VoteKey.email(user.email), null).bind()
                requestUserSessionReload(userId)
                true
            } else false
        } else {
            false
        }
    }

    fun requestUserSessionReload(userId: UUID) {
        userSessionReloadRequests.add(userId)
    }

    suspend fun consumeUserSessionReloadRequest(userId: UUID): User? =
        if (userSessionReloadRequests.contains(userId)) {
            userSessionReloadRequests.remove(userId)
            userRepository.getUser(userId).getOrNull()
        } else {
            null
        }

    suspend fun generatePasswordResetCode(email: String): AppResult<String> = either {
        val user = userRepository.findUserByEmail(email).bind()
        passwordResetRepository.generatePasswordResetCode(user.id).bind()
    }

    suspend fun verifyPasswordResetCode(code: String): AppResult<Unit> = either {
        passwordResetRepository.getPasswordResetUserId(code).bind()
    }

    suspend fun resetPassword(code: String, newPassword: String): AppResult<UUID> = either {
        val userId = passwordResetRepository.getPasswordResetUserId(code).bind()
        val hashedPassword = hashPassword(newPassword)
        userRepository.changePassword(userId, hashedPassword).bind()
        passwordResetRepository.invalidateCode(code).bind()
        // A reset is often triggered by suspected compromise, so evict any existing sessions.
        app.sessions.invalidateUserSessions(userId).bind()
        app.messages.sendMessage(userId, MessageType.SUCCESS, "Your password has been changed.").bind()
        userId
    }

    companion object {
        private const val DEFAULT_ADMIN_PASSWORD = "password"
    }
}

data class PasswordResetForm(
    @Label("Email")
    @Presentation(FieldPresentation.email)
    @NotEmpty
    @EmailAddress
    val email: String,
) : Validateable<PasswordResetForm> {
    companion object {
        val Empty = PasswordResetForm("")
    }
}

data class NewPasswordForm(
    @Field(presentation = FieldPresentation.hidden)
    val code: String,

    @Field(
        label = "Password",
        presentation = FieldPresentation.secret
    )
    @MinLength(8) // as at registration
    val password: String,

    @Field(
        label = "Password again",
        presentation = FieldPresentation.secret
    )
    val password2: String,
) : Validateable<NewPasswordForm> {
    override fun validationErrors(): List<Option<ValidationError.Message>> = listOf(
        expectEqual("password2", password2, password, "Enter the same password again"),
    )

    companion object {
        fun empty(code: String) = NewPasswordForm(code, "", "")
    }
}