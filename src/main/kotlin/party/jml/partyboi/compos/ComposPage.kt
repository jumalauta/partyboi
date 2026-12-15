package party.jml.partyboi.compos

import kotlinx.html.*
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.markdown

/** The compos and their rules as a sheet: a compo's name beside its rules, and what can be done in it now. */
object ComposPage {
    fun render(generalRules: GeneralRules, compos: List<Compo>) =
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
}
