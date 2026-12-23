package party.jml.partyboi.entries

import arrow.core.Option
import arrow.core.flatMap
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import kotlinx.serialization.Serializable
import kotliquery.Row
import kotliquery.TransactionalSession
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.*
import party.jml.partyboi.db.*
import party.jml.partyboi.entries.NewEntry.Companion.MAX_AUTHOR_LENGTH
import party.jml.partyboi.entries.NewEntry.Companion.MAX_SCREEN_COMMENT_LENGTH
import party.jml.partyboi.entries.NewEntry.Companion.MAX_TITLE_LENGTH
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.FieldPresentation
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.validation.MaxLength
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable
import java.util.*

class EntryRepository(app: AppServices) : Service(app) {
    private val db = app.db

    suspend fun storeFile(file: FileUpload, entryId: UUID, tx: TransactionalSession? = null): AppResult<FileDesc> =
        either {
            val desc = app.files.store(file, tx).bind()
            associateFile(desc.id, entryId, tx).bind()
            desc
        }

    suspend fun getAllEntries(): AppResult<List<Entry>> = db.use {
        many(queryOf("select * from entry").map(Entry.fromRow))
    }

    suspend fun getAllEntriesByCompo(): AppResult<Map<UUID, List<Entry>>> =
        getAllEntries().map { it.groupBy { it.compoId } }

    suspend fun getEntriesForCompo(compoId: UUID): AppResult<List<Entry>> = db.use {
        many(queryOf("select * from entry where compo_id = ? order by run_order, id", compoId).map(Entry.fromRow))
    }

    suspend fun getById(entryId: UUID): AppResult<Entry> = db.use {
        one(queryOf("SELECT * FROM entry WHERE id = ?", entryId).map(Entry.fromRow))
    }

    suspend fun getByFileId(fileId: UUID): AppResult<Entry> = db.use {
        one(
            queryOf(
                """
            SELECT *
            FROM entry_file
            JOIN entry ON entry.id = entry_file.entry_id
            WHERE file_id = ?
        """.trimIndent(), fileId
            ).map(Entry.fromRow)
        )
    }

    suspend fun associateFile(fileId: UUID, entryId: UUID, tx: TransactionalSession? = null): AppResult<Unit> =
        db.use(tx) {
            updateOne(
                queryOf("INSERT INTO entry_file(entry_id, file_id) VALUES(?, ?)", entryId, fileId)
            )
        }

    suspend fun getById(entryId: UUID, userId: UUID): AppResult<Entry> = db.use {
        one(
            queryOf(
                """
            SELECT *
            FROM entry
            WHERE id = ?
            AND (
            	user_id = ? OR
            	(SELECT is_admin FROM appuser WHERE id = ?)
            )
        """.trimIndent(),
                entryId,
                userId,
                userId,
            ).map(Entry.fromRow)
        )
    }

    suspend fun getUserEntries(userId: UUID): AppResult<List<EntryWithLatestFile>> = db.use {
        many(
            query = queryOf(
                """
            SELECT *
            FROM entry
                LEFT JOIN LATERAL (
                    SELECT
                        id,
                        orig_filename,
                        size,
                        uploaded_at
                    FROM file
                    JOIN entry_file ON entry_file.file_id = file.id
                    WHERE entry_id = entry.id
                    ORDER BY uploaded_at DESC
                    LIMIT 1) AS file_info ON true
            WHERE user_id = ?
            ORDER BY entry.timestamp, entry.title
        """.trimIndent(), userId
            ).map(EntryWithLatestFile.fromRow)
        )
    }

    suspend fun add(newEntry: NewEntry): AppResult<Entry> = either {
        val (entry, storedFile) = db.transaction {
            either {
                val compo = app.compos.getById(newEntry.compoId, this@transaction).bind()
                if (compo.requireFile == true && !newEntry.file.isDefined) {
                    FormError("${compo.displayName} requires a file").left().bind<Unit>()
                }

                val entry = one(
                    queryOf(
                        "insert into entry(title, author, compo_id, user_id, screen_comment, org_comment, origin, remote, ai_generated) values(?, ?, ?, ?, ?, ?, ?, ?, ?) returning *",
                        newEntry.title,
                        newEntry.author,
                        newEntry.compoId,
                        newEntry.userId,
                        newEntry.screenComment.nonEmptyString(),
                        newEntry.orgComment.nonEmptyString(),
                        app.config.instanceId,
                        newEntry.remote,
                        newEntry.aiGenerated,
                    ).map(Entry.fromRow)
                ).bind()

                val storedFile = if (newEntry.file.isDefined) {
                    storeFile(newEntry.file, entry.id, this@transaction).bind()
                } else {
                    null
                }

                entry to storedFile
            }
        }.bind()

        app.signals.emit(Signal.compoContentUpdated(newEntry.compoId, app.time))

        // Generate the entry preview only after the transaction has committed: preview generation
        // runs image/audio processing and persists the preview on its own connection, so it must see
        // the committed entry/file rows — otherwise the preview INSERT hits a foreign-key violation.
        // The preview is best-effort: a failure here is logged but must not fail entry submission.
        storedFile?.let { file ->
            app.previews.scanForScreenshotSource(file)?.let { source ->
                app.previews.store(entry.id, source).onLeft {
                    log.error("Failed to generate preview for entry {}: {}", entry.id, it.message)
                }
            }
        }

        entry
    }

    suspend fun update(entry: EntryUpdate, userId: UUID): AppResult<Entry> = either {
        val previousVersion = getById(entry.id).bind()
        db.use {
            one(
                queryOf(
                    """
            update entry set
                title = ?,
                author = ?,
                compo_id = ?,
                screen_comment = ?,
                org_comment = ?,
                remote = ?,
                ai_generated = ?
            where id = ? and (
            	user_id = ? OR
            	(SELECT is_admin FROM appuser WHERE id = ?)
            )
            returning *
            """.trimIndent(),
                    entry.title,
                    entry.author,
                    entry.compoId,
                    entry.screenComment.nonEmptyString(),
                    entry.orgComment.nonEmptyString(),
                    entry.remote,
                    entry.aiGenerated,
                    entry.id,
                    userId, userId
                ).map(Entry.fromRow)
            )
        }.onRight {
            app.signals.emit(Signal.compoContentUpdated(entry.compoId, app.time))
            if (previousVersion.compoId != entry.compoId) {
                app.signals.emit(Signal.compoContentUpdated(previousVersion.compoId, app.time))
            }
        }.bind()
    }

    suspend fun delete(entryId: UUID, userId: UUID): AppResult<Unit> = either {
        val entry = getById(entryId).bind()
        db.use {
            updateOne(queryOf("delete from entry where id = ? and user_id = ?", entryId, userId))
        }.onRight {
            app.signals.emit(Signal.compoContentUpdated(entry.compoId, app.time))
        }
    }

    suspend fun delete(entryId: UUID): AppResult<Unit> = either {
        val entry = getById(entryId).bind()
        db.use {
            updateOne(queryOf("DELETE FROM entry WHERE id = ?", entryId))
        }.onRight {
            app.signals.emit(Signal.compoContentUpdated(entry.compoId, app.time))
        }
    }

    suspend fun deleteAll(): AppResult<Unit> = db.use {
        exec(queryOf("DELETE FROM entry"))
    }

    suspend fun setQualified(entryId: UUID, state: Boolean): AppResult<Unit> =
        db.use {
            one(
                queryOf(
                    "update entry set qualified = ? where id = ? returning compo_id",
                    state,
                    entryId
                ).map({ it.uuid("compo_id") })
            )
        }.map { compoId ->
            app.signals.emit(Signal.compoContentUpdated(compoId, app.time))
        }

    suspend fun allowEdit(entryId: UUID, state: Boolean): AppResult<Unit> =
        db.use {
            updateOne(
                queryOf(
                    "update entry set allow_edit = ? where id = ?",
                    state,
                    entryId
                )
            )
        }

    suspend fun assertCanSubmit(entryId: UUID, isAdmin: Boolean): AppResult<Unit> = db.use {
        one(
            queryOf(
                "select ? or allow_edit from entry where id = ?",
                isAdmin,
                entryId,
            ).map { it.boolean(1) })
            .flatMap { if (it) Unit.right() else Forbidden().left() }
    }

    suspend fun setRunOrder(entryId: UUID, order: Int): AppResult<Unit> =
        db.use {
            updateOne(queryOf("update entry set run_order = ? where id = ?", order, entryId))
        }

    suspend fun setDuration(entryId: UUID, duration: Double?): AppResult<Unit> =
        db.use {
            one(
                queryOf(
                    "update entry set duration = ? where id = ? returning compo_id",
                    duration,
                    entryId
                ).map { it.uuid("compo_id") }
            )
        }.map { compoId ->
            app.signals.emit(Signal.compoContentUpdated(compoId, app.time))
        }

    /**
     * Latest uploaded file (if any) per entry in a compo, keyed by entry id. Used by the
     * compo edit Entries table to show the EXT · SIZE chip. Entries with no file are absent.
     */
    suspend fun getLatestFilesByCompo(compoId: UUID): AppResult<Map<UUID, FileDesc>> = db.use {
        many(
            queryOf(
                """
                SELECT entry.id AS entry_id, f.*
                FROM entry
                JOIN LATERAL (
                    SELECT file.*
                    FROM file
                    JOIN entry_file ON entry_file.file_id = file.id
                    WHERE entry_file.entry_id = entry.id
                    ORDER BY file.uploaded_at DESC
                    LIMIT 1
                ) f ON true
                WHERE entry.compo_id = ?
                """.trimIndent(), compoId
            ).map { row -> row.uuid("entry_id") to FileDesc.fromRow(row) }
        )
    }.map { it.toMap() }

    suspend fun getVotableEntries(userId: UUID): AppResult<List<VotableEntry>> = db.use {
        many(
            queryOf(
                """
                SELECT
                    compo_id,
                    compo.name AS compo_name,
                    compo.hide_author AS hide_author,
                    entry.id AS entry_id,
                    run_order,
                    title,
                    author,
                    points,
                    screen_comment,
                    remote,
                    ai_generated
                FROM entry
                JOIN compo ON compo.id = entry.compo_id
                LEFT JOIN vote ON vote.entry_id = entry.id AND vote.user_id = ?
                WHERE qualified AND allow_vote
                ORDER BY compo_id, run_order
            """.trimIndent(),
                userId
            )
                .map(VotableEntry.fromRow)
        )
    }
}

interface EntryBase {
    val id: UUID
    val title: String
    val author: String
    val compoId: UUID
    val remote: Boolean
    val aiGenerated: Boolean
}

@Serializable
data class Entry(
    @Serializable(with = UUIDSerializer::class)
    override val id: UUID,
    override val title: String,
    override val author: String,
    val screenComment: String?,
    val orgComment: String?,
    @Serializable(with = UUIDSerializer::class)
    override val compoId: UUID,
    @Serializable(with = UUIDSerializer::class)
    val userId: UUID,
    val qualified: Boolean,
    val runOrder: Int,
    val timestamp: Instant,
    val allowEdit: Boolean,
    val duration: Double?,
    override val remote: Boolean = false,
    override val aiGenerated: Boolean = false,
) : EntryBase {
    companion object {
        val fromRow: (Row) -> Entry = { row ->
            Entry(
                row.uuid("id"),
                row.string("title"),
                row.string("author"),
                row.stringOrNull("screen_comment"),
                row.stringOrNull("org_comment"),
                row.uuid("compo_id"),
                row.uuid("user_id"),
                row.boolean("qualified"),
                row.int("run_order"),
                row.instant("timestamp").toKotlinInstant(),
                row.boolean("allow_edit"),
                row.doubleOrNull("duration"),
                row.boolean("remote"),
                row.boolean("ai_generated"),
            )
        }
    }
}

data class EntryWithLatestFile(
    override val id: UUID,
    override val title: String,
    override val author: String,
    val screenComment: String?,
    val orgComment: String?,
    override val compoId: UUID,
    val userId: UUID,
    val qualified: Boolean,
    val runOrder: Int,
    val timestamp: Instant,
    val originalFilename: String?,
    val uploadedAt: Instant?,
    val fileSize: Long?,
    override val remote: Boolean,
    override val aiGenerated: Boolean,
) : EntryBase {
    companion object {
        val fromRow: (Row) -> EntryWithLatestFile = { row ->
            EntryWithLatestFile(
                row.uuid("id"),
                row.string("title"),
                row.string("author"),
                row.stringOrNull("screen_comment"),
                row.stringOrNull("org_comment"),
                row.uuid("compo_id"),
                row.uuid("user_id"),
                row.boolean("qualified"),
                row.int("run_order"),
                row.instant("timestamp").toKotlinInstant(),
                row.stringOrNull("orig_filename"),
                row.instantOrNull("uploaded_at")?.toKotlinInstant(),
                row.longOrNull("size"),
                row.boolean("remote"),
                row.boolean("ai_generated"),
            )
        }
    }
}

data class NewEntry(
    @Field("Compo")
    val compoId: UUID,
    @Field("Title")
    @NotEmpty
    @MaxLength(MAX_TITLE_LENGTH)
    val title: String,
    @Field("Author")
    @NotEmpty
    @MaxLength(MAX_AUTHOR_LENGTH)
    val author: String,
    @Field("File")
    @MaxLength(128)
    val file: FileUpload,
    @MaxLength(MAX_SCREEN_COMMENT_LENGTH)
    @Field("Message to the audience", presentation = FieldPresentation.large, description = "Shown on the big screen, on the voting page and in the results. Up to ${SlideSpace.TEXT_LINES} lines on the big screen.")
    val screenComment: String,
    @Field("Message to the organizers", presentation = FieldPresentation.large)
    val orgComment: String,
    val userId: UUID,
    @Field("Remote entry")
    val remote: Boolean = false,
    @Field("AI generated content")
    val aiGenerated: Boolean = false,
) : Validateable<NewEntry> {
    override fun validationErrors(): List<Option<ValidationError.Message>> =
        listOf(problem("screenComment", screenComment, screenCommentProblem(title, author, screenComment, remote, aiGenerated)))

    companion object {
        val Empty = NewEntry(
            title = "",
            author = "",
            file = FileUpload.Empty,
            compoId = UUIDv7.Empty,
            screenComment = "",
            orgComment = "",
            userId = UUIDv7.Empty,
            remote = false,
            aiGenerated = false,
        )

        const val MAX_TITLE_LENGTH = 128
        const val MAX_AUTHOR_LENGTH = 128
        const val MAX_SCREEN_COMMENT_LENGTH = 512
    }
}

data class EntryUpdate(
    @Field(presentation = FieldPresentation.hidden)
    val id: UUID,

    @Field("Title")
    @NotEmpty
    @MaxLength(MAX_TITLE_LENGTH)
    val title: String,

    @Field("Author")
    @NotEmpty
    @MaxLength(MAX_AUTHOR_LENGTH)
    val author: String,

    @Field("New version of the file")
    val file: FileUpload,

    @Field("Compo")
    val compoId: UUID,

    @Field(presentation = FieldPresentation.hidden)
    val userId: UUID,

    @Field("Message to the audience", presentation = FieldPresentation.large, description = "Shown on the big screen, on the voting page and in the results. Up to ${SlideSpace.TEXT_LINES} lines on the big screen.")
    @MaxLength(MAX_SCREEN_COMMENT_LENGTH)
    val screenComment: String,

    @Field("Message to the organizers", presentation = FieldPresentation.large)
    val orgComment: String,

    @Field("Remote entry")
    val remote: Boolean = false,

    @Field("AI generated content")
    val aiGenerated: Boolean = false,
) : Validateable<EntryUpdate> {
    override fun validationErrors(): List<Option<ValidationError.Message>> =
        listOf(problem("screenComment", screenComment, screenCommentProblem(title, author, screenComment, remote, aiGenerated)))

    companion object {
        fun fromEntry(e: Entry) = EntryUpdate(
            id = e.id,
            title = e.title,
            author = e.author,
            file = FileUpload.Empty,
            compoId = e.compoId,
            userId = e.userId,
            screenComment = e.screenComment ?: "",
            orgComment = e.orgComment ?: "",
            remote = e.remote,
            aiGenerated = e.aiGenerated,
        )
    }
}

// A message over the character limit is refused for that alone, with one error
private fun screenCommentProblem(title: String, author: String, message: String, remote: Boolean, aiGenerated: Boolean): String? =
    if (message.length > MAX_SCREEN_COMMENT_LENGTH) null
    else SlideSpace.entryProblem(title, author, message, TextSlide.entryChips(aiGenerated = aiGenerated, remote = remote))

data class VotableEntry(
    override val compoId: UUID,
    val compoName: String,
    val hideAuthor: Boolean,
    val entryId: UUID,
    val runOrder: Int,
    override val title: String,
    override val author: String,
    val points: Int?,
    val info: String?,
    override val remote: Boolean,
    override val aiGenerated: Boolean,
) : EntryBase {
    override val id = entryId

    companion object {
        val fromRow: (Row) -> VotableEntry = { row ->
            VotableEntry(
                compoId = row.uuid("compo_id"),
                compoName = row.string("compo_name"),
                hideAuthor = row.boolean("hide_author"),
                entryId = row.uuid("entry_id"),
                runOrder = row.int("run_order"),
                title = row.string("title"),
                author = row.string("author"),
                points = row.intOrNull("points"),
                info = row.stringOrNull("screen_comment")?.nonEmptyString(),
                remote = row.boolean("remote"),
                aiGenerated = row.boolean("ai_generated"),
            )
        }

        fun apply(entry: Entry, compoName: String, hideAuthor: Boolean, points: Int?) = VotableEntry(
            compoId = entry.compoId,
            compoName = compoName,
            hideAuthor = hideAuthor,
            entryId = entry.id,
            runOrder = entry.runOrder,
            title = entry.title,
            author = entry.author,
            points = points,
            info = entry.screenComment,
            remote = entry.remote,
            aiGenerated = entry.aiGenerated,
        )
    }
}
