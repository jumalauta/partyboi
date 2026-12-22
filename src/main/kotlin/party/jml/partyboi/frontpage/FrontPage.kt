package party.jml.partyboi.frontpage

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.html.*
import party.jml.partyboi.infoscreen.SlideRow
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import party.jml.partyboi.infoscreen.slides.networkTerms
import party.jml.partyboi.schedule.CompoTimes
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.schedule.SCHEDULE_SOON
import party.jml.partyboi.schedule.calendarLink
import party.jml.partyboi.schedule.dayAnchor
import party.jml.partyboi.schedule.schedule
import party.jml.partyboi.schedule.timeZoneNote
import party.jml.partyboi.schedule.timeZonesOf
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.toDate
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.LiveVoteState
import kotlin.time.Instant

/**
 * The info page: what the organisers show on it, as articles, and the whole schedule. From 1200 px the schedule is the
 * side column. In a narrower window the page is one column with the schedule last, so what's coming up next comes
 * first, in the first screen of a phone, with links to the schedule further down. A day it shows only in part says how
 * many of its events follow, with the way to them. Before the organisers have written anything the schedule is the
 * page. The page refreshes itself when an event starts.
 */
object FrontPage {
    /** How many of the next events the page shows. */
    const val COMING_UP = 3

    fun render(events: List<Event>, infoScreen: List<SlideRow>, liveVote: LiveVoteState?, now: Instant, times: CompoTimes, canChangeTimeZones: Boolean = false) = DsPage(
        "Info",
        mainAttributes = mapOf("data-ds-refresh" to "/signals/${SignalType.event}"),
    ) {
        h1 { +"Info" }

        if (liveVote?.open == true) {
            // A standing condition while the vote is open, with the way to it
            div {
                attributes["role"] = "note"
                dsIcon("info-circle")
                div {
                    p { +"Live voting is open for ${liveVote.compo.displayName}." }
                    p { a(href = "/vote", classes = "button primary") { +"Vote now" } }
                }
            }
        }

        val slides = infoScreen.map { it.getSlide() }.filter { it is TextSlide || it is QrCodeSlide || it is WifiSlide }
        if (slides.isEmpty()) {
            // Nothing from the organisers yet: the schedule is the page
            scheduleSection(events, times, canChangeTimeZones)
        } else {
            div(classes = "split text") {
                // Shown only while the schedule is not beside the articles
                if (events.isNotEmpty()) {
                    aside(classes = "brief") {
                        attributes["aria-labelledby"] = "coming-up-title"
                        comingUpSection(events, now, times)
                    }
                }
                div {
                    div(classes = "sheet stack") {
                        slides.forEachIndexed { index, slide ->
                            val headingId = "info-$index"
                            section {
                                attributes["aria-labelledby"] = headingId
                                when (slide) {
                                    is TextSlide -> {
                                        h2 { id = headingId; attributes["data-user-text"] = ""; +slide.title }
                                        div { markdown(slide.content, classes = "prose") }
                                    }

                                    is QrCodeSlide -> {
                                        h2 { id = headingId; attributes["data-user-text"] = ""; +slide.title }
                                        div {
                                            markdown(slide.description, classes = "prose")
                                            p { a(href = slide.qrcode) { +slide.qrcode } }
                                        }
                                    }

                                    // No code here: whoever reads this page has a network already
                                    is WifiSlide -> {
                                        h2 { id = headingId; attributes["data-user-text"] = ""; +slide.title }
                                        div {
                                            markdown(slide.description, classes = "prose")
                                            networkTerms(slide)
                                        }
                                    }

                                    else -> {}
                                }
                            }
                        }
                    }
                }
                aside {
                    attributes["aria-labelledby"] = SCHEDULE_TITLE_ID
                    scheduleSection(events, times, canChangeTimeZones)
                }
            }
        }
    }

    /** The whole schedule on this page, which "Full schedule" leads to. */
    private const val SCHEDULE_ID = "schedule"
    private const val SCHEDULE_TITLE_ID = "schedule-title"

    /** The whole schedule, with the way to take it along. */
    private fun FlowContent.scheduleSection(events: List<Event>, times: CompoTimes, canChangeTimeZones: Boolean) {
        section {
            id = SCHEDULE_ID
            attributes["aria-labelledby"] = SCHEDULE_TITLE_ID
            header {
                h2 { id = SCHEDULE_TITLE_ID; +"Schedule" }
                if (events.isNotEmpty()) calendarLink()
            }
            if (events.isEmpty()) {
                p { +SCHEDULE_SOON }
            } else {
                timeZoneNote(events, canChangeTimeZones)
                schedule(events, dayHeading = 3, eventNote = times::describe)
            }
        }
    }

    /** What's coming up, with the way to the whole schedule further down the page. */
    private fun FlowContent.comingUpSection(events: List<Event>, now: Instant, times: CompoTimes) {
        section {
            attributes["aria-labelledby"] = "coming-up-title"
            header {
                h2 { id = "coming-up-title"; +"Coming up" }
                a(href = "#$SCHEDULE_ID", classes = "button") { dsIcon("calendar"); +"Full schedule" }
            }
            val next = comingUp(events, now)
            if (next.isEmpty()) {
                p { +"Nothing more on the schedule." }
            } else {
                schedule(
                    next,
                    dayHeading = 3,
                    dayTitle = { dayOf(it, now) },
                    eventNote = times::describe,
                    dayId = { "next-${dayAnchor(it)}" },
                    // These days may share a time zone that the rest of the schedule doesn't
                    showTimeZones = timeZonesOf(events).size > 1,
                ) { date ->
                    // A day shown only in part says how much of it follows, and leads to it in the whole schedule
                    val more = events.count { it.startTime.toDate() == date && it !in next && (it.endTime ?: it.startTime) >= now }
                    if (more > 0) p { a(href = "#${dayAnchor(date)}") { +"$more more ${onDay(date, now)}" } }
                }
            }
        }
    }

    /** The next events: those still on, and those to come, in the order they start. */
    fun comingUp(events: List<Event>, now: Instant): List<Event> =
        events.filter { (it.endTime ?: it.startTime) >= now }.sortedBy { it.startTime }.take(COMING_UP)

    /** A day in a sentence, as the reader counts from today: "today", "tomorrow", or "on Saturday". */
    fun onDay(date: LocalDate, now: Instant): String {
        val today = now.toDate()
        return when (date) {
            today -> "today"
            today.plus(1, DateTimeUnit.DAY) -> "tomorrow"
            else -> "on " + date.dayOfWeek.name.lowercase().replaceFirstChar { it.titlecase() }
        }
    }

    /** A day as the reader counts from today: "Today", "Tomorrow", or its date. */
    fun dayOf(date: LocalDate, now: Instant): String {
        val today = now.toDate()
        return when (date) {
            today -> "Today"
            today.plus(1, DateTimeUnit.DAY) -> "Tomorrow"
            else -> date.displayDate()
        }
    }
}
