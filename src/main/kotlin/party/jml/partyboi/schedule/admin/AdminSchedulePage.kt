package party.jml.partyboi.schedule.admin

import kotlinx.datetime.LocalDate
import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.schedule.timeZoneNote
import party.jml.partyboi.schedule.timeZonesOf
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.toDate
import party.jml.partyboi.system.toLocalTimeString
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.triggers.NewScheduledTrigger
import party.jml.partyboi.triggers.TriggerRow
import party.jml.partyboi.triggers.dsTriggers

object AdminSchedulePage {
    /** The step "Shift this and later" offers first, in minutes. Any other number can be typed. */
    const val SHIFT_DEFAULT = 15

    fun render(
        newEventForm: Form<NewEvent>,
        events: List<Event>,
        dayOptions: Map<String, List<LocalDate>>,
    ) = DsPage("Schedule", error = newEventForm.hasErrors) {
        h1 { +"Schedule" }
        timeZoneNote(events, canChange = true)
        div(classes = "split") {
            div {
                if (events.isEmpty()) {
                    p { +"No events yet." }
                } else {
                    val showTimeZones = timeZonesOf(events).size > 1
                    events.groupBy { it.startTime.toDate() }.forEach { (day, dayEvents) -> dayTable(day, dayEvents, showTimeZones) }
                }
                // A row's fields belong to its form, after the tables: a form can't hold a table row
                events.forEach { event ->
                    form(action = "/admin/schedule/events/${event.id}/row", method = FormMethod.post) {
                        id = "event-row-${event.id}"
                        attributes["data-ds-autosave"] = "send"
                        attributes["data-ds-autosave-saved"] = "${rowName(event)} saved."
                    }
                }
            }
            aside {
                attributes["aria-label"] = "New event"
                section {
                    attributes["aria-labelledby"] = "new-title"
                    h2 { id = "new-title"; +"New event" }
                    dsForm(
                        url = "/admin/schedule/events",
                        form = newEventForm,
                        submitLabel = "Add event",
                        errorSummary = "The event wasn’t added",
                        dayOptions = dayOptions,
                        idPrefix = "new-",
                    )
                }
            }
        }
        events.forEach { event ->
            dialog {
                id = "delete-event-${event.id}"
                attributes["aria-labelledby"] = "delete-event-${event.id}-title"
                h2 { id = "delete-event-${event.id}-title"; attributes["data-user-text"] = ""; +"Delete ${rowName(event)}?" }
                deleteQuestion(event, inDialog = true)
            }
            dialog {
                id = "shift-event-${event.id}"
                attributes["aria-labelledby"] = "shift-event-${event.id}-title"
                h2 { id = "shift-event-${event.id}-title"; +shiftTitle(event) }
                shiftQuestion(event, inDialog = true)
            }
        }
    }

    /** The name a row goes by in labels and messages: its own, or its time while it has none. */
    fun rowName(event: Event) = event.name.ifBlank { "the event at ${event.startTime.toLocalTimeString()}" }

    /**
     * One day's events, earliest first. The times and the name are edited in place and Shown is a tick box, all
     * saved row by row as soon as one changes. The rest of what can be done to an event is in its row's menu.
     */
    private fun FlowContent.dayTable(day: LocalDate, events: List<Event>, showTimeZone: Boolean) {
        val dayId = "day-$day"
        section {
            attributes["aria-labelledby"] = dayId
            h2 {
                id = dayId
                +day.displayDate()
                if (showTimeZone) +" (${TimeService.timeZoneAt(day).id})"
            }
            div {
                attributes["role"] = "region"
                attributes["aria-labelledby"] = dayId
                attributes["tabindex"] = "0"
                table(classes = "lead wrap") {
                    thead {
                        tr {
                            th { scope = ThScope.col; +"Starts" }
                            th { scope = ThScope.col; +"Ends" }
                            th { scope = ThScope.col; +"Event" }
                            th { scope = ThScope.col; +"Shown" }
                            th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                        }
                    }
                    tbody { events.forEach { eventRow(it) } }
                }
            }
        }
    }

    private fun TBODY.eventRow(event: Event) {
        val form = "event-row-${event.id}"
        val name = rowName(event)
        tr {
            id = "event-${event.id}"
            td {
                input(type = InputType.time, name = "startTime") {
                    attributes["form"] = form
                    attributes["aria-label"] = "Start of $name"
                    value = event.startTime.toLocalTimeString()
                }
            }
            td {
                input(type = InputType.time, name = "endTime") {
                    attributes["form"] = form
                    attributes["aria-label"] = "End of $name"
                    value = event.endTime?.toLocalTimeString() ?: ""
                }
            }
            th {
                scope = ThScope.row
                // One line that wraps: a seminar's title is long
                textArea(rows = "1") {
                    attributes["name"] = "name"
                    attributes["form"] = form
                    attributes["aria-label"] = "Name of the event at ${event.startTime.toLocalTimeString()}"
                    attributes["autocomplete"] = "off"
                    +event.name
                }
            }
            td {
                label {
                    input(type = InputType.checkBox, name = "visible") {
                        attributes["form"] = form
                        checked = event.visible
                    }
                    span(classes = "visually-hidden") { +"Show $name in the public schedule" }
                }
            }
            td {
                // Sends the row's changes when scripts are off
                button(type = ButtonType.submit) {
                    attributes["form"] = form
                    attributes["data-ds-autosave-save"] = ""
                    +"Save"
                }
                button(type = ButtonType.button) {
                    attributes["aria-label"] = "More for $name"
                    attributes["aria-haspopup"] = "menu"
                    attributes["aria-controls"] = "event-menu-${event.id}"
                    attributes["popovertarget"] = "event-menu-${event.id}"
                    dsIcon("dots")
                }
                div {
                    id = "event-menu-${event.id}"
                    attributes["role"] = "menu"
                    attributes["aria-label"] = "More for $name"
                    attributes["popover"] = "manual"
                    a(href = "/admin/schedule/events/${event.id}") {
                        attributes["role"] = "menuitem"
                        +"Triggers"
                    }
                    a(href = "/admin/schedule/events/${event.id}/shift") {
                        attributes["role"] = "menuitem"
                        attributes["data-ds-dialog"] = "shift-event-${event.id}"
                        +"Shift this and later"
                    }
                    a(href = "/admin/schedule/events/${event.id}/delete") {
                        attributes["role"] = "menuitem"
                        attributes["data-ds-dialog"] = "delete-event-${event.id}"
                        +"Delete"
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Questions, in a dialog or as a page

    fun renderDelete(event: Event) = DsPage("Delete ${rowName(event)}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${rowName(event)}?" }
        deleteQuestion(event, inDialog = false)
    }

    private fun FlowContent.deleteQuestion(event: Event, inDialog: Boolean) {
        p { +"Its triggers won’t run. This can’t be undone." }
        form(method = FormMethod.post, action = "/admin/schedule/events/${event.id}/delete") {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete event" }
                keepButton("Keep event", inDialog)
            }
        }
    }

    private fun shiftTitle(event: Event) = "Shift the events from ${event.startTime.toLocalTimeString()}"

    fun renderShift(event: Event) = DsPage(shiftTitle(event), task = true) {
        h1 { +shiftTitle(event) }
        shiftQuestion(event, inDialog = false)
    }

    /** Running late: this event and every later one move by the same number of minutes. */
    private fun FlowContent.shiftQuestion(event: Event, inDialog: Boolean) {
        val key = "shift-${event.id}"
        p {
            span { attributes["data-user-text"] = ""; +rowName(event).replaceFirstChar { it.uppercase() } }
            +" and every event after it move, up to the first gap of three hours or more."
        }
        form(method = FormMethod.post, action = "/admin/schedule/events/${event.id}/shift") {
            attributes["novalidate"] = ""
            div {
                label { htmlFor = "$key-minutes"; +"Minutes" }
                input(type = InputType.text, name = "minutes") {
                    id = "$key-minutes"
                    attributes["inputmode"] = "numeric"
                    attributes["size"] = "3"
                    attributes["autocomplete"] = "off"
                    value = SHIFT_DEFAULT.toString()
                }
            }
            fieldSet(classes = "row") {
                legend { +"Direction" }
                listOf("later" to "Later", "earlier" to "Earlier").forEachIndexed { index, (value, words) ->
                    label {
                        input(type = InputType.radio, name = "direction") {
                            this.value = value
                            checked = index == 0
                        }
                        span { +words }
                    }
                }
            }
            div {
                button(type = ButtonType.submit, classes = "primary") { +"Shift events" }
                keepButton("Cancel", inDialog)
            }
        }
    }

    private fun DIV.keepButton(words: String, inDialog: Boolean) {
        if (inDialog) {
            button(type = ButtonType.button) {
                attributes["data-ds-dialog-close"] = ""
                attributes["autofocus"] = ""
                +words
            }
        } else {
            a(href = "/admin/schedule", classes = "button") { +words }
        }
    }

    // ---------------------------------------------------------------- One event and its triggers

    fun renderEdit(
        eventForm: Form<Event>,
        newTriggerForm: Form<NewScheduledTrigger>,
        triggers: List<TriggerRow>,
        compos: List<Compo>,
        dayOptions: Map<String, List<LocalDate>>,
    ) = DsPage(eventForm.data.name.ifBlank { "Event" }, error = eventForm.hasErrors || newTriggerForm.hasErrors) {
        val back = "/admin/schedule/events/${eventForm.data.id}"
        nav {
            attributes["aria-label"] = "Breadcrumb"
            ol { li { a(href = "/admin/schedule") { +"Schedule" } } }
        }
        h1 { attributes["data-user-text"] = ""; +eventForm.data.name.ifBlank { "Event" } }
        div(classes = "split") {
            div {
                dsForm(
                    url = back,
                    form = eventForm,
                    submitLabel = "Save event",
                    errorSummary = "The event wasn’t saved",
                    dayOptions = dayOptions,
                )
            }
            aside {
                attributes["aria-label"] = "Triggers"
                section {
                    attributes["aria-labelledby"] = "triggers-title"
                    h2 { id = "triggers-title"; +"Triggers" }
                    p { +"Run when the event starts." }
                    if (triggers.isNotEmpty()) dsTriggers(triggers, back)
                }
                section {
                    attributes["aria-labelledby"] = "new-trigger-title"
                    h2 { id = "new-trigger-title"; +"New trigger" }
                    dsForm(
                        url = "/admin/schedule/triggers",
                        form = newTriggerForm,
                        submitLabel = "Add trigger",
                        errorSummary = "The trigger wasn’t added",
                        options = mapOf("action" to NewScheduledTrigger.TriggerOptions, "compoId" to compos),
                        idPrefix = "trigger-",
                        // Saving the event is the page's one primary action
                        submitButton = { button(type = ButtonType.submit) { +"Add trigger" } },
                    )
                }
            }
        }
    }
}
