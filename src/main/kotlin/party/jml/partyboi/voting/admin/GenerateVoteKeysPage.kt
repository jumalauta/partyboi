package party.jml.partyboi.voting.admin

import kotlinx.html.article
import kotlinx.html.li
import kotlinx.html.ul
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import kotlinx.html.a
import kotlinx.html.h1
import kotlinx.html.p
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Page
import party.jml.partyboi.templates.components.cardHeader
import party.jml.partyboi.validation.Max
import party.jml.partyboi.validation.Min
import party.jml.partyboi.validation.Validateable
import party.jml.partyboi.voting.VoteKeyRow

object GenerateVoteKeysPage {
    fun renderForm(form: Form<GenerateVoteKeySettings>) = DsPage("Generate tickets", error = form.hasErrors, task = true) {
        h1 { +"Generate tickets" }
        p { +"Each ticket is a vote key on paper. The tickets of one go form a set, which opens as a sheet to print." }
        dsForm(
            url = "/admin/voting/generate",
            form = form,
            submitLabel = "Generate",
            errorSummary = "No tickets were made",
            actions = { a(href = "/admin/voting") { +"Cancel" } },
        )
    }

    fun renderTickets(tickets: List<VoteKeyRow>) = Page("Print vote keys") {
        article(classes = "votekeys") {
            cardHeader("Vote keys")
            ul {
                tickets.mapNotNull { it.key.id }.forEach {
                    li { +it }
                }
            }
        }
    }

    data class GenerateVoteKeySettings(
        @Label("Number of tickets")
        @Min(1)
        @Max(1000)
        val numberOfKeys: Int,
    ) : Validateable<GenerateVoteKeySettings> {
        companion object {
            val Empty = GenerateVoteKeySettings(72)
        }
    }
}
