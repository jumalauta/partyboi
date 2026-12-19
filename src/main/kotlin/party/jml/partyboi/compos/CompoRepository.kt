package party.jml.partyboi.compos

import arrow.core.flatMap
import arrow.core.left
import arrow.core.right
import kotlinx.serialization.Serializable
import kotliquery.Row
import kotliquery.TransactionalSession
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.auth.User
import party.jml.partyboi.data.*
import party.jml.partyboi.db.*
import party.jml.partyboi.db.DbBasicMappers.asBoolean
import party.jml.partyboi.entries.FileFormat
import party.jml.partyboi.form.*
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.NavItem
import party.jml.partyboi.validation.MaxLength
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable
import java.util.*

class CompoRepository(app: AppServices) : Service(app) {
    private val db = app.db

    val generalRules = property("GeneralRules", GeneralRules(""))

    suspend fun getById(id: UUID, tx: TransactionalSession? = null): AppResult<Compo> = db.use(tx) {
        one(queryOf("select * from compo where id = ?", id).map(Compo.fromRow))
    }

    suspend fun getAllCompos(): AppResult<List<Compo>> = db.use {
        many(queryOf("select * from compo order by name").map(Compo.fromRow))
    }

    suspend fun add(compo: NewCompo): AppResult<Compo> =
        create(Compo.Empty.copy(name = compo.name, rules = compo.rules))

    // Inserts a new hidden compo from the given configuration. The id is generated
    // by the database and the runtime-state fields (visible, allowSubmit, allowVote,
    // publicResults) always start false regardless of what the passed Compo carries.
    suspend fun create(compo: Compo, tx: TransactionalSession? = null): AppResult<Compo> = db.use(tx) {
        one(
            queryOf(
                """
                INSERT INTO compo (name, rules, formats, require_file, manual_results, hide_author, changeover_sec, default_slot_sec, visible)
                VALUES (?, ?, ?, ?::boolean, ?, ?, ?, ?, false)
                RETURNING *
                """,
                compo.name,
                compo.rules,
                compo.fileFormats.map { it.name }.toTypedArray(),
                compo.requireFile.toDatabaseEnum(),
                compo.manualResults,
                compo.hideAuthor,
                compo.changeoverSec,
                compo.defaultSlotSec,
            ).map(Compo.fromRow)
        )
    }

    suspend fun update(compo: Compo): AppResult<Unit> =
        db.use {
            updateOne(
                queryOf(
                    """
                UPDATE compo
                SET
                    name = ?,
                    rules = ?,
                    formats = ?,
                    require_file = ?::boolean,
                    manual_results = ?,
                    hide_author = ?,
                    changeover_sec = ?,
                    default_slot_sec = ?,
                    event_id = ?,
                    allow_submit = CASE WHEN ? THEN false ELSE allow_submit END,
                    allow_vote = CASE WHEN ? THEN false ELSE allow_vote END
                WHERE id = ?
                """,
                    compo.name,
                    compo.rules,
                    compo.fileFormats.map { it.name }.toTypedArray(),
                    compo.requireFile.toDatabaseEnum(),
                    compo.manualResults,
                    compo.hideAuthor,
                    compo.changeoverSec,
                    compo.defaultSlotSec,
                    compo.eventId,
                    compo.manualResults,
                    compo.manualResults,
                    compo.id,
                )
            )
        }.onRight {
            app.signals.emit(Signal.compoContentUpdated(compo.id, app.time))
        }


    /** Sets the event a compo is held in, if it isn't held in one yet: an import doesn't move a compo already placed. */
    suspend fun setEventIfNone(compoId: UUID, eventId: UUID, tx: TransactionalSession? = null): AppResult<Unit> =
        db.use(tx) {
            exec(queryOf("UPDATE compo SET event_id = ? WHERE id = ? AND event_id IS NULL", eventId, compoId))
        }

    suspend fun setVisible(compoId: UUID, state: Boolean): AppResult<Unit> = db.use {
        updateOne(queryOf("update compo set visible = ? where id = ?", state, compoId))
    }

    suspend fun allowSubmit(compoId: UUID, state: Boolean): AppResult<Unit> = db.use {
        updateOne(
            queryOf(
                "update compo set allow_submit = ? where id = ? and (not ? or (not allow_vote and not manual_results))",
                state,
                compoId,
                state
            )
        )
    }

    suspend fun allowVoting(compoId: UUID, state: Boolean): AppResult<Unit> = db.use {
        updateOne(
            queryOf(
                "update compo set allow_vote = ? where id = ? and (not ? or (not allow_submit and not manual_results))",
                state,
                compoId,
                state
            )
        ).onRight {
            app.signals.emit(if (state) Signal.votingOpened(compoId) else Signal.votingClosed(compoId))
        }
    }

    suspend fun publishResults(compoId: UUID, state: Boolean): AppResult<Unit> = db.use {
        updateOne(
            queryOf(
                "update compo set public_results = ? where id = ?",
                state,
                compoId,
            )
        )
    }

    suspend fun isVotingOpen(compoId: UUID): AppResult<Boolean> = db.use {
        one(queryOf("SELECT allow_vote FROM compo WHERE id = ?", compoId).map(asBoolean))
    }

    suspend fun assertCanSubmit(compoId: UUID, isAdmin: Boolean): AppResult<Unit> = db.use {
        one(
            queryOf(
                "select ? or (visible and allow_submit) from compo where id = ?",
                isAdmin,
                compoId,
            ).map { it.boolean(1) })
            .flatMap { if (it) Unit.right() else Forbidden().left() }
    }

    suspend fun deleteAll(): AppResult<Unit> =
        app.entries.deleteAll().flatMap {
            db.use { exec(queryOf("DELETE FROM compo")) }
        }
}

@Serializable
data class Compo(
    @Hidden
    @Serializable(with = UUIDSerializer::class)
    val id: UUID,
    @Label("Name")
    @NotEmpty
    @MaxLength(64)
    val name: String,
    @Label("Description / rules")
    @Large
    val rules: String,
    val visible: Boolean,
    val allowSubmit: Boolean,
    val allowVote: Boolean,
    val publicResults: Boolean,
    @Custom
    val manualResults: Boolean,
    @Custom
    val hideAuthor: Boolean,
    @Custom
    val requireFile: Boolean?,
    @Custom
    val fileFormats: List<FileFormat>,
    @Custom
    val changeoverSec: Int,
    @Custom
    val defaultSlotSec: Int,
    /** The schedule's event where the compo is held, often a block of several compos. */
    @Custom
    @Serializable(with = UUIDSerializer::class)
    val eventId: UUID? = null,
) : Validateable<Compo>, DropdownOptionSupport {
    val displayName: String get() = name.withCompoSuffix()

    fun canSubmit(user: User): Boolean = user.isAdmin || (visible && allowSubmit)

    // Organisers can send to a compo nobody else sees, so in their entry form it says so
    override fun toDropdownOption() = DropdownOption(
        value = id.toString(),
        label = if (visible) name else "$name (only organisers see it)",
        dataFields = mapOf(
            "uploadEnabled" to if (requireFile == false) null else "true",
            "accept" to acceptedFormatsString(),
        ),
    )

    fun toNavItem() = NavItem("/admin/compos/${id}", name)

    fun acceptedFormatsString() =
        fileFormats
            .flatMap { it.extensions.map { ext -> ".$ext" } + it.mimeTypes }
            .joinToString(",")

    companion object {
        val fromRow: (Row) -> Compo = { row ->
            Compo(
                id = row.uuid("id"),
                name = row.string("name"),
                rules = row.string("rules"),
                visible = row.boolean("visible"),
                allowSubmit = row.boolean("allow_submit"),
                allowVote = row.boolean("allow_vote"),
                publicResults = row.boolean("public_results"),
                manualResults = row.boolean("manual_results"),
                hideAuthor = row.boolean("hide_author"),
                fileFormats = row.arrayOrNull<String>("formats")?.map { FileFormat.valueOf(it) } ?: emptyList(),
                requireFile = row.optionalBooleanOrNull("require_file"),
                changeoverSec = row.int("changeover_sec"),
                defaultSlotSec = row.int("default_slot_sec"),
                eventId = row.uuidOrNull("event_id"),
            )
        }

        val Empty = Compo(
            id = UUIDv7.Empty,
            name = "",
            rules = "",
            visible = false,
            allowSubmit = false,
            allowVote = false,
            publicResults = false,
            manualResults = false,
            hideAuthor = false,
            fileFormats = emptyList(),
            requireFile = null,
            changeoverSec = 20,
            defaultSlotSec = 60,
        )
    }
}

data class NewCompo(
    @Label("Name")
    @NotEmpty
    @MaxLength(64)
    val name: String,

    @Field(label = "Description / rules", presentation = FieldPresentation.large)
    val rules: String,
) : Validateable<NewCompo> {
    companion object {
        val Empty = NewCompo("", "")
    }
}

@Serializable
data class GeneralRules(
    @Field(label = "General compo rules", presentation = FieldPresentation.large)
    val rules: String
) : Validateable<GeneralRules>

private val compoWordRegex = Regex("\\bcompo\\b", RegexOption.IGNORE_CASE)

fun String.withCompoSuffix(): String =
    if (compoWordRegex.containsMatchIn(this)) this else "$this compo"
