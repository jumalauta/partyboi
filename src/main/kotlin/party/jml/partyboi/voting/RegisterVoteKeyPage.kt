package party.jml.partyboi.voting

import kotlinx.html.h1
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

object RegisterVoteKeyPage {
    fun render(form: Form<VoteKeyForm>) = DsPage("Register vote key", error = form.hasErrors, task = true) {
        h1 { +"Register vote key" }
        dsForm(
            url = "/vote/register",
            form = form,
            submitLabel = "Register vote key",
            errorSummary = "The vote key wasn’t registered",
        )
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