package party.jml.partyboi.assets.admin

import kotlinx.html.*
import party.jml.partyboi.assets.Asset
import party.jml.partyboi.form.dsFieldError
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.dsIcon

/**
 * The files the info screen and other pages can show: a table for each folder, with the upload form beside them.
 * Deleting asks first in a dialog, or on a page of its own without the script, as an entry does.
 */
object AdminAssetsPage {
    /** What went wrong with an upload: a refusal of the field itself, or files the server wouldn't write. */
    data class UploadErrors(val field: String? = null, val files: List<String> = emptyList()) {
        val any get() = field != null || files.isNotEmpty()
    }

    fun render(assets: List<Asset>, showHidden: Boolean = false, errors: UploadErrors = UploadErrors()) =
        DsPage("Assets", error = errors.any) {
            h1 { +"Assets" }
            val hiddenCount = assets.count { it.isHidden }
            val shown = if (showHidden) assets else assets.filter { !it.isHidden }
            div(classes = "split") {
                div {
                    if (shown.isEmpty()) p { +"No files yet." }
                    shown.groupBy { it.directory }.entries.sortedBy { it.key.lowercase() }.forEach { (directory, files) ->
                        folder(directory, files)
                    }
                    if (hiddenCount > 0) {
                        p {
                            +"Files whose name or folder starts with . or _ are hidden. "
                            if (showHidden) {
                                a(href = "/admin/assets") { +"Hide them" }
                            } else {
                                a(href = "/admin/assets?hidden") {
                                    +(if (hiddenCount == 1) "Show the hidden file" else "Show $hiddenCount hidden files")
                                }
                            }
                        }
                    }
                }
                aside {
                    section {
                        attributes["aria-labelledby"] = "upload-title"
                        h2 { id = "upload-title"; +"Upload files" }
                        uploadForm(errors)
                    }
                }
            }
            shown.groupBy { it.directory }.forEach { (directory, files) ->
                if (directory.isNotEmpty()) {
                    dialog {
                        id = "delete-${dialogId(directory)}"
                        attributes["aria-labelledby"] = "delete-${dialogId(directory)}-title"
                        h2 { id = "delete-${dialogId(directory)}-title"; attributes["data-user-text"] = ""; +"Delete the folder $directory?" }
                        deleteFolderQuestion(directory, filesIn(assets, directory), inDialog = true)
                    }
                }
                files.forEach { asset ->
                    dialog {
                        id = "delete-${dialogId(asset.fullName)}"
                        attributes["aria-labelledby"] = "delete-${dialogId(asset.fullName)}-title"
                        h2 { id = "delete-${dialogId(asset.fullName)}-title"; attributes["data-user-text"] = ""; +"Delete ${asset.fileName}?" }
                        deleteFileQuestion(asset, inDialog = true)
                    }
                }
            }
        }

    /** Deleting a file without the script: the dialog's question as a page of its own. */
    fun renderDeleteFile(asset: Asset) = DsPage("Delete ${asset.fileName}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${asset.fileName}?" }
        deleteFileQuestion(asset, inDialog = false)
    }

    /** Deleting a folder without the script. */
    fun renderDeleteFolder(directory: String, fileCount: Int) = DsPage("Delete the folder $directory?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete the folder $directory?" }
        deleteFolderQuestion(directory, fileCount, inDialog = false)
    }

    /** Every file a folder's delete takes: hidden ones and those in its own folders too. */
    fun filesIn(assets: List<Asset>, directory: String) =
        assets.count { it.directory == directory || it.directory.startsWith("$directory/") }

    private fun dialogId(name: String) = name.map { if (it.isLetterOrDigit()) it else '-' }.joinToString("")

    private fun FlowContent.folder(directory: String, files: List<Asset>) {
        val titleId = "folder-${dialogId(directory.ifEmpty { "top" })}"
        section {
            attributes["aria-labelledby"] = titleId
            header {
                h2 {
                    id = titleId
                    if (directory.isEmpty()) +"Top level" else { attributes["data-user-text"] = ""; +directory }
                }
                if (directory.isNotEmpty()) {
                    a(href = "/admin/assets/delete-folder/$directory", classes = "button") {
                        attributes["data-ds-dialog"] = "delete-${dialogId(directory)}"
                        attributes["aria-label"] = "Delete the folder $directory"
                        attributes["data-user-text"] = ""
                        dsIcon("trash")
                    }
                }
            }
            div {
                attributes["role"] = "region"
                attributes["aria-labelledby"] = titleId
                attributes["tabindex"] = "0"
                table(classes = "lead") {
                    thead {
                        tr {
                            th { scope = ThScope.col; +"File" }
                            th(classes = "num") { scope = ThScope.col; +"Size" }
                            th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                        }
                    }
                    tbody {
                        files.sortedBy { it.fileName.lowercase() }.forEach { asset ->
                            tr(classes = if (asset.isHidden) "muted" else null) {
                                th {
                                    scope = ThScope.row
                                    attributes["data-user-text"] = ""
                                    a(href = "/assets/$asset") { +asset.fileName }
                                }
                                td(classes = "num") { +asset.formattedSize }
                                td {
                                    a(href = "/admin/assets/delete/$asset", classes = "button") {
                                        attributes["data-ds-dialog"] = "delete-${dialogId(asset.fullName)}"
                                        attributes["aria-label"] = "Delete ${asset.fileName}"
                                        attributes["data-user-text"] = ""
                                        dsIcon("trash")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun FlowContent.uploadForm(errors: UploadErrors) {
        form(action = "/admin/assets", method = FormMethod.post, encType = FormEncType.multipartFormData) {
            if (errors.any) {
                div {
                    attributes["data-ds-error-summary"] = ""
                    attributes["tabindex"] = "-1"
                    attributes["aria-labelledby"] = "errors-title"
                    h2 {
                        id = "errors-title"
                        dsIcon("alert-circle")
                        +(if (errors.field != null) "Nothing was uploaded" else "These files weren’t uploaded")
                    }
                    ul {
                        errors.field?.let { li { a(href = "#files") { +it } } }
                        errors.files.forEach { li { attributes["data-user-text"] = ""; +it } }
                    }
                }
            }
            div {
                label { htmlFor = "files"; +"Files" }
                small { id = "files-hint"; +"Choose one or more" }
                errors.field?.let { dsFieldError("files", it) }
                fileInput(name = "files") {
                    id = "files"
                    multiple = true
                    attributes["aria-describedby"] = if (errors.field != null) "files-hint files-error" else "files-hint"
                    if (errors.field != null) attributes["aria-invalid"] = "true"
                }
            }
            div { button(type = ButtonType.submit, classes = "primary") { +"Upload" } }
        }
    }

    private fun FlowContent.deleteFileQuestion(asset: Asset, inDialog: Boolean) {
        p { +"This can’t be undone." }
        deleteForm("/admin/assets/delete/$asset", "Delete file", "Keep file", inDialog)
    }

    private fun FlowContent.deleteFolderQuestion(directory: String, fileCount: Int, inDialog: Boolean) {
        p {
            +(if (fileCount == 1) "Its file is deleted with it." else "Its $fileCount files are deleted with it.")
            +" This can’t be undone."
        }
        deleteForm("/admin/assets/delete-folder/$directory", "Delete folder", "Keep folder", inDialog)
    }

    private fun FlowContent.deleteForm(action: String, deleteLabel: String, keepLabel: String, inDialog: Boolean) {
        form(method = FormMethod.post, action = action) {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +deleteLabel }
                if (inDialog) {
                    button(type = ButtonType.button) {
                        attributes["data-ds-dialog-close"] = ""
                        attributes["autofocus"] = ""
                        +keepLabel
                    }
                } else {
                    a(href = "/admin/assets", classes = "button") { +keepLabel }
                }
            }
        }
    }
}
