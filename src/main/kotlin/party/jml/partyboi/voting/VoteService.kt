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
import party.jml.partyboi.data.Notice
import party.jml.partyboi.data.Unauthorized
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.VotableEntry
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.system.AppResult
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
            Notice("Points are from $MIN_POINTS to $MAX_POINTS").left()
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

        /** What a saved vote says: its points and its entry, so each vote is told from the one before it. */
        fun saved(points: Int, title: String) = "$points ${if (points == 1) "point" else "points"} to $title."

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