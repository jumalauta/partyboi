package party.jml.partyboi.voting

import kotlinx.html.*
import party.jml.partyboi.entries.Preview
import party.jml.partyboi.entries.VotableEntry
import party.jml.partyboi.entries.byline
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.dsPreview
import party.jml.partyboi.templates.dsIcon

/**
 * Voting, on the design system: each compo open for voting as a sheet of its entries, under a line that says the
 * scale, with the points as a row of chips that saves as soon as one is chosen. The page refreshes itself when
 * voting opens or closes, or a live vote shows a new entry, keeping the voter's place.
 */
object UserVotingPage {
    fun render(
        entries: List<VotableEntry>,
        previews: List<Preview>,
        liveVote: LiveVoteState?,
    ) = DsPage(
        "Voting",
        mainAttributes = mapOf(
            "data-ds-refresh" to "/signals/${SignalType.vote} /signals/${SignalType.liveVote}",
            "data-ds-refresh-said" to "The entries to vote on changed.",
        ),
    ) {

        header { h1 { +"Voting" } }

        liveVote?.takeIf { it.entries.isEmpty() }?.let { live ->
            div {
                attributes["role"] = "note"
                dsIcon("player-play")
                div { p { attributes["data-user-text"] = ""; +"Live voting for ${live.compo.displayName} begins soon. The entries appear here as they are shown." } }
            }
        }

        div(classes = "split") {
            div {
                if (entries.isEmpty() && liveVote == null) {
                    p { id = "nothingToVote"; +"Nothing to vote on right now." }
                }
                entries.groupBy { it.compoId to it.compoName }.forEach { (key, compoEntries) ->
                    val (compoId, compoName) = key
                    val isLiveVote = compoId == liveVote?.compo?.id
                    section {
                        attributes["aria-labelledby"] = "compo-$compoId"
                        h2 { id = "compo-$compoId"; attributes["data-user-text"] = ""; +compoName }
                        // The scale where each compo's voting starts, wherever the voter lands. A party's results are
                        // places, where 1 is the best, so the chips alone can read the wrong way round.
                        p { +"Give each entry ${VoteService.MIN_POINTS} (worst) to ${VoteService.MAX_POINTS} (best) points." }
                        div(classes = "sheet") {
                            compoEntries.forEachIndexed { index, entry ->
                                val number = if (isLiveVote) compoEntries.size - index else index + 1
                                entryRow(entry, number, if (isLiveVote) null else previews.find { it.entryId == entry.entryId })
                            }
                        }
                    }
                }
            }

            aside {
                attributes["aria-labelledby"] = "how-voting-works"
                section {
                    attributes["aria-labelledby"] = "how-voting-works"
                    h2 { id = "how-voting-works"; +"How voting works" }
                    ul {
                        li { +"The vote is saved as soon as you choose." }
                        li { +"You can change a vote while voting is open." }
                        li { +"Once you vote on any entry in a compo, every other entry there gets ${VoteService.MEAN_POINTS} points from you. Skipping an entry isn’t voting against it." }
                        li { +"Vote on nothing in a compo and you give it no points." }
                    }
                }
            }
        }
    }

    private fun FlowContent.entryRow(entry: VotableEntry, number: Int, preview: Preview?) {
        section {
            id = "entry-${entry.entryId}"
            attributes["aria-labelledby"] = "entry-${entry.entryId}-name"
            div {
                h3 {
                    id = "entry-${entry.entryId}-name"
                    attributes["data-user-text"] = ""
                    +"$number. ${entry.title}"
                }
                val by = byline(if (entry.hideAuthor) "" else entry.author, entry.remote, entry.aiGenerated).removePrefix(", ")
                if (by.isNotEmpty()) small { attributes["data-user-text"] = ""; +by.replaceFirstChar { it.uppercase() } }
                entry.info?.takeIf { it.isNotBlank() }?.let { small { attributes["data-user-text"] = ""; +it } }
                preview?.let { dsPreview(it, entry.title) }
            }
            div {
                form(method = FormMethod.post, action = "/vote/${entry.entryId}") {
                    attributes["data-ds-autosave"] = "send"
                    fieldSet(classes = "row") {
                        legend(classes = "visually-hidden") { attributes["data-user-text"] = ""; +"Points for ${entry.title}" }
                        for (points in VoteService.POINT_RANGE) {
                            label {
                                input(type = InputType.radio, name = "points") {
                                    id = "entry-${entry.entryId}-$points"
                                    value = "$points"
                                    checked = entry.points == points
                                    // Each option says what it saved, so a second vote doesn't read as the first
                                    attributes["data-ds-autosave-saved"] = VoteService.saved(points, entry.title)
                                }
                                span { +"$points" }
                            }
                        }
                    }
                    button(type = ButtonType.submit) {
                        attributes["data-ds-autosave-save"] = ""
                        +"Save vote"
                    }
                }
            }
        }
    }
}
