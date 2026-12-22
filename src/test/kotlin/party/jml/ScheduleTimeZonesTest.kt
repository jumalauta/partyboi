package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.html.div
import kotlinx.html.stream.createHTML
import party.jml.partyboi.AppServices
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.queryOf
import party.jml.partyboi.infoscreen.slides.ScheduleSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.system.dateIn
import party.jml.partyboi.triggers.CloseVotingForAllCompos
import party.jml.partyboi.triggers.SuccessfulTriggerRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A party that sails from Helsinki to Stockholm and back: Saturday is on Stockholm's time, an hour behind. */
class ScheduleTimeZonesTest : PartyboiTester {
    private val helsinki = TimeZone.of("Europe/Helsinki")
    private val stockholm = TimeZone.of("Europe/Stockholm")
    private val friday = LocalDate(2027, 1, 29)
    private val saturday = LocalDate(2027, 1, 30)
    private val sunday = LocalDate(2027, 1, 31)
    private val page = "/admin/schedule/time-zones"

    private fun at(day: LocalDate, hour: Int, minute: Int, zone: TimeZone) = LocalDateTime(day, LocalTime(hour, minute)).toInstant(zone)

    // ---------------------------------------------------------------- Which date a moment belongs to

    private fun zoneAt(day: LocalDate) = if (day == saturday) stockholm else helsinki

    @Test
    fun `a moment belongs to the date it is on in that date's own zone`() {
        assertEquals(friday, at(friday, 0, 0, helsinki).dateIn(::zoneAt))
        assertEquals(friday, at(friday, 23, 59, helsinki).dateIn(::zoneAt))
        assertEquals(saturday, at(saturday, 0, 0, stockholm).dateIn(::zoneAt))
        assertEquals(sunday, at(sunday, 12, 0, helsinki).dateIn(::zoneAt))
        // Far from UTC, both ways
        assertEquals(friday, at(friday, 0, 30, TimeZone.of("Pacific/Kiritimati")).dateIn { TimeZone.of("Pacific/Kiritimati") })
        assertEquals(friday, at(friday, 23, 30, TimeZone.of("Pacific/Pago_Pago")).dateIn { TimeZone.of("Pacific/Pago_Pago") })
    }

    @Test
    fun `an hour on neither date or on both is the earlier date's`() {
        // Friday has ended in Helsinki, and Saturday hasn't begun in Stockholm
        assertEquals(friday, at(saturday, 0, 30, helsinki).dateIn(::zoneAt))
        // Saturday's last hour in Stockholm is Sunday's first in Helsinki
        assertEquals(saturday, at(saturday, 23, 30, stockholm).dateIn(::zoneAt))
    }

    // ---------------------------------------------------------------- The page

    private fun withParty(block: suspend (TestHtmlClient, AppServices) -> Unit) = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                addTestUser(this@setupServices).bind()
                time.timeZone.set(helsinki).bind()
                settings.partyStartDate.set(friday).bind()
                events.add(NewEvent("Departure", at(friday, 17, 0, helsinki), null, true)).bind()
                events.add(NewEvent("Arrival at Stockholm", at(saturday, 10, 0, helsinki), at(saturday, 11, 0, helsinki), true)).bind()
                events.add(NewEvent("Night disco", at(saturday, 23, 0, helsinki), at(sunday, 2, 0, helsinki), true)).bind()
                events.add(NewEvent("Prizegiving", at(sunday, 9, 0, helsinki), null, true)).bind()
                val info = screen.addSlide("default", TextSlide("Welcome", "On board")).bind()
                screen.showOnInfo(info.id, true).bind()
            }
        }
        it.login("admin")
        block(it, app!!)
    }

    private suspend fun TestHtmlClient.choose(saturday: String, events: String = "KEEP_CLOCK_TIME") =
        client.submitForm(page, parameters {
            append("zone-$friday", ""); append("zone-${this@ScheduleTimeZonesTest.saturday}", saturday); append("zone-$sunday", "")
            append("events", events)
        })

    private suspend fun AppServices.event(name: String): Event = events.getAll().getOrNull()!!.first { it.name == name }

    private suspend fun TestHtmlClient.scheduleRows(path: String, list: String) =
        get(path) { relaxed = true; findAll("$list dt").map { it.text } }

    @Test
    fun `clock times stay and the events and their triggers move`() = withParty { client, app ->
        val arrival = app.event("Arrival at Stockholm")
        app.triggers.add(arrival.signal(), CloseVotingForAllCompos).getOrNull()!!
        app.db.use { exec(queryOf("UPDATE trigger SET executed_at = now()")) }.getOrNull()!!
        suspend fun hasRun() = app.triggers.getTriggersForSignal(arrival.signal()).getOrNull()!!.single() is SuccessfulTriggerRow
        assertTrue(hasRun())

        client.choose("Europe/Stockholm").apply {
            assertEquals(HttpStatusCode.Found, status)
            assertEquals("/admin/schedule", headers["Location"])
        }

        assertEquals(mapOf(saturday to stockholm), app.time.timeZoneOverrides.get().getOrNull())
        assertEquals(at(saturday, 10, 0, stockholm), app.event("Arrival at Stockholm").startTime)
        assertEquals(at(saturday, 11, 0, stockholm), app.event("Arrival at Stockholm").endTime)
        assertFalse(hasRun(), "the trigger runs again at the new time")
        // An end on another day follows that day's zone
        assertEquals(at(saturday, 23, 0, stockholm), app.event("Night disco").startTime)
        assertEquals(at(sunday, 2, 0, helsinki), app.event("Night disco").endTime)
        // The other days stay where they were
        assertEquals(at(friday, 17, 0, helsinki), app.event("Departure").startTime)
        assertEquals(at(sunday, 9, 0, helsinki), app.event("Prizegiving").startTime)

        client.get("/admin/schedule") {
            relaxed = true
            findFirst("main [role=note]") { assertTrue(text.contains("Time zones saved. 2 events moved."), text) }
            findFirst("h2#day-$saturday") { text.toBe("Saturday 30.01.2027 (Europe/Stockholm)") }
        }

        // And back to the party's own time zone
        client.choose("")
        assertEquals(emptyMap(), app.time.timeZoneOverrides.get().getOrNull())
        assertEquals(at(saturday, 10, 0, helsinki), app.event("Arrival at Stockholm").startTime)
    }

    @Test
    fun `moments stay and the clock times change`() = withParty { client, app ->
        assertEquals(HttpStatusCode.Found, client.choose("Europe/Stockholm", "KEEP_MOMENT").status)
        assertEquals(at(saturday, 10, 0, helsinki), app.event("Arrival at Stockholm").startTime)
        assertTrue("09:00–10:00" in client.scheduleRows("/schedule", ".sheet"))
    }

    @Test
    fun `saving with nothing changed moves nothing`() = withParty { client, app ->
        client.choose("Europe/Stockholm")
        val before = app.events.getAll().getOrNull()
        client.choose("Europe/Stockholm")
        assertEquals(before, app.events.getAll().getOrNull())
        // The party's own time zone, chosen by its name, is no choice of the day's
        client.choose("Europe/Helsinki")
        assertEquals(emptyMap(), app.time.timeZoneOverrides.get().getOrNull())
    }

    @Test
    fun `what can't be saved is refused whole`() = withParty { client, app ->
        val before = app.events.getAll().getOrNull()
        client.choose("Europe/Atlantis").bodyAsText().let { assertTrue("Choose a time zone from the list for Saturday 30.01.2027" in it, it) }

        // On Saturday until just past midnight: many hours west, its start would come after its end
        client.choose("Pacific/Pago_Pago").bodyAsText().let { assertTrue("Night disco would end before it starts" in it, it) }

        assertEquals(before, app.events.getAll().getOrNull())
        assertEquals(emptyMap(), app.time.timeZoneOverrides.get().getOrNull())
    }

    @Test
    fun `the page is the organisers' and shows each day's choice`() = withParty { client, app ->
        app.time.timeZoneOverrides.set(mapOf(saturday to stockholm))
        client.get(page) {
            relaxed = true
            assertEquals(listOf("zone-$friday", "zone-$saturday", "zone-$sunday"), findAll("main select").map { it.attribute("name") })
            findFirst("#zone-$saturday option[selected]") { attribute("value").toBe("Europe/Stockholm") }
            findFirst("#zone-$friday option[selected]") { text.toBe("Europe/Helsinki (the party’s)") }
            findFirst("input[name=events][checked]") { attribute("value").toBe("KEEP_CLOCK_TIME") }
        }
        client.login("user")
        client.get(page, HttpStatusCode.Forbidden) {}
        assertEquals(HttpStatusCode.Forbidden, client.choose("").status)
        assertEquals(mapOf(saturday to stockholm), app.time.timeZoneOverrides.get().getOrNull())
    }

    @Test
    fun `ticking Shown moves nothing in the hour that is on neither date`() = withParty { client, app ->
        app.time.timeZoneOverrides.set(mapOf(saturday to stockholm))
        val start = at(saturday, 0, 30, helsinki)
        val event = app.events.add(NewEvent("Night snack", start, null, true)).getOrNull()!!
        client.client.submitForm("/admin/schedule/events/${event.id}/row", parameters {
            append("startTime", "00:30"); append("endTime", ""); append("name", "Night snack")
        }) { headers.append("DS-Autosave", "true") }.apply { assertEquals(HttpStatusCode.NoContent, status, bodyAsText()) }
        assertEquals(start, app.event("Night snack").startTime)
        assertEquals(false, app.event("Night snack").visible)
    }

    // ---------------------------------------------------------------- What everyone sees

    @Test
    fun `the schedule says its time zone, and organisers can change it`() = withParty { client, app ->
        val note = "main .split > aside:not(.brief) [role=note]"
        listOf("/" to note, "/schedule" to "main > [role=note]").forEach { (path, selector) ->
            client.get(path) {
                relaxed = true
                findFirst("$selector p") { text.toBe("Times are in Europe/Helsinki time.") }
                findFirst("$selector a") { attribute("href").toBe(page) }
                assertTrue(findAll("aside.brief [role=note]").isEmpty(), "not in Coming up")
            }
        }

        app.time.timeZoneOverrides.set(mapOf(saturday to stockholm))
        client.login("user")
        listOf("/" to note, "/schedule" to "main > [role=note]").forEach { (path, selector) ->
            client.get(path) {
                relaxed = true
                findFirst("$selector p") { text.toBe("Each day’s times are in the time zone after its date.") }
                assertTrue(findAll("$selector a").isEmpty(), "no way to change it")
                findFirst("#day-$friday") { text.toBe("Friday 29.01.2027 (Europe/Helsinki)") }
                findFirst("#day-$saturday") { text.toBe("Saturday 30.01.2027 (Europe/Stockholm)") }
            }
        }
    }

    @Test
    fun `the big screen shows the same times as the schedule`() = withParty { client, app ->
        client.choose("Europe/Stockholm")
        suspend fun slide(day: LocalDate): String {
            // The slide renders into any element
            val out = createHTML()
            return out.div { kotlinx.coroutines.runBlocking { ScheduleSlide(day).render(this@div, app) } }
        }
        slide(saturday).let { html ->
            assertTrue(Regex("10:00</th>\\s*<td>Arrival at Stockholm").containsMatchIn(html), html)
            assertTrue(Regex("23:00</th>\\s*<td>Night disco").containsMatchIn(html), html)
        }
        assertTrue(Regex("09:00</th>\\s*<td>Prizegiving").containsMatchIn(slide(sunday)))
    }

    @Test
    fun `an empty schedule has no note`() = test {
        setupServices { either { } }
        it.get("/schedule") {
            relaxed = true
            assertTrue(findAll("main [role=note]").isEmpty())
        }
    }
}
