package party.jml.partyboi.frontpage

import kotlinx.html.*
import party.jml.partyboi.infoscreen.SlideRow
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.schedule.SCHEDULE_SOON
import party.jml.partyboi.schedule.calendarLink
import party.jml.partyboi.schedule.schedule
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.LiveVoteState

/**
 * The info page: what the organisers show on it, as a sheet of text, and the schedule in the side column, which
 * sits beside the text in an extra-large window and under it otherwise.
 */
object FrontPage {
    fun render(events: List<Event>, infoScreen: List<SlideRow>, liveVote: LiveVoteState?) = DsPage("Info") {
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

        div(classes = "split") {
            div {
                val slides = infoScreen.map { it.getSlide() }.filter { it is TextSlide || it is QrCodeSlide }
                if (slides.isEmpty()) {
                    p { +"Nothing to share yet." }
                } else {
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

                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }
            aside {
                attributes["aria-labelledby"] = "schedule-title"
                section {
                    attributes["aria-labelledby"] = "schedule-title"
                    header {
                        h2 { id = "schedule-title"; +"Schedule" }
                        if (events.isNotEmpty()) calendarLink()
                    }
                    if (events.isEmpty()) {
                        p { +SCHEDULE_SOON }
                    } else {
                        schedule(events, dayHeading = 3)
                    }
                }
            }
        }
    }
}
