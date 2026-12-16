package party.jml.partyboi.users

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.voting.VoteKey
import party.jml.partyboi.voting.admin.forAdmin

/** An admin's view of a user: their account, their rights, where their voting rights came from and their email. */
object UserEditPage {
    /** Why no verification email can be sent. */
    const val NO_EMAIL_SERVICE = "This party has no email service, so no email can be sent."

    fun render(
        session: User,
        user: User,
        credentials: Form<UserCredentials>,
        voteKeys: List<VoteKey>,
        emailServiceConfigured: Boolean,
    ) = DsPage(user.name, error = credentials.hasErrors) {
        val self = session.id == user.id
        h1 { +user.name }
        div(classes = "split") {
            div {
                section {
                    attributes["aria-labelledby"] = "account-title"
                    h2 { id = "account-title"; +"Account" }
                    dsForm(
                        url = "/admin/users/${user.id}",
                        form = credentials,
                        submitLabel = "Save",
                        errorSummary = "The user wasn’t saved",
                        autocomplete = mapOf("password" to "new-password", "password2" to "new-password"),
                    )
                }
            }
            aside {
                attributes["aria-labelledby"] = "rights-title keys-title email-title"
                section {
                    attributes["aria-labelledby"] = "rights-title"
                    h2 { id = "rights-title"; +"Rights" }
                    // Saved as soon as a box is ticked. Without scripts, the Save button sends the form.
                    form(action = "/admin/users/${user.id}/rights", method = FormMethod.post) {
                        attributes["data-ds-autosave"] = "send"
                        fieldSet {
                            legend(classes = "visually-hidden") { +"Rights" }
                            label {
                                checkBoxInput(name = "voting") { id = "right-voting"; checked = user.votingEnabled }
                                span {
                                    +"Can vote"
                                    if (user.votingEnabled) small { +"Taking it away removes all of the user’s voting rights" }
                                }
                            }
                            label {
                                checkBoxInput(name = "admin") { id = "right-admin"; checked = user.isAdmin; disabled = self }
                                span {
                                    +"Admin"
                                    if (self) small { +"You can’t take away your own admin rights" }
                                }
                            }
                        }
                        button(type = ButtonType.submit) {
                            attributes["data-ds-autosave-save"] = ""
                            +"Save"
                        }
                    }
                }
                section {
                    attributes["aria-labelledby"] = "keys-title"
                    h2 { id = "keys-title"; +"Voting rights" }
                    if (voteKeys.isEmpty()) p { +"None yet." } else ul { voteKeys.forEach { li { +it.forAdmin() } } }
                }
                section {
                    attributes["aria-labelledby"] = "email-title"
                    h2 { id = "email-title"; +"Email" }
                    if (user.email == null) {
                        p { +"No email address." }
                    } else {
                        p {
                            a(href = "mailto:${user.email}") { +user.email }
                            +(if (user.emailVerified) ", verified" else ", not verified yet")
                        }
                        if (!user.emailVerified) {
                            form(action = "/admin/users/${user.id}/send-verification", method = FormMethod.post) {
                                // Without an email service the button stays, and says why it can't send (P10.9)
                                button(type = ButtonType.submit) {
                                    if (!emailServiceConfigured) {
                                        attributes["aria-disabled"] = "true"
                                        attributes["aria-describedby"] = "send-verification-reason"
                                    }
                                    +"Send a verification email"
                                }
                                if (!emailServiceConfigured) {
                                    small { id = "send-verification-reason"; +NO_EMAIL_SERVICE }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
