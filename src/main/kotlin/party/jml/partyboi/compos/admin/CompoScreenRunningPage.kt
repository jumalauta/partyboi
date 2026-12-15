package party.jml.partyboi.compos.admin

import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.infoscreen.admin.AdminScreenPage
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon

/** A compo's entries on the info screen, a slide at a time. */
object CompoScreenRunningPage {
    fun render(compo: Compo, steps: CompoSteps) = runPage(
        title = "${compo.displayName} entry slides",
        base = "/admin/compos/${compo.id}/run",
        current = steps.current,
        steps = steps.steps.map { it.title() to it.notes() },
    )
}

/** A compo's results on the info screen, revealed a slide at a time. */
object ResultsScreenRunningPage {
    fun render(compo: Compo, steps: ResultsSteps) = runPage(
        title = "${compo.displayName} result slides",
        base = "/admin/compos/${compo.id}/run-results",
        current = steps.current,
        steps = steps.steps.map { it.title() to it.notes() },
    )
}

/**
 * Slides an organiser steps through by hand, with the screen beside them. The list follows the screen when another
 * organiser moves it on.
 */
private fun runPage(title: String, base: String, current: Int?, steps: List<Pair<String, String?>>) = DsPage(title) {
    nav {
        attributes["aria-label"] = "Breadcrumb"
        ol { li { a(href = "/admin/screen/compos") { +"Compo slides" } } }
    }
    h1 { attributes["data-user-text"] = ""; +title }
    div(classes = "split") {
        div(classes = "page") {
            id = "steps"
            attributes["data-ds-refresh"] = "/signals/${SignalType.slideShown}"
            form(action = "$base/next", method = FormMethod.post) {
                div {
                    if (current == null) {
                        button(type = ButtonType.submit, classes = "primary") { dsIcon("player-play"); +"Start" }
                    } else {
                        button(type = ButtonType.submit) {
                            attributes["formaction"] = "$base/prev"
                            if (current <= 0) disabled = true
                            +"Previous"
                        }
                        button(type = ButtonType.submit, classes = "primary") {
                            if (current >= steps.size - 1) disabled = true
                            +"Next"
                        }
                    }
                }
            }
            div {
                attributes["role"] = "region"
                attributes["aria-label"] = "Slides"
                attributes["tabindex"] = "0"
                table(classes = "wrap") {
                    thead {
                        tr {
                            th(classes = "num") { scope = ThScope.col; +"Step" }
                            th { scope = ThScope.col; +"Slide" }
                        }
                    }
                    tbody {
                        steps.forEachIndexed { index, (stepTitle, notes) ->
                            tr {
                                id = "step-$index"
                                if (index == current) attributes["aria-current"] = "step"
                                td(classes = "num") { +"${index + 1}" }
                                th {
                                    scope = ThScope.row
                                    span { attributes["data-user-text"] = ""; +stepTitle }
                                    if (index == current) {
                                        +" "
                                        small { +"On screen" }
                                    }
                                    notes?.takeIf { it.isNotBlank() }?.let {
                                        +" "
                                        small {
                                            attributes["data-user-text"] = ""
                                            it.lines().forEachIndexed { i, line -> if (i > 0) br(); +line }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        with(AdminScreenPage) { screenPreview() }
    }
}
