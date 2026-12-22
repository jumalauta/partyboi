package party.jml.partyboi.schedule.admin

import arrow.core.flattenOption
import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import arrow.core.toNonEmptyListOrNull
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.templates.respondToForm
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.Notice
import party.jml.partyboi.data.parameterUUID
import party.jml.partyboi.data.processForm
import party.jml.partyboi.form.Form
import party.jml.partyboi.schedule.Event
import party.jml.partyboi.schedule.EventsOnZoneChange
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.schedule.ScheduleTimeZones
import party.jml.partyboi.schedule.TimeZoneChoices
import party.jml.partyboi.schedule.ValidateableEvent
import party.jml.partyboi.schedule.ZoneChange
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.toDate
import party.jml.partyboi.system.toLocalTimeString
import party.jml.partyboi.system.withTimeOfDay
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.triggers.NewScheduledTrigger
import java.util.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

// Validate only the start/end ordering of an event, not its other fields, which a row checks itself.
private fun Event.assertTimeOrder(): AppResult<Unit> =
    validationErrors().flattenOption().toNonEmptyListOrNull()
        ?.let { ValidationError(it).left() }
        ?: Unit.right()

fun Application.configureAdminScheduleRouting(app: AppServices) {

    // Days offered by the event forms' day dropdowns: the configured party days,
    // plus any dates already used by events and by the form's own value (so events
    // outside the configured range still render and round-trip). End times may
    // cross midnight, so the end-day list also includes the day after the last one.
    suspend fun eventFormDayOptions(
        events: List<Event>,
        current: ValidateableEvent<*>,
    ): Map<String, List<LocalDate>> {
        val startDays = (
                app.settings.partyDates().getOrNull().orEmpty() +
                        events.flatMap { listOfNotNull(it.startTime.toDate(), it.endTime?.toDate()) } +
                        listOfNotNull(current.startTime.toDate(), current.endTime?.toDate())
                ).distinct().sorted()
        val endDays = startDays + startDays.last().plus(1, DateTimeUnit.DAY)
        return mapOf("startTime" to startDays, "endTime" to endDays)
    }

    suspend fun renderSchedulesPage(newEventForm: Form<NewEvent>? = null) = either {
        val events = app.events.getAll().bind()
        val form = newEventForm ?: Form(NewEvent::class, NewEvent.make(events, app), true)
        AdminSchedulePage.render(
            newEventForm = form,
            events = events,
            dayOptions = eventFormDayOptions(events, form.data),
        )
    }

    suspend fun renderTimeZones(choices: TimeZoneChoices, refusal: AppError? = null) = either {
        val form = Form(ZoneChange::class, ZoneChange(choices.events), initial = true)
        TimeZonesPage.render(
            zones = choices.zones,
            form = refusal?.let { form.with(it) } ?: form,
            partyZone = app.time.timeZone.get().bind(),
        )
    }

    suspend fun renderEditSchedulePage(
        eventId: AppResult<UUID>,
        eventForm: Form<Event>? = null,
        newTriggerForm: Form<NewScheduledTrigger>? = null,
    ) = either {
        val event = app.events.get(eventId.bind()).bind()
        val events = app.events.getAll().bind()
        val form = eventForm ?: Form(Event::class, event, true)
        AdminSchedulePage.renderEdit(
            eventForm = form,
            newTriggerForm = newTriggerForm ?: Form(
                NewScheduledTrigger::class,
                NewScheduledTrigger.empty(eventId.bind()),
                initial = true
            ),
            triggers = app.triggers.getTriggersForSignal(event.signal()).bind(),
            compos = app.compos.getAllCompos().bind(),
            dayOptions = eventFormDayOptions(events, form.data),
        )
    }

    adminRouting {
        val redirectionToSchedules = Redirection("/admin/schedule")
        fun redirectionToEvent(id: UUID) = Redirection("/admin/schedule/events/$id")

        get("/admin/schedule") {
            call.respondEither { renderSchedulesPage().bind() }
        }

        post("/admin/schedule/events") {
            call.processForm<NewEvent>(
                {
                    app.events.add(it).bind()
                    app.screen.syncScheduleSlides().bind()
                    redirectionToSchedules
                },
                { renderSchedulesPage(newEventForm = it).bind() }
            )
        }

        get(TimeZonesPage.PATH) {
            call.respondEither { renderTimeZones(app.scheduleTimeZones.current().bind()).bind() }
        }

        post(TimeZonesPage.PATH) {
            val params = call.receiveParameters()
            call.respondEither {
                val user = call.userSession(app).bind()
                val current = app.scheduleTimeZones.current().bind()
                // Only the days the page offers: a day left out of the form keeps what it has
                val choices = TimeZoneChoices(
                    zones = current.zones.mapValues { (day, zone) -> params[ScheduleTimeZones.fieldName(day)] ?: zone },
                    events = EventsOnZoneChange.entries.find { it.name == params["events"] } ?: current.events,
                )
                app.scheduleTimeZones.save(choices).fold(
                    { renderTimeZones(choices, it).bind() },
                    { moved ->
                        val said = when (moved) {
                            0 -> "Time zones saved"
                            1 -> "Time zones saved. 1 event moved."
                            else -> "Time zones saved. $moved events moved."
                        }
                        app.messages.sendMessage(user.id, MessageType.SUCCESS, said).bind()
                        redirectionToSchedules
                    },
                )
            }
        }

        get("/admin/schedule/events/{id}") {
            call.respondEither { renderEditSchedulePage(call.parameterUUID("id")).bind() }
        }

        post("/admin/schedule/events/{id}") {
            call.processForm<Event>(
                {
                    app.events.update(it).bind()
                    app.screen.syncScheduleSlides().bind()
                    redirectionToSchedules
                },
                { renderEditSchedulePage(call.parameterUUID("id"), eventForm = it).bind() }
            )
        }

        // An event's row in the schedule: its times, its name and whether it is shown. Sent by autosave as soon as
        // a field changes, or by the row's Save button with scripts off. A time is a time of day on the event's own
        // date, so a row can't move an event to another day by accident: the event's page does that.
        post("/admin/schedule/events/{id}/row") {
            val eventId = call.parameterUUID("id")
            val params = call.receiveParameters()
            var back = "/admin/schedule"
            val result = either {
                val event = app.events.get(eventId.bind()).bind()
                back = "/admin/schedule#event-${event.id}"
                val name = params["name"]?.trim() ?: event.name
                if (name.isEmpty()) raise(Notice("Give the event a name"))
                val start = params["startTime"]?.takeIf { it.isNotBlank() }
                    ?: raise(Notice("Give the event a start time"))
                // A time that is as it was shown stays the moment it was, also in the hours where the time zone
                // changes, when a time of day and a date don't give the moment back
                fun Instant.at(time: String) = if (time == toLocalTimeString()) this else withTimeOfDay(time)
                val startTime = event.startTime.at(start.take(5))
                val endTime = params["endTime"]?.takeIf { it.isNotBlank() }
                    ?.let { (event.endTime ?: startTime).at(it.take(5)) }
                val visible = params["visible"] != null
                val changed = event.copy(name = name, startTime = startTime, endTime = endTime, visible = visible)
                changed.assertTimeOrder().mapLeft { Notice("An event can’t end before it starts") }.bind()
                if (name != event.name) app.events.setName(event.id, name).bind()
                if (startTime != event.startTime) app.events.setStartTime(event.id, startTime).bind()
                if (endTime != event.endTime) app.events.setEndTime(event.id, endTime).bind()
                if (visible != event.visible) app.events.setVisible(event.id, visible).bind()
                app.screen.syncScheduleSlides().bind()
                "$name saved"
            }
            call.respondToForm(app, result, back)
        }

        // Running late: the event and every later one move by the same number of minutes
        get("/admin/schedule/events/{id}/shift") {
            call.respondEither { AdminSchedulePage.renderShift(app.events.get(call.parameterUUID("id").bind()).bind()) }
        }

        post("/admin/schedule/events/{id}/shift") {
            val eventId = call.parameterUUID("id")
            val params = call.receiveParameters()
            val result = either {
                val event = app.events.get(eventId.bind()).bind()
                val minutes = params["minutes"]?.trim()?.toIntOrNull()?.takeIf { it in 1..1440 }
                    ?: raise(Notice("Write the minutes as a whole number from 1 to 1440"))
                val earlier = params["direction"] == "earlier"
                app.events.shiftFrom(event.startTime, (if (earlier) -minutes else minutes).minutes).bind()
                app.screen.syncScheduleSlides().bind()
                "${AdminSchedulePage.rowName(event).replaceFirstChar { it.uppercase() }} and later events moved $minutes minutes ${if (earlier) "earlier" else "later"}"
            }
            call.respondToForm(app, result, "/admin/schedule", refused = "Not moved")
        }

        get("/admin/schedule/events/{id}/delete") {
            call.respondEither { AdminSchedulePage.renderDelete(app.events.get(call.parameterUUID("id").bind()).bind()) }
        }

        post("/admin/schedule/events/{id}/delete") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val event = app.events.get(call.parameterUUID("id").bind()).bind()
                app.events.delete(event.id).bind()
                app.screen.syncScheduleSlides().bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "${AdminSchedulePage.rowName(event).replaceFirstChar { it.uppercase() }} deleted").bind()
                redirectionToSchedules
            }
        }

        post("/admin/schedule/triggers") {
            call.processForm<NewScheduledTrigger>(
                { t -> app.triggers.add(t.signal(), t.toAction()).map { redirectionToEvent(t.eventId) }.bind() },
                { renderEditSchedulePage(it.data.eventId.right(), newTriggerForm = it).bind() }
            )
        }

        // A trigger turned on or off, from the triggers table of an event, a slide or the timer. Sent by autosave
        // as soon as its tick box changes, or by its Save button with scripts off.
        post("/admin/triggers/{id}/enabled") {
            val triggerId = call.parameterUUID("id")
            val params = call.receiveParameters()
            val back = params["back"]?.takeIf { it.startsWith("/admin/") && !it.startsWith("//") } ?: "/admin"
            val result = either {
                val enabled = params["enabled"] != null
                app.triggers.setEnabled(triggerId.bind(), enabled).bind()
                if (enabled) "Trigger turned on" else "Trigger turned off"
            }
            call.respondToForm(app, result, back)
        }
    }
}
