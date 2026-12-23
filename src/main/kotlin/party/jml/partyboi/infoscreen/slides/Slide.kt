package party.jml.partyboi.infoscreen.slides

import arrow.core.Option
import kotlinx.html.FlowContent
import kotlinx.serialization.Serializable
import party.jml.partyboi.AppServices
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Form
import party.jml.partyboi.infoscreen.SlideType
import party.jml.partyboi.validation.Validateable

@Serializable
sealed interface Slide<A : Validateable<A>> {
    suspend fun render(ctx: FlowContent, app: AppServices)
    fun variant(): String? = null
    fun getForm(): Form<A>
    fun toJson(): String
    fun getName(): String
    fun getType(): SlideType

    /** The texts that take more space than the screen has, see SlideSpace. */
    fun spaceErrors(): List<Option<ValidationError.Message>> = emptyList()
}
