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
import party.jml.partyboi.schedule.schedule
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.toDate
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.LiveVoteState
import kotlin.time.Instant

/**
 * The info page: what's coming up next on the schedule, with the way to the whole schedule, and what the organisers
 * show on it, as a sheet of text. What's coming up comes first, so on a phone it is in the first screen, and it is
 * the top of the side column in an extra-large window. Before the organisers have written anything it is the page.
 * A day it shows only in part says how many of its events follow, with the way to them. The page refreshes itself
 * when an event starts.
 */
object FrontPage {
    /** How many of the next events the page shows. */
    const val COMING_UP = 3

    fun render(events: List<Event>, infoScreen: List<SlideRow>, liveVote: LiveVoteState?, now: Instant, times: CompoTimes) = DsPage(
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
            // Nothing from the organisers yet: what's coming up is the page
            comingUpSection(events, now, times)
        } else {
            div(classes = "split") {
                aside {
                    attributes["aria-labelledby"] = "coming-up-title"
                    comingUpSection(events, now, times)
                }
                div {
                    div(classes = "sheet") {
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
            }
        }
    }

    /** What's coming up, with the way to the whole schedule. */
    private fun FlowContent.comingUpSection(events: List<Event>, now: Instant, times: CompoTimes) {
        section {
            attributes["aria-labelledby"] = "coming-up-title"
            header {
                h2 { id = "coming-up-title"; +"Coming up" }
                if (events.isNotEmpty()) {
                    a(href = "/schedule", classes = "button") { dsIcon("calendar"); +"Full schedule" }
                }
            }
            val next = comingUp(events, now)
            when {
                events.isEmpty() -> p { +SCHEDULE_SOON }
                next.isEmpty() -> p { +"Nothing more on the schedule." }
                else -> schedule(next, dayHeading = 3, dayTitle = { dayOf(it, now) }, eventNote = times::describe) { date ->
                    // A day shown only in part says how much of it follows, and leads to it in the whole schedule
                    val more = events.count { it.startTime.toDate() == date && it !in next && (it.endTime ?: it.startTime) >= now }
                    if (more > 0) p { a(href = "/schedule#day-$date") { +"$more more ${onDay(date, now)}" } }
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
