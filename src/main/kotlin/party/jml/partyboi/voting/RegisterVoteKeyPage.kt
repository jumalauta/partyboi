package party.jml.partyboi.voting

import kotlinx.html.a
import kotlinx.html.h1
import kotlinx.html.p
import party.jml.partyboi.auth.User
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.validation.MaxLength
import party.jml.partyboi.validation.MinLength
import party.jml.partyboi.validation.Validateable

/** A vote key that no ticket has, or one already used: the same answer for both, so it doesn't say which. */
const val VOTE_KEY_UNKNOWN = "That vote key is unknown or already used. Check the key and enter it again."

/**
 * Where Voting leads a user who can't vote yet: how this party gives the right. While the party prints tickets,
 * it is the form that takes a ticket's vote key. Without them it only says what to do.
 */
object RegisterVoteKeyPage {
    fun render(form: Form<VoteKeyForm>, user: User, rules: VotingRules): DsPage {
        val how = HowToVote.of(user, rules)
        if (!rules.tickets) return DsPage("Voting", task = true) {
            h1 { +"Voting" }
            p { +"You can’t vote yet." }
            p { +how.text }
            if (how.toProfile) p { a(href = "/profile") { +"Go to your profile" } }
        }
        return DsPage("Register vote key", error = form.hasErrors, task = true) {
            h1 { +"Register vote key" }
            p { +how.text }
            if (how.toProfile) p { a(href = "/profile") { +"Go to your profile" } }
            dsForm(
                url = "/vote/register",
                form = form,
                submitLabel = "Register vote key",
                errorSummary = "The vote key wasn’t registered",
            )
        }
    }
}

data class VoteKeyForm(
    @Label("Vote key")
    @MinLength(8)
    @MaxLength(8)
    val code: String
) : Validateable<VoteKeyForm> {
    companion object {
        val Empty: VoteKeyForm = VoteKeyForm(code = "")
    }
}