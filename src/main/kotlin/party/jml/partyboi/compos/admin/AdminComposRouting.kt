package party.jml.partyboi.compos.admin

import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.html.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.pre
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.auth.adminApiRouting
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.compos.*
import party.jml.partyboi.data.*
import party.jml.partyboi.entries.respondFileShow
import party.jml.partyboi.entries.respondNamedFileDownload
import party.jml.partyboi.form.Form
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage
import party.jml.partyboi.templates.respondToForm
import java.nio.file.Path
import java.util.*
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.math.roundToInt

fun Application.configureAdminComposRouting(app: AppServices) {

    suspend fun renderAdminComposPage(
        newCompoForm: Form<NewCompo>? = null,
        generalRulesForm: Form<GeneralRules>? = null,
    ) = either {
        AdminComposPage.render(
            newCompoForm = newCompoForm ?: Form(NewCompo::class, NewCompo.Empty, initial = true),
            generalRulesForm = generalRulesForm ?: Form(
                GeneralRules::class,
                app.compos.generalRules.get().bind(),
                initial = true
            ),
            compos = app.compos.getAllCompos().bind(),
            entries = app.entries.getAllEntriesByCompo().bind(),
            manualResultCounts = app.manualResults.countByCompo().bind(),
        )
    }

    suspend fun renderAdminEditCompoPage(
        compoId: AppResult<UUID>,
        activeTab: CompoTab = CompoTab.SETTINGS,
        compoForm: Form<Compo>? = null,
        manualResultForm: Form<NewManualResult>? = null,
        editManualResultId: String? = null,
    ) = either {
        val id = compoId.bind()
        val compo = compoForm?.data ?: app.compos.getById(id).bind()
        // Entries / results are needed for the second tab's badge count regardless of
        // which tab is active; the heavier per-entry file & preview lookups are only
        // needed to render the entries table itself.
        val entries = if (compo.manualResults) emptyList() else app.entries.getEntriesForCompo(id).bind()
        val showEntries = activeTab == CompoTab.ENTRIES && !compo.manualResults
        val files = if (showEntries) app.entries.getLatestFilesByCompo(id).bind() else emptyMap()
        val previews = if (showEntries) app.previews.getEntryPreviews(entries) else emptyList()
        AdminEditCompoPage.render(
            compoForm = compoForm ?: Form(Compo::class, compo, initial = true),
            state = app.compos.getById(id).bind(),
            entries = entries,
            files = files,
            previews = previews.associateBy { it.entryId },
            manualResults = if (compo.manualResults) app.manualResults.getByCompoId(id).bind() else emptyList(),
            manualResultForm = manualResultForm,
            editManualResultId = editManualResultId,
            activeTab = activeTab,
        )
    }

    adminRouting {
        val redirectionToCompos = Redirection("/admin/compos")

        get("/admin/compos") {
            call.respondEither { renderAdminComposPage().bind() }
        }

        post("/admin/compos") {
            call.processForm<NewCompo>(
                { app.compos.add(it).map { redirectionToCompos }.bind() },
                { renderAdminComposPage(newCompoForm = it).bind() }
            )
        }

        // The results page's own button: a form, so it works without the script, and the page says what changed.
        post("/admin/compos/{id}/publishResults") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val id = call.parameterUUID("id").bind()
                val publish = call.receiveParameters()["publish"] == "true"
                setResultsPublic(app, id, publish).bind()
                val compo = app.compos.getById(id).bind()
                app.messages.sendMessage(
                    user.id, MessageType.SUCCESS,
                    if (publish) "Results of ${compo.name} published" else "Results of ${compo.name} hidden",
                ).bind()
                Redirection("/results#$id")
            }
        }

        post("/admin/compos/generalRules") {
            call.processForm<GeneralRules>(
                {
                    app.compos.generalRules.set(it)
                    redirectionToCompos
                },
                { renderAdminComposPage(generalRulesForm = it).bind() }
            )
        }

        get("/admin/compos/{id}") {
            call.respondEither {
                renderAdminEditCompoPage(call.parameterUUID("id"), CompoTab.SETTINGS).bind()
            }
        }

        // Second tab (entries for normal compos, results for manual ones). Both render the
        // same tab; the page branches on the compo type.
        get("/admin/compos/{id}/entries") {
            call.respondEither {
                renderAdminEditCompoPage(call.parameterUUID("id"), CompoTab.ENTRIES).bind()
            }
        }

        get("/admin/compos/{id}/results") {
            call.respondEither {
                renderAdminEditCompoPage(call.parameterUUID("id"), CompoTab.ENTRIES).bind()
            }
        }

        post("/admin/compos/{id}") {
            call.processForm<Compo>(
                { compo -> app.compos.update(compo).map { Redirection("/admin/compos/${compo.id}") }.bind() },
                { renderAdminEditCompoPage(call.parameterUUID("id"), CompoTab.SETTINGS, compoForm = it).bind() }
            )
        }

        post("/admin/compos/{id}/manual-results") {
            val compoId = call.parameterUUID("id")
            val redirectToResults = Redirection("/admin/compos/${call.parameters["id"]}/results")
            call.processForm<NewManualResult>(
                {
                    val id = compoId.bind()
                    app.manualResults.add(it.copy(compoId = id)).bind()
                    redirectToResults
                },
                { renderAdminEditCompoPage(compoId, CompoTab.ENTRIES, manualResultForm = it).bind() }
            )
        }

        get("/admin/compos/{id}/manual-results/{rid}") {
            call.respondEither {
                val compoId = call.parameterUUID("id")
                val cid = compoId.bind()
                val resultId = call.parameterUUID("rid").bind()
                val result = app.manualResults.getByCompoId(cid).bind()
                    .find { it.id == resultId } ?: raise(NotFound("Manual result"))
                renderAdminEditCompoPage(
                    compoId = compoId,
                    activeTab = CompoTab.ENTRIES,
                    manualResultForm = Form(
                        NewManualResult::class,
                        NewManualResult(
                            title = result.title,
                            author = result.author,
                            scoreText = result.scoreText,
                            screenComment = result.screenComment ?: "",
                            compoId = cid,
                        ),
                        initial = true,
                    ),
                    editManualResultId = resultId.toString(),
                ).bind()
            }
        }

        post("/admin/compos/{id}/manual-results/{rid}") {
            val compoId = call.parameterUUID("id")
            val resultId = call.parameterUUID("rid")
            val redirectToResults = Redirection("/admin/compos/${call.parameters["id"]}/results")
            call.processForm<NewManualResult>(
                {
                    val cid = compoId.bind()
                    val rid = resultId.bind()
                    val existing = app.manualResults.getByCompoId(cid).bind()
                        .find { it.id == rid } ?: raise(NotFound("Manual result"))
                    app.manualResults.update(
                        ManualResult(
                            id = rid,
                            compoId = cid,
                            title = it.title,
                            author = it.author,
                            scoreText = it.scoreText,
                            screenComment = it.screenComment.takeIf { s -> s.isNotBlank() },
                            position = existing.position,
                        )
                    ).bind()
                    redirectToResults
                },
                { formWithErrors ->
                    renderAdminEditCompoPage(
                        compoId = compoId,
                        activeTab = CompoTab.ENTRIES,
                        manualResultForm = formWithErrors,
                        editManualResultId = call.parameters["rid"],
                    ).bind()
                }
            )
        }

        // A compo's phase and whether it is shown, from its row in the compo list or the State form of its page.
        // The design system's autosave sends it as soon as a field changes. Opening entries, voting or results
        // also shows the compo, whatever the box said.
        post("/admin/compos/{id}/state") {
            val compoId = call.parameterUUID("id")
            val params = call.receiveParameters()
            val result = either {
                val compo = app.compos.getById(compoId.bind()).bind()
                val phase = CompoPhase.fromValue(params["phase"]) ?: raise(Notice("Choose a phase"))
                if (phase !in CompoPhase.choicesFor(compo)) {
                    raise(Notice("A compo with results entered by hand has no entries or voting"))
                }
                val current = CompoPhase.of(compo)
                if (phase != current) setPhase(app, compo, phase).bind()
                val shown = params["shown"] != null
                if ((phase == current || phase == CompoPhase.CLOSED) && shown != compo.visible) {
                    app.compos.setVisible(compo.id, shown).bind()
                }
                app.signals.emit(Signal.compoStateChanged(compo.id))
                "${compo.name} saved"
            }
            val back = if (params["from"] == "page") "/admin/compos/${call.parameters["id"]}" else "/admin/compos"
            call.respondToForm(app, result, back)
        }

        // An entry's row on its compo's page: its length, whether it qualified, and whether its entrant can still
        // change it. Sent by autosave as soon as a field changes, or by the row's Save button with scripts off.
        post("/admin/compos/entries/{id}/state") {
            val entryId = call.parameterUUID("id")
            val params = call.receiveParameters()
            var back = "/admin/compos"
            val result = either {
                val entry = app.entries.getById(entryId.bind()).bind()
                back = "/admin/compos/${entry.compoId}/entries#entry-${entry.id}"
                val length = parseLength(params["duration"]).bind()
                if (length != entry.duration?.roundToInt()) app.entries.setDuration(entry.id, length?.toDouble()).bind()
                val qualified = params["qualified"] != null
                if (qualified != entry.qualified) app.entries.setQualified(entry.id, qualified).bind()
                val allowEdit = params["allowEdit"] != null
                if (allowEdit != entry.allowEdit) app.entries.allowEdit(entry.id, allowEdit).bind()
                "${entry.title} saved"
            }
            call.respondToForm(app, result, back)
        }

        // The running order of a compo's entries, from the design system's reorder: every entry's id in the new
        // order, and with scripts off the move asked for, such as up=<id>.
        post("/admin/compos/{id}/run-order") {
            val compoId = call.parameterUUID("id")
            val params = call.receiveParameters()
            val result = either {
                val id = compoId.bind()
                val entries = app.entries.getEntriesForCompo(id).bind()
                val (order, moved) = reorder(params, entries.map { it.id }).bind()
                order.forEachIndexed { index, entryId -> app.entries.setRunOrder(entryId, index).bind() }
                app.signals.emit(Signal.compoContentUpdated(id, app.time))
                moved?.let { (entryId, words) -> "${entries.first { it.id == entryId }.title} moved $words" }
                    ?: "Running order saved"
            }
            val anchor = reorderedId(params)?.let { "#entry-$it" }.orEmpty()
            call.respondToForm(app, result, "/admin/compos/${call.parameters["id"]}/entries$anchor", refused = "Not moved")
        }

        // The order of results entered by hand, as the running order above
        post("/admin/compos/{id}/manual-results/order") {
            val compoId = call.parameterUUID("id")
            val params = call.receiveParameters()
            val result = either {
                val results = app.manualResults.getByCompoId(compoId.bind()).bind()
                val (order, moved) = reorder(params, results.map { it.id }).bind()
                order.forEachIndexed { index, resultId -> app.manualResults.setPosition(resultId, index + 1).bind() }
                moved?.let { (resultId, words) -> "${results.first { it.id == resultId }.author} moved $words" }
                    ?: "Order saved"
            }
            val anchor = reorderedId(params)?.let { "#result-$it" }.orEmpty()
            call.respondToForm(app, result, "/admin/compos/${call.parameters["id"]}/results$anchor", refused = "Not moved")
        }

        // Deleting an entry without the script: the dialog's question as a page of its own, then the form it holds
        get("/admin/compos/entries/{id}/delete") {
            call.respondEither {
                val entry = app.entries.getById(call.parameterUUID("id").bind()).bind()
                AdminEditCompoPage.renderDeleteEntry(entry)
            }
        }

        post("/admin/compos/entries/{id}/delete") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val entry = app.entries.getById(call.parameterUUID("id").bind()).bind()
                app.entries.delete(entry.id).bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "${entry.title} deleted").bind()
                Redirection("/admin/compos/${entry.compoId}/entries")
            }
        }

        get("/admin/compos/{id}/manual-results/{rid}/delete") {
            call.respondEither {
                val compoId = call.parameterUUID("id").bind()
                val result = app.manualResults.getByCompoId(compoId).bind()
                    .find { it.id == call.parameterUUID("rid").bind() } ?: raise(NotFound())
                AdminEditCompoPage.renderDeleteResult(result)
            }
        }

        post("/admin/compos/{id}/manual-results/{rid}/delete") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val compoId = call.parameterUUID("id").bind()
                val result = app.manualResults.getByCompoId(compoId).bind()
                    .find { it.id == call.parameterUUID("rid").bind() } ?: raise(NotFound())
                app.manualResults.delete(result.id).bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "Result of ${result.author} deleted").bind()
                Redirection("/admin/compos/$compoId/results")
            }
        }

        get("/admin/compos/{id}/run") {
            call.respondEither {
                val compoId = call.parameterUUID("id").bind()
                val compo = app.compos.getById(compoId).bind()
                val steps = app.compoRun.initCompoSteps(compo).bind()

                CompoScreenRunningPage.render(
                    compo = compo,
                    steps = steps,
                )
            }
        }

        post("/admin/compos/{id}/run/next") {
            call.apiRespond {
                // TODO: Verify that the compo id matches the current compo
                app.compoRun.nextCompoStep().bind()
            }
        }

        post("/admin/compos/{id}/run/prev") {
            call.apiRespond {
                // TODO: Verify that the compo id matches the current compo
                app.compoRun.prevCompoStep().bind()
            }
        }

        get("/admin/compos/{id}/run-results") {
            call.respondEither {
                val compoId = call.parameterUUID("id").bind()
                val compo = app.compos.getById(compoId).bind()
                val steps = app.resultsRun.initResultsSteps(compo).bind()

                ResultsScreenRunningPage.render(
                    compo = compo,
                    steps = steps,
                )
            }
        }

        post("/admin/compos/{id}/run-results/next") {
            call.apiRespond {
                app.resultsRun.nextResultsStep().bind()
            }
        }

        post("/admin/compos/{id}/run-results/prev") {
            call.apiRespond {
                app.resultsRun.prevResultsStep().bind()
            }
        }

        get("/admin/compos/{id}/download") {
            either {
                val compoId = call.parameterUUID("id").bind()
                val useFoldersForSingleFiles = call.request.queryParameters["win"] == "true"
                val compo = app.compos.getById(compoId).bind()
                val entries = app.compoRun.prepareFiles(compoId, useFoldersForSingleFiles).bind()
                val zipFile = app.compoRun.compressDirectory(entries.path).bind()

                val compoName = compo.name.toFilenameToken(true)
                val timestamp = app.time.isoLocalTime().toFilenameToken(true)

                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment.withParameter(
                        ContentDisposition.Parameters.FileName,
                        "$compoName-compo-$timestamp.zip"
                    ).toString()
                )
                call.respondFile(zipFile)
            }.onLeft {
                call.respondPage(it)
            }
        }

        get("/admin/compos/results.txt") {
            either {
                call.respondText(app.votes.getResultsFileContent(includeInfo = false).bind())
            }.onLeft {
                call.respondPage(it)
            }
        }

        get("/admin/compos/results-with-info.txt") {
            either {
                call.respondText(app.votes.getResultsFileContent(includeInfo = true).bind())
            }.onLeft {
                call.respondPage(it)
            }
        }

        get("/admin/compos/entries.zip") {
            either {
                val pkg = app.compoRun.compressAllEntries().bind()
                call.respondNamedFileDownload(pkg.file, "${pkg.name}.zip")
            }.onLeft {
                call.respondPage(it)
            }
        }

        get("/admin/host/{fileId}") {
            either {
                val fileId = call.parameterUUID("fileId").bind()
                val hostedEntry = app.compoRun.extractEntryFiles(fileId).bind()
                call.hostFile(hostedEntry)
            }.mapLeft { error ->
                call.respondPage(error)
            }
        }

        get("/admin/host/{fileId}/{path...}") {
            either {
                val fileId = call.parameterUUID("fileId").bind()
                val path = call.parameterPath("path") { Path.of(it) }.bind()
                val hostedEntry = app.compoRun.extractEntryFiles(fileId).bind()
                call.hostFile(hostedEntry, path)
            }.mapLeft { error ->
                call.respondPage(error)
            }
        }
    }

    // The sync harness and other tools set a compo's state through these. The pages use the forms above.
    adminApiRouting {
        put("/admin/compos/{id}/setVisible/{state}") {
            call.switchApiUuid { id, state ->
                either {
                    app.compos.setVisible(id, state).bind()
                    app.signals.emit(Signal.compoStateChanged(id))
                }
            }
        }

        put("/admin/compos/{id}/setSubmit/{state}") {
            call.switchApiUuid { id, state ->
                either {
                    if (state) {
                        app.compos.allowVoting(id, false).bind()
                        app.compos.publishResults(id, false).bind()
                        app.compos.setVisible(id, true).bind()
                    }
                    app.compos.allowSubmit(id, state).bind()
                    app.signals.emit(Signal.compoStateChanged(id))
                }
            }
        }

        put("/admin/compos/{id}/setVoting/{state}") {
            call.switchApiUuid { id, state ->
                either {
                    if (state) {
                        app.compos.allowSubmit(id, false).bind()
                        app.compos.publishResults(id, false).bind()
                        app.compos.setVisible(id, true).bind()
                    }
                    app.compos.allowVoting(id, state).bind()
                    app.signals.emit(Signal.compoStateChanged(id))
                }
            }
        }

        put("/admin/compos/{id}/publishResults/{state}") {
            call.switchApiUuid { id, state -> setResultsPublic(app, id, state) }
        }
    }
}

suspend fun ApplicationCall.hostFile(hostedEntry: ExtractedEntry, filename: Path? = null) {
    val baseDir = hostedEntry.dir.toPath().normalize()
    val target = if (filename == null) baseDir else baseDir.resolve(filename).normalize()
    // Reject paths that escape the extracted-entry directory (e.g. ../../etc/passwd or an absolute
    // path) before touching the filesystem.
    if (!target.startsWith(baseDir)) {
        respondPage(NotFound("File not found"))
        return
    }
    // Hosted entries are untrusted uploads served as-is (e.g. HTML browser demos). The sandbox
    // keeps scripts runnable for previewing but denies same-origin access, so an entry's script
    // cannot act with the admin's session.
    response.header("Content-Security-Policy", "sandbox allow-scripts")
    if (target.toFile().isDirectory()) {
        val entries = target.listDirectoryEntries()
        respondHtml {
            body {
                pre {
                    entries.forEach { file ->
                        a(href = request.uri + "/" + file.name) {
                            +file.name
                            if (file.isDirectory()) {
                                +" <dir>"
                            }
                        }
                        +"\n"
                    }
                }
            }
        }
    } else {
        respondFileShow(target.toFile())
    }
}

/** Publishing a compo's results ends its submissions and voting, and shows the compo. */
private suspend fun setResultsPublic(app: AppServices, id: UUID, state: Boolean): AppResult<Unit> = either {
    if (state) {
        app.compos.allowSubmit(id, false).bind()
        app.compos.allowVoting(id, false).bind()
        app.compos.setVisible(id, true).bind()
    }
    app.compos.publishResults(id, state).bind()
    app.signals.emit(Signal.compoStateChanged(id))
}

/** Moves a compo to [phase], closing the one it was in. Any phase but closed also shows the compo. */
private suspend fun setPhase(app: AppServices, compo: Compo, phase: CompoPhase): AppResult<Unit> = either {
    val id = compo.id
    if (compo.allowSubmit && phase != CompoPhase.ENTRIES) app.compos.allowSubmit(id, false).bind()
    if (compo.allowVote && phase != CompoPhase.VOTING) app.compos.allowVoting(id, false).bind()
    if (compo.publicResults && phase != CompoPhase.RESULTS) app.compos.publishResults(id, false).bind()
    if (phase != CompoPhase.CLOSED && !compo.visible) app.compos.setVisible(id, true).bind()
    when (phase) {
        CompoPhase.ENTRIES -> if (!compo.allowSubmit) app.compos.allowSubmit(id, true).bind()
        CompoPhase.VOTING -> if (!compo.allowVote) app.compos.allowVoting(id, true).bind()
        CompoPhase.RESULTS -> if (!compo.publicResults) app.compos.publishResults(id, true).bind()
        CompoPhase.CLOSED -> {}
    }
}

/** A length typed as minutes and seconds, such as 3:05, or as seconds alone, in seconds. Empty is none. */
fun parseLength(text: String?): AppResult<Int?> {
    val typed = text?.trim().orEmpty()
    if (typed.isEmpty()) return null.right()
    val refused = Notice("Write the length as minutes and seconds, such as 3:05")
    val match = Regex("^(?:(\\d{1,3}):)?(\\d{1,5})$").matchEntire(typed) ?: return refused.left()
    val (minutes, seconds) = match.destructured
    if (minutes.isNotEmpty() && (seconds.length != 2 || seconds.toInt() >= 60)) return refused.left()
    return ((minutes.toIntOrNull() ?: 0) * 60 + seconds.toInt()).right()
}

private val MOVES = listOf("up", "down", "first", "last")

private fun uuidOrNull(text: String?): UUID? = text?.let { runCatching { UUID.fromString(it) }.getOrNull() }

/** The item a reorder form's move names, such as up=<id>, sent by its menu with scripts off. */
private fun reorderedId(params: Parameters): UUID? = MOVES.firstNotNullOfOrNull { uuidOrNull(params[it]) }

/**
 * The order a reorder form asks for: the items' ids as the form lists them, then the move it names, if any, with
 * the words that say where the item went. The form lists every item once. An item added or removed meanwhile
 * means the user moved an old list, so nothing is changed.
 */
private fun reorder(params: Parameters, current: List<UUID>): AppResult<Pair<List<UUID>, Pair<UUID, String>?>> = either {
    val order = params.getAll("order").orEmpty().map { uuidOrNull(it) ?: raise(NotFound()) }.toMutableList()
    if (order.any { it !in current }) raise(NotFound())
    if (order.size != current.size || order.toSet() != current.toSet()) raise(Notice("Someone changed the list meanwhile"))
    val move = MOVES.firstNotNullOfOrNull { name -> params[name]?.let { name to (uuidOrNull(it) ?: raise(NotFound())) } }
    val moved = move?.let { (name, id) ->
        val at = order.indexOf(id).takeIf { it >= 0 } ?: raise(NotFound())
        val to = when (name) {
            "up" -> at - 1
            "down" -> at + 1
            "first" -> 0
            else -> order.lastIndex
        }.coerceIn(0, order.lastIndex)
        order.removeAt(at)
        order.add(to, id)
        id to when (name) {
            "up" -> "up"
            "down" -> "down"
            "first" -> "to the top"
            else -> "to the bottom"
        }
    }
    order to moved
}
