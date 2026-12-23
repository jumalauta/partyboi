package party.jml.partyboi.partytemplate.admin

import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.partytemplate.ImportPreview
import party.jml.partyboi.partytemplate.ImportReport
import party.jml.partyboi.partytemplate.TemplateSlide
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage

object PartyTemplatePages {
    fun renderExportPage(
        generalRules: String,
        partyDays: Int,
        resultsFileHeader: String,
        compos: List<Compo>,
        events: List<Event>,
        slideSets: List<Pair<SlideSetRow, List<TemplateSlide>>>,
        timeZone: TimeZone,
    ) = DsPage("Export a party template") {
        h1 { +"Export a party template" }
        p {
            +"The template is a file for next year’s Partyboi. The schedule is kept relative to the party’s first day, "
            +"so it lands on the right days when imported."
        }
        // The answer is a file to download, so the page stays and the form must not wait for it.
        form(action = "/admin/settings/export", method = FormMethod.post, encType = FormEncType.multipartFormData, classes = "page") {
            attributes["data-ds-download"] = ""
            div(classes = "split even") { div {
            fieldSet {
                legend { +"Settings" }
                choice("partyDays", null, checked = true, "Party length", "$partyDays days")
                choice("timeZone", null, checked = true, "Time zone", timeZone.id)
                choice("resultsFileHeader", null, checked = resultsFileHeader.isNotBlank(), "results.txt header",
                    if (resultsFileHeader.isBlank()) "Empty" else null)
            }
            fieldSet {
                legend { +"General rules" }
                choice("generalRules", null, checked = generalRules.isNotBlank(), "General compo rules",
                    if (generalRules.isBlank()) "Empty" else null)
            }
            fieldSet {
                legend { +"Compos" }
                if (compos.isEmpty()) small { +"There are no compos yet." }
                compos.forEach { compo -> choice("compoIds", compo.id.toString(), checked = true, compo.name) }
            }
            fieldSet {
                legend { +"Info screen" }
                small { +"Text, QR code and Wi-Fi slides go in the template. Pictures and the schedule don’t." }
                if (slideSets.isEmpty()) small { +"There are no slide sets yet." }
                slideSets.forEach { (set, slides) ->
                    choice("slideSetIds", set.id, checked = slides.isNotEmpty(), set.name,
                        if (slides.isEmpty()) "No text, QR code or Wi-Fi slides" else slideCount(slides.size),
                        disabled = slides.isEmpty())
                }
            }
            }
            div {
            fieldSet {
                legend { +"Schedule" }
                small { +"A trigger that starts a compo left out of the template is left out too." }
                if (events.isEmpty()) small { +"There are no events yet." }
                events.forEach { event ->
                    choice("eventIds", event.id.toString(), checked = true, event.name, event.startTime.displayDateTime(timeZone))
                }
            }
            } }
            div { button(type = ButtonType.submit, classes = "primary") { +"Export" } }
        }
    }

    fun renderImportSelectionPage(
        preview: ImportPreview,
        payload: String,
        confirmUrl: String,
    ) = DsPage("Import a party template") {
        // Times must be shown in the same zone they were computed in.
        val timeZone = preview.previewTimeZone
        h1 { +"Import a party template" }

        if (preview.hasNothing) {
            p { +"The template holds no compos, events or general rules." }
            return@DsPage
        }

        p { +"Choose what to bring from the template. What has the same name here already is left as it is." }
        form(action = confirmUrl, method = FormMethod.post, encType = FormEncType.multipartFormData, classes = "page") {
            hiddenInput(name = "payload") { value = payload }
            div(classes = "split even") { div {

            if (preview.hasSettings) {
                fieldSet {
                    legend { +"Settings" }
                    preview.partyDays?.let { days ->
                        choice("partyDays", null, checked = true, "Party length: $days days",
                            if (days != preview.currentPartyDays) "Now ${preview.currentPartyDays} days" else null)
                    }
                    preview.timeZone?.let { tzId ->
                        choice("timeZone", null, checked = true, "Time zone: $tzId",
                            if (tzId != preview.currentTimeZone) "Now ${preview.currentTimeZone}" else null)
                    }
                    preview.resultsFileHeader?.let {
                        choice("resultsFileHeader", null, checked = !preview.resultsFileHeaderOverwrite, "results.txt header",
                            if (preview.resultsFileHeaderOverwrite) "Replaces the current header" else null)
                    }
                }
            }

            if (preview.hasGeneralRules) {
                fieldSet {
                    legend { +"General rules" }
                    choice("generalRules", null, checked = !preview.generalRulesOverwrite, "General compo rules",
                        if (preview.generalRulesOverwrite) "Replaces the current rules" else null)
                }
            }

            if (preview.compos.isNotEmpty()) {
                fieldSet {
                    legend { +"Compos" }
                    preview.compos.forEach { compo ->
                        choice("compos", compo.index.toString(), checked = !compo.alreadyExists, compo.name,
                            if (compo.alreadyExists) ALREADY_HERE else null, disabled = compo.alreadyExists)
                    }
                }
            }

            if (preview.slideSets.isNotEmpty()) {
                fieldSet {
                    legend { +"Info screen" }
                    preview.slideSets.forEach { set ->
                        val note = when {
                            set.alreadyExists -> "Every slide is already here, so it’s left as it is"
                            set.existingCount > 0 -> "${slideCount(set.slideCount)}, of which ${set.existingCount} already here"
                            else -> slideCount(set.slideCount)
                        }
                        choice("slideSets", set.index.toString(), checked = !set.alreadyExists, set.name, note,
                            disabled = set.alreadyExists)
                    }
                }
            }

            }
            div {
            if (preview.events.isNotEmpty()) {
                fieldSet {
                    legend { +"Schedule" }
                    small {
                        +"Times are in the time zone ${timeZone.id}. A trigger that starts a compo that isn’t here or "
                        +"imported is left out."
                    }
                    preview.events.forEach { event ->
                        val notes = listOf(event.startTime.displayDateTime(timeZone)) + event.triggerLabels +
                            listOfNotNull(if (event.alreadyExists) ALREADY_HERE else null)
                        choice("events", event.index.toString(), checked = !event.alreadyExists, event.name,
                            notes.joinToString(". "), disabled = event.alreadyExists)
                    }
                }
            }

            } }
            div { button(type = ButtonType.submit, classes = "primary") { +"Import" } }
        }
    }

    fun renderImportReportPage(report: ImportReport, continueUrl: String) = DsPage("Party template imported") {
        h1 { +"Party template imported" }
        val imported = listOf(
            "Settings" to report.importedSettings + listOfNotNull(if (report.generalRulesImported) "General compo rules" else null),
            "Compos" to report.createdCompos,
            "Events" to report.createdEvents + listOfNotNull(report.createdTriggers.takeIf { it > 0 }?.let {
                if (it == 1) "1 schedule trigger" else "$it schedule triggers"
            }),
            "Slides" to report.createdSlides,
        ).filter { it.second.isNotEmpty() }
        val leftOut = listOf(
            "Compos already here" to report.skippedCompos,
            "Events already here" to report.skippedEvents,
            "Slides already here" to report.skippedSlides,
            "Slides left out: too much text for the screen" to report.tooLongSlides,
            "Triggers whose compo isn’t here" to report.droppedTriggers,
        ).filter { it.second.isNotEmpty() }
        if (imported.isEmpty() && leftOut.isEmpty()) p { +"Nothing was chosen, so nothing was imported." }
        // Two parts of equal weight, side by side in a wide window
        div(classes = if (imported.isNotEmpty() && leftOut.isNotEmpty()) "split even" else null) {
            terms("imported", "Imported", imported)
            terms("left-out", "Left out", leftOut)
        }
        p { a(href = continueUrl, classes = "button primary") { +"Continue" } }
    }

    private fun FlowContent.terms(id: String, title: String, rows: List<Pair<String, List<String>>>) {
        if (rows.isEmpty()) return
        section {
            attributes["aria-labelledby"] = "$id-title"
            h2 { this.id = "$id-title"; +title }
            dl {
                rows.forEach { (term, items) ->
                    dt { +term }
                    dd { ul { items.forEach { li { +it } } } }
                }
            }
        }
    }

    private const val ALREADY_HERE = "Already here, so it’s left as it is"

    private fun slideCount(n: Int) = if (n == 1) "1 slide" else "$n slides"

    /** A tick box with its words, and a line more under them when [note] says something. */
    private fun FlowContent.choice(
        name: String,
        value: String?,
        checked: Boolean,
        label: String,
        note: String? = null,
        disabled: Boolean = false,
    ) {
        label {
            checkBoxInput(name = name) {
                value?.let { this.value = it }
                this.checked = checked
                this.disabled = disabled
            }
            span {
                +label
                note?.takeIf { it.isNotEmpty() }?.let { +" "; small { +it } }
            }
        }
    }
}
