package party.jml.partyboi.auth

import party.jml.partyboi.data.Notice

import arrow.core.Option
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import kotlinx.serialization.Serializable
import kotliquery.Row
import org.mindrot.jbcrypt.BCrypt
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.UUIDSerializer
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.data.nonEmptyString
import party.jml.partyboi.data.randomStringId
import party.jml.partyboi.db.*
import party.jml.partyboi.db.DbBasicMappers.asOptionalString
import party.jml.partyboi.db.DbBasicMappers.asString
import party.jml.partyboi.form.*
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.validation.*
import java.util.*

class UserRepository(app: AppServices) : Service(app) {
    private val db = app.db

    suspend fun getUsers(): AppResult<List<User>> = db.use {
        many(
            queryOf(
                """
                SELECT
                    id,
                    name,
                    password,
                    is_admin,
                    email,
                    email_verified,
                    votekey.key is not null as voting_enabled
                FROM appuser
                LEFT JOIN votekey ON votekey.user_id = appuser.id
                """,
            ).map(User.fromRow)
        )
    }

    suspend fun getUser(name: String): AppResult<User> = db.use {
        one(
            queryOf(
                """
                SELECT
                    id,
                    name,
                    password,
                    is_admin,
                    email,
                    email_verified,
                    votekey.key is not null as voting_enabled
                FROM appuser
                LEFT JOIN votekey ON votekey.user_id = appuser.id
                WHERE name = ?
                """,
                name
            ).map(User.fromRow)
        )
    }

    suspend fun findUserByEmail(email: String): AppResult<User> = db.use {
        one(
            queryOf(
                """
                SELECT
                    id,
                    name,
                    password,
                    is_admin,
                    email,
                    email_verified,
                    votekey.key is not null as voting_enabled
                FROM appuser
                LEFT JOIN votekey ON votekey.user_id = appuser.id
                WHERE email = ?
                """,
                email
            ).map(User.fromRow)
        )
    }

    suspend fun getUser(id: UUID): AppResult<User> = db.use {
        one(
            queryOf(
                """
                SELECT
                    id,
                    name,
                    password,
                    is_admin,
                    email,
                    email_verified,
                    votekey.key is not null as voting_enabled
                FROM appuser
                LEFT JOIN votekey ON votekey.user_id = appuser.id
                WHERE id = ?
                """,
                id
            ).map(User.fromRow)
        )
    }

    suspend fun createUser(user: UserCredentials) = db.use {
        one(
            queryOf(
                """
                        INSERT INTO appuser (name, password, email, origin)
                        	VALUES (?, ?, ?, ?)
                        RETURNING
                        	*, FALSE AS voting_enabled
                    """.trimIndent(),
                user.name,
                user.hashedPassword(),
                user.email.nonEmptyString(),
                app.config.instanceId
            ).map(User.fromRow)
        )
    }

    suspend fun updateUser(userId: UUID, user: UserCredentials): AppResult<Unit> = db.transaction {
        either {
            if (user.password.isNotEmpty()) {
                updateOne(
                    queryOf(
                        "UPDATE appuser SET password = ? WHERE id = ?",
                        user.hashedPassword(),
                        userId
                    )
                ).bind()
            }

            updateOne(
                queryOf(
                    "UPDATE appuser SET name = ?, email = ? WHERE id = ?",
                    user.name,
                    user.email.nonEmptyString(),
                    userId
                )
            ).bind()
        }
    }

    suspend fun changePassword(userId: UUID, hashedPassword: String) = db.use {
        updateOne(
            queryOf(
                "UPDATE appuser SET password = ? WHERE id = ?",
                hashedPassword,
                userId
            )
        )
    }

    suspend fun deleteAll() = db.use {
        exec(queryOf("DELETE FROM appuser"))
    }

    /** What deleting these users takes with them: the entries they sent and the votes they gave. */
    suspend fun deletionImpact(ids: List<UUID>): AppResult<DeletionImpact> = db.use {
        either {
            fun count(sql: String) = ids.sumOf { id -> one(queryOf(sql, id).map { it.int("n") }).bind() }
            DeletionImpact(
                entries = count("SELECT count(*) AS n FROM entry WHERE user_id = ?"),
                votes = count("SELECT count(*) AS n FROM vote WHERE user_id = ?"),
            )
        }
    }

    /**
     * Deletes users. The database deletes their entries (with their files' rows and previews), votes, vote keys,
     * messages and password resets with them. Sessions and dismissed duplicates have no foreign key, so they go here.
     * Returns the compos that lost entries.
     */
    suspend fun deleteUsers(ids: List<UUID>): AppResult<Set<UUID>> = db.transaction {
        either {
            val compos = ids.flatMap { id ->
                many(queryOf("SELECT DISTINCT compo_id FROM entry WHERE user_id = ?", id).map { it.uuid("compo_id") }).bind()
            }.toSet()
            ids.forEach { id ->
                exec(queryOf("DELETE FROM session WHERE user_id = ?", id)).bind()
                exec(queryOf("DELETE FROM dismissed_duplicate WHERE id_a = ? OR id_b = ?", id, id)).bind()
                updateOne(queryOf("DELETE FROM appuser WHERE id = ?", id)).bind()
            }
            compos
        }
    }

    suspend fun getEmailVerificationCode(userId: UUID) = db.use {
        one(
            queryOf(
                "SELECT verification_code FROM appuser WHERE id = ?",
                userId
            ).map(asOptionalString)
        )
    }

    suspend fun setEmailVerified(userId: UUID, verified: Boolean = true): AppResult<Unit> = db.use {
        exec(
            queryOf(
                """
                    UPDATE appuser
                    SET
                        verification_code = NULL,
                        email_verified = ?
                    WHERE id = ?
                """.trimIndent(),
                verified,
                userId
            )
        )
    }

    suspend fun generateVerificationCode(userId: UUID): AppResult<String> = db.use {
        val code = randomStringId(32)
        one(
            queryOf(
                """
            UPDATE appuser
            SET verification_code = ?
            WHERE id = ?
            RETURNING verification_code
        """.trimIndent(),
                code,
                userId
            ).map(asString)
        )
    }

    suspend fun makeAdmin(userId: UUID, state: Boolean) = db.use {
        updateOne(queryOf("UPDATE appuser SET is_admin = ? WHERE id = ?", state, userId))
    }

    suspend fun createAdminUser() = db.use {
        val password = app.config.adminPassword
        val admin = UserCredentials(app.config.adminUsername, password, password, "")
        exec(
            queryOf(
                "INSERT INTO appuser(name, password, is_admin, origin) VALUES (?, ?, true, ?) ON CONFLICT DO NOTHING",
                admin.name,
                admin.hashedPassword(),
                app.config.instanceId
            )
        )
    }
}

@Serializable
data class User(
    @Serializable(with = UUIDSerializer::class)
    val id: UUID,
    val name: String,
    val hashedPassword: String,
    val isAdmin: Boolean,
    val votingEnabled: Boolean,
    val email: String?,
    val emailVerified: Boolean,
) {
    fun authenticate(plainPassword: String): AppResult<User> =
        if (BCrypt.checkpw(plainPassword, hashedPassword)) {
            this.right()
        } else {
            LoginError.left()
        }

    companion object {
        val fromRow: (Row) -> User = { row ->
            User(
                id = row.uuid("id"),
                name = row.string("name"),
                hashedPassword = row.string("password"),
                isAdmin = row.boolean("is_admin"),
                votingEnabled = row.boolean("voting_enabled"),
                email = row.stringOrNull("email"),
                emailVerified = row.boolean("email_verified"),
            )
        }

        val LoginError = Notice(LOGIN_FAILED)
    }
}

/** The rule for a password someone chooses, and the words that state it at the field, kept together (P10.1). */
const val PASSWORD_MIN_LENGTH = 8
const val PASSWORD_RULE = "At least $PASSWORD_MIN_LENGTH characters."

data class UserCredentials(
    @Label("User name")
    @NotEmpty
    @MaxLength(64)
    val name: String,

    @Label("Password")
    @Presentation(FieldPresentation.secret)
    @Description(PASSWORD_RULE)
    @EmptyOrMinLength(PASSWORD_MIN_LENGTH) // empty keeps the current password on the profile; sign-up refuses it
    val password: String,

    @Label("Password again")
    @Presentation(FieldPresentation.secret)
    val password2: String, // as long as the password: it must equal it

    @Label("Email")
    @Presentation(FieldPresentation.email)
    @Description("Optional: the organizers can use your email address to contact you about your entries. Emails given to Partyboi are never used for any other purpose.")
    @EmailAddress
    val email: String,

    @Hidden
    val isUpdate: Boolean = false,

    @PropertyName("g-recaptcha-response")
    val recaptchaResponse: String? = null,
) : Validateable<UserCredentials> {
    override fun validationErrors(): List<Option<ValidationError.Message>> = listOf(
        expectEqual("password2", password2, password, "Enter the same password again"),
    )

    fun hashedPassword(): String = hashPassword(password)

    companion object {
        val Empty = UserCredentials("", "", "", "")

        fun fromUser(user: User): UserCredentials = UserCredentials(
            name = user.name,
            password = "",
            password2 = "",
            isUpdate = true,
            email = user.email ?: "",
        )

        fun hashPassword(password: String): String = BCrypt.hashpw(password, BCrypt.gensalt())

        fun emailFieldDescription(
            emailServiceConfigured: Boolean,
            automaticVoteKeys: AutomaticVoteKeys,
            verifiedEmailsOnly: Boolean,
        ): String {
            if (!emailServiceConfigured) {
                return "Optional: the organizers can use your email address to contact you about your entries. " +
                        "Emails given to Partyboi are never used for any other purpose."
            }
            val votingRights = when (automaticVoteKeys) {
                AutomaticVoteKeys.PER_EMAIL ->
                    "It also gives you voting rights: use the email address you registered to the party with" +
                            (if (verifiedEmailsOnly) ", and confirm it with the link we send you. " else ". ")
                AutomaticVoteKeys.PER_VERIFIED_EMAIL ->
                    "It also gives you voting rights once you confirm it with the link we send you. "
                else -> ""
            }
            return "Optional but recommended: with an email address you can reset a forgotten password, " +
                    "and the organizers can contact you about your entries. " +
                    votingRights +
                    "Emails given to Partyboi are never used for any other purpose."
        }
    }
}

data class DeletionImpact(val entries: Int, val votes: Int)
