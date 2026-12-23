package party.jml.partyboi.infoscreen.slides

import arrow.core.Option
import kotlinx.html.FlowContent
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.span
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.withCompoSuffix
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.form.Description
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Hidden
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.Large
import party.jml.partyboi.infoscreen.AutoRunHalting
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.SlideType
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.validation.Validateable

@Serializable
data class TextSlide(
    @Label("Title")
    val title: String,
    @Label("Content")
    @Description("Up to ${SlideSpace.TEXT_LINES} lines on the big screen, about ${SlideSpace.FULL_WIDTH} characters each.")
    @Large
    val content: String,
    @Label("Variant")
    @Hidden
    val variant: String? = null,
    val chips: List<String>? = null,
    val author: String? = null,
) : Slide<TextSlide>, Validateable<TextSlide>, AutoRunHalting {
    override suspend fun render(ctx: FlowContent, app: AppServices) {
        with(ctx) {
            h1 {
                +title
                chips?.forEach {
                    +" "
                    span(classes = "chip") { +it }
                }
            }
            author?.let { h2 { +it } }
            markdown(content)
        }
    }

    override fun spaceErrors(): List<Option<ValidationError.Message>> = listOf(
        problem("title", title, SlideSpace.titleProblem(title)),
        problem("content", content, SlideSpace.textProblem("Content", content, title = title)),
    )

    override fun validationErrors(): List<Option<ValidationError.Message>> = spaceErrors()

    override fun variant(): String? = variant

    override fun getForm(): Form<TextSlide> = Form(TextSlide::class, this, true)
    override fun toJson(): String = Json.encodeToString(this)
    override fun getName(): String = title
    override fun getType(): SlideType = SlideType("article", "Text slide")

    override fun haltAutoRun(): Boolean = variant == CompoInfoVariant || variant == CompoEntryVariant

    companion object {
        val Empty = TextSlide("", "", null)

        const val CompoInfoVariant = "compo-info"
        const val CompoEntryVariant = "compo-entry"

        fun compoSlide(index: Int, entry: Entry, hideAuthor: Boolean): TextSlide =
            TextSlide(
                "#${index + 1} ${entry.title}",
                entry.screenComment ?: "",
                CompoEntryVariant,
                chips = entryChips(aiGenerated = entry.aiGenerated, remote = entry.remote).ifEmpty { null },
                author = if (hideAuthor) null else entry.author,
            )

        fun entryChips(aiGenerated: Boolean, remote: Boolean): List<String> =
            listOfNotNull("AI".takeIf { aiGenerated }, "Remote".takeIf { remote })

        fun compoStartsSoon(compoName: String): TextSlide =
            TextSlide("${compoName.withCompoSuffix()} starts soon", "", CompoInfoVariant)

        fun compoStartsNow(compoName: String): TextSlide =
            TextSlide("${compoName.withCompoSuffix()} starts NOW!", "", CompoInfoVariant)

        fun compoHasEnded(compoName: String): TextSlide =
            TextSlide("${compoName.withCompoSuffix()} has ended", "", CompoInfoVariant)
    }
}