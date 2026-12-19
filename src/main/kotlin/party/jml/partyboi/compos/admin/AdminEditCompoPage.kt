package party.jml.partyboi.compos.admin

import party.jml.partyboi.system.toDate
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.schedule.Event
import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.compos.CompoPhase
import party.jml.partyboi.compos.ManualResult
import party.jml.partyboi.compos.NewManualResult
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.FileDesc
import party.jml.partyboi.entries.FileFormatCategory
import party.jml.partyboi.entries.Preview
import party.jml.partyboi.entries.byline
import party.jml.partyboi.form.*
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.dsPreview
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.templates.reorderHandle
import java.util.*
import kotlin.math.roundToInt

/** The two views of a compo's page, each at its own address. */
enum class CompoTab { SETTINGS, ENTRIES }

object AdminEditCompoPage {
    /**
     * A compo's page: its settings, and its entries or, for a compo whose results are entered by hand, its results.
     * [state] is the compo as it is saved, for the title and the views: [compoForm] may hold a refused change.
     */
    fun render(
        compoForm: Form<Compo>,
        state: Compo,
        entries: List<Entry>,
        files: Map<UUID, FileDesc> = emptyMap(),
        previews: Map<UUID, Preview> = emptyMap(),
        manualResults: List<ManualResult> = emptyList(),
        manualResultForm: Form<NewManualResult>? = null,
        editManualResultId: String? = null,
        activeTab: CompoTab = CompoTab.SETTINGS,
        events: List<Event> = emptyList(),
    ) = DsPage(state.displayName, error = compoForm.hasErrors || manualResultForm?.hasErrors == true) {
        nav {
            attributes["aria-label"] = "Breadcrumb"
            ol { li { a(href = "/admin/compos") { +"Compos" } } }
        }
        h1 { attributes["data-user-text"] = ""; +state.displayName }
        if (!state.visible) onlyOrganisers(state)
        views(state, activeTab)
        when {
            activeTab == CompoTab.SETTINGS -> settings(compoForm, state, events)
            state.manualResults -> manualResults(
                compo = state,
                results = manualResults,
                form = manualResultForm ?: Form(NewManualResult::class, NewManualResult.empty(state.id), initial = true),
                editId = editManualResultId,
            )
            else -> entries(state, entries, files, previews)
        }
    }

    /**
     * A compo only organisers see, such as one kept for a surprise, says so above both views, with the way to show it.
     * Its state is far down the Settings view, and a tester left a hidden compo believing it was open.
     */
    private fun FlowContent.onlyOrganisers(compo: Compo) {
        div {
            attributes["data-tone"] = "info"
            attributes["role"] = "note"
            dsIcon("info-circle")
            div {
                p {
                    attributes["data-user-text"] = ""
                    +"Only organisers see ${compo.name}. Nobody else can see it or send entries to it."
                }
                form(action = "/admin/compos/${compo.id}/state", method = FormMethod.post) {
                    hiddenInput(name = "from") { value = "page" }
                    hiddenInput(name = "phase") { value = CompoPhase.of(compo).value }
                    hiddenInput(name = "shown") { value = "true" }
                    button(type = ButtonType.submit) { +"Show it to everyone" }
                }
            }
        }
    }

    /** The page's two views, as links between addresses. */
    private fun FlowContent.views(compo: Compo, active: CompoTab) {
        nav {
            attributes["aria-label"] = compo.name
            ul {
                li {
                    a(href = "/admin/compos/${compo.id}") {
                        if (active == CompoTab.SETTINGS) attributes["aria-current"] = "page"
                        +"Settings"
                    }
                }
                li {
                    val second = if (compo.manualResults) "results" else "entries"
                    a(href = "/admin/compos/${compo.id}/$second") {
                        if (active == CompoTab.ENTRIES) attributes["aria-current"] = "page"
                        +if (compo.manualResults) "Results" else "Entries"
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Settings

    private fun FlowContent.settings(form: Form<Compo>, state: Compo, events: List<Event>) {
        val compo = form.data
        div(classes = "split form") {
            div {
                dsForm(
                    url = "/admin/compos/${state.id}",
                    form = form,
                    submitLabel = "Save settings",
                    errorSummary = "The settings weren’t saved",
                    more = {
                        dsField(
                            form.field("eventId", "Held in", "The event in the schedule where the compo is shown. The Compos page gives its time."),
                            heldInOptions(events),
                        )
                        choice("manualResults", compo.manualResults, "Results entered by hand", "No entries or voting. The places are entered on the Results view.")
                        choice("hideAuthor", compo.hideAuthor, "Authors hidden during the compo", "Not shown on the voting page or the big screen until the results are out")
                        if (state.manualResults) {
                            // Kept as they are, for when the compo takes entries again
                            hiddenInput(name = "requireFile") { value = requireFileValue(compo) }
                            compo.fileFormats.forEach { format -> hiddenInput(name = "fileFormats") { value = format.name } }
                            hiddenInput(name = "changeoverSec") { value = compo.changeoverSec.toString() }
                            hiddenInput(name = "defaultSlotSec") { value = compo.defaultSlotSec.toString() }
                        } else {
                            fieldSet(classes = "row") {
                                legend { +"Files" }
                                listOf("true" to "Required", "none" to "Optional", "false" to "Not taken").forEach { (value, words) ->
                                    label {
                                        radioInput(name = "requireFile") {
                                            if (value == "true") id = "requireFile"
                                            this.value = value
                                            checked = requireFileValue(compo) == value
                                        }
                                        span { +words }
                                    }
                                }
                            }
                            fieldSet {
                                legend { +"Accepted formats" }
                                FileFormatCategory.entries.forEach { category ->
                                    fieldSet(classes = "row") {
                                        legend { +category.description }
                                        category.formats().forEach { format ->
                                            label {
                                                checkBoxInput(name = "fileFormats") {
                                                    value = format.name
                                                    checked = compo.fileFormats.any { it.name == format.name }
                                                }
                                                span { +format.description }
                                            }
                                        }
                                    }
                                }
                            }
                            dsField(form.field("changeoverSec", "Changeover between entries", "In seconds, added between entries in the running time"), null)
                            dsField(form.field("defaultSlotSec", "Time for an entry without a length", "In seconds, counted for pictures and for entries whose length isn’t known"), null)
                        }
                    },
                )
            }
            aside {
                attributes["aria-labelledby"] = "state-title"
                h2 { id = "state-title"; +"State" }
                stateForm(state)
            }
        }
    }

    /** The schedule's events in time order, and none. An event people don't see says so. */
    private fun heldInOptions(events: List<Event>) =
        listOf(DropdownOption("", "Not in the schedule")) + events.sortedBy { it.startTime }.map { event ->
            val time = event.startTime.displayDateTime(TimeService.timeZoneAt(event.startTime.toDate()))
            DropdownOption(
                event.id.toString(),
                "${event.name}, $time" + if (event.visible) "" else " (only organisers see it)",
            )
        }

    private fun requireFileValue(compo: Compo) = when (compo.requireFile) {
        true -> "true"
        false -> "false"
        null -> "none"
    }

    /** A setting that is on or off, with a word more under it. */
    private fun FlowContent.choice(name: String, checked: Boolean, words: String, more: String) {
        label {
            checkBoxInput(name = name) {
                id = name
                value = "true"
                this.checked = checked
            }
            span {
                +words
                +" "
                small { +more }
            }
        }
    }

    /**
     * The compo's phase and who sees it, saved as soon as either changes, as in its row of the compo list.
     * It updates when they change elsewhere: opening a phase also shows the compo.
     */
    private fun FlowContent.stateForm(compo: Compo) {
        div {
            id = "state"
            attributes["data-ds-refresh"] = "/signals/${SignalType.compoState}"
            form(action = "/admin/compos/${compo.id}/state", method = FormMethod.post) {
                attributes["data-ds-autosave"] = "send"
                attributes["data-ds-autosave-saved"] = "${compo.name} saved."
                hiddenInput(name = "from") { value = "page" }
                fieldSet {
                    attributes["aria-describedby"] = "phase-hint"
                    legend { +"Phase" }
                    small { id = "phase-hint"; +"Opening entries, voting or results also shows the compo." }
                    CompoPhase.choicesFor(compo).forEach { phase ->
                        label {
                            radioInput(name = "phase") {
                                id = "phase-${phase.value}"
                                value = phase.value
                                checked = phase == CompoPhase.of(compo)
                            }
                            span { +phase.label }
                        }
                    }
                }
                fieldSet {
                    legend { +"Seen by" }
                    label {
                        radioInput(name = "shown") { id = "shown-true"; value = "true"; checked = compo.visible }
                        span { +"Everyone" }
                    }
                    label {
                        radioInput(name = "shown") { id = "shown-false"; value = "false"; checked = !compo.visible }
                        span { +"Only organisers" }
                    }
                }
                div {
                    button(type = ButtonType.submit) {
                        attributes["data-ds-autosave-save"] = ""
                        +"Save"
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Entries

    private fun FlowContent.entries(compo: Compo, entries: List<Entry>, files: Map<UUID, FileDesc>, previews: Map<UUID, Preview>) {
        val qualified = entries.filter { it.qualified }
        p { +runningTime(compo, qualified) }
        div {
            a(href = "/entries/submit/${compo.id}", classes = "button") { dsIcon("plus"); +"Add entry" }
            if (files.isNotEmpty()) {
                a(href = "/admin/compos/${compo.id}/download", classes = "button") { dsIcon("download"); +"Download files" }
            }
        }
        if (entries.isEmpty()) {
            p { +"No entries yet." }
            return
        }
        p {
            id = "length-hint"
            +"A length is minutes and seconds, such as 3:05. An entry without one counts as ${length(compo.defaultSlotSec)}."
        }
        // The table updates when an entry changes elsewhere, such as one more qualifying or arriving
        div {
            id = "entries"
            attributes["data-ds-refresh"] = "/signals/${SignalType.compoContentUpdated}"
            form(action = "/admin/compos/${compo.id}/run-order", method = FormMethod.post) {
                id = "run-order"
                attributes["hidden"] = ""
            }
            // Wider than a narrow window: it scrolls sideways, and the keyboard reaches it
            div {
                attributes["role"] = "region"
                attributes["aria-label"] = "Entries"
                attributes["tabindex"] = "0"
            // A table of many columns alone on its page: the entry's name takes what the others leave and wraps,
            // so the table fits a laptop's window and the delete column stays in view
            table(classes = "wrap") {
                thead {
                    tr {
                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Order" } }
                        th(classes = "num") { scope = ThScope.col; +"Place" }
                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Preview" } }
                        th { scope = ThScope.col; +"Entry" }
                        th { scope = ThScope.col; +"Length" }
                        th { scope = ThScope.col; +"File" }
                        th { scope = ThScope.col; +"Qualified" }
                        th { scope = ThScope.col; +"Entrant can edit" }
                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                    }
                }
                tbody {
                    attributes["data-ds-reorder"] = "run-order"
                    var place = 0
                    entries.forEachIndexed { index, entry ->
                        val form = "entry-state-${entry.id}"
                        tr(classes = if (entry.qualified) null else "muted") {
                            id = "entry-${entry.id}"
                            td { reorderHandle("run-order", entry.id, entry.title, index, entries.size) }
                            td(classes = "num") {
                                // Only a qualified entry runs, so only it has a place
                                if (entry.qualified) {
                                    attributes["data-ds-place"] = ""
                                    +(++place).toString()
                                }
                            }
                            td { previews[entry.id]?.let { dsPreview(it, entry.title) } }
                            th {
                                scope = ThScope.row
                                attributes["data-user-text"] = ""
                                a(href = "/entries/${entry.id}") { +entry.title }
                                +" "
                                small { +byline(entry.author, entry.remote, entry.aiGenerated) }
                            }
                            td {
                                textInput(name = "duration") {
                                    id = "$form-duration"
                                    attributes["form"] = form
                                    attributes["size"] = "5"
                                    attributes["autocomplete"] = "off"
                                    attributes["aria-label"] = "Length of ${entry.title}"
                                    attributes["aria-describedby"] = "length-hint"
                                    attributes["placeholder"] = "–"
                                    value = entry.duration?.let { length(it.roundToInt()) } ?: ""
                                }
                            }
                            td {
                                val file = files[entry.id]
                                if (file != null) {
                                    a(href = "/entries/download/${file.id}") { +"${file.extension.uppercase()}, ${humanSize(file.size)}" }
                                } else {
                                    +"No file"
                                }
                            }
                            td {
                                label {
                                    checkBoxInput(name = "qualified") {
                                        id = "$form-qualified"
                                        attributes["form"] = form
                                        value = "true"
                                        checked = entry.qualified
                                    }
                                    span(classes = "visually-hidden") { +"${entry.title} qualified" }
                                }
                            }
                            td {
                                label {
                                    checkBoxInput(name = "allowEdit") {
                                        id = "$form-allowEdit"
                                        attributes["form"] = form
                                        value = "true"
                                        checked = entry.allowEdit
                                    }
                                    span(classes = "visually-hidden") { +"The entrant can change ${entry.title}" }
                                }
                            }
                            // The row's actions. Save sends the row's changes when scripts are off.
                            td {
                                button(type = ButtonType.submit) {
                                    attributes["form"] = form
                                    attributes["data-ds-autosave-save"] = ""
                                    +"Save"
                                }
                                +" "
                                a(href = "/admin/compos/entries/${entry.id}/delete", classes = "button") {
                                    attributes["data-ds-dialog"] = "delete-entry-${entry.id}"
                                    attributes["aria-label"] = "Delete ${entry.title}"
                                    dsIcon("trash")
                                }
                            }
                        }
                    }
                }
            }
            }
            entries.forEach { entry ->
                form(action = "/admin/compos/entries/${entry.id}/state", method = FormMethod.post) {
                    id = "entry-state-${entry.id}"
                    attributes["data-ds-autosave"] = "send"
                    attributes["data-ds-autosave-saved"] = "${entry.title} saved."
                }
            }
        }
        entries.forEach { entry ->
            dialog {
                id = "delete-entry-${entry.id}"
                attributes["aria-labelledby"] = "delete-entry-${entry.id}-title"
                h2 { id = "delete-entry-${entry.id}-title"; attributes["data-user-text"] = ""; +"Delete ${entry.title}?" }
                deleteEntryQuestion(entry, inDialog = true)
            }
        }
    }

    /** How long the qualified entries run, in a sentence. */
    private fun runningTime(compo: Compo, qualified: List<Entry>): String {
        if (qualified.isEmpty()) return "No entry has qualified yet."
        val content = qualified.sumOf { it.duration?.roundToInt() ?: compo.defaultSlotSec }
        val changeovers = (qualified.size - 1) * compo.changeoverSec
        return if (qualified.size == 1) "1 qualified entry runs for about ${length(content)}."
        else "${qualified.size} qualified entries run for about ${length(content + changeovers)}: " +
            "${length(content)} of entries and ${length(changeovers)} of changeovers."
    }

    /** Deleting an entry without the script: the dialog's question as a page of its own. */
    fun renderDeleteEntry(entry: Entry) = DsPage("Delete ${entry.title}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${entry.title}?" }
        deleteEntryQuestion(entry, inDialog = false)
    }

    private fun FlowContent.deleteEntryQuestion(entry: Entry, inDialog: Boolean) {
        p { +"Its files and its preview are deleted with it. This can’t be undone." }
        form(method = FormMethod.post, action = "/admin/compos/entries/${entry.id}/delete") {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete entry" }
                keepButton("Keep entry", "/admin/compos/${entry.compoId}/entries", inDialog)
            }
        }
    }

    private fun DIV.keepButton(words: String, back: String, inDialog: Boolean) {
        if (inDialog) {
            button(type = ButtonType.button) {
                attributes["data-ds-dialog-close"] = ""
                attributes["autofocus"] = ""
                +words
            }
        } else {
            a(href = back, classes = "button") { +words }
        }
    }

    // ---------------------------------------------------------------- Results entered by hand

    private fun FlowContent.manualResults(compo: Compo, results: List<ManualResult>, form: Form<NewManualResult>, editId: String?) {
        div(classes = "split") {
            div {
                if (results.isEmpty()) {
                    p { +"No results yet." }
                } else {
                    resultsTable(compo, results)
                }
            }
            aside {
                attributes["aria-labelledby"] = "result-title"
                val edited = editId?.let { id -> results.find { it.id.toString() == id } }
                if (editId != null) {
                    h2 {
                        id = "result-title"
                        attributes["data-user-text"] = ""
                        +(edited?.let { "Result of ${it.author}" } ?: "Edit result")
                    }
                    dsForm(
                        url = "/admin/compos/${compo.id}/manual-results/$editId",
                        form = form,
                        submitLabel = "Save result",
                        errorSummary = "The result wasn’t saved",
                        actions = { a(href = "/admin/compos/${compo.id}/results", classes = "button") { +"Cancel" } },
                    )
                } else {
                    h2 { id = "result-title"; +"New result" }
                    dsForm(
                        url = "/admin/compos/${compo.id}/manual-results",
                        form = form,
                        submitLabel = "Add result",
                        errorSummary = "The result wasn’t added",
                    )
                }
            }
        }
        results.forEach { result ->
            dialog {
                id = "delete-result-${result.id}"
                attributes["aria-labelledby"] = "delete-result-${result.id}-title"
                h2 { id = "delete-result-${result.id}-title"; attributes["data-user-text"] = ""; +"Delete the result of ${result.author}?" }
                deleteResultQuestion(result, inDialog = true)
            }
        }
    }

    private fun FlowContent.resultsTable(compo: Compo, results: List<ManualResult>) {
        val titles = results.any { it.title.isNotBlank() }
        form(action = "/admin/compos/${compo.id}/manual-results/order", method = FormMethod.post) {
            id = "result-order"
            attributes["hidden"] = ""
        }
        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Results"
            attributes["tabindex"] = "0"
        table(classes = "lead") {
            thead {
                tr {
                    th { scope = ThScope.col; span(classes = "visually-hidden") { +"Order" } }
                    th(classes = "num") { scope = ThScope.col; +"Place" }
                    th { scope = ThScope.col; +"Author" }
                    if (titles) th { scope = ThScope.col; +"Title" }
                    th { scope = ThScope.col; +"Score" }
                    th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                }
            }
            tbody {
                attributes["data-ds-reorder"] = "result-order"
                results.forEachIndexed { index, result ->
                    tr {
                        id = "result-${result.id}"
                        td { reorderHandle("result-order", result.id, result.author, index, results.size) }
                        td(classes = "num") { attributes["data-ds-place"] = ""; +(index + 1).toString() }
                        th {
                            scope = ThScope.row
                            attributes["data-user-text"] = ""
                            a(href = "/admin/compos/${compo.id}/manual-results/${result.id}") { +result.author }
                        }
                        if (titles) td { attributes["data-user-text"] = ""; +result.title }
                        td { attributes["data-user-text"] = ""; +result.scoreText }
                        td {
                            a(href = "/admin/compos/${compo.id}/manual-results/${result.id}/delete", classes = "button") {
                                attributes["data-ds-dialog"] = "delete-result-${result.id}"
                                attributes["aria-label"] = "Delete the result of ${result.author}"
                                dsIcon("trash")
                            }
                        }
                    }
                }
            }
        }
        }
    }

    /** Deleting a result without the script: the dialog's question as a page of its own. */
    fun renderDeleteResult(result: ManualResult) = DsPage("Delete the result of ${result.author}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete the result of ${result.author}?" }
        deleteResultQuestion(result, inDialog = false)
    }

    private fun FlowContent.deleteResultQuestion(result: ManualResult, inDialog: Boolean) {
        p { +"This can’t be undone." }
        form(method = FormMethod.post, action = "/admin/compos/${result.compoId}/manual-results/${result.id}/delete") {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete result" }
                keepButton("Keep result", "/admin/compos/${result.compoId}/results", inDialog)
            }
        }
    }

    // ---------------------------------------------------------------- Shared

    /**
     * The design system's reorder handle for one item: its id in the order form, the handle, and the menu of moves
     * the handle opens. The moves are the form's submit buttons, so they work with scripts off.
     */
    /** Minutes and seconds, such as 3:05, as a length is typed. */
    private fun length(seconds: Int): String = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

    private fun humanSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes / 1024.0
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        val rounded = if (value >= 10) value.roundToInt().toString() else ((value * 10).roundToInt() / 10.0).toString()
        return "$rounded ${units[unit]}"
    }
}
