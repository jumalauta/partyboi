package party.jml.partyboi.users

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.data.toPercentage
import party.jml.partyboi.templates.DsPage
import java.util.*

object UserListPage {
    fun render(users: List<User>, jmlCaptchaScores: Map<UUID, Double>) = DsPage("Users") {
        h1 { +"Users" }
        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Users"
            attributes["tabindex"] = "0"
            table(classes = "lead") {
                thead {
                    tr {
                        th { scope = ThScope.col; +"Name" }
                        th { scope = ThScope.col; +"Email" }
                        th { scope = ThScope.col; +"Rights" }
                        th(classes = "num") { scope = ThScope.col; +"jmlCAPTCHA" }
                    }
                }
                tbody {
                    users.forEach { user ->
                        tr {
                            th {
                                scope = ThScope.row
                                a(href = "/admin/users/${user.id}") { +user.name }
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
}
