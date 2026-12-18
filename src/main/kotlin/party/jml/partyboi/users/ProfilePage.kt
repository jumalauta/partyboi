package party.jml.partyboi.users

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.VoteKey
import party.jml.partyboi.voting.VoteKeyType
import party.jml.partyboi.voting.HowToVote
import party.jml.partyboi.voting.VotingRules

/**
 * The user's own profile, on the design system: the account, whether they can vote, and this device's theme.
 * An admin's view of any user, with its rights switches, is UserEditPage, until the admin pages move.
 */
object ProfilePage {
    /** The theme switch's choices, in the design system's values for the ds-theme cookie. */
    val THEMES = listOf("device" to "Same as the device", "light" to "Light", "dark" to "Dark")

    fun render(
        user: User,
        credentials: Form<UserCredentials>,
        voteKeys: List<VoteKey>,
        theme: String,
        rules: VotingRules,
        unconfirmedEmail: String? = null,
        confirmingGivesVote: Boolean = false,
    ) = DsPage("Profile", error = credentials.hasErrors) {
        h1 { +"Profile" }
        div(classes = "split") {
            div {
                section {
                    attributes["aria-labelledby"] = "account-title"
                    h2 { id = "account-title"; +"Account" }
                    // Until the address is confirmed the account says so, with the way to have the link sent again.
                    // It is a standing condition, so a note in the page and not a passing message (P11.8): testers
                    // came here to look for it after the message about the link had gone. It says first that the
                    // address is in use, since a tester read "not confirmed" as "not in use yet".
                    unconfirmedEmail?.let { email ->
                        div {
                            attributes["data-tone"] = "info"
                            attributes["role"] = "note"
                            dsIcon("info-circle")
                            div {
                                p {
                                    +"Mail goes to $email. Open the link we sent there to confirm it’s yours."
                                    if (confirmingGivesVote) +" Confirming it gives you the right to vote."
                                }
                                form(action = "/profile/send-verification", method = FormMethod.post) {
                                    button(type = ButtonType.submit) { +"Send the link again" }
                                }
                            }
                        }
                    }
                    dsForm(
                        url = "/profile",
                        form = credentials,
                        submitLabel = "Save",
                        errorSummary = "Your profile wasn’t saved",
                        autocomplete = mapOf("name" to "username", "password" to "new-password", "password2" to "new-password", "email" to "email"),
                    )
                }
            }
            aside {
                attributes["aria-labelledby"] = "voting-title appearance-title"
                section {
                    attributes["aria-labelledby"] = "voting-title"
                    h2 { id = "voting-title"; +"Voting" }
                    if (voteKeys.isEmpty()) {
                        // The way to the right is on this page or at the organizers: only a ticket has a page of its own
                        p { +"You can’t vote yet. ${HowToVote.of(user, rules).text}" }
                        if (rules.tickets) p { a(href = "/vote/register") { +"Register a vote key" } }
                    } else {
                        p { +"You can vote." }
                        ul { voteKeys.forEach { li { +it.forUser() } } }
                    }
                }
                section {
                    attributes["aria-labelledby"] = "appearance-title"
                    h2 { id = "appearance-title"; +"Appearance" }
                    form(action = "/profile/theme", method = FormMethod.post) {
                        attributes["data-ds-theme"] = ""
                        fieldSet(classes = "row") {
                            legend { +"Theme" }
                            THEMES.forEach { (value, label) ->
                                label {
                                    radioInput(name = "theme") {
                                        this.value = value
                                        checked = value == theme
                                    }
                                    span { +label }
                                }
                            }
                        }
                        button(type = ButtonType.submit) {
                            attributes["data-ds-theme-save"] = ""
                            +"Save"
                        }
                    }
                }
            }
        }
    }

    /** How the user came by a vote key, in their own terms. */
    private fun VoteKey.forUser(): String = when (keyType) {
        VoteKeyType.USER -> "Given when you registered"
        VoteKeyType.IP -> "Given to the party network"
        VoteKeyType.TICKET -> "From the ticket ${id ?: ""}".trim()
        VoteKeyType.EMAIL -> "From your email address ${id ?: ""}".trim()
        VoteKeyType.MANUAL, VoteKeyType.OTHER -> "Given by the organizers"
    }
}
