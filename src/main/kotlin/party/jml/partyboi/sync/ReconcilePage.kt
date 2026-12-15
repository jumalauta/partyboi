package party.jml.partyboi.sync

import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon

/**
 * Pairs that look like one person or entry twice after a sync. Each pair is a table with a column for each copy,
 * the button that keeps a copy under its column, and the button that says they are two different things.
 */
object ReconcilePage {
    fun render(
        entryCandidates: List<DuplicateEntryCandidate>,
        userCandidates: List<DuplicateUserCandidate>,
        tz: TimeZone,
    ) = DsPage("Duplicates") {
        h1 { +"Duplicates" }
        p {
            +"When both servers took submissions before a sync, the same person or entry can be there twice after it. "
            +"Merging keeps one copy and moves the other’s files and votes onto it. Where a voter voted for both, the higher points stay."
        }
        if (userCandidates.isEmpty() && entryCandidates.isEmpty()) {
            p { +"No duplicates are found now." }
            return@DsPage
        }
        div {
            attributes["role"] = "note"
            attributes["data-tone"] = "warning"
            dsIcon("alert-triangle")
            div { p { +"Merging can’t be undone." } }
        }

        if (userCandidates.isNotEmpty()) {
            section {
                attributes["aria-labelledby"] = "accounts-title"
                h2 { id = "accounts-title"; +"Accounts" }
                p { +"Merge accounts before entries, as entries and votes follow their account. The kept account keeps its password, and the other is deleted." }
                div(classes = "sheet") { userCandidates.forEach { candidate ->
                    pair(
                        id = "user-${candidate.a.id}",
                        title = "${candidate.a.name} and ${candidate.b.name}",
                        reason = if (candidate.emailMatch) "The same email address" else "Similar names",
                        rows = listOf(
                            "Name" to (candidate.a.name to candidate.b.name),
                            "Email" to ((candidate.a.email ?: "None") to (candidate.b.email ?: "None")),
                            "From" to (origin(candidate.a.origin) to origin(candidate.b.origin)),
                            "Entries" to (candidate.a.entryCount.toString() to candidate.b.entryCount.toString()),
                            "Votes" to (candidate.a.voteCount.toString() to candidate.b.voteCount.toString()),
                        ),
                        keep = "Keep this account",
                        mergeA = "/sync/reconcile/user/${candidate.a.id}/merge/${candidate.b.id}",
                        mergeB = "/sync/reconcile/user/${candidate.b.id}/merge/${candidate.a.id}",
                        dismiss = "/sync/reconcile/user/${candidate.a.id}/dismiss/${candidate.b.id}",
                    )
                } }
            }
        }

        if (entryCandidates.isNotEmpty()) {
            section {
                attributes["aria-labelledby"] = "entries-title"
                h2 { id = "entries-title"; +"Entries" }
                div(classes = "sheet") { entryCandidates.forEach { candidate ->
                    pair(
                        id = "entry-${candidate.a.id}",
                        title = "${candidate.a.title} in ${candidate.compoName}",
                        reason = if (candidate.checksumMatch) "The same file" else "The same title and author",
                        rows = listOf(
                            "Title" to (candidate.a.title to candidate.b.title),
                            "Author" to (candidate.a.author to candidate.b.author),
                            "Submitted by" to (candidate.a.userName to candidate.b.userName),
                            "From" to (origin(candidate.a.origin) to origin(candidate.b.origin)),
                            "Submitted" to (candidate.a.timestamp.displayDateTime(tz) to candidate.b.timestamp.displayDateTime(tz)),
                            "Votes" to (candidate.a.voteCount.toString() to candidate.b.voteCount.toString()),
                            "Files" to (candidate.a.fileCount.toString() to candidate.b.fileCount.toString()),
                        ),
                        keep = "Keep this copy",
                        mergeA = "/sync/reconcile/entry/${candidate.a.id}/merge/${candidate.b.id}",
                        mergeB = "/sync/reconcile/entry/${candidate.b.id}/merge/${candidate.a.id}",
                        dismiss = "/sync/reconcile/entry/${candidate.a.id}/dismiss/${candidate.b.id}",
                    )
                } }
            }
        }
    }

    private fun origin(origin: String?) = origin ?: "This server"

    private fun FlowContent.pair(
        id: String,
        title: String,
        reason: String,
        rows: List<Pair<String, Pair<String, String>>>,
        keep: String,
        mergeA: String,
        mergeB: String,
        dismiss: String,
    ) {
        val titleId = "$id-title"
        // A row of the sheet: the pair's name and why it looks like one, then the two copies side by side
        section {
            attributes["aria-labelledby"] = titleId
            div {
                h3 { this.id = titleId; attributes["data-user-text"] = ""; +title }
                small { +reason }
            }
            div {
                div {
                    attributes["role"] = "region"
                    attributes["aria-labelledby"] = titleId
                    attributes["tabindex"] = "0"
                    table {
                        thead {
                            tr {
                                td {}
                                th { scope = ThScope.col; +"First copy" }
                                th { scope = ThScope.col; +"Second copy" }
                            }
                        }
                        tbody {
                            rows.forEach { (name, values) ->
                                tr {
                                    th { scope = ThScope.row; +name }
                                    td { attributes["data-user-text"] = ""; +values.first }
                                    td { attributes["data-user-text"] = ""; +values.second }
                                }
                            }
                        }
                        tfoot {
                            tr {
                                td {}
                                td { form(method = FormMethod.post, action = mergeA) { button(type = ButtonType.submit) { +keep } } }
                                td { form(method = FormMethod.post, action = mergeB) { button(type = ButtonType.submit) { +keep } } }
                            }
                        }
                    }
                }
                form(method = FormMethod.post, action = dismiss) {
                    div { button(type = ButtonType.submit) { +"Not the same" } }
                }
            }
        }
    }
}
