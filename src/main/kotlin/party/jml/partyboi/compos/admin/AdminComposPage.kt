package party.jml.partyboi.compos.admin

import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.compos.CompoPhase
import party.jml.partyboi.compos.GeneralRules
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon
import java.util.*

object AdminComposPage {
    fun render(
        newCompoForm: Form<NewCompo>,
        generalRulesForm: Form<GeneralRules>,
        compos: List<Compo>,
        entries: Map<UUID, List<Entry>>,
        manualResultCounts: Map<UUID, Int>,
    ) = DsPage("Compos", error = newCompoForm.hasErrors || generalRulesForm.hasErrors) {
        h1 { +"Compos" }
        div(classes = "split") {
            div {
                if (compos.isEmpty()) {
                    p { +"No compos yet." }
                } else {
                    compoStates(compos, entries, manualResultCounts)
                }
                section {
                    attributes["aria-labelledby"] = "rules-title"
                    h2 { id = "rules-title"; +"Rules for every compo" }
                    dsForm(
                        url = "/admin/compos/generalRules",
                        form = generalRulesForm,
                        submitLabel = "Save rules",
                        errorSummary = "The rules weren’t saved",
                        idPrefix = "rules-",
                        // Adding a compo is the page's one primary action
                        submitButton = { button(type = ButtonType.submit) { +"Save rules" } },
                    )
                }
            }
            aside {
                attributes["aria-label"] = "New compo and downloads"
                section {
                    attributes["aria-labelledby"] = "new-title"
                    h2 { id = "new-title"; +"New compo" }
                    dsForm(
                        url = "/admin/compos",
                        form = newCompoForm,
                        submitLabel = "Add compo",
                        errorSummary = "The compo wasn’t added",
                        idPrefix = "new-",
                    )
                }
                if (compos.isNotEmpty()) {
                    section {
                        attributes["aria-labelledby"] = "downloads-title"
                        h2 { id = "downloads-title"; +"Downloads" }
                        div {
                            a(href = "/admin/compos/results.txt", classes = "button") { dsIcon("download"); +"Results" }
                            a(href = "/admin/compos/results-with-info.txt", classes = "button") { dsIcon("download"); +"Results with the screen’s comments" }
                            a(href = "/admin/compos/entries.zip", classes = "button") { dsIcon("download"); +"Every entry, for scene.org" }
                        }
                    }
                }
            }
        }
    }

    /**
     * Each compo's phase and who sees it, saved row by row as soon as a field changes. Each row's fields
     * belong to a form after the table. The table updates when a compo changes elsewhere: on its own page, by
     * another admin, or by a new entry.
     */
    private fun FlowContent.compoStates(compos: List<Compo>, entries: Map<UUID, List<Entry>>, manualResultCounts: Map<UUID, Int>) {
        div {
            id = "compo-states"
            attributes["data-ds-refresh"] = "/signals/${SignalType.compoState} /signals/${SignalType.compoContentUpdated}"
            // Wider than a phone: it scrolls sideways, and the keyboard reaches it
            div {
                attributes["role"] = "region"
                attributes["aria-label"] = "Compos"
                attributes["tabindex"] = "0"
            table(classes = "lead") {
                thead {
                    tr {
                        th { scope = ThScope.col; +"Compo" }
                        th(classes = "num") { scope = ThScope.col; +"Entries" }
                        th { scope = ThScope.col; +"Seen by" }
                        th { scope = ThScope.col; +"Phase" }
                    }
                }
                tbody {
                    compos.forEach { compo ->
                        val count = if (compo.manualResults) manualResultCounts[compo.id] ?: 0 else entries[compo.id]?.size ?: 0
                        // The view that has something in it, or else the settings
                        val href = when {
                            count == 0 -> "/admin/compos/${compo.id}"
                            compo.manualResults -> "/admin/compos/${compo.id}/results"
                            else -> "/admin/compos/${compo.id}/entries"
                        }
                        val form = "state-${compo.id}"
                        tr {
                            th {
                                scope = ThScope.row
                                attributes["data-user-text"] = ""
                                a(href = href) { +compo.name }
                            }
                            // A compo with results entered by hand takes no entries
                            td(classes = "num") { if (!compo.manualResults) +count.toString() }
                            // Who sees it, in words: a compo kept for a surprise reads "Only organisers" beside its phase
                            td {
                                select {
                                    id = "$form-shown"
                                    name = "shown"
                                    attributes["form"] = form
                                    attributes["aria-label"] = "Who sees ${compo.name}"
                                    option { value = "true"; selected = compo.visible; +"Everyone" }
                                    option { value = "false"; selected = !compo.visible; +"Only organisers" }
                                }
                            }
                            td {
                                select {
                                    id = "$form-phase"
                                    name = "phase"
                                    attributes["form"] = form
                                    attributes["aria-label"] = "Phase of ${compo.name}"
                                    CompoPhase.choicesFor(compo).forEach { phase ->
                                        option {
                                            value = phase.value
                                            selected = phase == CompoPhase.of(compo)
                                            +phase.label
                                        }
                                    }
                                }
                                +" "
                                button(type = ButtonType.submit) {
                                    attributes["form"] = form
                                    attributes["data-ds-autosave-save"] = ""
                                    +"Save"
                                }
                            }
                        }
                    }
                }
            }
            }
            compos.forEach { compo ->
                form(action = "/admin/compos/${compo.id}/state", method = FormMethod.post) {
                    id = "state-${compo.id}"
                    attributes["data-ds-autosave"] = "send"
                    attributes["data-ds-autosave-saved"] = "${compo.name} saved."
                }
            }
        }
    }
}
