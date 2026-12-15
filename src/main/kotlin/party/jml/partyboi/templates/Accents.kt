package party.jml.partyboi.templates

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The design system's accents, read from its dist/accents.json (copied into the resources under ds/ by the
 * build). The party's colour setting lists them, so an accent added to the design system shows up here when
 * the designsystem/ submodule moves, with no change in this app.
 */
object Accents {
    @Serializable
    data class Colours(val light: String, val dark: String)

    @Serializable
    data class Accent(
        val name: String,
        val label: String,
        /** Relative to the design system's dist/. */
        val stylesheet: String,
        /** A primary button's colour. */
        val solid: Colours,
        /** A link's colour. */
        val text: Colours,
    )

    @Serializable
    private data class File(val default: String, val accents: List<Accent>)

    private val file: File by lazy {
        val text = Accents::class.java.classLoader.getResourceAsStream("ds/dist/accents.json")
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("ds/dist/accents.json is missing from the resources: is the designsystem/ submodule checked out?")
        Json { ignoreUnknownKeys = true }.decodeFromString(File.serializer(), text)
    }

    val all: List<Accent> get() = file.accents
    val default: Accent get() = all.first { it.name == file.default }

    /**
     * The accent a stored setting names. Before the design system the setting held one of Pico's colour schemes,
     * such as "Blue": those still read, as the nearest accent.
     */
    fun resolve(name: String?): Accent =
        all.find { it.name == name }
            ?: ColorScheme.entries.find { it.name == name }?.let { scheme -> all.find { it.name == scheme.nearestAccent } }
            ?: default
}
