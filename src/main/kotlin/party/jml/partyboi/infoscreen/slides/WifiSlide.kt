package party.jml.partyboi.infoscreen.slides

import arrow.core.Option
import kotlinx.html.FlowContent
import kotlinx.html.dd
import kotlinx.html.div
import kotlinx.html.dl
import kotlinx.html.dt
import kotlinx.html.h1
import kotlinx.html.img
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import party.jml.partyboi.AppServices
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.form.Description
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Label
import party.jml.partyboi.form.Large
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.SlideType
import party.jml.partyboi.qrcode.QrCode
import party.jml.partyboi.templates.components.markdown
import party.jml.partyboi.validation.NotEmpty
import party.jml.partyboi.validation.Validateable

/** A code that phones scan to join a Wi-Fi network, with the network's name and password beside it for the rest. */
@Serializable
data class WifiSlide(
    @Label("Title")
    val title: String,
    @Label("Network name")
    @NotEmpty
    val network: String,
    @Label("Password")
    @Description("Leave it empty for an open network.")
    val password: String = "",
    @Label("Hidden network")
    val hidden: Boolean = false,
    @Label("Description")
    @Description("Up to ${SlideSpace.WIFI_LINES} lines beside the code, about ${SlideSpace.BESIDE_CODE_WIDTH} characters each.")
    @Large
    val description: String = "",
) : Slide<WifiSlide>, Validateable<WifiSlide> {
    override suspend fun render(ctx: FlowContent, app: AppServices) {
        val slide = this
        with(ctx) {
            h1 { +slide.title }
            div(classes = "columns") {
                div(classes = "qrcode") {
                    img(src = QrCode.imageSrc(slide.code()))
                }
                div(classes = "description") {
                    networkTerms(slide)
                    markdown(slide.description)
                }
            }
        }
    }

    /**
     * The text in the code, in the format phones read from a Wi-Fi code. A network with a password says WPA,
     * which phones take for any network with a password.
     */
    fun code(): String = buildString {
        append("WIFI:")
        append(if (password.isEmpty()) "T:nopass;" else "T:WPA;")
        append("S:").append(escape(network)).append(';')
        if (password.isNotEmpty()) append("P:").append(escape(password)).append(';')
        if (hidden) append("H:true;")
        append(';')
    }

    override fun spaceErrors(): List<Option<ValidationError.Message>> = listOf(
        problem("title", title, SlideSpace.titleProblem(title)),
        problem("description", description, SlideSpace.textProblem(
            "Description", description, SlideSpace.WIFI_LINES, SlideSpace.BESIDE_CODE_WIDTH, title,
        )),
    )

    override fun validationErrors(): List<Option<ValidationError.Message>> = listOf(
        // The limit of a network's name is in bytes, not in letters
        cond(
            "network", network, network.toByteArray(Charsets.UTF_8).size > NETWORK_MAX_BYTES,
            "Network name can have at most $NETWORK_MAX_BYTES characters, and letters such as ä and ö take two",
        ),
        cond(
            "password", password, !isValidPassword(password),
            "Password needs 8 to 63 characters. Leave it empty for an open network.",
        ),
    ) + spaceErrors()

    override fun getForm(): Form<WifiSlide> = Form(WifiSlide::class, this, initial = true)
    override fun toJson(): String = Json.encodeToString(this)
    override fun getName(): String = title
    override fun getType(): SlideType = SlideType("wifi", "Wi-Fi slide")

    companion object {
        val Empty = WifiSlide(
            title = "",
            network = "",
        )

        private const val NETWORK_MAX_BYTES = 32
        private val HEX_KEY = Regex("[0-9a-fA-F]{64}")

        /** None, a passphrase of 8 to 63 characters, or a key of 64 hex digits. */
        fun isValidPassword(password: String): Boolean =
            password.isEmpty() || password.length in 8..63 || HEX_KEY.matches(password)

        /** A backslash before each character that the format gives a meaning. */
        private fun escape(text: String): String = buildString {
            text.forEach { c ->
                if (c in "\\;,:\"") append('\\')
                append(c)
            }
        }
    }
}

/** The network's name and password, for those who can't scan the code. */
fun FlowContent.networkTerms(slide: WifiSlide) {
    dl {
        dt { +"Network" }
        dd { attributes["data-user-text"] = ""; +slide.network }
        dt { +"Password" }
        if (slide.password.isEmpty()) {
            dd { +"None: the network is open" }
        } else {
            dd { attributes["data-user-text"] = ""; +slide.password }
        }
    }
}
