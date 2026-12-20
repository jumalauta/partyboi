package party.jml.partyboi.infoscreen.admin

import arrow.core.raise.either
import arrow.core.right
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.auth.userSession
import party.jml.partyboi.data.*
import party.jml.partyboi.entries.FileDesc
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.collect
import party.jml.partyboi.form.multipartSizeLimit
import party.jml.partyboi.infoscreen.NewSlideSet
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.infoscreen.slides.ImageSlide
import party.jml.partyboi.messages.MessageType
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.Slide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.Renderable
import party.jml.partyboi.templates.reorder
import party.jml.partyboi.templates.reorderedId
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.Navigation
import party.jml.partyboi.templates.respondToForm
import party.jml.partyboi.validation.Validateable
import java.util.*

fun Application.configureAdminScreenRouting(app: AppServices) {
    suspend fun slideSetRow(id: String): AppResult<SlideSetRow> = either {
        app.screen.getSlideSets().bind().find { it.id == id } ?: raise(NotFound())
    }

    suspend fun renderAdHocEdit(form: Form<*>? = null): AppResult<DsPage> = either {
        AdminScreenPage.renderAdHocForm(
            form ?: (app.screen.getAddHoc().bind()?.getSlide()?.getForm()
                ?: Form(TextSlide::class, TextSlide.Empty, true)),
        )
    }

    suspend fun renderSlideSetPage(slideSetName: AppResult<String>) = either {
        val set = slideSetRow(slideSetName.bind()).bind()
        val slides = app.screen.getSlideSet(set.id).bind()
        val (state, isRunning) = app.screen.currentState()
        AdminScreenPage.renderSlideSet(
            set = set,
            screenState = state,
            isRunning = isRunning,
            slides = slides.map(SlideEditData.fromRow),
            onScreen = Navigation.onScreen(state)?.let { url ->
                Navigation.screenViews(app.screen.getSlideSets().bind(), url).find { it.url == url }
            },
        )
    }

    // [refused] is a form the admin sent that was refused: it is shown again as they wrote it, with its errors.
    suspend fun renderSlideEdit(
        slideSetName: AppResult<String>,
        slideId: AppResult<UUID>,
        refused: Form<*>? = null,
    ) = either {
        val slide = app.screen.getSlide(slideId.bind()).bind()
        AdminScreenPage.renderSlideForm(
            set = slideSetRow(slideSetName.bind()).bind(),
            slide = SlideEditData.fromRow(slide),
            triggers = app.triggers.getTriggersForSignal(slide.whenShown()).bind(),
            assetImages = app.assets.getList(FileDesc.IMAGE),
            refused = refused,
        )
    }

    // Render the form for creating a new slide: empty, or a refused one as the admin wrote it.
    // The slide isn't persisted yet; the matching POST handler does that only after the admin
    // submits, so abandoning the form leaves no row behind.
    suspend fun renderNewSlideEdit(
        slideSetName: AppResult<String>,
        form: Form<*>,
    ) = either {
        AdminScreenPage.renderNewSlideForm(slideSetRow(slideSetName.bind()).bind(), form)
    }

    // Render the image-slides picker: every image asset not already used by an
    // ImageSlide in this slide set, with an embedded upload form for adding more.
    suspend fun renderImageSlidesPicker(
        slideSetName: AppResult<String>,
        uploadError: String? = null,
    ) = either {
        val set = slideSetRow(slideSetName.bind()).bind()
        val usedImages = app.screen.getSlideSet(set.id).bind()
            .mapNotNull { (it.getSlide() as? ImageSlide)?.assetImage }
            .toSet()
        val availableImages = app.assets.getList(FileDesc.IMAGE)
            .filterNot { it.fullName in usedImages }
        AdminScreenPage.renderImageSlidesPicker(set, availableImages, uploadError)
    }

    adminRouting {
        get("/admin/screen") {
            call.respondRedirect("/admin/screen/${SlideSetRow.DEFAULT}")
        }

        get("/admin/screen/adhoc") {
            call.respondEither { renderAdHocEdit().bind() }
        }

        post("/admin/screen/adhoc") {
            call.processForm<TextSlide>(
                { app.screen.addAdHoc(it).map { Redirection("/admin/screen/adhoc") }.bind() },
                { renderAdHocEdit(it).bind() }
            )
        }

        get("/admin/screen/compos") {
            call.respondEither { AdminScreenPage.renderCompoRunnerPage(app.compos.getAllCompos().bind()) }
        }

        // New-slideset form: registered before the {slideSet} catch-all so Ktor's
        // literal-segment preference routes /admin/screen/new here even if some
        // future migration introduces a slide set called "new".
        get("/admin/screen/new") {
            call.respondEither {
                AdminScreenPage.renderNewSlideSetForm(Form(NewSlideSet::class, NewSlideSet.Empty, initial = true))
            }
        }

        post("/admin/screen/new") {
            call.processForm<NewSlideSet>(
                { data ->
                    val id = app.screen.createSlideSet(data.name).bind()
                    Redirection("/admin/screen/$id")
                },
                { form -> AdminScreenPage.renderNewSlideSetForm(form) }
            )
        }

        get("/admin/screen/{slideSet}") {
            call.respondEither {
                renderSlideSetPage(call.parameterString("slideSet")).bind()
            }
        }

        // Create flow for text, QR code and Wi-Fi slides: the menu links here, the form
        // is rendered with an empty template, and only the POST persists the slide.
        get("/admin/screen/{slideSet}/new/textslide") {
            call.respondEither {
                renderNewSlideEdit(call.parameterString("slideSet"), TextSlide.Empty.getForm()).bind()
            }
        }

        post("/admin/screen/{slideSet}/new/textslide") {
            call.createSlide<TextSlide>(app) { s, f -> renderNewSlideEdit(s, f) }
        }

        get("/admin/screen/{slideSet}/new/qrcodeslide") {
            call.respondEither {
                renderNewSlideEdit(call.parameterString("slideSet"), QrCodeSlide.Empty.getForm()).bind()
            }
        }

        post("/admin/screen/{slideSet}/new/qrcodeslide") {
            call.createSlide<QrCodeSlide>(app) { s, f -> renderNewSlideEdit(s, f) }
        }

        get("/admin/screen/{slideSet}/new/wifislide") {
            call.respondEither {
                renderNewSlideEdit(call.parameterString("slideSet"), WifiSlide.Empty.getForm()).bind()
            }
        }

        post("/admin/screen/{slideSet}/new/wifislide") {
            call.createSlide<WifiSlide>(app) { s, f -> renderNewSlideEdit(s, f) }
        }

        // Create flow for image slides: a picker for many at once. Each picked asset becomes
        // its own ImageSlide.
        get("/admin/screen/{slideSet}/new/imageslide") {
            call.respondEither {
                renderImageSlidesPicker(call.parameterString("slideSet")).bind()
            }
        }

        post("/admin/screen/{slideSet}/new/imageslide") {
            val slideSetName = call.parameters["slideSet"].orEmpty()
            val params = call.receiveParameters()
            val result = either {
                val set = slideSetRow(slideSetName).bind()
                val picks = (params.getAll("assetImage") ?: emptyList()).filter { it.isNotBlank() }
                if (picks.isEmpty()) raise(Notice("Select an image first"))
                picks.forEach { app.screen.addSlide(set.id, ImageSlide(it), makeVisible = true).bind() }
                if (picks.size == 1) "1 image slide added" else "${picks.size} image slides added"
            }
            val back = if (result.isRight()) "/admin/screen/$slideSetName" else "/admin/screen/$slideSetName/new/imageslide"
            call.respondToForm(app, result, back, refused = "Not added")
        }

        post("/admin/screen/{slideSet}/new/imageslide/upload") {
            val slideSetName = call.parameterString("slideSet").getOrNull() ?: return@post
            val (_, files) = try {
                call.receiveMultipart(formFieldLimit = multipartSizeLimit(app.config.maxFileUploadSize)).collect()
            } catch (e: Exception) {
                call.respondEither {
                    renderImageSlidesPicker(slideSetName.right(), uploadError = "The upload stopped: ${e.message}").bind()
                }
                return@post
            }
            val uploadedFiles = (files["files"] ?: emptyList()).filter { it.isDefined }

            if (uploadedFiles.isEmpty()) {
                call.respondEither {
                    renderImageSlidesPicker(slideSetName.right(), uploadError = "Choose the images to upload").bind()
                }
                return@post
            }

            val errors = uploadedFiles.mapNotNull { file ->
                app.assets.write(file).fold({ "${file.name}: ${it.message}" }, { null })
            }

            if (errors.isNotEmpty()) {
                call.respondEither {
                    renderImageSlidesPicker(slideSetName.right(), uploadError = errors.joinToString(". ")).bind()
                }
            } else {
                call.respondRedirect("/admin/screen/$slideSetName/new/imageslide")
            }
        }

        get("/admin/screen/{slideSet}/{slideId}") {
            call.respondEither {
                renderSlideEdit(
                    call.parameterString("slideSet"),
                    call.parameterUUID("slideId"),
                ).bind()
            }
        }

        post("/admin/screen/{slideSet}/{slideId}/textslide") {
            call.updateSlide<TextSlide>(app) { s, i, f -> renderSlideEdit(s, i, f) }
        }

        post("/admin/screen/{slideSet}/{slideId}/qrcodeslide") {
            call.updateSlide<QrCodeSlide>(app) { s, i, f -> renderSlideEdit(s, i, f) }
        }

        post("/admin/screen/{slideSet}/{slideId}/wifislide") {
            call.updateSlide<WifiSlide>(app) { s, i, f -> renderSlideEdit(s, i, f) }
        }

        post("/admin/screen/{slideSet}/{slideId}/imageslide") {
            call.updateSlide<ImageSlide>(app) { s, i, f -> renderSlideEdit(s, i, f) }
        }

        // Auto run, and showing one slide: forms that return to the set
        post("/admin/screen/{slideSet}/start") {
            val slideSetName = call.parameters["slideSet"].orEmpty()
            val result = either {
                val slides = app.screen.getSlideSet(slideSetRow(slideSetName).bind().id).bind()
                if (slides.none { it.visible }) raise(Notice("Tick Shown on a slide first"))
                app.screen.startSlideSet(slideSetName).bind()
                "Auto run started"
            }
            call.respondToForm(app, result, "/admin/screen/$slideSetName", refused = "Not started")
        }

        post("/admin/screen/{slideSet}/stop") {
            app.screen.stopSlideSet()
            call.respondToForm(app, "Auto run paused".right(), "/admin/screen/${call.parameters["slideSet"].orEmpty()}")
        }

        post("/admin/screen/{slideSet}/next") {
            val slideSetName = call.parameters["slideSet"].orEmpty()
            val result = either {
                app.screen.showNextSlideFromSet(slideSetName).bind()
                "Next slide on screen"
            }
            call.respondToForm(app, result, "/admin/screen/$slideSetName", refused = "Not shown")
        }

        post("/admin/screen/{slideSet}/{slideId}/show") {
            val slideSetName = call.parameters["slideSet"].orEmpty()
            val result = either {
                val slide = app.screen.getSlide(call.parameterUUID("slideId").bind()).bind()
                app.screen.showStoredSlide(slide.id).bind()
                "${SlideEditData.fromRow(slide).getName()} on screen"
            }
            call.respondToForm(app, result, "/admin/screen/$slideSetName", refused = "Not shown")
        }

        // A slide's tick boxes, saved as they change
        post("/admin/screen/slides/{id}/state") {
            val params = call.receiveParameters()
            var back = "/admin/screen"
            val result = either {
                val slide = app.screen.getSlide(call.parameterUUID("id").bind()).bind()
                back = "/admin/screen/${slide.slideSet}#slide-${slide.id}"
                app.screen.setVisible(slide.id, params["visible"] != null).bind()
                app.screen.showOnInfo(slide.id, params["showOnInfo"] != null).bind()
                "${SlideEditData.fromRow(slide).getName()} saved"
            }
            call.respondToForm(app, result, back)
        }

        post("/admin/screen/{slideSet}/run-order") {
            val slideSetName = call.parameters["slideSet"].orEmpty()
            val params = call.receiveParameters()
            val result = either {
                val slides = app.screen.getSlideSet(slideSetRow(slideSetName).bind().id).bind()
                val (order, moved) = reorder(params, slides.map { it.id }).bind()
                order.forEachIndexed { index, slideId -> app.screen.setRunOrder(slideId, index).bind() }
                moved?.let { (slideId, words) ->
                    "${SlideEditData.fromRow(slides.first { it.id == slideId }).getName()} moved $words"
                } ?: "Running order saved"
            }
            val anchor = reorderedId(params)?.let { "#slide-$it" }.orEmpty()
            call.respondToForm(app, result, "/admin/screen/$slideSetName$anchor", refused = "Not moved")
        }

        // Deleting a slide without the script: the dialog's question as a page of its own, then the form it holds
        get("/admin/screen/slides/{id}/delete") {
            call.respondEither {
                val slide = app.screen.getSlide(call.parameterUUID("id").bind()).bind()
                AdminScreenPage.renderDeleteSlide(SlideEditData.fromRow(slide))
            }
        }

        post("/admin/screen/slides/{id}/delete") {
            var back = "/admin/screen"
            val result = either {
                val slide = app.screen.getSlide(call.parameterUUID("id").bind()).bind()
                back = "/admin/screen/${slide.slideSet}"
                if (slide.readOnly) raise(Notice("This slide is made from the party’s own data"))
                app.screen.delete(slide.id).bind()
                "${SlideEditData.fromRow(slide).getName()} deleted"
            }
            call.respondToForm(app, result, back, refused = "Not deleted")
        }

        get("/admin/screen/slideset/{id}/delete") {
            call.respondEither {
                val set = slideSetRow(call.parameterString("id").bind()).bind()
                AdminScreenPage.renderDeleteSet(set, app.screen.getSlideSet(set.id).bind().size)
            }
        }

        post("/admin/screen/slideset/{id}/delete") {
            val id = call.parameters["id"].orEmpty()
            val result = either {
                val set = slideSetRow(id).bind()
                app.screen.deleteSlideSet(set.id).bind()
                "${set.name} deleted"
            }
            val back = if (result.isRight()) "/admin/screen/${SlideSetRow.DEFAULT}" else "/admin/screen/$id"
            call.respondToForm(app, result, back, refused = "Not deleted")
        }

        // How many image slides a round of auto run shows: empty is all of them
        post("/admin/screen/slideset/{id}/images") {
            val id = call.parameters["id"].orEmpty()
            val raw = call.receiveParameters()["maxImageSlides"].orEmpty().trim()
            val result = either {
                val set = slideSetRow(id).bind()
                val value = if (raw.isEmpty()) null else {
                    raw.toIntOrNull()?.takeIf { it >= 0 }
                        ?: raise(Notice("Write a whole number, or leave it empty to show them all"))
                }
                app.screen.setMaxImageSlides(set.id, value).bind()
                "Images per round saved"
            }
            call.respondToForm(app, result, "/admin/screen/$id")
        }
    }
}

// Process a "create slide" form submission: persist a new slide of type T in the
// given slide set (visible by default, matching the new dropdown flow) and redirect
// back to the slide-set page. When it is refused, re-render the form as it was sent, with its errors.
suspend inline fun <reified T> ApplicationCall.createSlide(
    app: AppServices,
    crossinline onError: suspend (AppResult<String>, Form<T>) -> AppResult<Renderable>
) where
        T : Slide<T>,
        T : Validateable<T> {
    processForm<T>(
        { slide ->
            val slideSetName = parameterString("slideSet").bind()
            app.screen.addSlide(slideSetName, slide, makeVisible = true).bind()
            userSession(app).getOrNull()?.let { app.messages.sendMessage(it.id, MessageType.SUCCESS, "${slide.getName().ifBlank { "Slide" }} added") }
            Redirection("/admin/screen/$slideSetName")
        },
        { refused ->
            onError(parameterString("slideSet"), refused).bind()
        }
    )
}

suspend inline fun <reified T> ApplicationCall.updateSlide(
    app: AppServices,
    crossinline onError: suspend (AppResult<String>, AppResult<UUID>, Form<T>) -> AppResult<Renderable>
) where
        T : Slide<T>,
        T : Validateable<T> {
    processForm<T>(
        { slide ->
            val id = parameterUUID("slideId").bind()
            val slideSetName = parameterString("slideSet").bind()
            app.screen.update(id, slide).bind()
            userSession(app).getOrNull()?.let { app.messages.sendMessage(it.id, MessageType.SUCCESS, "${slide.getName().ifBlank { "Slide" }} saved") }
            Redirection("/admin/screen/$slideSetName")
        },
        { refused ->
            onError(
                parameterString("slideSet"),
                parameterUUID("slideId"),
                refused,
            ).bind()
        }
    )
}
