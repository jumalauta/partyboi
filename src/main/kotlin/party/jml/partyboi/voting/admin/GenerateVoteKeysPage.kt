package party.jml.partyboi.voting.admin

import kotlinx.html.*
import kotlinx.html.stream.createHTML
import party.jml.partyboi.BuildInfo
import party.jml.partyboi.Config
import party.jml.partyboi.auth.User
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Renderable
import party.jml.partyboi.templates.faviconLinks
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

    fun renderTickets(tickets: List<VoteKeyRow>): Renderable = TicketSheet(tickets.mapNotNull { it.key.id })

    /** The tickets to print: a page of its own, outside the design system, as paper has its own typography. */
    private class TicketSheet(val keys: List<String>) : Renderable {
        override fun getContent(user: User?, path: String): String =
            "<!DOCTYPE html>\n" + createHTML().html {
                lang = "en"
                head {
                    meta { charset = "utf-8" }
                    meta { name = "viewport"; content = "width=device-width, initial-scale=1" }
                    title { +"Vote keys - ${Config.get().instanceName}" }
                    faviconLinks()
                    link(rel = "stylesheet", href = BuildInfo.asset("/assets/votekeys.css"), type = "text/css")
                }
                body {
                    header {
                        h1 { +"Vote keys" }
                        p { +"${keys.size} tickets. Print this page and cut along the lines." }
                        p { a(href = "/admin/voting") { +"Back to voting" } }
                    }
                    ul {
                        keys.forEach { li { +it } }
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
