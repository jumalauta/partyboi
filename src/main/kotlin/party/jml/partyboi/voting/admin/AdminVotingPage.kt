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
import party.jml.partyboi.voting.VotingRules
import party.jml.partyboi.templates.dsIcon
import kotlinx.datetime.LocalDateTime
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.system.displayTime

/**
 * Who can vote, and how they get the right: the settings, then everyone's rights grouped by where they came from.
 * Printed tickets show only while the party uses them. The rules that work by email can't be chosen without an
 * email service.
 */
object AdminVotingPage {
    fun render(
        voteKeys: List<VoteKeyRow>,
        users: List<User>,
        settings: Form<VoteSettings>,
        rules: VotingRules,
    ) = DsPage("Voting rights", error = settings.hasErrors) {
        header {
            h1 { +"Voting rights" }
            if (rules.tickets) a(href = "/admin/voting/generate", classes = "button primary") { +"Generate tickets" }
        }
        val byId = users.associateBy { it.id }
        // Tickets first, a set at a time: they are what an admin prints and hands out. Without tickets, those people
        // already entered still give the right: they are a group of their own.
        val ticketSets = if (rules.tickets) {
            voteKeys.filter { it.key.keyType == VoteKeyType.TICKET }.groupBy { it.set }.entries.sortedByDescending { it.key ?: "" }
        } else emptyList()
        val groups = (if (rules.tickets) VoteKeyType.entries.filter { it != VoteKeyType.TICKET } else VoteKeyType.entries)
            .map { type -> type to voteKeys.filter { it.key.keyType == type && (rules.tickets || type != VoteKeyType.TICKET || it.userId != null) } }
            .filter { (_, keys) -> keys.isNotEmpty() }

        // The settings are a form, so the page is one of forms: who can vote is a side column beside it (P7.16)
        div(classes = "split form") {
            div {
                section {
                    attributes["aria-labelledby"] = "settings-title"
                    h2 { id = "settings-title"; +"Settings" }
                    // A rule saved while there was an email service, which no longer has one, gives no one the right
                    if (rules.automatic.needsEmail && !rules.emailServiceConfigured) {
                        div {
                            attributes["data-tone"] = "warning"
                            attributes["role"] = "note"
                            dsIcon("alert-triangle")
                            div {
                                p { +"“${rules.automatic.label}” gives no one voting rights: this party has no email service. Choose another way." }
                            }
                        }
                    }
                    val noEmail = !rules.emailServiceConfigured
                    dsForm(
                        url = "/admin/voting/settings",
                        form = settings,
                        submitLabel = "Save",
                        errorSummary = "The settings weren’t saved",
                        options = mapOf("automaticVoteKeys" to AutomaticVoteKeys.entries.map {
                            val unavailable = it.needsEmail && noEmail
                            DropdownOption(
                                value = it.name,
                                label = it.label,
                                description = if (unavailable) VoteSettings.NEEDS_EMAIL_SERVICE else null,
                                disabled = unavailable,
                            )
                        }),
                        unavailable = if (noEmail) mapOf(
                            "listOfEmails" to VoteSettings.NEEDS_EMAIL_SERVICE,
                            "verifiedEmailsOnly" to VoteSettings.NEEDS_EMAIL_SERVICE,
                        ) else emptyMap(),
                        // Generating tickets leads the page while there are tickets, so saving the settings is a plain button.
                        submitButton = if (rules.tickets) ({ button(type = ButtonType.submit) { +"Save" } }) else null,
                    )
                }
                if (voteKeys.none { it.userId != null }) p { +"No one can vote yet." }
            }
            if (ticketSets.isNotEmpty() || groups.isNotEmpty()) {
                aside {
                    attributes["aria-labelledby"] = (ticketSets.map { (set, _) -> titleId(VoteKeyType.TICKET, set) } +
                            groups.map { (type, _) -> titleId(type, null) }).joinToString(" ")
                    ticketSets.forEach { (set, keys) -> voteKeyTable(VoteKeyType.TICKET, keys, byId, set) }
                    groups.forEach { (type, keys) -> voteKeyTable(type, keys, byId) }
                }
            }
        }
    }

    private fun titleId(type: VoteKeyType, set: String?) =
        "keys-${type.name.lowercase()}" + (set?.let { "-" + it.filter(Char::isLetterOrDigit) } ?: "")

    /** A ticket set is named by the local time it was made, in ISO form: shown as the party's other times are. */
    private fun setName(set: String): String =
        runCatching { LocalDateTime.parse(set).let { "${it.date.displayDate()} ${it.displayTime()}" } }.getOrDefault(set)

    private fun FlowContent.voteKeyTable(type: VoteKeyType, keys: List<VoteKeyRow>, users: Map<java.util.UUID, User>, set: String? = null) {
        val titleId = titleId(type, set)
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
