package party.jml

import arrow.core.raise.either
import io.ktor.client.request.forms.*
import it.skrape.matchers.toBe
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.triggers.CloseVotingForAllCompos
import party.jml.partyboi.triggers.OpenCloseSubmitting
import party.jml.partyboi.triggers.OpenCloseVoting
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * A compo says when its entries close, when it's shown and when its voting closes, and the schedule says what its
 * events mean for the compos, from the event each compo is held in and the events' triggers.
 */
class CompoTimesTest : PartyboiTester {
    private val zone = TimeZone.currentSystemDefault()
    private val today = Clock.System.todayIn(zone)
    private fun at(days: Int, hour: Int): Instant =
        LocalDateTime(today.plus(days, DateTimeUnit.DAY), LocalTime(hour, 0)).toInstant(zone)

    private fun Instant.words() = displayDateTime(zone)

    private fun List<String>.isList(expected: List<String>) = assertEquals(expected, this)

    @Test
    fun testCompoTimesOnThePublicPages() = test {
        var demoId = UUID.randomUUID()
        setupServices {
            either {
                addTestUser(this@setupServices).bind()
                val demo = compos.add(NewCompo("PC demo", "")).bind()
                val photo = compos.add(NewCompo("Photo", "")).bind()
                val secret = compos.add(NewCompo("Surprise", "")).bind()
                demoId = demo.id
                listOf(demo, photo).forEach { compos.setVisible(it.id, true).bind() }
                listOf(demo, photo, secret).forEach { compos.allowSubmit(it.id, true).bind() }

                val deadline = events.add(NewEvent(name = "PC demo deadline", startTime = at(1, 21), visible = true)).bind()
                val block = events.add(NewEvent(name = "Compo block", startTime = at(1, 22), visible = true)).bind()
                val hidden = events.add(NewEvent(name = "Photo deadline", startTime = at(1, 20), visible = false)).bind()
                val closing = events.add(NewEvent(name = "Voting closes", startTime = at(2, 11), visible = true)).bind()

                triggers.add(deadline.signal(), OpenCloseSubmitting(demo.id, false)).bind()
                triggers.add(deadline.signal(), OpenCloseSubmitting(secret.id, false)).bind()
                triggers.add(block.signal(), OpenCloseVoting(demo.id, true)).bind()
                triggers.add(hidden.signal(), OpenCloseSubmitting(photo.id, false)).bind()
                triggers.add(closing.signal(), CloseVotingForAllCompos).bind()

                compos.update(demo.copy(eventId = block.id)).bind()
                compos.update(photo.copy(eventId = block.id)).bind()
                compos.update(secret.copy(eventId = block.id)).bind()
            }
        }

        // Each compo says what's still to come. The photo compo's deadline is an event people don't see, and nothing
        // opens its voting, so it says only when it's shown.
        it.get("/compos") {
            findFirst("#compo-row-$demoId dl") {
                text.toBe("Entries close ${at(1, 21).words()} Shown ${at(1, 22).words()} Voting closes ${at(2, 11).words()}")
            }
            findAll("main dl").map { it.text }.isList(
                listOf(
                    "Entries close ${at(1, 21).words()} Shown ${at(1, 22).words()} Voting closes ${at(2, 11).words()}",
                    "Shown ${at(1, 22).words()}",
                )
            )
        }

        // The schedule says what each event means for the compos, and never names one only organisers see. The demo's
        // voting opens when it's shown, which goes without saying.
        it.get("/schedule") {
            findAll("main dd").map { it.text }.isList(
                listOf(
                    "PC demo deadline Entries to PC demo close.",
                    "Compo block PC demo and Photo are shown.",
                    "Voting closes Voting closes in every compo.",
                )
            )
        }

        // The entry form gives each compo's deadline
        it.login()
        it.get("/entries/submit/$demoId") {
            findAll("fieldset label").map { it.text }.isList(
                listOf("PC demo Entries close ${at(1, 21).words()}", "Photo")
            )
        }
    }

    @Test
    fun testTheEventACompoIsHeldInIsChosenInItsSettings() = test {
        var app: AppServices? = null
        var compoId = UUID.randomUUID()
        var blockId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                compoId = compos.add(NewCompo("PC demo", "")).bind().id
                blockId = events.add(NewEvent(name = "Compo block", startTime = at(1, 22), visible = true)).bind().id
                events.add(NewEvent(name = "Organisers' dinner", startTime = at(1, 19), visible = false)).bind()
            }
        }
        it.login("admin")
        suspend fun eventOf() = app!!.compos.getById(compoId).fold({ throw AssertionError(it.message) }, { it.eventId })

        // The schedule's events in time order, after none. One people don't see says so. A few are a radio group.
        it.get("/admin/compos/$compoId") {
            findAll("fieldset:has(input[name=eventId]) label").map { it.text }.isList(
                listOf(
                    "Not in the schedule",
                    "Organisers' dinner, ${at(1, 19).words()} (only organisers see it)",
                    "Compo block, ${at(1, 22).words()}",
                )
            )
        }

        fun settings(eventId: String) = formData {
            append("id", compoId.toString())
            append("name", "PC demo")
            append("rules", "")
            append("eventId", eventId)
            append("requireFile", "none")
            append("changeoverSec", "20")
            append("defaultSlotSec", "60")
        }
        it.post("/admin/compos/$compoId", settings(blockId.toString())) {}
        assertEquals(blockId, eventOf())
        it.get("/admin/compos/$compoId") {
            findFirst("input[name=eventId][checked]") { attribute("value").toBe(blockId.toString()) }
        }

        it.post("/admin/compos/$compoId", settings("")) {}
        assertNull(eventOf())
    }
}
