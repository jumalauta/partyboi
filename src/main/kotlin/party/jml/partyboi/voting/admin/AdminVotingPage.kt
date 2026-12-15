package party.jml.partyboi.voting.admin

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.form.DropdownOption
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.settings.VoteSettings
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.voting.VoteKeyRow
import party.jml.partyboi.voting.VoteKeyType
import kotlinx.datetime.LocalDateTime
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.displayTime

object AdminVotingPage {
    fun render(
        voteKeys: List<VoteKeyRow>,
        users: List<User>,
        settings: Form<VoteSettings>
    ) = DsPage("Vote keys", error = settings.hasErrors) {
        header {
            h1 { +"Vote keys" }
            a(href = "/admin/voting/generate", classes = "button primary") { +"Generate tickets" }
        }
        section {
            attributes["aria-labelledby"] = "settings-title"
            h2 { id = "settings-title"; +"Settings" }
            dsForm(
                url = "/admin/voting/settings",
                form = settings,
                submitLabel = "Save",
                errorSummary = "The settings weren’t saved",
                options = mapOf("automaticVoteKeys" to DropdownOption.fromEnum<AutomaticVoteKeys> { it.label }),
                // Generating tickets leads the page, so saving the settings is a plain button.
                submitButton = { button(type = ButtonType.submit) { +"Save" } },
            )
        }
        val byId = users.associateBy { it.id }
        // Tickets first, a set at a time: they are what an admin prints and hands out.
        voteKeys.filter { it.key.keyType == VoteKeyType.TICKET }.groupBy { it.set }
            .entries.sortedByDescending { it.key ?: "" }
            .forEach { (set, keys) -> voteKeyTable(VoteKeyType.TICKET, keys, byId, set) }
        VoteKeyType.entries.filter { it != VoteKeyType.TICKET }.forEach { type ->
            val keys = voteKeys.filter { it.key.keyType == type }
            if (keys.isNotEmpty()) voteKeyTable(type, keys, byId)
        }
        if (voteKeys.isEmpty()) p { +"No one has a vote key yet." }
    }

    /** A ticket set is named by the local time it was made, in ISO form: shown as the party's other times are. */
    private fun setName(set: String): String =
        runCatching { LocalDateTime.parse(set).let { "${it.date.displayDate()} ${it.displayTime()}" } }.getOrDefault(set)

    private fun FlowContent.voteKeyTable(type: VoteKeyType, keys: List<VoteKeyRow>, users: Map<java.util.UUID, User>, set: String? = null) {
        val titleId = "keys-${type.name.lowercase()}" + (set?.let { "-" + it.filter(Char::isLetterOrDigit) } ?: "")
        // A key of these kinds is the user's own id, so the user is the key.
        val userIsKey = type == VoteKeyType.USER || type == VoteKeyType.MANUAL || type == VoteKeyType.OTHER
        val sorted = keys.sortedWith(compareBy({ it.userId?.let(users::get)?.name?.lowercase() ?: "￿" }, { it.key.id }))
        section {
            attributes["aria-labelledby"] = titleId
            if (set != null) {
                header {
                    h2 { id = titleId; +"Tickets made ${setName(set)}" }
                    a(href = "/admin/voting/print/$set", classes = "button") { +"Print" }
                }
            } else {
                h2 { id = titleId; +type.adminGroup }
            }
            div {
                attributes["role"] = "region"
                attributes["aria-labelledby"] = titleId
                attributes["tabindex"] = "0"
                table(classes = "lead") {
                    thead {
                        tr {
                            th {
                                scope = ThScope.col
                                +when (type) {
                                    VoteKeyType.TICKET -> "Ticket"
                                    VoteKeyType.IP -> "Network address"
                                    VoteKeyType.EMAIL -> "Email"
                                    else -> "User"
                                }
                            }
                            if (!userIsKey) th { scope = ThScope.col; +"User" }
                        }
                    }
                    tbody {
                        sorted.forEach { row ->
                            val user = row.userId?.let(users::get)
                            tr {
                                th {
                                    scope = ThScope.row
                                    if (userIsKey) user?.let { a(href = "/admin/users/${it.id}") { +it.name } }
                                    else code { +(row.key.id ?: "") }
                                }
                                if (!userIsKey) td { user?.let { a(href = "/admin/users/${it.id}") { +it.name } } }
                            }
                        }
                    }
                }
            }
        }
    }
}
