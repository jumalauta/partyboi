package party.jml.partyboi.sync

import kotlinx.html.*
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.system.admin.preRegion
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage
import java.net.URI

/**
 * Syncing with another Partyboi server: the actions and their log in the main column, and in the side column the
 * server this one syncs with and whether others may sync with this one.
 */
object SyncPage {
    fun render(
        apiKey: String?,
        canSync: Boolean,
        remote: Form<RemoteInstance>,
        syncLog: List<SyncLogEntry>,
        duplicateCandidates: Int,
    ) = DsPage("Sync", error = remote.hasErrors) {
        h1 { +"Sync" }
        p {
            +"Sync copies data and files between two Partyboi servers: the entries from a server used before the party, "
            +"and the results back to it after."
        }
        div(classes = "split") {
            div {
                if (canSync) {
                    section {
                        attributes["aria-labelledby"] = "now-title"
                        h2 { id = "now-title"; +"Sync now" }
                        p {
                            +"Both directions copy every table and the files the other side lacks, in the background. "
                            +"Rows that share an id are overwritten where they arrive, so send only from the server that holds the current data."
                        }
                        form(method = FormMethod.post, action = "/sync/download") {
                            div {
                                button(type = ButtonType.submit) { +"Download from the remote" }
                                button(type = ButtonType.submit) {
                                    formAction = "/sync/upload"
                                    +"Upload to the remote"
                                }
                            }
                        }
                    }
                }
                section {
                    attributes["aria-labelledby"] = "duplicates-title"
                    h2 { id = "duplicates-title"; +"Duplicates" }
                    p {
                        +"When both servers took submissions before a sync, the same entry or person can be there twice after it. "
                        when (duplicateCandidates) {
                            0 -> +"None are found now."
                            1 -> a(href = "/sync/reconcile") { +"Review the possible duplicate" }
                            else -> a(href = "/sync/reconcile") { +"Review $duplicateCandidates possible duplicates" }
                        }
                    }
                }
                if (syncLog.isNotEmpty()) log(syncLog)
            }
            aside {
                section {
                    attributes["aria-labelledby"] = "remote-title"
                    h2 { id = "remote-title"; +"Remote" }
                    p { +"The server this one syncs with, and the token made on its sync page." }
                    dsForm(
                        url = "/sync/remote",
                        form = remote,
                        submitLabel = "Save",
                        errorSummary = "The remote wasn’t saved",
                        submitButton = { button(type = ButtonType.submit) { +"Save" } },
                    )
                }
                section {
                    attributes["aria-labelledby"] = "others-title"
                    h2 { id = "others-title"; +"Syncing with this server" }
                    p { +"Anyone with this server’s address and its token can read and change its data through sync." }
                    p {
                        +(if (apiKey == null) "It’s off: no other server can reach this one."
                        else "It’s on. A new token stops the current one from working.")
                    }
                    form(action = "/sync/new-token", method = FormMethod.post) {
                        div {
                            button(type = ButtonType.submit) {
                                +(if (apiKey == null) "Turn on and make a token" else "Make a new token")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun FlowContent.log(syncLog: List<SyncLogEntry>) {
        val tz = TimeService.timeZone()
        section {
            attributes["aria-labelledby"] = "log-title"
            h2 { id = "log-title"; +"Log" }
            div {
                attributes["role"] = "region"
                attributes["aria-labelledby"] = "log-title"
                attributes["tabindex"] = "0"
                table(classes = "lead wrap") {
                    thead {
                        tr {
                            th { scope = ThScope.col; +"Step" }
                            th { scope = ThScope.col; +"State" }
                            th { scope = ThScope.col; +"Started" }
                            th { scope = ThScope.col; +"Finished" }
                        }
                    }
                    tbody {
                        syncLog.forEach { entry ->
                            tr {
                                th {
                                    scope = ThScope.row
                                    attributes["data-user-text"] = ""
                                    +entry.description
                                    entry.error?.let { +" "; small { +it } }
                                }
                                td {
                                    +when {
                                        !entry.hasEnded -> "Running"
                                        entry.isSuccess -> "Done"
                                        else -> "Failed"
                                    }
                                }
                                td { +entry.startTime.displayDateTime(tz) }
                                td { entry.endTime?.let { +it.displayDateTime(tz) } }
                            }
                        }
                    }
                }
            }
        }
    }

    fun renderNewToken(host: URI, token: String) = DsPage("A new token") {
        h1 { +"A new token" }
        p { +"Enter these on the other server’s sync page, under Remote. The token shows only here: if it’s lost, make a new one." }
        dl {
            dt { +"Address" }
            dd { code { +host.toString() } }
            dt { id = "token-term"; +"Token" }
            // Longer than the column: it keeps its one line and scrolls, so it is copied whole
            dd { preRegion(token, "token-term") }
        }
        p { a(href = "/sync", classes = "button primary") { +"Done" } }
    }
}
