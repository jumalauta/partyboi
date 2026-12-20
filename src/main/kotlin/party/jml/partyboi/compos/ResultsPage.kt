package party.jml.partyboi.compos

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.data.Filesize
import party.jml.partyboi.entries.FileDesc
import party.jml.partyboi.entries.Preview
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.dsPreview
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.voting.CompoResult
import java.util.*

data class ResultsPageData(
    val results: List<CompoResult>,
    val previews: Map<UUID, Preview>,
    val files: Map<UUID, FileDesc>,
    val publicCompoIds: Set<UUID>,
)

/**
 * The results, one table for each compo (the design system's Data table, class="lead wrap"): the place, the entry
 * and its points first, so they fit on a phone, then the preview and the download. An admin also sees the
 * compos whose results aren't published, and publishes or hides them here.
 */
object ResultsPage {
    fun render(user: User?, data: ResultsPageData) = DsPage("Results") {
        val groupedResults = CompoResult.groupResults(data.results)
        val isAdmin = user?.isAdmin == true

        header {
            h1 { +"Results" }
            if (groupedResults.keys.any { it.id in data.publicCompoIds }) {
                div {
                    a(href = "/results.txt", classes = "button") {
                        attributes["download"] = ""
                        dsIcon("download")
                        +"Download results"
                    }
                }
            }
        }

        if (groupedResults.isEmpty()) {
            p {
                id = "noResults"
                +"No results are published yet."
            }
        }

        groupedResults.forEach { (compo, results) ->
            val isManual = results.any { it.results.any { r -> r.isManual } }
            val hasTitles = !isManual || results.any { it.results.any { r -> r.title.isNotBlank() } }
            val isPublic = compo.id in data.publicCompoIds
            val headingId = "results-${compo.id}"

            section {
                id = compo.id.toString()
                attributes["aria-labelledby"] = headingId
                header {
                    h2 {
                        id = headingId
                        attributes["data-user-text"] = ""
                        +compo.name
                    }
                    if (isAdmin) {
                        form(method = FormMethod.post, action = "/admin/compos/${compo.id}/publishResults") {
                            input(type = InputType.hidden, name = "publish") { value = (!isPublic).toString() }
                            button(type = ButtonType.submit) {
                                if (isPublic) {
                                    dsIcon("eye-off"); +"Hide results"
                                } else {
                                    dsIcon("eye"); +"Publish results"
                                }
                            }
                        }
                    }
                }
                if (isAdmin && !isPublic) {
                    div {
                        attributes["role"] = "note"
                        dsIcon("eye-off")
                        div { p { +"Only admins see these results until they’re published." } }
                    }
                }
                div {
                    attributes["role"] = "region"
                    attributes["aria-labelledby"] = headingId
                    attributes["tabindex"] = "0"
                    table(classes = "lead wrap stack") {
                        thead {
                            tr {
                                th(classes = "num") { scope = ThScope.col; +"Place" }
                                th { scope = ThScope.col; +"Entry" }
                                th(classes = "num") { scope = ThScope.col; +(if (isManual) "Score" else "Points") }
                                if (!isManual) {
                                    th { scope = ThScope.col; span(classes = "visually-hidden") { +"Preview" } }
                                    th { scope = ThScope.col; +"Download" }
                                }
                            }
                        }
                        tbody {
                            results.forEach { (place, resultsForPlace) ->
                                resultsForPlace.forEach { result -> resultRow(place, result, hasTitles, data) }
                            }
                        }
                    }
                }
                // Every vote of the compo, without the voters
                if (!isManual) {
                    p {
                        a(href = "/results/${compo.id}/votes") {
                            dsIcon("table")
                            +"How the votes were given"
                        }
                    }
                }
            }
        }
    }

    private fun TBODY.resultRow(place: Int, result: CompoResult, hasTitles: Boolean, data: ResultsPageData) {
        val name = if (hasTitles && result.title.isNotBlank()) result.title else result.author
        tr {
            td(classes = "num") { +"$place" }
            th {
                scope = ThScope.row
                attributes["data-user-text"] = ""
                +name
                val byline = listOfNotNull(
                    result.author.takeIf { name != it },
                    "remote".takeIf { result.remote },
                    "AI generated".takeIf { result.aiGenerated },
                )
                if (byline.isNotEmpty()) {
                    +" "
                    small { +byline.joinToString(", ").replaceFirstChar { it.uppercase() } }
                }
                result.info?.let {
                    +" "
                    small { +it }
                }
            }
            if (result.isManual) {
                td(classes = "num") { result.scoreText?.let { +it } }
            } else {
                td(classes = "num") { +"${result.points}" }
                td { data.previews[result.entryId]?.let { dsPreview(it, name) } }
                td {
                    data.files[result.entryId]?.let { file ->
                        a(href = "/entries/download/${file.id}") {
                            attributes["download"] = ""
                            span(classes = "visually-hidden") { attributes["data-user-text"] = ""; +"Download $name, " }
                            +"${file.extension.uppercase()}, ${Filesize.humanFriendly(file.size)}"
                        }
                    }
                }
            }
        }
    }
}
