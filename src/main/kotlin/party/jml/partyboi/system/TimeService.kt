package party.jml.partyboi.system

import kotlinx.coroutines.runBlocking
import kotlinx.datetime.*
import kotlinx.datetime.format.DateTimeComponents
import kotlinx.datetime.format.char
import kotlin.time.Clock
import kotlin.time.Instant
import party.jml.partyboi.AppServices
import party.jml.partyboi.AppServicesImpl
import party.jml.partyboi.Service
import java.time.format.DateTimeFormatter
import java.util.Locale.getDefault
import kotlin.time.Duration

val LOCAL_ISO_DATETIME_FORMAT = LocalDateTime.Format {
    date(LocalDate.Formats.ISO)
    char('T')
    hour()
    char(':')
    minute()
    char(':')
    second()
}

val LOCAL_TIME_FORMAT = LocalTime.Format {
    hour()
    char(':')
    minute()
}

class TimeService(app: AppServices) : Service(app) {
    val fallbackTime = Instant.DISTANT_PAST
    val timeZone = property("timeZone", TimeZone.currentSystemDefault())
    val timeZoneOverrides = property<Map<LocalDate, TimeZone>>("timeZoneOverrides", emptyMap())

    /** Now, by the app's clock (AppServices.clock): every server-side "now" comes from here. */
    fun now(): Instant = app.clock.now()

    suspend fun localTime(): LocalDateTime =
        now().toLocalDateTime(timeZone())

    suspend fun isoLocalTime(): String =
        localTime().format(LocalDateTime.Formats.ISO)

    // Resolved against the base configured timezone (not timeZoneAt, which would
    // need today's date and recurse through timeZone()).
    suspend fun today(): LocalDate =
        app.clock.todayIn(timeZone.getOrNull() ?: TimeZone.currentSystemDefault())

    suspend fun timeZone(): TimeZone =
        timeZoneAt(today())

    suspend fun timeZoneAt(date: LocalDate): TimeZone =
        timeZoneOverrides.getOrNull()?.let { it[date] }
            ?: timeZone.getOrNull()
            ?: TimeZone.currentSystemDefault()

    // Whether the timezone has ever been explicitly stored (settings save, template
    // import) as opposed to falling back to the system default. Used to decide if
    // the wizard may autofill the browser's timezone.
    suspend fun isTimeZoneStored(): AppResult<Boolean> =
        app.properties.get("${this::class.simpleName}.timeZone", false).map { it != null }


    companion object {
        /**
         * Now, by the app's clock, for code that has no AppServices at hand (form defaults, signals, formatting).
         * Before the services exist it is the system clock.
         */
        fun now(): Instant = AppServicesImpl.globalInstance?.clock?.now() ?: Clock.System.now()

        fun timeZoneAt(date: LocalDate): TimeZone =
            runBlocking { AppServicesImpl.globalInstance!!.time.timeZoneAt(date) }

        fun timeZone(): TimeZone = runBlocking { AppServicesImpl.globalInstance!!.time.timeZone() }
    }
}

fun LocalDate.displayDate(): String {
    val nameOfDay = dayOfWeek.name
        .lowercase()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(getDefault()) else it.toString() }
    val dateStr = format(LocalDate.Format {
        day()
        char('.')
        monthNumber()
        char('.')
        year()
    })
    return "$nameOfDay $dateStr"
}


fun LocalDateTime.displayTime(): String =
    toJavaLocalDateTime().format(DateTimeFormatter.ofPattern("HH:mm"))

fun Instant.displayTime(tz: TimeZone): String =
    toLocalDateTime(tz).displayTime()

fun Instant.displayDateTime(tz: TimeZone): String {
    val time = toLocalDateTime(tz)
    return "${time.date.displayDate()} ${time.displayTime()}"
}

fun Instant.displayDuration(): String {
    return TimeService.now().minus(this).displayDuration()
}

fun Instant.toDate(): LocalDate = toLocalDateTime(TimeService.timeZone()).date

fun Instant.toIsoString(): String = format(DateTimeComponents.Formats.ISO_DATE_TIME_OFFSET)

fun Instant.toLocalIsoString(): String {
    val date = toLocalDateTime(TimeService.timeZone()).date
    return toLocalDateTime(TimeService.timeZoneAt(date)).format(LOCAL_ISO_DATETIME_FORMAT)
}

// Parse a wall-clock datetime string (no offset, e.g. "2026-07-15T22:00:00") into an
// Instant using the timezone effective on that date, so DST is handled correctly.
fun parseLocalDateTime(value: String): Instant {
    val ldt = LocalDateTime.parse(value, LOCAL_ISO_DATETIME_FORMAT)
    return ldt.toInstant(TimeService.timeZoneAt(ldt.date))
}

// The time of day (e.g. "18:30") in the timezone effective on this instant's date.
fun Instant.toLocalTimeString(): String {
    val date = toLocalDateTime(TimeService.timeZone()).date
    return toLocalDateTime(TimeService.timeZoneAt(date)).time.format(LOCAL_TIME_FORMAT)
}

// Keep this instant's calendar date but replace its time of day (e.g. "18:30").
// Used by inline time-only editing, where the date must not change by accident.
fun Instant.withTimeOfDay(time: String): Instant {
    val date = toLocalDateTime(TimeService.timeZone()).date
    val tz = TimeService.timeZoneAt(date)
    return LocalDateTime(date, LocalTime.parse(time, LOCAL_TIME_FORMAT)).toInstant(tz)
}

fun Instant.utcToTimeZone(tz: TimeZone): Instant = this.toLocalDateTime(tz).toInstant(TimeZone.UTC)

fun Duration.displayDuration(): String {
    if (inWholeSeconds < 60) {
        return "${inWholeSeconds} seconds"
    }
    if (inWholeMinutes < 60) {
        return "${inWholeMinutes} minutes"
    }
    if (inWholeHours < 24) {
        return "${inWholeHours} hours"
    }
    return "${inWholeDays} days"
}