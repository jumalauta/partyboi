package party.jml.visual

import arrow.core.getOrElse
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import party.jml.fixture.Party
import party.jml.fixture.PartyOptions
import party.jml.fixture.Pictures
import party.jml.fixture.Stage
import party.jml.fixture.Who
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.queryOf
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.plugins.ErrorContext
import party.jml.partyboi.sync.RemoteInstance
import party.jml.partyboi.system.AppResult
import java.nio.file.Files
import java.util.UUID
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** What the screens need to find in the fixture. */
class Content(
    val users: Map<String, User>,
    val compos: Map<String, Compo>,
    val entries: Map<String, Entry>,
    val slides: Map<String, UUID>,
    val events: Map<String, UUID>,
    val errors: List<UUID>,
    val tasks: List<UUID>,
    val manualResults: List<UUID>,
    val unusedVoteKey: String,
) {
    fun user(who: Who) = users.getValue(who.userName!!)
    fun compo(name: String) = compos.getValue(name)
    fun entry(title: String) = entries.getValue(title)
}

/**
 * The party (party.jml.fixture.Party) on its second evening, the same on every run, with what only the screens need: a
 * copy that came over the sync, a sync log, errors and tasks. Then pinned where the database stamps its own time
 * (now() defaults), so that every page shows the same dates.
 */
object Fixture {
    const val PASSWORD = Party.PASSWORD

    private val app: AppServices get() = VisualApp.app

    val content: Content by lazy { runBlocking { build() } }

    private fun <T> AppResult<T>.get(): T = getOrElse { throw it.throwable ?: RuntimeException(it.message) }

    private suspend fun sql(statement: String, vararg params: Any?) =
        app.db.use { exec(queryOf(statement, *params)) }.get()

    private fun at(dayOffset: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime(2026, 7, 24 + dayOffset, hour, minute).toInstant(VisualApp.zone)

    private fun Instant.sqlTime() = java.sql.Timestamp.from(toJavaInstant())

    private suspend fun build(): Content {
        val party = Party.build(app, PartyOptions(Stage.MIDPARTY, VisualApp.partyStart, zone = VisualApp.zone))
        val compos = party.compos

        // A duplicate of an entry from the fallback instance
        val duplicate = app.entries.add(
            NewEntry(
                compoId = compos.getValue("Wild").id, title = "Stop Motion Sandcastle", author = "Hiekka",
                file = FileUpload.fromByteArray("stop-motion-sandcastle.mp4", Pictures.bytes(39, 30_000)),
                screenComment = "", orgComment = "", userId = party.users.getValue("Hiekka").id,
            )
        ).get()
        sql("UPDATE entry SET origin = 'harbourlights-fallback' WHERE id = ?", duplicate.id)
        // A user who registered on the fallback instance too, renamed by the sync
        val nyx = app.users.addUser(UserCredentials("Nyx-KQF-ZRT", PASSWORD, PASSWORD, ""), "192.0.2.11").get()
        sql("UPDATE appuser SET origin = 'harbourlights-fallback' WHERE id = ?", nyx.id)
        app.messages.consumeUnreadMessages(nyx.id).get()

        // A remote instance to sync with
        app.sync.remoteInstance.set(RemoteInstance("https://fallback.harbourlights.example", "not-a-real-token")).get()

        // A sync before the party: three steps done, one failed and one still running
        listOf(
            Triple("Table compo", 2, null), Triple("Table entry", 3, null), Triple("Table appuser", 4, null),
            Triple("File beyond-the-breakwater-final.zip", 6, "Connection timed out after 30 seconds"),
        ).forEachIndexed { i, (description, minutes, error) ->
            val start = at(-1, 20, 30) + (i * 2).minutes
            sql("INSERT INTO synclog (id, description, start_time, end_time, success, error) VALUES (?, ?, ?, ?, ?, ?)",
                "sync-$i", description, start.sqlTime(), (start + minutes.minutes).sqlTime(), error == null, error)
        }
        sql("INSERT INTO synclog (id, description, start_time) VALUES (?, ?, ?)", "sync-4", "Table vote", at(-1, 20, 40).sqlTime())

        // The error log and the work queue
        val errorKeys = listOf("Hq3Zt9", "pL2mXv", "a8RkW1")
        app.errors.save(errorKeys[0], java.io.IOException("Connection reset by peer while receiving the upload"),
            Json.encodeToString(ErrorContext("POST /entries", mapOf("User-Agent" to listOf("Mozilla/5.0 (X11; Linux x86_64) Firefox/140.0")), emptyMap()))).get()
        app.errors.save(errorKeys[1], IllegalStateException("Preview generation failed for screenshot.png: Unsupported or broken image file")).get()
        app.errors.save(errorKeys[2], Error("Hupsista"),
            Json.encodeToString(ErrorContext("GET /admin/test", emptyMap(), emptyMap()))).get()
        listOf(at(0, 19, 12), at(1, 9, 41), at(1, 18, 5)).zip(errorKeys).forEach { (time, key) -> sql("UPDATE error SET time = ? WHERE key = ?", time.sqlTime(), key) }
        val errors = app.errors.getErrors(100, 0).get().map { it.id }
        val tasks = app.workQueue.repository.list().get().sortedBy { it.createdAt }.map { it.id }
        tasks.forEachIndexed { i, id ->
            val created = at(1, 12, 0) + (i * 23).minutes
            when {
                i < tasks.size - 4 -> sql("UPDATE task SET state = 'Success', created_at = ?, started_at = ?, finished_at = ?, attempts = 1 WHERE id = ?",
                    created.sqlTime(), (created + 1.minutes).sqlTime(), (created + 3.minutes).sqlTime(), id)
                i == tasks.size - 4 -> sql("UPDATE task SET state = 'Failed', created_at = ?, started_at = ?, finished_at = ?, attempts = 3 WHERE id = ?",
                    created.sqlTime(), (created + 1.minutes).sqlTime(), (created + 9.minutes).sqlTime(), id)
                else -> sql("UPDATE task SET created_at = ? WHERE id = ?", created.sqlTime(), id)
            }
        }

        // One trigger of the events that have begun ran in vain
        app.events.getAll().get().find { it.name == "Pixel graphics voting closes" }?.let {
            sql("UPDATE trigger SET error = 'Voting was already closed by hand' WHERE signal = ?", it.signal().toString())
        }

        pinTimes(party.entries.values.toList() + duplicate)

        return Content(
            users = party.users + (nyx.name to nyx),
            compos = compos,
            entries = party.entries,
            slides = party.slides,
            events = party.events,
            errors = errors,
            tasks = tasks,
            manualResults = party.manualResults,
            unusedVoteKey = party.unusedVoteKey!!,
        )
    }

    /** No other instance may sync with this one until a screen makes a token (sync-new-token). */
    suspend fun forgetSyncToken() = Party.forgetSyncToken(app)

    /** The database stamps entries and files with its own now(): set them to times during the party instead. */
    private suspend fun pinTimes(entries: List<Entry>) {
        val deadlines = mapOf(
            "Pixel graphics" to at(1, 13, 0), "Tracked music" to at(1, 15, 30), "Combined intro" to at(1, 18, 0),
            "PC demo" to at(1, 20, 20), "Photo" to at(1, 20, 30), "Wild" to at(1, 20, 35),
        )
        val composById = app.compos.getAllCompos().get().associate { it.id to it.name }
        entries.sortedBy { it.id }.forEachIndexed { i, entry ->
            val time = deadlines.getValue(composById.getValue(entry.compoId)) - ((i * 37) % 600 + 5).minutes
            sql("UPDATE entry SET timestamp = ? WHERE id = ?", time.sqlTime(), entry.id)
        }
        // Each file version a quarter of an hour after the one before, the first when its entry was submitted
        sql(
            """
            UPDATE file SET uploaded_at = v.time FROM (
                SELECT ef.file_id, e.timestamp + (row_number() OVER (PARTITION BY e.id ORDER BY f.uploaded_at, f.id) - 1) * interval '15 minutes' AS time
                FROM entry_file ef JOIN entry e ON e.id = ef.entry_id JOIN file f ON f.id = ef.file_id
            ) v WHERE file.id = v.file_id
            """.trimIndent()
        )
        sql("UPDATE file SET uploaded_at = ? WHERE id NOT IN (SELECT file_id FROM entry_file)", at(1, 12, 0).sqlTime())
        // A task keeps a copy of its file, upload time included
        sql(
            """
            UPDATE task SET task = jsonb_set(task, '{file,uploadedAt}', to_jsonb(to_char(f.uploaded_at AT TIME ZONE 'UTC', ?)))
            FROM file f WHERE task.task -> 'file' IS NOT NULL AND f.id = (task.task -> 'file' ->> 'id')::uuid
            """.trimIndent(),
            "YYYY-MM-DD\"T\"HH24:MI:SS\"Z\"", // a parameter: kotliquery would read :MI and :SS as names
        )
        // A user's own entries are listed without an order (EntryRepository.getUserEntries), so in the order of the
        // table's rows, which the updates above have shuffled: write the rows in the order they were made
        sql("CLUSTER entry USING entry_pkey")
    }

    /** The template the fixture imports, as a file to upload on the import pages. */
    val templateFile: java.nio.file.Path by lazy {
        Files.createTempFile("harbour-lights", ".json").also { Files.writeString(it, Party.templateJson); it.toFile().deleteOnExit() }
    }
}
