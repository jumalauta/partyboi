package party.jml.partyboi.infoscreen.slides

import arrow.core.Option
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.img
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import party.jml.partyboi.AppServices
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Description
import party.jml.partyboi.form.FieldPresentation
import party.jml.partyboi.form.Presentation
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.Large
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.SlideType
import party.jml.partyboi.qrcode.QrCode
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable

@Serializable
data class QrCodeSlide(
    @Label("Title")
    val title: String,
    @Label("Address")
    @Description("The web address the code opens.")
    @Presentation(FieldPresentation.url)
    @NotEmpty
    val qrcode: String,
    @Label("Description")
    @Description("Up to ${SlideSpace.TEXT_LINES} lines beside the code, about ${SlideSpace.BESIDE_CODE_WIDTH} characters each.")
    @Large
    val description: String,
) : Slide<QrCodeSlide>, Validateable<QrCodeSlide> {
    override suspend fun render(ctx: FlowContent, app: AppServices) {
        val myTitle = title
        with(ctx) {
            h1 { +myTitle }
            div(classes = "columns") {
                div(classes = "qrcode") {
                    img(src = qrCodeSrc())
                }
                div(classes = "description") {
                    markdown(description)
                }
            }
        }
    }

    override fun spaceErrors(): List<Option<ValidationError.Message>> = listOf(
        problem("title", title, SlideSpace.titleProblem(title)),
        problem("description", description, SlideSpace.textProblem("Description", description, width = SlideSpace.BESIDE_CODE_WIDTH, title = title)),
    )

    override fun validationErrors(): List<Option<ValidationError.Message>> = spaceErrors()

    override fun getForm(): Form<QrCodeSlide> = Form(QrCodeSlide::class, this, initial = true)
    override fun toJson(): String = Json.encodeToString(this)
    override fun getName(): String = title
    override fun getType(): SlideType = SlideType("qrcode", "QR code slide")

    fun qrCodeSrc(): String = QrCode.imageSrc(qrcode)

    companion object {
        val Empty = QrCodeSlide(
            title = "",
            qrcode = "",
            description = "",
        )
    }
}