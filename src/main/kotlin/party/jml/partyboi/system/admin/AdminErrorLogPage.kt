package party.jml.partyboi.system.admin

import kotlinx.datetime.TimeZone
import kotlinx.html.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import party.jml.partyboi.system.ErrorRow
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage

/**
 * The server's errors, by the key an error page shows to whoever met it, so an admin can find the one they're
 * told about.
 */
object AdminErrorLogPage {
    fun renderList(errors: List<ErrorRow>, tz: TimeZone) = DsPage("Error log") {
        h1 { +"Error log" }
        if (errors.isEmpty()) {
            p { +"No errors yet." }
            return@DsPage
        }
        div {
            attributes["role"] = "region"
            attributes["aria-label"] = "Errors"
            attributes["tabindex"] = "0"
            table(classes = "lead wrap") {
                thead {
                    tr {
                        th { scope = ThScope.col; +"Error" }
                        th { scope = ThScope.col; +"Time" }
                        th { scope = ThScope.col; +"Message" }
                    }
                }
                tbody {
                    errors.forEach { error ->
                        tr {
                            th { scope = ThScope.row; a(href = "/admin/errors/${error.id}") { code { +error.key } } }
                            td { +error.time.displayDateTime(tz) }
                            td { attributes["data-user-text"] = ""; +error.message }
                        }
                    }
                }
            }
        }
    }

    fun renderStackTrace(error: ErrorRow, tz: TimeZone) = DsPage("Error ${error.key}") {
        h1 { +"Error ${error.key}" }
        dl {
            dt { +"Time" }; dd { +error.time.displayDateTime(tz) }
            dt { +"Message" }; dd { attributes["data-user-text"] = ""; +error.message }
        }
        error.trace?.let { trace ->
            section {
                attributes["aria-labelledby"] = "trace-title"
                h2 { id = "trace-title"; +"Stack trace" }
                preRegion(trace, "trace-title")
            }
        }
        error.context?.let { ctx ->
            section {
                attributes["aria-labelledby"] = "context-title"
                h2 { id = "context-title"; +"Request" }
                renderJson(ctx, "context-title")
            }
        }
    }
}

/**
 * Text that keeps its lines, such as a stack trace: it scrolls in a region of its own, named by its heading, so the
 * page never scrolls sideways and the keyboard can scroll it.
 */
fun FlowContent.preRegion(text: String, labelledBy: String) {
    pre {
        attributes["role"] = "region"
        attributes["aria-labelledby"] = labelledBy
        attributes["tabindex"] = "0"
        attributes["data-user-text"] = ""
        +text
    }
}

fun FlowContent.renderJson(json: String, labelledBy: String) {
    val element = Json.parseToJsonElement(json)
    preRegion(prettyJsonFormat.encodeToString(JsonElement.serializer(), element), labelledBy)
}

@OptIn(ExperimentalSerializationApi::class)
val prettyJsonFormat = Json {
    prettyPrint = true
    prettyPrintIndent = "  "
}
