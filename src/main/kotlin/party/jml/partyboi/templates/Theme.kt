package party.jml.partyboi.templates

data class Theme(
    val accent: Accents.Accent,
) {
    companion object {
        val Default get() = Theme(accent = Accents.default)
    }

    /** The Pico colour scheme closest to the accent, for the pages not moved to the design system yet. */
    val picoFile: String
        get() = mapOf(
            "azure" to "pico.min.css", "indigo" to "pico.indigo.min.css", "violet" to "pico.violet.min.css",
            "pink" to "pico.pink.min.css", "teal" to "pico.cyan.min.css", "green" to "pico.green.min.css",
            "cream" to "pico.sand.min.css", "grey" to "pico.grey.min.css",
        )[accent.name] ?: "pico.min.css"
}

/**
 * Pico's colour schemes, which the party's colour setting held before the design system. A stored name still
 * reads, as the accent nearest to it (see Accents.resolve). Red and amber are the design system's danger and
 * warning colours, so a red or yellow scheme moves to the nearest accent that isn't one of them.
 */
enum class ColorScheme(val nearestAccent: String) {
    Red("pink"),
    Pink("pink"),
    Fuchsia("pink"),
    Purple("violet"),
    Violet("violet"),
    Indigo("indigo"),
    Blue("azure"),
    Azure("azure"),
    Cyan("teal"),
    Jade("teal"),
    Green("green"),
    Lime("green"),
    Yellow("cream"),
    Amber("cream"),
    Pumpkin("cream"),
    Orange("pink"),
    Sand("cream"),
    Grey("grey"),
    Zinc("grey"),
    Slate("grey"),
}
