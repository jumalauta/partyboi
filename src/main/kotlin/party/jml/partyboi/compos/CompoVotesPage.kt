package party.jml.partyboi.compos

import kotlinx.html.*
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.CompoBallots
import party.jml.partyboi.voting.CompoResult
import party.jml.partyboi.voting.VoteService

/**
 * How the votes in a compo were given: one row for each voter's ballot, in random order, and one column for each
 * entry, in results order. No voter is named. A skipped entry counts as the middle of the range, so its cell is the
 * design system's filled-in value (`td class="assumed"`), and the page says so in words. The columns are numbered,
 * with a list of the entries as their key, so a ballot fits a phone.
 */
object CompoVotesPage {
    fun render(data: CompoBallots, isAdmin: Boolean) = DsPage("How the votes were given in ${data.compo.name}") {
        val compo = data.compo
        nav {
            attributes["aria-label"] = "Breadcrumb"
            ol {
                li { a(href = "/results") { +"Results" } }
                li { a(href = "/results#${compo.id}") { attributes["data-user-text"] = ""; +compo.name } }
            }
        }
        h1 {
            id = "votes-title"
            attributes["data-user-text"] = ""
            +"How the votes were given in ${compo.name}"
        }
        if (isAdmin && !compo.publicResults) {
            div {
                attributes["role"] = "note"
                dsIcon("eye-off")
                div { p { +"Only admins see these votes until the results are published." } }
            }
        }
        if (data.ballots.isEmpty()) {
            p { +"No one has voted in this compo." }
            return@DsPage
        }
        val mean = VoteService.MEAN_POINTS
        p {
            +(if (data.ballots.size == 1) "1 person voted. " else "${data.ballots.size} people voted. ")
            +"Each row is one voter’s ballot, in random order."
        }
        div(classes = "split") {
            // The key to the columns: titles are too long for a column's header, which keeps the table narrow enough
            // to read a ballot on a phone. Before the table, so on a narrow screen it comes first.
            aside {
                attributes["aria-labelledby"] = "entries-key-title"
                h2 { id = "entries-key-title"; +"Entries" }
                p { +"The columns are numbered in the order of the results." }
                ol {
                    id = "entries-key"
                    data.entries.forEach { (_, entry) ->
                        li {
                            span { attributes["data-user-text"] = ""; +name(entry) }
                            +" "
                            small { +(if (entry.points == 1) "1 point" else "${entry.points} points") }
                        }
                    }
                }
            }
            div {
                if (data.ballots.any { ballot -> ballot.any { !it.given } }) {
                    p { +"A shaded $mean is an entry the voter skipped: it counts as $mean points." }
                }
                div {
                    attributes["role"] = "region"
                    attributes["aria-labelledby"] = "votes-title"
                    attributes["tabindex"] = "0"
                    table(classes = "fit") {
                        thead {
                            tr {
                                th { scope = ThScope.col; +"Voter" }
                                data.entries.forEachIndexed { index, (_, entry) ->
                                    th(classes = "num") {
                                        scope = ThScope.col
                                        +"${index + 1}"
                                        span(classes = "visually-hidden") { attributes["data-user-text"] = ""; +" ${name(entry)}" }
                                    }
                                }
                            }
                        }
                        tbody {
                            data.ballots.forEachIndexed { index, ballot ->
                                tr {
                                    th { scope = ThScope.row; +"${index + 1}" }
                                    ballot.forEach { vote ->
                                        if (vote.given) {
                                            td(classes = "num") { +"${vote.points}" }
                                        } else {
                                            td(classes = "num assumed") {
                                                +"${vote.points}"
                                                span(classes = "visually-hidden") { +", not given" }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun name(entry: CompoResult) = entry.title.ifBlank { entry.author }
}
