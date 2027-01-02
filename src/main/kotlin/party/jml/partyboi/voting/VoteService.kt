package party.jml.partyboi.voting

import arrow.core.*
import arrow.core.raise.either
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.updateAndGet
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.auth.User
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.compos.ResultsFileGenerator
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.data.Notice
import party.jml.partyboi.data.Unauthorized
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.VotableEntry
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.system.AppResult
import java.security.SecureRandom
import java.util.*

class VoteService(app: AppServices) : Service(app) {
    private val repository = VoteRepository(app)
    private val live = MutableStateFlow(LiveVoteState.Empty)

    suspend fun start() {
        app.signals.flow.collect { signal ->
            try {
                // A rule chosen, or the list or its "verified only" changed: give the right to those who now qualify
                if (signal.type == SignalType.propertyUpdated && signal.target in EMAIL_RULE_PROPERTIES) {
                    grantByEmailRule()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (error: Throwable) {
                // A failure while handling one signal must never tear down the collector — that would
                // silently stop automatic vote-key granting for the rest of the process lifetime.
                log.error("Vote signal handling failed for signal {}", signal, error)
            }
        }
    }

    private suspend fun grantByEmailRule() {
        val granted = either {
            when (app.settings.automaticVoteKeys.get().bind()) {
                AutomaticVoteKeys.PER_VERIFIED_EMAIL -> app.voteKeys.grantVotingRightsToVerifiedEmails().bind()
                AutomaticVoteKeys.PER_EMAIL ->
                    app.voteKeys.grantVotingRightsByEmail(app.settings.verifiedEmailsOnly.get().bind()).bind()
                else -> emptyList()
            }
        }
        granted.onLeft { log.error("Failed to grant voting rights by email: {}", it.message) }
    }

    suspend fun castVote(user: User, entryId: UUID, points: Int): AppResult<Unit> =
        if (user.votingEnabled) {
            either {
                val validPoints = validatePoints(points).bind()
                val entry = app.entries.getById(entryId).bind()
                if (isVotingOpen(entry).bind()) {
                    repository.castVote(user.id, entryId, validPoints).bind()
                } else {
                    raise(Notice("Voting on this entry is closed"))
                }
            }
        } else {
            Unauthorized("You can’t vote yet").left()
        }

    suspend fun startLiveVoting(compoId: UUID) {
        either {
            val compo = app.compos.getById(compoId).bind()
            live.emit(LiveVoteState(true, compo, emptyList()))
            app.signals.emit(Signal.liveVotingOpened(compoId))
        }
    }

    suspend fun addEntryToLiveVoting(entry: Entry) {
        live.updateAndGet { it.with(entry) }
        app.signals.emit(Signal.liveVotingEntry(entry.id))
    }

    suspend fun removeEntryFromLiveVoting(entry: Entry) {
        val newState = live.updateAndGet { it.without(entry) }
        newState.entries.lastOrNull()?.let { app.signals.emit(Signal.liveVotingEntry(it.id)) }
    }

    suspend fun closeLiveVoting() {
        live.emit(LiveVoteState.Empty)
        app.signals.emit(Signal.liveVotingClosed())
    }

    fun getLiveVoteState(): LiveVoteState? = if (live.value.open) live.value else null

    suspend fun getVotableEntries(userId: UUID): AppResult<List<VotableEntry>> =
        either {
            val normalVoting = app.entries.getVotableEntries(userId).bind()
            val liveVoting = if (live.value.open) {
                val userVotes = repository.getUserVotes(userId).bind()
                live.value.entries
                    .sortedWith(compareBy({ it.runOrder }, { it.timestamp }))
                    .reversed()
                    .map { entry ->
                        VotableEntry.apply(
                            entry,
                            "Live: ${live.value.compo.name}",
                            live.value.compo.hideAuthor,
                            userVotes.find { it.entryId == entry.id }?.points
                        )
                    }
            } else emptyList()

            liveVoting + normalVoting
        }

    suspend fun getAllVotes(): AppResult<List<VoteRow>> = repository.getAllVotes()

    suspend fun getResults(): AppResult<List<CompoResult>> = either {
        val voteResults = repository.getResults(onlyPublic = false).bind()
        val manualResults = app.manualResults.getResults(onlyPublic = false).bind()
        voteResults + manualResults
    }

    /**
     * How the votes in a compo were given: one ballot for each voter, with their points for each qualified entry in
     * results order. As in the results, a voter who voted in the compo counts as giving [MEAN_POINTS] to an entry they
     * skipped, so each column adds up to the entry's points. The ballots are shuffled on every request and carry no
     * user: ids are time-ordered, so any order derived from them would give voters away.
     *
     * Anyone sees a compo's ballots once its results are published, and admins before that. Otherwise, and for a
     * compo with results entered by hand, the compo isn't found.
     */
    suspend fun getBallots(compoId: UUID, user: User?): AppResult<CompoBallots> = either {
        val compo = app.compos.getById(compoId).bind()
        if (compo.manualResults || !(compo.publicResults || user?.isAdmin == true)) raise(NotFound())
        val results = repository.getResults(onlyPublic = false).bind().filter { it.compoId == compoId }
        val entries = CompoResult.groupResults(results).values.firstOrNull().orEmpty()
            .flatMap { group -> group.results.map { group.place to it } }
        val votes = repository.getCompoVotes(compoId).bind()
        val byVoter = votes.groupBy { it.userId }.values.map { ballot -> ballot.associate { it.entryId to it.points } }
        val ballots = byVoter.map { points ->
            entries.map { (_, entry) ->
                points[entry.entryId]?.let { Ballot(it, given = true) } ?: Ballot(MEAN_POINTS, given = false)
            }
        }
        CompoBallots(compo, entries, ballots.shuffled(SecureRandom()))
    }

    suspend fun getResultsForUser(user: User?): AppResult<List<CompoResult>> =
        either {
            val onlyPublic = user?.let { !it.isAdmin } ?: true
            val voteResults = repository.getResults(onlyPublic = onlyPublic).bind()
            val manualResults = app.manualResults.getResults(onlyPublic = onlyPublic).bind()
            voteResults + manualResults
        }

    suspend fun getResultsFileContent(includeInfo: Boolean, onlyPublic: Boolean = false): AppResult<String> = either {
        val header = app.settings.resultsFileHeader.get().bind()
        val results = if (onlyPublic) {
            repository.getResults(onlyPublic = true).bind() + app.manualResults.getResults(onlyPublic = true).bind()
        } else {
            getResults().bind()
        }
        ResultsFileGenerator.generate(header, results, includeInfo)
    }

    suspend fun deleteAll() = repository.deleteAll()

    private suspend fun isVotingOpen(entry: Entry): AppResult<Boolean> =
        if (!entry.qualified) {
            false.right()
        } else if (live.value.openFor(entry)) {
            true.right()
        } else {
            app.compos.isVotingOpen(entry.compoId)
        }

    private fun validatePoints(points: Int): AppResult<Int> =
        if (points < MIN_POINTS || points > MAX_POINTS) {
            Notice("Rating is from $MIN_POINTS to $MAX_POINTS stars").left()
        } else {
            points.right()
        }

    companion object {
        const val MIN_POINTS = 1
        const val MAX_POINTS = 5

        // Neutral middle of the range. Awarded by getResults() to entries that a voter
        // skipped in a compo they otherwise participated in, so skipping isn't equivalent
        // to voting zero against them.
        const val MEAN_POINTS = (MIN_POINTS + MAX_POINTS) / 2
        val POINT_RANGE = MIN_POINTS..MAX_POINTS

        /** What a saved vote says: its rating and its entry, so each vote is told from the one before it. */
        fun saved(points: Int, title: String) = "$points ${if (points == 1) "star" else "stars"} for $title."

        /** The settings that decide who gets voting rights by email. */
        private val EMAIL_RULE_PROPERTIES = setOf(
            "SettingsService.automaticVoteKeys",
            "SettingsService.voteKeyEmailList",
            "SettingsService.verifiedEmailsOnly",
        )
    }
}

data class LiveVoteState(
    val open: Boolean,
    val compo: Compo,
    val entries: List<Entry>,
) {
    fun openFor(entry: Entry): Boolean =
        open && compo.id == entry.compoId && entries.find { it.id == entry.id } != null

    fun with(entry: Entry) = without(entry).let { it.copy(entries = it.entries + entry) }

    fun without(entry: Entry) = copy(entries = entries.filter { it.id != entry.id })

    companion object {
        val Empty = LiveVoteState(false, Compo.Empty, emptyList())
    }
}

/** A compo's votes as ballots: its entries with their places, in results order, and each voter's points for them. */
data class CompoBallots(
    val compo: Compo,
    val entries: List<Pair<Int, CompoResult>>,
    val ballots: List<List<Ballot>>,
)

/** One voter's points for one entry. Not [given]: the voter skipped it, and it counts as the middle of the range. */
data class Ballot(val points: Int, val given: Boolean)
