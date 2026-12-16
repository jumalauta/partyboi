package party.jml.visual

import arrow.core.getOrElse
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.compos.NewManualResult
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.queryOf
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.infoscreen.slides.ImageSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.partytemplate.ImportSelection
import party.jml.partyboi.partytemplate.parsePartyTemplate
import party.jml.partyboi.plugins.ErrorContext
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.sync.RemoteInstance
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.timer.TimerPhase
import party.jml.partyboi.voting.VoteKey
import java.nio.file.Files
import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** Who a screen is seen as. Their password is [Fixture.PASSWORD]. */
enum class Who(val userName: String?) {
    NOBODY(null),
    /** An organiser: an admin. */
    ADMIN("Hanna Virtanen"),
    /** A visitor with four entries and voting rights, who has voted. */
    ENTRANT("Pixelmancer"),
    /** A visitor who has just registered: no entries, no vote key, no email. */
    NEWCOMER("Jaakko Korhonen"),
}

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
 * The content of a party on its second evening, the same on every run: built with the app's own services (the party
 * template import makes the compos, the schedule with its triggers and the slide sets), then pinned where the database
 * stamps its own time (now() defaults), so that every page shows the same dates.
 */
object Fixture {
    const val PASSWORD = "harbour-lights"
    private const val DISQUALIFIED = "Kalakukko Still Life (with Rye Bread and Butter Knife)"

    private val app: AppServices get() = VisualApp.app

    val content: Content by lazy { runBlocking { build() } }

    private fun <T> AppResult<T>.get(): T = getOrElse { throw it.throwable ?: RuntimeException(it.message) }

    private suspend fun sql(statement: String, vararg params: Any?) =
        app.db.use { exec(queryOf(statement, *params)) }.get()

    private fun at(dayOffset: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime(2026, 7, 24 + dayOffset, hour, minute).toInstant(VisualApp.zone)

    private fun Instant.sqlTime() = java.sql.Timestamp.from(toJavaInstant())

    // -------------------------------------------------------------------------------------------------------- people

    private class Person(val name: String, val email: String? = null, val verified: Boolean = false, val voteKey: Boolean = true)

    private val people = listOf(
        Person("Hanna Virtanen", "hanna@harbourlights.example", verified = true),
        Person("Pixelmancer", "pixelmancer@example.com", verified = true),
        Person("Jaakko Korhonen", voteKey = false),
        Person("Sanna Leinonen", "sanna.leinonen@example.fi", verified = true),
        Person("Kernel Panic Kim", "kim@kernelpanic.example"),
        Person("aurora_borealis"),
        Person("Mikko Hämäläinen-Lindqvist", "mikko.hamalainen-lindqvist@example.fi", verified = true),
        Person("Tsunami", "tsunami@revolversound.example", verified = true),
        Person("Lumikki"),
        Person("Otto von Oscilloscope", "otto@example.de"),
        Person("dj_saimaa", "saimaa@example.fi", verified = true),
        Person("Riikka Nieminen", "riikka@example.fi", verified = true),
        Person("Bitmap Brothers Fan"),
        Person("Kaisa", "kaisa@salmiakki.example", verified = true),
        Person("Polar Pixel Paula", "paula@polarpixel.example"),
        Person("Teemu Salonen", "teemu.salonen@example.fi", verified = true),
        Person("Vapor", "vapor@vaportrail.example", verified = true),
        Person("chipzel_fan_1994"),
        Person("Antti-Ville Kärkkäinen", "avk@example.fi"),
        Person("Nyx", "nyx@example.org", verified = true),
        Person("Fjord", "fjord@example.no", verified = true),
        Person("Elina Mäkelä", "elina.makela@example.fi", verified = true),
        Person("the real slim shader"),
        Person("Hiekka", "hiekka@example.fi"),
        Person("Juho", voteKey = false),
        Person("MarkusTheTrackerWizard", "markus@example.com", voteKey = false),
        Person("Laura Koskinen", "laura@salmiakki.example", verified = true, voteKey = false),
        Person("Ville", voteKey = false),
        Person("Rasterbar Rauno", "rauno@example.fi", voteKey = false),
        Person("Petra S.", "petra@mokki.example", voteKey = false),
    )

    // ------------------------------------------------------------------------------------------------------- entries

    private enum class Kind { PIXELS, PHOTO, MODULE, RELEASE, VIDEO }

    private class Work(
        val compo: String, val user: String, val title: String, val author: String, val kind: Kind,
        val screenComment: String = "", val orgComment: String = "", val remote: Boolean = false, val ai: Boolean = false,
        val cover: Boolean = false, val duration: Double? = null,
    )

    // Entrants type as people do: straight quotes, double hyphens. The audit reads that as copy where a page doesn't
    // mark it as the user's (VisualTest.ALLOW).
    private val works = listOf(
        Work("Pixel graphics", "Pixelmancer", "Lighthouse Keeper’s Last Night Shift", "Pixelmancer / Polar Pixel", Kind.PIXELS,
            screenComment = "Made in 41 hours with a mouse and too much coffee."),
        Work("Pixel graphics", "Lumikki", "Seven Seagulls and a Very Suspicious Cat", "Lumikki", Kind.PIXELS),
        Work("Pixel graphics", "Kaisa", "Harbour", "Kaisa / Salmiakki Crew", Kind.PIXELS),
        Work("Pixel graphics", "Polar Pixel Paula", "Northern Lights Over the Old Fish Market", "Paula / Polar Pixel", Kind.PIXELS,
            orgComment = "Work stages are in the stages folder of the archive."),
        Work("Pixel graphics", "Nyx", "Night Ferry", "Nyx", Kind.PIXELS),
        Work("Pixel graphics", "Rasterbar Rauno", "16 Colours Ought to Be Enough for Anybody", "Rauno of Rasterbar Rangers", Kind.PIXELS,
            screenComment = "Greetings to everyone who still counts colours."),
        Work("Pixel graphics", "Hiekka", "Sandcastle", "Hiekka", Kind.PIXELS),
        Work("Pixel graphics", "Petra S.", "Kalakukko Still Life (with Rye Bread and Butter Knife)", "Petra S. / Mökki Collective", Kind.PIXELS,
            orgComment = "Disqualified: traced from a photo, see the rules."),

        Work("Tracked music", "Pixelmancer", "Sunset at Pier 4", "Pixelmancer", Kind.MODULE, cover = true, duration = 214.0),
        Work("Tracked music", "dj_saimaa", "Saimaa Seal Disco", "DJ Saimaa", Kind.MODULE, cover = true, duration = 187.5,
            screenComment = "For the seals -- they've earned it."),
        Work("Tracked music", "Tsunami", "Undertow", "Tsunami / Revolver Sound", Kind.MODULE, cover = true, duration = 239.0),
        Work("Tracked music", "Otto von Oscilloscope", "Oscillating Wildly Between Major and Minor", "Otto von Oscilloscope", Kind.MODULE, duration = 201.0),
        Work("Tracked music", "Fjord", "Fjordbeat", "Fjord", Kind.MODULE, cover = true, remote = true, duration = 176.0,
            orgComment = "Remote entry, I can’t make it to the party this year."),
        Work("Tracked music", "chipzel_fan_1994", "Waiting for the Night Bus in Kallio", "Chipfan", Kind.MODULE, duration = 228.0),
        Work("Tracked music", "MarkusTheTrackerWizard", "Teletext Dreams", "Markus", Kind.MODULE, duration = 195.0),
        Work("Tracked music", "Vapor", "Vaporwave Is Not Dead, It Is Just Resting", "Vapor / Vapor Trail", Kind.MODULE, cover = true, duration = 240.0),

        Work("Combined intro", "Kernel Panic Kim", "Stack Overflow at the Lighthouse", "Kernel Panic", Kind.RELEASE, duration = 165.0),
        Work("Combined intro", "the real slim shader", "Raymarching Through the Fog", "Slim Shader / Lumikki Labs", Kind.RELEASE, duration = 180.0,
            screenComment = "64 kilobytes, no samples, all synth."),
        Work("Combined intro", "Juho", "Four Kilobytes of Summer", "Juho / Oldskool Ninjas", Kind.RELEASE, duration = 120.0),
        Work("Combined intro", "Teemu Salonen", "Seagull Simulator 64k", "Teemu Salonen", Kind.RELEASE, duration = 150.0),
        Work("Combined intro", "Antti-Ville Kärkkäinen", "Harbour Crane Ballet", "AVK / Kernel Panic", Kind.RELEASE, remote = true, duration = 172.0),
        Work("Combined intro", "Sanna Leinonen", "Paper Boats", "Sanna & Riikka / Hiekka", Kind.RELEASE, duration = 140.0),

        Work("PC demo", "Pixelmancer", "Beyond the Breakwater", "Polar Pixel", Kind.RELEASE,
            screenComment = "Our first demo in ten years. Thank you for waiting.", orgComment = "Needs the latest graphics driver. Runs at 1920 × 1080."),
        Work("PC demo", "Vapor", "Rust Never Sleeps", "Vapor Trail", Kind.RELEASE),
        Work("PC demo", "aurora_borealis", "Magnetic North", "Aurora / Lumikki Labs", Kind.RELEASE),
        Work("PC demo", "Mikko Hämäläinen-Lindqvist", "Saunatonttu Returns: The Steam Strikes Back", "Mökki Collective", Kind.RELEASE,
            screenComment = "Löyly, löyly, löyly."),
        Work("PC demo", "Elina Mäkelä", "Glass Harbour", "Elina Mäkelä / Northern Dragons", Kind.RELEASE),
        Work("PC demo", "Bitmap Brothers Fan", "A Demo Called Demo", "BBF", Kind.RELEASE, ai = true,
            orgComment = "The music is generated, the code is ours."),
        Work("PC demo", "Laura Koskinen", "Night Shift at the Fish Factory", "Laura & Ville / Salmiakki Crew", Kind.RELEASE),

        Work("Photo", "Pixelmancer", "Blue Hour at the Ferry Terminal", "Pixelmancer", Kind.PHOTO),
        Work("Photo", "Riikka Nieminen", "Don't Trip Over the Mooring Lines", "Riikka Nieminen", Kind.PHOTO),
        Work("Photo", "Elina Mäkelä", "Reflections of a Container Crane", "Elina Mäkelä", Kind.PHOTO),
        Work("Photo", "Ville", "Last Tram to the Harbour", "Ville", Kind.PHOTO),
        Work("Photo", "Sanna Leinonen", "Fog", "Sanna Leinonen", Kind.PHOTO),
        Work("Photo", "Laura Koskinen", "Neon Kiosk, 2:14 a.m.", "Laura Koskinen", Kind.PHOTO),

        Work("Wild", "Otto von Oscilloscope", "Oscilloscope Music Live (Plus a Theremin)", "Otto von Oscilloscope", Kind.VIDEO,
            orgComment = "Live act, agreed with Hanna. Needs two XLR inputs on stage."),
        Work("Wild", "Hiekka", "Stop Motion Sandcastle", "Hiekka", Kind.VIDEO),
        Work("Wild", "Kernel Panic Kim", "Demo on a Smart Fridge", "Kernel Panic", Kind.RELEASE),
        Work("Wild", "Fjord", "The Making of Fjordbeat", "Fjord", Kind.RELEASE, remote = true),
        Work("Wild", "Teemu Salonen", "Commodore 64 Plays Mölkky", "Teemu Salonen", Kind.RELEASE),
    )

    private val fastMusic = listOf(
        NewManualResult("Sample Pack Surprise", "DJ Saimaa", "1st, jury", "Two hours well spent.", UUIDv7.Empty),
        NewManualResult("Sixteen Bars of Panic", "Tsunami", "2nd, jury", "", UUIDv7.Empty),
        NewManualResult("", "Otto von Oscilloscope", "3rd, jury", "", UUIDv7.Empty),
        NewManualResult("Pier Pressure", "Vapor", "4th", "", UUIDv7.Empty),
        NewManualResult("What Is a Bassline Anyway", "chipzel_fan_1994", "5th", "", UUIDv7.Empty),
        NewManualResult("Seagulls (Radio Edit)", "Fjord", "6th", "", UUIDv7.Empty),
    )

    // --------------------------------------------------------------------------------------------------------- build

    private suspend fun build(): Content {
        reset()

        // Settings, then the party template: compos, schedule with triggers, slide sets, rules, time zone
        app.settings.automaticVoteKeys.set(AutomaticVoteKeys.DISABLED).get()
        app.settings.voteKeyTickets.set(true).get()
        app.settings.voteKeyEmailList.set(emptyList()).get()
        app.settings.verifiedEmailsOnly.set(true).get()
        app.settings.wizardCompleted.set(true).get()
        app.settings.partyStartDate.set(VisualApp.partyStart).get()
        app.settings.partyDays.set(3).get()
        app.time.timeZone.set(VisualApp.zone).get()
        app.time.timeZoneOverrides.set(emptyMap()).get()
        val template = parsePartyTemplate(templateJson).get()
        app.partyTemplates.import(
            template,
            ImportSelection(
                payload = "", generalRules = true, partyDays = true, timeZone = true, resultsFileHeader = true,
                compos = template.compos.indices.toList(), events = template.events.indices.toList(),
                slideSets = template.slideSets.indices.toList(),
            )
        ).get()
        val compos = app.compos.getAllCompos().get().associateBy { it.name }
        val events = app.events.getAll().get()

        // People. Everyone but the newcomer and a few others gets voting rights from a ticket of the first key set.
        val users = mutableMapOf<String, User>()
        for (person in people) {
            users[person.name] = app.users.addUser(UserCredentials(person.name, PASSWORD, PASSWORD, person.email ?: ""), "192.0.2.10").get()
        }
        app.users.makeAdmin(users.getValue(Who.ADMIN.userName!!).id, true).get()
        for (person in people.filter { it.verified }) sql("UPDATE appuser SET email_verified = true, verification_code = NULL WHERE id = ?", users.getValue(person.name).id)
        val codes = ticketCodes(32)
        val keySet = "2026-07-24T15:30:00"
        codes.forEach { app.voteKeys.insertVoteKey(null, VoteKey.ticket(it), keySet).get() }
        people.filter { it.voteKey }.forEachIndexed { i, person -> app.voteKeys.registerTicket(users.getValue(person.name).id, codes[i]).get() }
        // Two voting rights granted by hand at the info desk
        listOf("Laura Koskinen", "Ville").forEach { name -> users.getValue(name).id.let { app.voteKeys.insertVoteKey(it, VoteKey.manual(it), null).get() } }
        people.forEach { users[it.name] = app.users.getById(users.getValue(it.name).id).get() }

        // Compos open for submissions while entries come in
        compos.values.forEach { compo ->
            app.compos.setVisible(compo.id, compo.name != "Shader showdown").get()
            app.compos.allowSubmit(compo.id, compo.name != "Shader showdown" && compo.name != "Fast music").get()
        }

        // Entries, each with its file; pictures and archives with a screenshot get their preview from the app itself
        val entries = mutableMapOf<String, Entry>()
        works.forEachIndexed { i, work ->
            val entry = app.entries.add(
                NewEntry(
                    compoId = compos.getValue(work.compo).id, title = work.title, author = work.author, file = file(i, work),
                    screenComment = work.screenComment, orgComment = work.orgComment, userId = users.getValue(work.user).id,
                    remote = work.remote, aiGenerated = work.ai,
                )
            ).get()
            entries[work.title] = entry
            if (work.cover) withTemp(Pictures.jpeg(Pictures.plate(1000 + i, 800, 800))) { app.previews.store(entry.id, it).get() }
            work.duration?.let { app.entries.setDuration(entry.id, it).get() }
        }
        // The entrant uploaded their demo three times; the last one also has a duplicate from the fallback instance
        val demo = entries.getValue("Beyond the Breakwater")
        app.entries.storeFile(FileUpload.fromByteArray("beyond-the-breakwater-v2.zip", Pictures.release(77, "Beyond the Breakwater")), demo.id).get()
        app.entries.storeFile(FileUpload.fromByteArray("beyond-the-breakwater-final.zip", Pictures.release(78, "Beyond the Breakwater")), demo.id).get()
        val duplicate = app.entries.add(
            NewEntry(
                compoId = compos.getValue("Wild").id, title = "Stop Motion Sandcastle", author = "Hiekka",
                file = FileUpload.fromByteArray("stop-motion-sandcastle.mp4", Pictures.bytes(39, 30_000)),
                screenComment = "", orgComment = "", userId = users.getValue("Hiekka").id,
            )
        ).get()
        sql("UPDATE entry SET origin = 'harbourlights-fallback' WHERE id = ?", duplicate.id)
        // A user who registered on the fallback instance too, renamed by the sync
        val nyx = app.users.addUser(UserCredentials("Nyx-KQF-ZRT", PASSWORD, PASSWORD, ""), "192.0.2.11").get()
        sql("UPDATE appuser SET origin = 'harbourlights-fallback' WHERE id = ?", nyx.id)
        users[nyx.name] = nyx

        // Run order as listed; one entry disqualified
        works.groupBy { it.compo }.values.forEach { list -> list.forEachIndexed { i, w -> app.entries.setRunOrder(entries.getValue(w.title).id, i).get() } }
        app.entries.setQualified(entries.getValue(DISQUALIFIED).id, false).get()

        // Votes: the compos whose voting is or was open. Each voter votes on most entries of most compos.
        // (voting opens only once submissions have closed)
        listOf("Pixel graphics", "Tracked music", "Combined intro").forEach {
            app.compos.allowSubmit(compos.getValue(it).id, false).get()
            app.compos.allowVoting(compos.getValue(it).id, true).get()
        }
        val voters = users.values.filter { it.votingEnabled }.sortedBy { it.name }
        for ((v, voter) in voters.withIndex()) {
            for (compo in listOf("Pixel graphics", "Tracked music", "Combined intro")) {
                val random = Random(v * 97 + compo.length)
                if (random.nextInt(10) < 2 && voter.name != Who.ENTRANT.userName) continue
                works.filter { it.compo == compo }.forEachIndexed { i, work ->
                    if (random.nextInt(10) < 8 && work.title != DISQUALIFIED) {
                        val points = (1 + random.nextInt(5) + (if (i % 3 == 0) 1 else 0)).coerceAtMost(5)
                        app.votes.castVote(voter, entries.getValue(work.title).id, points).get()
                    }
                }
            }
        }

        // The compos as they stand on Saturday evening
        suspend fun state(name: String, submit: Boolean, vote: Boolean, results: Boolean) {
            val id = compos.getValue(name).id
            // Submissions and voting are never open at once: close one before opening the other
            if (submit) app.compos.allowVoting(id, false).get() else app.compos.allowSubmit(id, false).get()
            if (submit) app.compos.allowSubmit(id, true).get() else app.compos.allowVoting(id, vote).get()
            app.compos.publishResults(id, results).get()
        }
        state("Pixel graphics", submit = false, vote = false, results = true)
        state("Fast music", submit = false, vote = false, results = true)
        state("Tracked music", submit = false, vote = true, results = false)
        state("Combined intro", submit = false, vote = true, results = false)
        state("PC demo", submit = true, vote = false, results = false)
        state("Photo", submit = true, vote = false, results = false)
        state("Wild", submit = true, vote = false, results = false)
        state("Shader showdown", submit = false, vote = false, results = false)
        // A late fix the organisers allowed after the deadline. By SQL: EntryRepository.allowEdit fails (an UPDATE with
        // RETURNING run as an update: "A result was returned when none was expected"), as does the admin's toggle.
        sql("UPDATE entry SET allow_edit = true WHERE id = ?", entries.getValue("Undertow").id)

        val manual = fastMusic.map { app.manualResults.add(it.copy(compoId = compos.getValue("Fast music").id)).get().id }

        // Assets, and the slides that show them
        val assets = listOf(
            "harbour-lights-poster.png" to Pictures.png(Pictures.plate(501, 1080, 1520)),
            "sponsors/byte-bakery.png" to Pictures.png(Pictures.plate(502, 1200, 600)),
            "sponsors/harbour-hardware.png" to Pictures.png(Pictures.plate(503, 1200, 600)),
            "sponsors/nordic-pixel-cooperative.png" to Pictures.png(Pictures.plate(504, 1200, 600)),
            "compo-backgrounds/pixel-graphics.jpg" to Pictures.jpeg(Pictures.scene(505, 1920, 1080)),
            "compo-backgrounds/tracked-music.jpg" to Pictures.jpeg(Pictures.scene(506, 1920, 1080)),
            "jingles/opening.mp3" to Pictures.bytes(507, 120_000),
            "_drafts/poster-draft.png" to Pictures.png(Pictures.plate(508, 540, 760)),
        )
        assets.forEach { (name, bytes) -> app.assets.write(FileUpload.fromByteArray(name, bytes)).get() }
        assets.filter { it.first.startsWith("sponsors/") }.forEach { app.screen.addSlide("sponsors", ImageSlide(it.first), makeVisible = true).get() }
        app.screen.addSlide(SlideSetRow.DEFAULT, ImageSlide("harbour-lights-poster.png"), makeVisible = true).get()
        val slides = app.screen.getAllSlides().get().associate { it.getSlide().getName() to it.id }
        listOf("Welcome to Harbour Lights 2026", "Wi-Fi and network", "Vote from your phone", "Code of conduct")
            .forEach { app.screen.showOnInfo(slides.getValue(it), true).get() }
        app.screen.setVisible(slides.getValue("Party chat"), false).get()
        app.screen.addAdHoc(TextSlide("Lost and found", "A blue backpack with a Commodore sticker was found by the sauna. Ask at the info desk.")).get()
        app.screen.stopSlideSet()
        app.screen.showStoredSlide(slides.getValue("Welcome to Harbour Lights 2026")).get()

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

        // Triggers of the events that have begun have run, one of them in vain
        events.filter { it.startTime <= VisualApp.now }.forEach { event ->
            sql("UPDATE trigger SET executed_at = ? WHERE signal = ?", event.startTime.sqlTime(), event.signal().toString())
        }
        events.find { it.name == "Pixel graphics voting closes" }?.let {
            sql("UPDATE trigger SET error = 'Voting was already closed by hand' WHERE signal = ?", it.signal().toString())
        }

        pinTimes(entries.values.toList() + duplicate)

        // Nothing waits for anyone: the messages of registration and voting rights are read
        users.values.forEach { app.messages.consumeUnreadMessages(it.id).get() }

        return Content(
            users = users,
            compos = compos,
            entries = entries,
            slides = slides,
            events = events.associate { it.name to it.id },
            errors = errors,
            tasks = tasks,
            manualResults = manual,
            unusedVoteKey = codes.last(),
        )
    }

    /** What the tests reset (PartyboiTester.setupServices), and what they leave for each other. */
    private suspend fun reset() {
        app.countdown.currentState().let { if (it.phase != TimerPhase.IDLE) app.countdown.stop().get() }
        app.votes.closeLiveVoting()
        app.screen.stopSlideSet()
        app.files.deleteAll().get()
        app.assets.deleteAll().get()
        app.triggers.deleteAll().get()
        app.events.deleteAll().get()
        app.screen.deleteAll().get()
        app.votes.deleteAll().get()
        app.voteKeys.deleteAll().get()
        app.manualResults.deleteAll().get()
        app.entries.deleteAll().get()
        app.compos.deleteAll().get()
        app.compos.generalRules.set(party.jml.partyboi.compos.GeneralRules("")).get()
        app.users.deleteAll().get()
        app.settings.resultsFileHeader.set("").get()
        app.settings.partyDays.set(3).get()
        app.sync.remoteInstance.set(null).get()
        app.email.reset()
        sql("TRUNCATE TABLE error, task, synclog, dismissed_duplicate, session, password_reset")
        forgetSyncToken()
    }

    /** No other instance may sync with this one until a screen makes a token (sync-new-token). */
    suspend fun forgetSyncToken() = sql("DELETE FROM property WHERE key = 'SyncService.apiKey'")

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

    private val templateJson: String by lazy { javaClass.getResource("/visual/party.json")!!.readText() }

    /** The template the fixture imports, as a file to upload on the import pages. */
    val templateFile: java.nio.file.Path by lazy {
        Files.createTempFile("harbour-lights", ".json").also { Files.writeString(it, templateJson); it.toFile().deleteOnExit() }
    }

    private fun file(i: Int, work: Work): FileUpload {
        val name = Pictures.slug(work.title)
        return when (work.kind) {
            Kind.PIXELS -> FileUpload.fromByteArray("$name.png", Pictures.png(Pictures.pixelArt(i)))
            Kind.PHOTO -> FileUpload.fromByteArray("$name.jpg", Pictures.jpeg(Pictures.scene(i, 1600, 1067)))
            Kind.MODULE -> FileUpload.fromByteArray("$name.xm", Pictures.bytes(i, 60_000 + i * 1000))
            Kind.RELEASE -> FileUpload.fromByteArray("$name.zip", Pictures.release(i, work.title))
            Kind.VIDEO -> FileUpload.fromByteArray("$name.mp4", Pictures.bytes(i, 90_000))
        }
    }

    private suspend fun withTemp(bytes: ByteArray, block: suspend (java.nio.file.Path) -> Unit) {
        val path = Files.createTempFile("visual", ".jpg")
        try {
            Files.write(path, bytes)
            block(path)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    /** Vote key tickets: eight letters and digits, the same on every run. */
    private fun ticketCodes(count: Int): List<String> {
        val random = Random(2026)
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return List(count) { String(CharArray(8) { alphabet[random.nextInt(alphabet.length)] }) }
    }
}
