package party.jml.partyboi.entries

import kotlinx.datetime.TimeZone
import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.data.AppError
import party.jml.partyboi.data.Filesize
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.form.hasErrors
import party.jml.partyboi.system.displayDateTime
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.components.dsPreview
import party.jml.partyboi.templates.dsIcon

/**
 * One entry, on the design system: its details, which can be changed while its compo takes submissions, its file
 * versions, and beside them its preview. An admin also sees who submitted it, and can make the preview again from
 * the entry's file.
 */
object EditEntryPage {
    fun render(
        user: User,
        entry: Entry,
        entryUpdateForm: Form<EntryUpdate>,
        previewForm: Form<NewPreview>,
        compos: List<Compo>,
        files: List<FileDesc>,
        preview: Preview?,
        allowEdit: Boolean,
        uploader: User?,
        tz: TimeZone,
        regenerateError: AppError? = null,
    ) = DsPage(entry.title, error = entryUpdateForm.hasErrors || previewForm.hasErrors || regenerateError != null) {
        val compo = compos.find { it.id == entry.compoId }
        header {
            h1 { attributes["data-user-text"] = ""; +entry.title }
        }
        uploader?.let { by ->
            p {
                +"Submitted by "
                a(href = "/admin/users/${by.id}") { attributes["data-user-text"] = ""; +by.name }
                by.email?.let { email ->
                    +" ("
                    a(href = "mailto:$email") { attributes["data-user-text"] = ""; +email }
                    +")"
                }
            }
        }
        if (!allowEdit) {
            div {
                attributes["role"] = "note"
                dsIcon("lock")
                div { p { +"Submitting to ${compo?.name ?: "this compo"} has closed, so the entry can’t be changed." } }
            }
        }

        div(classes = "split") {
            div {
                section {
                    attributes["aria-labelledby"] = "details-title"
                    h2 { id = "details-title"; +"Details" }
                    if (allowEdit) {
                        dsForm(
                            url = "/entries/${entry.id}",
                            form = entryUpdateForm,
                            submitLabel = "Save",
                            errorSummary = "The entry wasn’t saved",
                            options = mapOf("compoId" to compos.map { it.toDropdownOption() }),
                        )
                    } else {
                        dl {
                            attributes["data-user-text"] = ""
                            dt { +"Title" }; dd { +entry.title }
                            dt { +"Author" }; dd { +entry.author }
                            dt { +"Compo" }; dd { +(compo?.name ?: "") }
                            entry.screenComment?.takeIf { it.isNotBlank() }?.let { dt { +"Message to the audience" }; dd { +it } }
                            entry.orgComment?.takeIf { it.isNotBlank() }?.let { dt { +"Message to the organizers" }; dd { +it } }
                            if (entry.remote || entry.aiGenerated) {
                                dt { +"Also" }
                                dd { +listOfNotNull("Remote entry".takeIf { entry.remote }, "AI generated content".takeIf { entry.aiGenerated }).joinToString(", ") }
                            }
                        }
                    }
                }

                val shown = files.filter { !it.processed || user.isAdmin }
                if (shown.isNotEmpty()) {
                    section {
                        attributes["aria-labelledby"] = "files-title"
                        h2 { id = "files-title"; +"File versions" }
                        div {
                            attributes["role"] = "region"
                            attributes["aria-labelledby"] = "files-title"
                            attributes["tabindex"] = "0"
                            table(classes = "lead stack") {
                                thead {
                                    tr {
                                        th { scope = ThScope.col; +"File" }
                                        th(classes = "num") { scope = ThScope.col; +"Size" }
                                        th { scope = ThScope.col; +"Uploaded" }
                                        th { scope = ThScope.col; +"MD5" }
                                        th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                                    }
                                }
                                tbody {
                                    shown.forEach { file ->
                                        tr(classes = if (file.processed) "muted" else null) {
                                            th {
                                                scope = ThScope.row
                                                attributes["data-user-text"] = ""
                                                +file.originalFilename
                                                if (file.processed) {
                                                    +" "
                                                    small { +"Made by the server" }
                                                }
                                            }
                                            td(classes = "num") { +Filesize.humanFriendly(file.size) }
                                            td { +file.uploadedAt.displayDateTime(tz) }
                                            td { code { +file.checksum.orEmpty() } }
                                            td {
                                                a(href = "/entries/download/${file.id}", classes = "button") {
                                                    attributes["download"] = ""
                                                    attributes["aria-label"] = "Download ${file.originalFilename}"
                                                    attributes["data-user-text"] = ""
                                                    dsIcon("download")
                                                }
                                                if (user.isAdmin) {
                                                    +" "
                                                    a(href = "/admin/host/${file.id}", classes = "button", target = "_blank") {
                                                        attributes["aria-label"] = "Open ${file.originalFilename} in a new tab"
                                                        attributes["data-user-text"] = ""
                                                        dsIcon("external-link")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            aside {
                attributes["aria-labelledby"] = "preview-title"
                section {
                    attributes["aria-labelledby"] = "preview-title"
                    h2 { id = "preview-title"; +"Preview" }
                    if (preview != null) {
                        dsPreview(preview, entry.title, large = true)
                    } else {
                        p { +"No preview yet." }
                    }
                    regenerateError?.let { error ->
                        div {
                            attributes["role"] = "note"
                            attributes["data-tone"] = "danger"
                            dsIcon("alert-circle")
                            div { p { +error.message } }
                        }
                    }
                    if (allowEdit || user.isAdmin) {
                        dsForm(
                            url = "/entries/${entry.id}/preview",
                            form = previewForm,
                            submitLabel = "Set preview",
                            errorSummary = "The preview wasn’t set",
                            idPrefix = "preview-",
                            // Save leads on this page: the preview's button is a plain one (P13.5).
                            submitButton = { button(type = ButtonType.submit) { +"Set preview" } },
                            actions = if (user.isAdmin) {
                                {
                                    // Sends the form to the regenerate address instead. formnovalidate: the file isn't needed.
                                    button(type = ButtonType.submit) {
                                        attributes["formaction"] = "/admin/entries/${entry.id}/regenerate-preview"
                                        attributes["formnovalidate"] = ""
                                        +"Make from the entry’s file"
                                    }
                                }
                            } else null,
                        )
                    }
                }
            }
        }
    }
}
