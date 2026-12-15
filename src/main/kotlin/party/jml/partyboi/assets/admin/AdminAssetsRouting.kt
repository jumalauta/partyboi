package party.jml.partyboi.assets.admin

import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.data.parameterPathString
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.form.collect
import party.jml.partyboi.form.multipartSizeLimit
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondPage

fun Application.configureAdminAssetsRouting(app: AppServices) {
    adminRouting {
        val redirectionToAssets = Redirection("/admin/assets")

        get("/admin/assets") {
            call.respondPage(AdminAssetsPage.render(
                assets = app.assets.getList(),
                showHidden = call.request.queryParameters.contains("hidden"),
            ))
        }

        post("/admin/assets") {
            val (_, files) = try {
                call.receiveMultipart(formFieldLimit = multipartSizeLimit(app.config.maxFileUploadSize)).collect()
            } catch (e: Exception) {
                call.respondPage(AdminAssetsPage.render(
                    assets = app.assets.getList(),
                    errors = AdminAssetsPage.UploadErrors(field = e.message ?: "The upload broke off. Try again."),
                ))
                return@post
            }
            val uploadedFiles = (files["files"] ?: emptyList()).filter { it.isDefined }

            if (uploadedFiles.isEmpty()) {
                call.respondPage(AdminAssetsPage.render(
                    assets = app.assets.getList(),
                    errors = AdminAssetsPage.UploadErrors(field = "Choose a file to upload"),
                ))
                return@post
            }

            val results = uploadedFiles.map { file -> file to app.assets.write(file).fold({ it.message }, { null }) }
            val written = results.filter { it.second == null }.map { it.first.name }
            val refused = results.mapNotNull { (file, error) -> error?.let { "${file.name}: $it" } }
            val user = call.userSession(app).getOrNull()
            if (user != null && written.isNotEmpty()) {
                app.messages.sendMessage(
                    user.id, MessageType.SUCCESS,
                    if (written.size == 1) "${written.first()} uploaded" else "${written.size} files uploaded",
                )
            }

            if (refused.isNotEmpty()) {
                call.respondPage(AdminAssetsPage.render(
                    assets = app.assets.getList(),
                    errors = AdminAssetsPage.UploadErrors(files = refused),
                ))
            } else {
                call.respondPage(redirectionToAssets)
            }
        }

        // Deleting without the script: the question as a page, then the form it holds.
        get("/admin/assets/delete/{file...}") {
            call.respondEither {
                val name = call.parameterPathString("file").bind()
                val asset = app.assets.getList().find { it.fullName == name }
                    ?: raise(NotFound("There’s no file $name"))
                AdminAssetsPage.renderDeleteFile(asset)
            }
        }

        post("/admin/assets/delete/{file...}") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val name = call.parameterPathString("file").bind()
                app.assets.delete(name).bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "${name.substringAfterLast('/')} deleted").bind()
                redirectionToAssets
            }
        }

        get("/admin/assets/delete-folder/{dir...}") {
            call.respondEither {
                val dir = call.parameterPathString("dir").bind()
                val count = AdminAssetsPage.filesIn(app.assets.getList(), dir)
                if (count == 0) raise(NotFound("There’s no folder $dir"))
                AdminAssetsPage.renderDeleteFolder(dir, count)
            }
        }

        post("/admin/assets/delete-folder/{dir...}") {
            call.respondEither {
                val user = call.userSession(app).bind()
                val dir = call.parameterPathString("dir").bind()
                app.assets.deleteDirectory(dir).bind()
                app.messages.sendMessage(user.id, MessageType.SUCCESS, "Folder $dir deleted").bind()
                redirectionToAssets
            }
        }
    }
}
