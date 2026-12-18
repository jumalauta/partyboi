package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The forms of the compo list and a compo's page, as autosave and reorder send them, and with scripts off. */
class AdminCompoFormsTest : PartyboiTester {
    private fun HttpRequestBuilder.byScript(header: String = "DS-Autosave") = headers.append(header, "true")

    @Test
    fun testPhaseOpensAndShowsTheCompo() = test {
        var app: AppServices? = null
        var compoId = UUID.randomUUID()
        var manualId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                compoId = compos.add(NewCompo("Demo", "")).bind().id
                val manual = compos.add(NewCompo("Photo", "")).bind()
                compos.update(manual.copy(manualResults = true)).bind()
                manualId = manual.id
            }
        }
        it.login("admin")
        suspend fun compo(id: UUID) = app!!.compos.getById(id).fold({ throw AssertionError(it.message) }, { it })

        // Opening voting shows the compo, though its box was unticked
        it.client.submitForm("/admin/compos/$compoId/state", parameters { append("phase", "voting") }) { byScript() }.apply {
            assertEquals(HttpStatusCode.NoContent, status, bodyAsText())
        }
        compo(compoId).let { assertTrue(it.allowVote && it.visible && !it.allowSubmit && !it.publicResults) }

        // Taking entries closes voting
        it.client.submitForm("/admin/compos/$compoId/state", parameters { append("phase", "entries"); append("shown", "true") }) { byScript() }
        compo(compoId).let { assertTrue(it.allowSubmit && !it.allowVote && it.visible) }

        // Closing it hides it when the box is unticked
        it.client.submitForm("/admin/compos/$compoId/state", parameters { append("phase", "closed") }) { byScript() }
        compo(compoId).let { assertTrue(!it.allowSubmit && !it.allowVote && !it.publicResults && !it.visible) }

        // With scripts off: back to the page the form was on, with what happened as a message
        it.client.submitForm("/admin/compos/$compoId/state", parameters { append("phase", "results"); append("from", "page") }).apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/compos/$compoId", headers[HttpHeaders.Location])
        }
        assertTrue(compo(compoId).publicResults)

        // A compo with results entered by hand has no voting
        it.client.submitForm("/admin/compos/$manualId/state", parameters { append("phase", "voting") }) { byScript() }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertEquals("A compo with results entered by hand has no entries or voting", bodyAsText())
        }
        assertFalse(compo(manualId).allowVote)
    }

    // A compo only organisers see stays possible, for a surprise, and says so wherever an organiser meets it: in the
    // list's "Seen by", in a note on its page with the way to show it, and in the organiser's entry form.
    @Test
    fun testACompoOnlyOrganisersSeeSaysSo() = test {
        var app: AppServices? = null
        var compoId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                compoId = compos.add(NewCompo("4k intro", "")).bind().id
            }
        }
        it.login("admin")
        suspend fun compo() = app!!.compos.getById(compoId).fold({ throw AssertionError(it.message) }, { it })

        it.get("/admin/compos") {
            findFirst("#state-$compoId-shown option[selected]") { assertEquals("Only organisers", text) }
        }
        it.get("/admin/compos/$compoId") {
            findFirst("main > [role=note] p") { assertEquals("Only organisers see 4k intro. Nobody else can see it or send entries to it.", text) }
            findFirst("main > [role=note] form button") { assertEquals("Show it to everyone", text) }
        }
        it.get("/entries/submit") {
            findFirst("label:has(input[name=compoId][value='$compoId'])") { assertEquals("4k intro (only organisers see it)", text) }
        }

        // The note's button shows it and keeps its phase
        val phase = compo().allowSubmit
        it.client.submitForm("/admin/compos/$compoId/state", parameters {
            append("from", "page"); append("phase", "entries"); append("shown", "true")
        }).apply { assertEquals(HttpStatusCode.Found, status) }
        compo().let { assertTrue(it.visible); assertEquals(phase, it.allowSubmit) }
        it.get("/admin/compos/$compoId") {
            assertTrue(findAll("main > [role=note] p").none { it.text.startsWith("Only organisers see") })
        }
        it.get("/entries/submit") {
            findFirst("label:has(input[name=compoId][value='$compoId'])") { assertEquals("4k intro", text) }
        }

        // And "Only organisers" in the list hides it again, for a surprise
        it.client.submitForm("/admin/compos/$compoId/state", parameters { append("phase", "entries"); append("shown", "false") }) { byScript() }
        compo().let { assertFalse(it.visible); assertTrue(it.allowSubmit) }
    }

    @Test
    fun testEntryRowSavesItsLengthAndState() = test {
        var app: AppServices? = null
        var entryId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                val user = addTestUser(this@setupServices, "submitter").bind()
                val compo = compos.add(NewCompo("Demo", "")).bind()
                entryId = entries.add(entry("Neon Cathedral", compo.id, user.id)).bind().id
            }
        }
        it.login("admin")
        suspend fun entry() = app!!.entries.getById(entryId).fold({ throw AssertionError(it.message) }, { it })

        it.client.submitForm(
            "/admin/compos/entries/$entryId/state",
            parameters { append("duration", "3:05"); append("qualified", "true") },
        ) { byScript() }.apply { assertEquals(HttpStatusCode.NoContent, status, bodyAsText()) }
        entry().let {
            assertEquals(185.0, it.duration)
            assertTrue(it.qualified)
            assertFalse(it.allowEdit)
        }

        // A length that isn't minutes and seconds is refused, and nothing else in the row changes
        it.client.submitForm(
            "/admin/compos/entries/$entryId/state",
            parameters { append("duration", "3:75"); append("allowEdit", "true") },
        ) { byScript() }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertEquals("Write the length as minutes and seconds, such as 3:05", bodyAsText())
        }
        entry().let {
            assertEquals(185.0, it.duration)
            assertTrue(it.qualified)
            assertFalse(it.allowEdit)
        }

        // The entrant may edit it after the deadline, and then no longer
        it.client.submitForm(
            "/admin/compos/entries/$entryId/state",
            parameters { append("duration", "3:05"); append("qualified", "true"); append("allowEdit", "true") },
        ) { byScript() }.apply { assertEquals(HttpStatusCode.NoContent, status, bodyAsText()) }
        assertTrue(entry().allowEdit)
        it.client.submitForm(
            "/admin/compos/entries/$entryId/state",
            parameters { append("duration", "3:05"); append("qualified", "true") },
        ) { byScript() }.apply { assertEquals(HttpStatusCode.NoContent, status, bodyAsText()) }
        assertFalse(entry().allowEdit)

        // An empty length is none
        it.client.submitForm("/admin/compos/entries/$entryId/state", parameters { append("duration", "") }) { byScript() }
        assertNull(entry().duration)
    }

    @Test
    fun testRunOrderMovesWithAndWithoutScripts() = test {
        var app: AppServices? = null
        var compoId = UUID.randomUUID()
        val ids = mutableListOf<UUID>()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                val user = addTestUser(this@setupServices, "submitter").bind()
                compoId = compos.add(NewCompo("Demo", "")).bind().id
                listOf("A", "B", "C").forEach { title -> ids += entries.add(entry(title, compoId, user.id)).bind().id }
                ids.forEachIndexed { index, id -> entries.setRunOrder(id, index).bind() }
            }
        }
        it.login("admin")
        suspend fun order() = app!!.entries.getEntriesForCompo(compoId).fold({ throw AssertionError(it.message) }, { it }).map { it.title }.joinToString("")
        fun ordered(vararg titles: String) = parameters { titles.forEach { t -> append("order", ids["ABC".indexOf(t)].toString()) } }

        // With scripts off, a menu item posts the order and its move
        it.client.submitForm("/admin/compos/$compoId/run-order", parameters {
            appendAll(ordered("A", "B", "C"))
            append("down", ids[0].toString())
        }).apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/compos/$compoId/entries#entry-${ids[0]}", headers[HttpHeaders.Location])
        }
        assertEquals("BAC", order())

        // The script sends the order it has made
        it.client.submitForm("/admin/compos/$compoId/run-order", ordered("C", "B", "A")) { byScript("DS-Reorder") }.apply {
            assertEquals(HttpStatusCode.NoContent, status, bodyAsText())
        }
        assertEquals("CBA", order())

        // A list that misses an entry was an old one: nothing moves
        it.client.submitForm("/admin/compos/$compoId/run-order", ordered("A", "B")) { byScript("DS-Reorder") }.apply {
            assertEquals(HttpStatusCode.BadRequest, status)
            assertEquals("Someone changed the list meanwhile", bodyAsText())
        }
        assertEquals("CBA", order())
    }

    @Test
    fun testLettersInANumberAreSaidBesideTheField() = test {
        var app: AppServices? = null
        var compoId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                compoId = compos.add(NewCompo("Demo", "")).bind().id
            }
        }
        it.login("admin")
        val before = app!!.compos.getById(compoId).fold({ throw AssertionError(it.message) }, { it })

        it.post("/admin/compos/$compoId", formData {
            append("id", compoId.toString())
            append("name", "Demo")
            append("rules", "")
            append("requireFile", "none")
            append("changeoverSec", "2o")
            append("defaultSlotSec", "60")
        }) {
            findFirst("#changeoverSec") { assertEquals("2o", attribute("value")) }
            findFirst("#changeoverSec-error") { assertTrue(text.contains("Write a whole number")) }
            findFirst("[data-ds-error-summary] a[href='#changeoverSec']") { assertTrue(text.contains("Write a whole number")) }
        }
        assertEquals(before, app!!.compos.getById(compoId).fold({ throw AssertionError(it.message) }, { it }))
    }

    private fun entry(title: String, compoId: UUID, userId: UUID) = NewEntry(
        title = title,
        author = "Fairlight",
        file = FileUpload.createTestData("$title.dat", 256),
        compoId = compoId,
        screenComment = "",
        orgComment = "",
        userId = userId,
    )
}
