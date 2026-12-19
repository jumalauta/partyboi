@file:Suppress("EscapedRaise")

package party.jml.partyboi.entries

import party.jml.partyboi.schedule.CompoTimes
import arrow.core.raise.either
import io.ktor.http.*
import io.ktor.server.http.content.LocalFileContent
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.*
import party.jml.partyboi.data.*
import party.jml.partyboi.form.Form
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage
import java.util.*

fun Application.configureEntriesRouting(app: AppServices) {
    suspend fun renderEntriesPage(userSession: AppResult<User>) = either {
        val user = userSession.bind()
        val userEntries = app.entries.getUserEntries(user.id).bind()
        val previews = app.previews.getEntryPreviews(userEntries)
        val compos = app.compos.getAllCompos().bind()

        EntriesPage.render(
            openCompos = compos.filter { it.canSubmit(user) },
            compos = compos,
            userEntries = userEntries,
            previews = previews,
        )
    }

    suspend fun renderSubmitPage(userSession: AppResult<User>, form: Form<NewEntry>) = either {
        val user = userSession.bind()
        EntriesPage.renderSubmit(
            form,
            app.compos.getAllCompos().bind().filter { it.canSubmit(user) },
            CompoTimes.load(app).bind(),
            app.time.now(),
        )
    }

    suspend fun renderEditEntryPage(
        entryId: AppResult<UUID>,
        user: AppResult<User>,
        entryUpdateForm: Form<EntryUpdate>? = null,
        previewForm: Form<NewPreview>? = null,
        regenerateError: AppError? = null,
    ) = either {
        val files = app.files.getAllVersions(entryId.bind()).bind()
        val preview = app.previews.get(entryId.bind()).getOrNull()
        val entry = app.entries.getById(entryId.bind(), user.bind().id).bind()
        val compos = app.compos.getAllCompos().bind().filter { it.canSubmit(user.bind()) || it.id == entry.compoId }

        val allowEdit =
            compos.find { it.id == entry.compoId }?.allowSubmit == true ||
                    app.entries.assertCanSubmit(
                        entryId.bind(),
                        user.bind().isAdmin
                    ).isRight()

        val uploader = if (user.bind().isAdmin) {
            app.users.getById(entry.userId).bind()
        } else null

        val tz = app.time.timeZone.get().bind()

        EditEntryPage.render(
            user = user.bind(),
            entry = entry,
            entryUpdateForm = entryUpdateForm ?: Form(
                EntryUpdate::class,
                EntryUpdate.fromEntry(entry),
                initial = true
            ),
            previewForm = previewForm ?: Form(NewPreview::class, NewPreview.Empty, true),
            compos = compos,
            files = files,
            preview = preview,
            allowEdit = allowEdit,
            uploader = uploader,
            tz = tz,
            regenerateError = regenerateError,
        )
    }

    userRouting {
        get("/entries") {
            call.respondEither { renderEntriesPage(call.userSession(app)).bind() }
        }

        get("/entries/submit") {
            call.respondEither {
                renderSubmitPage(call.userSession(app), Form(NewEntry::class, NewEntry.Empty, initial = true)).bind()
            }
        }

        get("/entries/submit/{compoId}") {
            call.respondEither {
                val compoId = call.parameterUUID("compoId").bind()
                val form = Form(NewEntry::class, NewEntry.Empty.copy(compoId = compoId), initial = true)
                renderSubmitPage(call.userSession(app), form).bind()
            }
        }

        // Deleting without the script: the question as a page, then the form it holds.
        get("/entries/{id}/delete") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val entry = app.entries.getById(call.parameterUUID("id").bind(), user.id).bind()
                app.compos.assertCanSubmit(entry.compoId, user.isAdmin).bind()
                EntriesPage.renderDelete(entry)
            }
        }

        post("/entries/{id}/delete") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val entry = app.entries.getById(call.parameterUUID("id").bind(), user.id).bind()
                // An entry leaves only while its compo takes submissions, as it is changed only then.
                app.compos.assertCanSubmit(entry.compoId, user.isAdmin).bind()
                app.entries.delete(entry.id, user.id).bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "${entry.title} deleted").bind()
                Redirection("/entries")
            }
        }

        post("/entries") {
            call.processForm<NewEntry>(
                { newEntry ->
                    val user = call.userSession(app).bind()
                    val entry = newEntry.copy(userId = user.id)
                    app.compos.assertCanSubmit(entry.compoId, user.isAdmin).bind()
                    val savedEntry = app.entries.add(entry).bind()
                    app.messages.sendMessage(user.id, MessageType.SUCCESS, "${entry.title} submitted")
                    Redirection("/entries/${savedEntry.id}")
                },
                {
                    renderSubmitPage(call.userSession(app), it).bind()
                },
                maxUploadSize = app.config.maxFileUploadSize,
            )
        }

        get("/entries/{id}") {
            call.respondEither {
                renderEditEntryPage(call.parameterUUID("id"), call.userSession(app)).bind()
            }
        }

        post("/entries/{id}") {
            call.processForm<EntryUpdate>(
                { entry ->
                    val user = call.userSession(app).bind()

                    firstRight(
                        app.compos.assertCanSubmit(entry.compoId, user.isAdmin),
                        app.entries.assertCanSubmit(entry.id, user.isAdmin),
                    ).bind()

                    app.entries.update(entry, user.id).bind()

                    if (entry.file.isDefined) {
                        val file = app.entries.storeFile(entry.file, entry.id).bind()
                        // Preview generation is best-effort and must not fail the upload,
                        // but a failure has to leave a trace in the log.
                        app.previews.scanForScreenshotSource(file)?.let { source ->
                            app.previews.store(entry.id, source).onLeft {
                                log.error("Failed to generate preview for entry {}: {}", entry.id, it.message)
                            }
                        }
                        app.messages.sendMessage(user.id, MessageType.SUCCESS, "${entry.title} saved with the file ${entry.file.name}")
                    } else {
                        app.messages.sendMessage(user.id, MessageType.SUCCESS, "${entry.title} saved")
                    }
                    Redirection("/entries/${entry.id}")
                },
                {
                    renderEditEntryPage(
                        entryId = call.parameterUUID("id"),
                        user = call.userSession(app),
                        entryUpdateForm = it
                    ).bind()
                },
                maxUploadSize = app.config.maxFileUploadSize,
            )
        }

        post("/entries/{id}/preview") {
            call.processForm<NewPreview>(
                { preview ->
                    val user = call.userSession(app).bind()
                    val entryId = call.parameterUUID("id").bind()
                    val entry = app.entries.getById(entryId, user.id).bind()

                    firstRight(
                        app.compos.assertCanSubmit(entry.compoId, user.isAdmin),
                        app.entries.assertCanSubmit(entry.id, user.isAdmin),
                    ).bind()
                    app.previews.store(entry.id, preview.file).bind()
                    app.messages.sendMessage(user.id, MessageType.SUCCESS, "Preview saved.").bind()

                    Redirection("/entries/$entryId")
                },
                {
                    renderEditEntryPage(
                        entryId = call.parameterUUID("id"),
                        user = call.userSession(app),
                        previewForm = it
                    ).bind()
                },
                maxUploadSize = app.config.maxFileUploadSize,
            )
        }
    }

    // Anonymous visitors may load preview assets only for entries whose compo has published
    // results; logged-in users keep unrestricted access (the voting page relies on it).
    suspend fun assertPreviewVisible(call: ApplicationCall, entryId: UUID): AppResult<Unit> = either {
        val user = call.optionalUserSession(app)
        if (user == null) {
            val entry = app.entries.getById(entryId).bind()
            val compo = app.compos.getById(entry.compoId).bind()
            if (!compo.publicResults) raise(NotFound("Preview is not available"))
        }
    }

    publicRouting {
        get("/entries/{id}/preview-thumbnail") {
            either {
                val id = call.parameterUUID("id").bind()
                assertPreviewVisible(call, id).bind()
                app.previews.getThumbnailFileDesc(id)
                    .mapLeft { NotFound("Preview image is missing") }
                    .bind()
            }.fold(
                { call.respondPage(it) },
                { call.respondPreviewAsset(it) }
            )
        }

        get("/entries/{id}/preview-file") {
            either {
                val id = call.parameterUUID("id").bind()
                assertPreviewVisible(call, id).bind()
                app.previews.getPreviewFileDesc(id)
                    .mapLeft { NotFound("Preview file is missing") }
                    .bind()
            }.fold(
                { call.respondPage(it) },
                { call.respondPreviewAsset(it) }
            )
        }

        get("/entries/{id}/preview-audio") {
            either {
                val id = call.parameterUUID("id").bind()
                assertPreviewVisible(call, id).bind()
                app.previews.getPreviewAudioFileDesc(id)
                    .mapLeft { NotFound("Audio preview is missing") }
                    .bind()
            }.fold(
                { call.respondPage(it) },
                { call.respondPreviewAsset(it) }
            )
        }

        get("/entries/download/{fileId}") {
            either {
                val fileId = call.parameterUUID("fileId").bind()
                val user = call.optionalUserSession(app)
                val entry = app.entries.getByFileId(fileId).bind()
                if (user?.let { it.isAdmin || it.id == entry.userId } == true
                    || app.compos.getById(entry.compoId).bind().publicResults
                ) {
                    app.files.getById(fileId).bind()
                } else {
                    raise(NotFound("Downloading this file is disabled until results are public"))
                }
            }.fold(
                { call.respondPage(it) },
                {
                    call.response.header(
                        HttpHeaders.ContentDisposition,
                        ContentDisposition.Attachment.withParameter(
                            ContentDisposition.Parameters.FileName,
                            it.originalFilename
                        ).toString()
                    )
                    call.respondFile(it.getStorageFile())
                }
            )
        }
    }

    adminRouting {
        post("/admin/entries/{id}/regenerate-preview") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val entryId = call.parameterUUID("id").bind()
                app.previews.regenerate(entryId).fold(
                    { error ->
                        // Show the failure on the entry page, under the regenerate button.
                        renderEditEntryPage(
                            entryId = call.parameterUUID("id"),
                            user = call.userSession(app),
                            regenerateError = error,
                        ).bind()
                    },
                    { message ->
                        app.messages.sendMessage(user.id, MessageType.SUCCESS, message)
                        Redirection("/entries/$entryId")
                    }
                )
            }
        }
    }

    userApiRouting {
        delete("/entries/{id}") {
            call.apiRespond {
                val user = call.userSession(app).bind()
                val id = call.parameterUUID("id").bind()
                app.entries.delete(id, user.id).bind()
            }
        }
    }
}

// Stored files are saved as bare UUIDs on disk (no extension), so respondFile would
// fall back to application/octet-stream and browsers refuse to play it as <video> or
// download it with the URL's last path segment as filename. Use the FileDesc's
// originalFilename (e.g. "preview-…​.webm") to derive the right Content-Type instead.
//
// The pages ask for a preview by the file it shows (?v=<file id>, `Preview`). That address never shows another
// picture, so a browser may keep it for good. Any other address, an older file's or one without it, shows whatever the
// preview is now, so the browser asks again each time.
private suspend fun io.ktor.server.application.ApplicationCall.respondPreviewAsset(fileDesc: FileDesc) {
    val current = request.queryParameters["v"] == fileDesc.id.toString()
    response.headers.append(HttpHeaders.CacheControl, if (current) "public, max-age=31536000, immutable" else "no-cache")
    respond(
        LocalFileContent(
            file = fileDesc.getStorageFile(),
            contentType = ContentType.defaultForFilePath(fileDesc.originalFilename),
        )
    )
}
