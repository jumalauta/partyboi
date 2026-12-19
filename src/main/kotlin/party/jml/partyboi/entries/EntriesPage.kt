package party.jml.partyboi.entries

import kotlin.time.Instant
import party.jml.partyboi.system.toDate
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.schedule.CompoMoment
import party.jml.partyboi.schedule.CompoTimes
import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.dsPreview
import party.jml.partyboi.templates.dsIcon

/**
 * The user's own entries, on the design system: a table of them, with submitting a new one as a page of its own
 * (a task page) and deleting one asked first in a dialog, or on a page of its own without the script.
 */
object EntriesPage {
    fun render(
        openCompos: List<Compo>,
        compos: List<Compo>,
        userEntries: List<EntryWithLatestFile>,
        previews: List<Preview>,
    ) = DsPage("Entries") {
        header {
            h1 { +"Entries" }
            if (openCompos.isNotEmpty()) {
                div {
                    a(href = "/entries/submit", classes = "button primary") {
                        dsIcon("plus")
                        +"Submit an entry"
                    }
                }
            }
        }

        if (userEntries.isEmpty()) {
            p {
                id = "noEntries"
                +(if (openCompos.isEmpty()) "Submitting is closed." else "You haven’t submitted any entries yet.")
            }
            return@DsPage
        }

        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Your entries"
            attributes["tabindex"] = "0"
            table(classes = "lead wrap stack") {
                thead {
                    tr {
                        th { scope = ThScope.col; +"Entry" }
                        th { scope = ThScope.col; +"Compo" }
                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Preview" } }
                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                    }
                }
                tbody {
                    userEntries.forEach { entry ->
                        val compo = compos.find { it.id == entry.compoId }
                        tr {
                            th {
                                scope = ThScope.row
                                attributes["data-user-text"] = ""
                                a(href = "/entries/${entry.id}") { +entry.title }
                                +" "
                                small { +byline(entry.author, entry.remote, entry.aiGenerated) }
                            }
                            td { attributes["data-user-text"] = ""; compo?.let { +it.name } }
                            td { previews.find { it.entryId == entry.id }?.let { dsPreview(it, entry.title) } }
                            td {
                                if (compo?.allowSubmit == true) {
                                    a(href = "/entries/${entry.id}/delete", classes = "button") {
                                        attributes["data-ds-dialog"] = "delete-${entry.id}"
                                        attributes["aria-label"] = "Delete ${entry.title}"
                                        attributes["data-user-text"] = ""
                                        dsIcon("trash")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        userEntries.filter { e -> compos.find { it.id == e.compoId }?.allowSubmit == true }.forEach { entry ->
            dialog {
                id = "delete-${entry.id}"
                attributes["aria-labelledby"] = "delete-${entry.id}-title"
                h2 { id = "delete-${entry.id}-title"; attributes["data-user-text"] = ""; +"Delete ${entry.title}?" }
                deleteQuestion(entry.id, inDialog = true)
            }
        }
    }

    /**
     * Submitting an entry: a page of one task, with the compo chosen when it came from a compo's own button. Each compo
     * says when its entries close, from the schedule.
     */
    fun renderSubmit(form: Form<NewEntry>, openCompos: List<Compo>, times: CompoTimes, now: Instant) =
        DsPage("Submit an entry", error = form.hasErrors, task = true) {
            h1 { +"Submit an entry" }
            if (openCompos.isEmpty()) {
                p { +"Submitting is closed." }
            } else {
                dsForm(
                    url = "/entries",
                    form = form,
                    submitLabel = "Submit entry",
                    errorSummary = "The entry wasn’t submitted",
                    options = mapOf("compoId" to openCompos.map { compo ->
                        val closes = times.of(compo, now)[CompoMoment.ENTRIES_CLOSE]?.startTime
                        compo.toDropdownOption().copy(description = closes?.let {
                            "Entries close ${it.displayDateTime(TimeService.timeZoneAt(it.toDate()))}"
                        })
                    }),
                    actions = { a(href = "/entries", classes = "button") { +"Cancel" } },
                )
            }
        }

    /** Deleting an entry without the script: the dialog's question as a page of its own. */
    fun renderDelete(entry: Entry) = DsPage("Delete ${entry.title}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${entry.title}?" }
        deleteQuestion(entry.id, inDialog = false)
    }

    private fun FlowContent.deleteQuestion(entryId: java.util.UUID, inDialog: Boolean) {
        p { +"Its files and its preview are deleted with it. This can’t be undone." }
        form(method = FormMethod.post, action = "/entries/$entryId/delete") {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete entry" }
                if (inDialog) {
                    button(type = ButtonType.button) {
                        attributes["data-ds-dialog-close"] = ""
                        attributes["autofocus"] = ""
                        +"Keep entry"
                    }
                } else {
                    a(href = "/entries", classes = "button") { +"Keep entry" }
                }
            }
        }
    }
}

/** Who made an entry, and whether it is remote or made with AI, as one line. */
fun byline(author: String, remote: Boolean, aiGenerated: Boolean): String =
    listOfNotNull(author, "remote".takeIf { remote }, "AI generated".takeIf { aiGenerated }).joinToString(", ")
