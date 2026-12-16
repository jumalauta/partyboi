package party.jml.partyboi.settings

import arrow.core.raise.either
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Field
import party.jml.partyboi.form.FieldPresentation
import party.jml.partyboi.form.Label
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.system.toDate
import party.jml.partyboi.templates.Accents
import party.jml.partyboi.templates.Theme
import party.jml.partyboi.validation.Min
import party.jml.partyboi.validation.Validateable
import party.jml.partyboi.voting.VotingRules

class SettingsService(app: AppServices) : Service(app) {
    val automaticVoteKeys = property("automaticVoteKeys", AutomaticVoteKeys.DISABLED)
    // Vote keys printed on tickets, which a user types in. On by default, so a party that had them keeps them.
    val voteKeyTickets = property("voteKeyTickets", true)
    val voteKeyEmailList = property("voteKeyEmailList", emptyList<String>())
    val verifiedEmailsOnly = property("verifiedEmailsOnly", true)
    val resultsFileHeader = property("resultsFileHeader", "")
    // An accent of the design system, by name. Stored under its old key: before the design system it held a
    // Pico colour scheme, such as "Blue", which still reads as the nearest accent (Accents.resolve).
    val colorScheme = property("colorScheme", "azure")
    val wizardCompleted = property("wizardCompleted", false)
    val partyStartDate = property<LocalDate?>("partyStartDate", null)
    val partyDays = property("partyDays", 3)

    suspend fun getGeneralSettings() = either {
        GeneralSettings(
            resultsFileHeader = resultsFileHeader.get().bind(),
            colorScheme = Accents.resolve(colorScheme.get().bind()).name,
            timeZone = app.time.timeZone.get().bind(),
            partyStartDate = partyStartDate.get().bind(),
            partyDays = partyDays.get().bind(),
        )
    }

    // The days the party runs on, from the configured start date and length.
    // Empty when the start date has not been set.
    suspend fun partyDates(): AppResult<List<LocalDate>> = either {
        val start = partyStartDate.get().bind() ?: return@either emptyList()
        val days = partyDays.get().bind().coerceAtLeast(1)
        (0 until days).map { start.plus(it, DateTimeUnit.DAY) }
    }

    // Installations that completed the wizard before these settings existed have no
    // party dates; derive them once from the schedule so the day dropdowns work
    // without re-running the wizard. A database with no events is left untouched.
    suspend fun initPartyDatesFromSchedule(): AppResult<Unit> = either {
        if (partyStartDate.get().bind() != null) return@either
        val events = app.events.getAll().bind()
        if (events.isEmpty()) return@either
        val dates = events.flatMap { listOfNotNull(it.startTime.toDate(), it.endTime?.toDate()) }
        val first = dates.min()
        partyStartDate.set(first).bind()
        partyDays.set((first.daysUntil(dates.max()) + 1).coerceAtLeast(1)).bind()
    }

    suspend fun getVoteSettings() = either {
        VoteSettings(
            tickets = voteKeyTickets.get().bind(),
            automaticVoteKeys = automaticVoteKeys.get().bind(),
            listOfEmails = voteKeyEmailList.get().bind().joinToString("\n"),
            verifiedEmailsOnly = verifiedEmailsOnly.get().bind()
        )
    }

    /** The rules that decide who can vote, for the pages that explain them to a user who can't vote yet. */
    suspend fun getVotingRules(): AppResult<VotingRules> = either {
        VotingRules(
            automatic = automaticVoteKeys.get().bind(),
            verifiedEmailsOnly = verifiedEmailsOnly.get().bind(),
            tickets = voteKeyTickets.get().bind(),
            emailServiceConfigured = app.email.isConfigured(),
        )
    }

    suspend fun getTheme() = either {
        Theme(
            accent = Accents.resolve(colorScheme.get().bind()),
        )
    }

    suspend fun saveSettings(settings: GeneralSettings) = either {
        listOf(
            resultsFileHeader.set(settings.resultsFileHeader.trimEnd()),
            colorScheme.set(Accents.resolve(settings.colorScheme).name),
            app.time.timeZone.set(settings.timeZone),
            partyStartDate.set(settings.partyStartDate),
            partyDays.set(settings.partyDays),
        ).bindAll()
    }

    suspend fun saveSettings(settings: VoteSettings) = either {
        val emailServiceConfigured = app.email.isConfigured()
        settings.refusalWithoutEmail(emailServiceConfigured)?.let { raise(it) }

        // Each one saved signals VoteService to grant the rights it gives. The rule goes last, so no grant runs on
        // an older, looser "verified only" or list. Without an email service their fields are disabled and the
        // browser doesn't send them: they keep what they held, ready for when there is one.
        listOfNotNull(
            if (emailServiceConfigured) verifiedEmailsOnly.set(settings.verifiedEmailsOnly) else null,
            if (emailServiceConfigured) voteKeyEmailList.set(
                settings.listOfEmails
                    .split(Regex("\\s+"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            ) else null,
            voteKeyTickets.set(settings.tickets),
            automaticVoteKeys.set(settings.automaticVoteKeys),
        ).bindAll()
    }
}

data class GeneralSettings(
    @Field(label = "results.txt header", presentation = FieldPresentation.monospace)
    val resultsFileHeader: String,
    @Label("Color")
    val colorScheme: String,
    @Label("Time zone")
    val timeZone: TimeZone,
    @Label("Party start date")
    val partyStartDate: LocalDate?,
    @Label("Party length (days)")
    @Min(1)
    val partyDays: Int,
) : Validateable<GeneralSettings>

data class VoteSettings(
    @Label("Vote keys on printed tickets")
    val tickets: Boolean,
    @Label("Who gets voting rights automatically")
    val automaticVoteKeys: AutomaticVoteKeys,
    @Field(
        label = "Email list",
        description = "The addresses that may vote when the list decides, one on each line",
        presentation = FieldPresentation.large,
    )
    val listOfEmails: String,
    @Label("Only once the email address is verified")
    val verifiedEmailsOnly: Boolean,
) : Validateable<VoteSettings> {
    /** A rule that works by email can't be chosen when the party has no email service to confirm addresses with. */
    fun refusalWithoutEmail(emailServiceConfigured: Boolean): ValidationError? =
        if (automaticVoteKeys.needsEmail && !emailServiceConfigured)
            ValidationError("automaticVoteKeys", NEEDS_EMAIL_SERVICE, automaticVoteKeys.name)
        else null

    companion object {
        /** Why an option that works by email can't be chosen. */
        const val NEEDS_EMAIL_SERVICE = "Needs an email service, and this party has none"
    }
}

/** Who gets voting rights without anyone handing them out. The values are stored by name. */
enum class AutomaticVoteKeys(val label: String, val needsEmail: Boolean = false) {
    DISABLED("No one automatically"),
    PER_USER("Everyone who registers"),
    PER_IP_ADDRESS("The first to register from each network address"),
    PER_VERIFIED_EMAIL("Everyone who confirms their email address", needsEmail = true),
    PER_EMAIL("Those whose email address is on the list", needsEmail = true),
}