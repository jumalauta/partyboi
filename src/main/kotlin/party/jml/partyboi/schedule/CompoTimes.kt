package party.jml.partyboi.schedule

import arrow.core.raise.either
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.triggers.CloseVotingForAllCompos
import party.jml.partyboi.triggers.OpenCloseSubmitting
import party.jml.partyboi.triggers.OpenCloseVoting
import party.jml.partyboi.triggers.TriggerRow
import java.util.*
import kotlin.time.Instant

/** What an event in the schedule means for a compo. */
enum class CompoMoment { ENTRIES_OPEN, ENTRIES_CLOSE, SHOWN, VOTING_OPENS, VOTING_CLOSES }

/**
 * What the schedule means for the compos: the event each compo is held in, chosen in its settings, and what the
 * events' triggers do to it: close its entries, open and close its voting. Only what people may see counts: a disabled
 * trigger, an event left out of the public schedule and a compo only organisers see are never named.
 */
class CompoTimes(events: List<Event>, triggers: List<TriggerRow>, compos: List<Compo>) {
    private val shown = compos.filter { it.visible }
    private val shownById = shown.associateBy { it.id }
    private val publicEvents = events.filter { it.visible }
    private val eventsById = publicEvents.associateBy { it.id }
    private val eventsBySignal = publicEvents.associateBy { it.signal().toString() }

    private val fromTriggers: List<Triple<UUID, CompoMoment, Compo>> = triggers
        .filter { it.enabled }
        .flatMap { row ->
            val event = eventsBySignal[row.signal] ?: return@flatMap emptyList()
            when (val action = row.getAction().getOrNull()) {
                is OpenCloseSubmitting -> listOfNotNull(shownById[action.compoId]?.let {
                    Triple(event.id, if (action.open) CompoMoment.ENTRIES_OPEN else CompoMoment.ENTRIES_CLOSE, it)
                })

                is OpenCloseVoting -> listOfNotNull(shownById[action.compoId]?.let {
                    Triple(event.id, if (action.open) CompoMoment.VOTING_OPENS else CompoMoment.VOTING_CLOSES, it)
                })

                is CloseVotingForAllCompos -> shown.map { Triple(event.id, CompoMoment.VOTING_CLOSES, it) }
                else -> emptyList()
            }
        }

    private val heldIn: List<Triple<UUID, CompoMoment, Compo>> = shown.mapNotNull { compo ->
        compo.eventId?.takeIf { it in eventsById }?.let { Triple(it, CompoMoment.SHOWN, compo) }
    }

    /** Each public event's moments, by the event's id, in the compos' order. */
    private val moments: Map<UUID, List<Pair<CompoMoment, Compo>>> = (heldIn + fromTriggers)
        .distinct()
        .groupBy({ it.first }) { it.second to it.third }
        .mapValues { (_, list) -> list.sortedBy { (_, compo) -> shown.indexOf(compo) } }

    private val closesAllVoting: Set<UUID> = triggers
        .filter { it.enabled && it.getAction().getOrNull() is CloseVotingForAllCompos }
        .mapNotNull { eventsBySignal[it.signal]?.id }
        .toSet()

    /** When each moment of [compo] comes next, from [now] on. */
    fun of(compo: Compo, now: Instant): Map<CompoMoment, Event> =
        moments.entries
            .flatMap { (eventId, list) ->
                list.filter { it.second.id == compo.id }.map { it.first to eventsById.getValue(eventId) }
            }
            .filter { (_, event) -> event.startTime >= now }
            .sortedBy { (_, event) -> event.startTime }
            .distinctBy { it.first }
            .toMap()

    /**
     * What [event] means for the compos, in a sentence or two, or null when nothing. The voting of a compo held in the
     * event opens with it, so that goes without saying.
     */
    fun describe(event: Event): String? {
        val list = moments[event.id] ?: return null
        fun names(moment: CompoMoment) = list.filter { it.first == moment }.map { it.second.name }
        val held = names(CompoMoment.SHOWN)
        val opening = names(CompoMoment.ENTRIES_OPEN)
        val closing = names(CompoMoment.ENTRIES_CLOSE)
        val votingOpens = names(CompoMoment.VOTING_OPENS) - held.toSet()
        val votingCloses = names(CompoMoment.VOTING_CLOSES)
        return buildList {
            if (held.isNotEmpty() && closing == held) {
                add("${held.joined()} ${held.isAre()} shown, and ${if (held.size == 1) "its" else "their"} entries close.")
            } else {
                if (held.isNotEmpty()) add("${held.joined()} ${held.isAre()} shown.")
                if (closing.isNotEmpty()) add("Entries to ${closing.joined()} close.")
            }
            if (opening.isNotEmpty()) add("Entries to ${opening.joined()} open.")
            if (votingOpens.isNotEmpty()) add("Voting opens in ${votingOpens.joined()}.")
            if (event.id in closesAllVoting) add("Voting closes in every compo.")
            else if (votingCloses.isNotEmpty()) add("Voting closes in ${votingCloses.joined()}.")
        }.joinToString(" ").ifEmpty { null }
    }

    companion object {
        suspend fun load(app: AppServices): AppResult<CompoTimes> = either {
            CompoTimes(app.events.getAll().bind(), app.triggers.getAllTriggers().bind(), app.compos.getAllCompos().bind())
        }

        private fun List<String>.isAre() = if (size == 1) "is" else "are"

        private fun List<String>.joined(): String = when (size) {
            1 -> first()
            else -> dropLast(1).joinToString(", ") + " and " + last()
        }
    }
}
