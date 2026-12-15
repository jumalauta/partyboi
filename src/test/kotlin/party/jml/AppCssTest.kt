package party.jml

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `assets/app.css` is layout glue on top of the design system: where things sit and how much room they take. The design
 * system styles plain HTML, so this stylesheet restyles none of the elements it styles, and gives none of its own
 * elements a class the design system uses. Every colour, font, size of text, radius and gap in it is one of the design
 * system's tokens. What a page needs beyond that is added to the design system, not here.
 */
class AppCssTest {
    private val css = stripComments(File("src/main/resources/assets/app.css").readText())
    private val rules = rulesOf(css)
    private val designSystem = File(System.getProperty("designSystemDir") ?: "designsystem")

    /** The class names the design system's components use: reserved for it. */
    private val reserved = Regex("\"([a-z][a-z0-9-]*)\"").findAll(designSystem.resolve("dist/classes.json").readText()
        .substringAfter("\"reserved\"")).map { it.groupValues[1] }.toSet()

    /** The elements the design system's components style: the element of a rule's subject, where the rule does more than place it. */
    private val styledElements = rulesOf(stripComments(designSystem.resolve("dist/components.css").readText()))
        .filter { (_, body) -> declarationsOf(body).any { (property, _) -> !property.startsWith("--") && !PLACEMENT.matches(property) } }
        .flatMap { (selector, _) -> splitTopLevel(selector).flatMap { elementsOf(subjectOf(it)) } }
        .toSet()
    private val declarations = rules.flatMap { (selector, body) ->
        body.split(";").map { it.trim() }.filter { it.isNotEmpty() }.map { Triple(selector, it.substringBefore(":").trim(), it.substringAfter(":").trim()) }
    }

    /** Properties whose value is the design system's to give. */
    private val themed = setOf("color", "background", "background-color", "fill", "stroke", "border-color", "outline-color", "box-shadow",
        "font-family", "font-size", "font-weight", "line-height", "border-radius")
    private val spacing = setOf("gap", "row-gap", "column-gap", "margin", "padding", "inset")
    private val token = Regex("var\\(--ds-[a-z0-9-]+\\)")
    private val plain = setOf("0", "none", "inherit", "currentColor", "transparent", "auto")

    @Test
    fun `the stylesheet and the design system are found`() {
        assertTrue(File("src/main/resources/assets/app.css").isFile, "src/main/resources/assets/app.css")
        assertTrue(designSystem.resolve("dist/components.css").isFile, "No design system in $designSystem")
    }

    @Test
    fun `the design system's elements and reserved names are read`() {
        assertTrue(reserved.containsAll(setOf("primary", "list", "icon")), "Reserved names: $reserved")
        assertTrue(styledElements.containsAll(setOf("button", "input", "table", "dialog")), "Styled elements: $styledElements")
    }

    @Test
    fun `no class takes a name the design system uses`() =
        assertEquals(emptyList(), rules.flatMap { (selector, _) -> Regex("\\.([A-Za-z_][\\w-]*)").findAll(selector).map { it.groupValues[1] }
            .filter { it in reserved }.map { ".$it in $selector" } }, "Classes reserved by the design system (dist/classes.json)")

    @Test
    fun `no rule restyles an element the design system styles`() =
        assertEquals(emptyList(), rules.filter { (_, body) -> declarationsOf(body).any { (property, _) -> !property.startsWith("--") && !PLACEMENT.matches(property) } }
            .flatMap { (selector, _) -> splitTopLevel(selector).filter { part -> subjectOf(part).let { s -> isBare(s) && elementsOf(s).any { it in styledElements } } } },
            "Rules whose subject is a bare element the design system styles: give the element a class of the page's own")

    @Test
    fun `colours, type and radii are tokens`() =
        assertEquals(emptyList(), declarations.filter { (_, property, value) -> property in themed && !token.matches(value) && value !in plain }
            .map { (selector, property, value) -> "$selector { $property: $value }" })

    @Test
    fun `gaps, margins and padding are tokens`() =
        assertEquals(emptyList(), declarations.filter { (_, property, _) -> spacing.any { property == it || property.startsWith("$it-") } }
            .filter { (_, _, value) -> !value.split(" ").all { token.matches(it) || it in plain } }
            .map { (selector, property, value) -> "$selector { $property: $value }" })

    @Test
    fun `no colour is written out, and every variable is the design system's`() {
        val values = declarations.map { it.third }
        assertEquals(emptyList(), values.filter { Regex("#[0-9a-fA-F]{3,8}\\b|\\b(rgba?|hsla?|oklch|oklab|lab|lch|color-mix|color)\\(").containsMatchIn(it) })
        assertEquals(emptyList(), values.flatMap { Regex("var\\((--[a-z0-9-]+)").findAll(it).map { m -> m.groupValues[1] } }.filter { !it.startsWith("--ds-") })
    }

    companion object {
        /** What only places or sizes a box, as the design system's audit counts it: the page's own layout, not a restyle. */
        val PLACEMENT = Regex("^(margin.*|grid-(area|column|row).*|flex(-grow|-shrink|-basis)?|align-self|justify-self|place-self|order|(min-|max-)?(inline-size|block-size|width|height))$")

        fun stripComments(css: String) = css.replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
        /** Every innermost rule, its selector and its body. Layers and media queries are only wrappers here. */
        fun rulesOf(css: String) = Regex("([^{}]+)\\{([^{}]*)\\}").findAll(css).map { it.groupValues[1].trim() to it.groupValues[2] }
            .filter { !it.first.startsWith("@") }.toList()
        fun declarationsOf(body: String) = body.split(";").map { it.trim() }.filter { ":" in it }.map { it.substringBefore(":").trim() to it.substringAfter(":").trim() }

        /** A selector list split at its own commas, not at those inside parentheses. */
        fun splitTopLevel(selector: String): List<String> {
            val parts = mutableListOf<String>(); var depth = 0; var start = 0
            selector.forEachIndexed { i, c ->
                when (c) { '(' -> depth++; ')' -> depth--; ',' -> if (depth == 0) { parts += selector.substring(start, i).trim(); start = i + 1 } }
            }
            return parts + selector.substring(start).trim()
        }
        /** The last compound of a selector: what it styles. */
        fun subjectOf(selector: String): String {
            var depth = 0; var start = 0
            selector.forEachIndexed { i, c ->
                when (c) { '(' -> depth++; ')' -> depth--; ' ', '>', '+', '~' -> if (depth == 0) start = i + 1 }
            }
            return selector.substring(start).trim()
        }
        /** A compound with the functional parts that don't name its element left out: :not(), :has() and attribute values. */
        private fun own(compound: String): String {
            var s = compound.replace(Regex("\\[[^\\]]*\\]"), "[]")
            while (true) {
                val m = Regex(":(not|has)\\(").find(s) ?: break
                var depth = 0; var end = m.range.last
                for (i in m.range.last until s.length) { if (s[i] == '(') depth++; if (s[i] == ')') { depth--; if (depth == 0) { end = i; break } } }
                s = s.removeRange(m.range.first, end + 1)
            }
            return s
        }
        /** The element names in a compound, also those in its :is() and :where() lists. */
        fun elementsOf(compound: String) = Regex("(?<![\\w.#:-])([a-z][a-z0-9]*)(?![\\w(-])").findAll(own(compound)).map { it.groupValues[1] }.toSet()
        /** A compound that names no class, id or attribute of its own. */
        fun isBare(compound: String) = own(compound).let { "." !in it && "#" !in it && "[" !in it }
    }
}
