package party.jml.partyboi.auth

import party.jml.partyboi.signals.Signal
import party.jml.partyboi.validation.MinLength
import arrow.core.Either
import arrow.core.getOrElse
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

    /** Saves the account. Gives the new email address when it changed and a link to confirm it went there. */
    suspend fun updateUser(userId: UUID, user: UserCredentials): AppResult<String?> = either {
        val oldUser = userRepository.getUser(userId).bind()
        userRepository.updateUser(userId, user)
            .mapLeft {
                if (it.message.contains("duplicate key value")) {
                    ValidationError("email", "An account with that email address already exists. Use another address.", user.email)
                } else it
            }
            .bind()

        // The new address is in use at once. The link only proves it is the user's.
        val linkSentTo = if (oldUser.email != user.email) {
            userRepository.setEmailVerified(userId, false)
            val updatedUser = userRepository.getUser(userId).bind()
            updatedUser.email.takeIf { sendVerificationEmail(updatedUser)?.bind() == true }
        } else null

        // A password change must not leave older sessions (e.g. on a lost or compromised device)
        // usable, so evict all of this user's sessions; they re-authenticate with the new password.
        if (user.password.isNotEmpty()) {
            app.sessions.invalidateUserSessions(userId).bind()
        }
        linkSentTo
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

    suspend fun deletionImpact(ids: List<UUID>) = userRepository.deletionImpact(ids)

    /** Deletes users with what is theirs, and tells the compos that lost entries. Their sessions end with them. */
    suspend fun deleteUsers(ids: List<UUID>): AppResult<Unit> = either {
        val compos = userRepository.deleteUsers(ids).bind()
        compos.forEach { app.signals.emit(Signal.compoContentUpdated(it, app.time)) }
    }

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

            // One message for the one action. The account can be used whether or not the address is confirmed, so
            // the message says so first, and says what the link is for: a tester otherwise wondered whether it had
            // to be opened before entering a compo. It speaks of a link only when one left: with no address, or no email
            // service, none did. Until the address is confirmed the profile says so in a note, with a way to have
            // the link sent again.
            val ready = "Welcome, ${assignedUser.name}. Your account is ready to use."
            val sent = sendVerificationEmail(assignedUser)
            when {
                sent == null || sent.getOrNull() == false ->
                    app.messages.sendMessage(assignedUser.id, MessageType.SUCCESS, ready)

                sent.isRight() -> app.messages.sendMessage(
                    assignedUser.id, MessageType.SUCCESS,
                    "$ready We sent a link to ${assignedUser.email} to confirm the address is yours." +
                            (if (confirmingGivesVote(assignedUser)) " Confirming it gives you the right to vote." else "")
                )

                else -> app.messages.sendMessage(
                    assignedUser.id, MessageType.WARNING,
                    "$ready The link to confirm ${assignedUser.email} couldn’t be sent. You can send it again from your profile."
                )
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
                "Your email address is confirmed."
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

    /**
     * Whether confirming the user's email address would give them the right to vote: under the rule for everyone who
     * confirms, or when the party's email list holds the address and counts it only once confirmed.
     */
    suspend fun confirmingGivesVote(user: User): Boolean =
        !user.votingEnabled && user.email != null &&
                when (app.settings.automaticVoteKeys.get().getOrNull()) {
                    AutomaticVoteKeys.PER_VERIFIED_EMAIL -> true
                    AutomaticVoteKeys.PER_EMAIL ->
                        app.settings.verifiedEmailsOnly.get().getOrElse { true } &&
                                app.settings.voteKeyEmailList.get().getOrElse { emptyList() }.contains(user.email)
                    else -> false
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
        presentation = FieldPresentation.secret,
        description = PASSWORD_RULE,
    )
    @MinLength(PASSWORD_MIN_LENGTH)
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