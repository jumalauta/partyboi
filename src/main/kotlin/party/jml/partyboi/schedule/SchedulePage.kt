package party.jml.partyboi.schedule

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.schedule.admin.TimeZonesPage
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.toDate
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon

object SchedulePage {
    fun render(events: List<Event>, times: CompoTimes, canChangeTimeZones: Boolean = false) = DsPage("Schedule") {
        header {
            h1 { +"Schedule" }
            if (events.isNotEmpty()) div { calendarLink() }
        }
        if (events.isEmpty()) {
            p { +SCHEDULE_SOON }
        } else {
            timeZoneNote(events, canChangeTimeZones)
            schedule(events, dayHeading = 2, eventNote = times::describe)
        }
    }
}

const val SCHEDULE_SOON = "The schedule will be published soon."

/** The id of a day in the whole schedule, for links to it. */
fun dayAnchor(date: LocalDate) = "day-$date"

/** The time zones of the days the events are on, each once. */
fun timeZonesOf(events: List<Event>): List<TimeZone> =
    events.map { it.startTime.toDate() }.distinct().map { TimeService.timeZoneAt(it) }.distinct()

/**
 * Which time zone the schedule's times are in. When the days differ, each day's heading has its own. An organiser,
 * who [canChange] them, gets the way to.
 */
fun FlowContent.timeZoneNote(events: List<Event>, canChange: Boolean) {
    val zones = timeZonesOf(events)
    if (zones.isEmpty()) return
    div {
        attributes["role"] = "note"
        dsIcon("info-circle")
        div {
            p {
                +(zones.singleOrNull()?.let { "Times are in ${it.id} time." }
                    ?: "Each day’s times are in the time zone after its date.")
            }
            if (canChange) p { a(href = TimeZonesPage.PATH, classes = "button") { +"Change time zones" } }
        }
    }
}

/** The link that downloads the schedule for a calendar app. */
fun FlowOrPhrasingContent.calendarLink() {
    a(href = "/schedule.ics", classes = "button") {
        dsIcon("download")
        +"Download calendar"
    }
}

/**
 * The schedule as the design system's sheet: a row for each day, its date as the row's name and its events beside
 * it as terms, the time beside each event. [dayHeading] is the level of a day's heading, and [dayTitle] names a day
 * other than by its date. [eventNote] says more on an event under its name, such as what it does to the compos.
 * [dayEnd] adds what goes under a day's events, such as a word on what the list leaves out of it. A day's heading has
 * the id [dayId] gives it, which links lead to: a page with two lists gives one of them ids of its own. It names the
 * day's time zone when the days differ, or when a list of only some of the days is told to with [showTimeZones].
 */
fun FlowContent.schedule(
    events: List<Event>,
    dayHeading: Int,
    dayTitle: (LocalDate) -> String = { it.displayDate() },
    eventNote: (Event) -> String? = { null },
    dayId: (LocalDate) -> String = ::dayAnchor,
    showTimeZones: Boolean = timeZonesOf(events).size > 1,
    dayEnd: FlowContent.(LocalDate) -> Unit = {},
) {
    val eventsByDate = events.groupBy { it.startTime.toDate() }

    div(classes = "sheet") {
        eventsByDate.forEach { (date, events) ->
            val timeZone = TimeService.timeZoneAt(date)
            val headingId = dayId(date)
            section {
                attributes["aria-labelledby"] = headingId
                val title = if (showTimeZones) "${dayTitle(date)} (${timeZone.id})" else dayTitle(date)
                if (dayHeading == 2) h2 { id = headingId; +title } else h3 { id = headingId; +title }
                div {
                    dl {
                        events.forEach { event ->
                            dt { +event.formatTime(timeZone) }
                            dd {
                                attributes["data-user-text"] = ""
                                +event.name
                                eventNote(event)?.let { br(); small { +it } }
                            }
                        }
                    }
                    dayEnd(date)
                }
            }
        }
    }
}
