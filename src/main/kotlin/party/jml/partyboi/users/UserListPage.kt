package party.jml.partyboi.users

import kotlinx.html.*
import party.jml.partyboi.auth.DeletionImpact
import party.jml.partyboi.auth.User
import party.jml.partyboi.data.toPercentage
import party.jml.partyboi.templates.DsPage
import java.util.*

object UserListPage {
    /**
     * Every user, each with a tick box. The users ticked can be given voting rights, or deleted after a question.
     * Without scripts the tick boxes are sent as they are, and the buttons are always there.
     */
    fun render(users: List<User>, jmlCaptchaScores: Map<UUID, Double>) = DsPage("Users") {
        h1 { +"Users" }
        form(action = "/admin/users/voting", method = FormMethod.post) {
            id = "selected-users"
            div {
                button(type = ButtonType.submit) {
                    attributes["data-ds-needs-selection"] = "users"
                    +"Give voting rights"
                }
                button(type = ButtonType.submit) {
                    attributes["data-ds-needs-selection"] = "users"
                    attributes["formaction"] = "/admin/users/delete"
                    attributes["formmethod"] = "get"
                    +"Delete"
                }
                small {
                    attributes["data-ds-selection-summary"] = "users"
                    attributes["data-ds-one"] = "{n} user selected"
                    attributes["data-ds-many"] = "{n} users selected"
                }
            }
        }
        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Users"
            attributes["tabindex"] = "0"
            table(classes = "lead") {
                attributes["data-ds-table"] = ""
                attributes["data-ds-key"] = "users"
                thead {
                    tr {
                        th {
                            label {
                                input(type = InputType.checkBox) {
                                    attributes["aria-label"] = "Select all users"
                                    attributes["data-ds-select-all"] = ""
                                }
                            }
                        }
                        th { scope = ThScope.col; +"Name" }
                        th { scope = ThScope.col; +"Email" }
                        th { scope = ThScope.col; +"Rights" }
                        th(classes = "num") { scope = ThScope.col; +"jmlCAPTCHA" }
                    }
                }
                tbody {
                    users.forEach { user ->
                        tr {
                            td {
                                label {
                                    input(type = InputType.checkBox, name = "user") {
                                        value = user.id.toString()
                                        attributes["form"] = "selected-users"
                                        attributes["aria-label"] = "Select ${user.name}"
                                    }
                                }
                            }
                            th {
                                scope = ThScope.row
                                a(href = "/admin/users/${user.id}") { attributes["data-user-text"] = ""; +user.name }
                            }
                            td { user.email?.let { a(href = "mailto:$it") { +it } } }
                            td { +listOfNotNull(if (user.isAdmin) "Admin" else null, if (user.votingEnabled) "Can vote" else null).joinToString(", ") }
                            td(classes = "num") { jmlCaptchaScores[user.id]?.let { +it.toPercentage() } }
                        }
                    }
                }
            }
        }
    }

    /**
     * The question before users are deleted, naming them and what goes with them. The signed-in organiser's own
     * account is never deleted: [kept] says so when it was ticked.
     */
    fun renderDelete(users: List<User>, kept: User?, impact: DeletionImpact) =
        DsPage(deleteTitle(users), task = true) {
            h1 { attributes["data-user-text"] = ""; +deleteTitle(users) }
            if (users.size > 1) {
                ul { users.forEach { li { attributes["data-user-text"] = ""; +it.name } } }
            }
            kept?.let { p { attributes["data-user-text"] = ""; +"You can’t delete your own account, so ${it.name} stays." } }
            p { +(consequences(impact) + "This can’t be undone.") }
            form(action = "/admin/users/delete", method = FormMethod.post) {
                users.forEach { hiddenInput(name = "user") { value = it.id.toString() } }
                div {
                    button(type = ButtonType.submit, classes = "destructive") {
                        +(if (users.size == 1) "Delete user" else "Delete ${users.size} users")
                    }
                    a(href = "/admin/users", classes = "button") { +(if (users.size == 1) "Keep user" else "Keep them") }
                }
            }
        }

    private fun deleteTitle(users: List<User>) =
        if (users.size == 1) "Delete ${users.first().name}?" else "Delete ${users.size} users?"

    private fun consequences(impact: DeletionImpact): String {
        val entries = count(impact.entries, "entry", "entries")
        val votes = count(impact.votes, "vote", "votes")
        return when {
            impact.entries > 0 && impact.votes > 0 -> "Their $entries, with their files, and the $votes they gave are deleted with them. "
            impact.entries > 0 -> "Their $entries, with their files, are deleted with them. "
            impact.votes > 0 -> "The $votes they gave are deleted with them. "
            else -> ""
        }
    }

    fun count(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"
}
