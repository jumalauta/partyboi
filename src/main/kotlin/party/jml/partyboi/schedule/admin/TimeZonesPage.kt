package party.jml.partyboi.schedule.admin

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsErrorSummary
import party.jml.partyboi.form.dsFieldError
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.schedule.EventsOnZoneChange
import party.jml.partyboi.schedule.ScheduleTimeZones
import party.jml.partyboi.schedule.ZoneChange
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.templates.DsPage

/** A time zone for each day of the party, and what a change does to the day's events. */
object TimeZonesPage {
    const val PATH = "/admin/schedule/time-zones"

    fun render(zones: Map<LocalDate, String>, form: Form<ZoneChange>, partyZone: TimeZone) = DsPage("Time zones", error = form.hasErrors) {
        nav {
            attributes["aria-label"] = "Breadcrumb"
            ol { li { a(href = "/admin/schedule") { +"Schedule" } } }
        }
        h1 { +"Time zones" }
        p {
            +"The party’s time zone is ${partyZone.id}, from "
            a(href = "/admin/settings") { +"Settings" }
            +". A day spent somewhere else can have its own."
        }
        if (zones.isEmpty()) {
            p { +"No days yet. Set the party’s start date in Settings, or add an event." }
            return@DsPage
        }
        form(action = PATH, method = FormMethod.post) {
            attributes["novalidate"] = ""
            dsErrorSummary(form, "The time zones weren’t saved")
            zones.forEach { (day, zone) ->
                val key = ScheduleTimeZones.fieldName(day)
                val error = form.errorOf(key)
                div {
                    label { htmlFor = key; +day.displayDate() }
                    error?.let { dsFieldError(key, it) }
                    select {
                        id = key
                        name = key
                        attributes["data-ds-combobox"] = ""
                        error?.let {
                            attributes["aria-invalid"] = "true"
                            attributes["aria-describedby"] = "$key-error"
                        }
                        // The party's first, and one stored under a name the list doesn't have is still the day's choice
                        (listOf(partyZone.id, zone) + zoneIds).filter { it.isNotEmpty() }.distinct().forEach { id ->
                            option {
                                value = id
                                selected = id == zone.ifEmpty { partyZone.id }
                                +(if (id == partyZone.id) "$id (the party’s)" else id)
                            }
                        }
                    }
                }
            }
            fieldSet {
                legend { +"Events on the days you change" }
                choice(form, EventsOnZoneChange.KEEP_CLOCK_TIME, "Keep the clock time",
                    "10:00 stays 10:00 in the new time zone. The event and its triggers move.")
                choice(form, EventsOnZoneChange.KEEP_MOMENT, "Keep the moment",
                    "Nothing moves. The clock times change, so 10:00 may become 9:00.")
            }
            div {
                button(type = ButtonType.submit, classes = "primary") { +"Save time zones" }
                a(href = "/admin/schedule", classes = "button") { +"Cancel" }
            }
        }
    }

    private val zoneIds = TimeZone.availableZoneIds.sorted()

    private fun FIELDSET.choice(form: Form<ZoneChange>, choice: EventsOnZoneChange, words: String, meaning: String) {
        label {
            radioInput(name = "events") {
                value = choice.name
                checked = form.data.events == choice
            }
            span { +words; +" "; small { +meaning } }
        }
    }
}
