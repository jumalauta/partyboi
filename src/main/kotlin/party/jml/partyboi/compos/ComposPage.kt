package party.jml.partyboi.compos

import kotlin.time.Instant
import party.jml.partyboi.system.toDate
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.schedule.CompoMoment
import party.jml.partyboi.schedule.CompoTimes
import kotlinx.html.*
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.markdown

/**
 * The compos and their rules as a sheet: a compo's name beside its rules, and what can be done in it now. A compo
 * says first when its entries close, when it's shown and when its voting closes, from the schedule.
 */
object ComposPage {
    fun render(generalRules: GeneralRules, compos: List<Compo>, times: CompoTimes, now: Instant) =
        DsPage("Compos") {
            h1 { +"Compos" }

            val visible = compos.filter { it.visible }
            if (visible.isEmpty()) {
                p {
                    id = "noCompos"
                    +"No compos are published yet."
                }
            }

            if (generalRules.rules.isNotEmpty() || visible.isNotEmpty()) {
                div(classes = "sheet") {
                    if (generalRules.rules.isNotEmpty()) {
                        section {
                            id = "generalRules"
                            attributes["aria-labelledby"] = "general-rules"
                            h2 { id = "general-rules"; +"General rules" }
                            div { markdown(generalRules.rules, classes = "prose") }
                        }
                    }

                    visible.forEach { compo ->
                        val headingId = "compo-${compo.id}"
                        section {
                            id = "compo-row-${compo.id}"
                            attributes["aria-labelledby"] = headingId
                            h2 { id = headingId; attributes["data-user-text"] = ""; +compo.name }
                            div {
                                compoTimes(compo, times, now)
                                markdown(compo.rules, classes = "prose")
                                if (compo.allowSubmit || compo.allowVote || compo.publicResults) {
                                    div {
                                        if (compo.allowSubmit) {
                                            a(href = "/entries/submit/${compo.id}", classes = "button") { +"Submit an entry" }
                                        }
                                        if (compo.allowVote) {
                                            a(href = "/vote", classes = "button") { +"Vote" }
                                        }
                                        if (compo.publicResults) {
                                            a(href = "/results#${compo.id}", classes = "button") { +"Results" }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    /**
     * When the compo's entries close, when it's shown and when its voting closes, of what is still to come. Its voting
     * opens when it's shown, so that goes without saying.
     */
    private fun FlowContent.compoTimes(compo: Compo, times: CompoTimes, now: Instant) {
        val next = times.of(compo, now)
        // A compo has voting while it's open or once a trigger opens it, and never with results entered by hand
        val voting = !compo.manualResults && (compo.allowVote || CompoMoment.VOTING_OPENS in next)
        val terms = listOfNotNull(
            next[CompoMoment.ENTRIES_CLOSE]?.takeIf { compo.allowSubmit }?.let { "Entries close" to it },
            next[CompoMoment.SHOWN]?.let { "Shown" to it },
            next[CompoMoment.VOTING_CLOSES]?.takeIf { voting }?.let { "Voting closes" to it },
        )
        if (terms.isNotEmpty()) dl {
            terms.forEach { (term, event) ->
                dt { +term }
                dd { +event.startTime.displayDateTime(TimeService.timeZoneAt(event.startTime.toDate())) }
            }
        }
    }
}
