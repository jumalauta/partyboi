package party.jml.partyboi.schedule

import arrow.core.raise.either
import arrow.core.toNonEmptyListOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Custom
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.dateIn
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.toDate
import party.jml.partyboi.validation.Validateable
import kotlin.time.Instant

/** What happens to the events of a day whose time zone changes. */
enum class EventsOnZoneChange {
    /** 10:00 stays 10:00, so the event moves to another moment. */
    KEEP_CLOCK_TIME,

    /** The event stays at its moment, so its clock time changes. */
    KEEP_MOMENT,
}

/** A time zone for each day, by the zone's id. The party's own, or an empty one, is no choice of the day's. */
data class TimeZoneChoices(val zones: Map<LocalDate, String>, val events: EventsOnZoneChange)

/** The part of the choices a form can describe, and what carries the errors. The page lays out the days itself. */
data class ZoneChange(
    @Custom
    val events: EventsOnZoneChange,
) : Validateable<ZoneChange>

/**
 * The time zones of single days, for a party that crosses from one to another. They are TimeService's
 * timeZoneOverrides: a day with none of its own is in the party's time zone, from Settings.
 */
class ScheduleTimeZones(app: AppServices) : Service(app) {
    /** The days a time zone can be chosen for: the party's, those with events and those that have one already. */
    suspend fun days(): AppResult<List<LocalDate>> = either {
        val events = app.events.getAll().bind()
        (app.settings.partyDates().bind() +
                events.flatMap { listOfNotNull(it.startTime.toDate(), it.endTime?.toDate()) } +
                app.time.timeZoneOverrides.get().bind().keys).distinct().sorted()
    }

    /** The choices as they stand. */
    suspend fun current(): AppResult<TimeZoneChoices> = either {
        val overrides = app.time.timeZoneOverrides.get().bind()
        val base = app.time.timeZone.get().bind()
        TimeZoneChoices(days().bind().associateWith { (overrides[it] ?: base).id }, EventsOnZoneChange.KEEP_CLOCK_TIME)
    }

    /**
     * Saves the choices and answers how many events moved. A day that isn't among them keeps what it has. The events
     * move in one transaction, and the zones are stored after it: the property store can't join one.
     */
    suspend fun save(choices: TimeZoneChoices): AppResult<Int> = either {
        val base = app.time.timeZone.get().bind()
        val before = app.time.timeZoneOverrides.get().bind()
        choices.zones
            .filterValues { it.isNotEmpty() && it != base.id && it !in TimeZone.availableZoneIds }
            .map { (day, id) -> ValidationError.Message(fieldName(day), "Choose a time zone from the list for ${day.displayDate()}", id) }
            .toNonEmptyListOrNull()?.let { raise(ValidationError(it)) }

        val chosen = choices.zones.filterValues { it.isNotEmpty() && it != base.id }.mapValues { TimeZone.of(it.value) }
        val after = before - choices.zones.keys + chosen

        val moved = when (choices.events) {
            EventsOnZoneChange.KEEP_MOMENT -> emptyList()
            EventsOnZoneChange.KEEP_CLOCK_TIME ->
                movedEvents(app.events.getAll().bind(), { before[it] ?: base }, { after[it] ?: base })
        }
        moved.filter { event -> event.endTime?.let { it < event.startTime } == true }
            .map {
                val day = it.startTime.dateIn { date -> after[date] ?: base }
                ValidationError.Message(
                    fieldName(day).takeIf { day in choices.zones },
                    "${it.name.ifBlank { "An event" }} would end before it starts. Change its end time first.",
                    "",
                )
            }
            .toNonEmptyListOrNull()?.let { raise(ValidationError(it)) }

        if (moved.isNotEmpty()) app.events.reschedule(moved).bind()
        app.time.timeZoneOverrides.set(after).bind()
        app.screen.syncScheduleSlides().bind()
        moved.size
    }

    companion object {
        /** The name of a day's field in the form. */
        fun fieldName(day: LocalDate) = "zone-$day"

        /** The events that move when their clock times stay and the days' zones change, at their new moments. */
        fun movedEvents(events: List<Event>, before: (LocalDate) -> TimeZone, after: (LocalDate) -> TimeZone): List<Event> {
            fun move(moment: Instant): Instant {
                val day = moment.dateIn(before)
                return if (before(day) == after(day)) moment else moment.toLocalDateTime(before(day)).toInstant(after(day))
            }
            return events
                .map { it to it.copy(startTime = move(it.startTime), endTime = it.endTime?.let(::move)) }
                .filter { (old, new) -> old != new }
                .map { (_, new) -> new }
        }
    }
}
