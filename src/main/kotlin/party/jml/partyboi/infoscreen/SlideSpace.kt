package party.jml.partyboi.infoscreen

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import party.jml.partyboi.templates.components.markdownToHtml

/**
 * How much text fits a slide of the info screen, so that it reads from across the hall. The measures are the default
 * theme's (assets/screen/screen.css at 1920 x 1080) whatever theme is in use: themes change after the slides are
 * written, so the limit stays the same. /screen/examples shows the fullest slides, for themes to be designed against.
 */
object SlideSpace {
    /** Lines of text on a text slide, under a QR code slide's title and in an entry's message to the audience. */
    const val TEXT_LINES = 8

    /** Lines of a Wi-Fi slide's description, below the network's name and password. */
    const val WIFI_LINES = 4

    /** Lines of a timer's message, below the time left. */
    const val TIMER_LINES = 4

    /** Lines of events on one page of the schedule. */
    const val SCHEDULE_LINES = 12

    private const val MAX_TITLE_LINES = 3
    private const val MIN_TEXT_LINES = 2

    // Characters on a line
    const val FULL_WIDTH = 100
    const val BESIDE_CODE_WIDTH = 65
    private const val TITLE_WIDTH = 38
    private const val AUTHOR_WIDTH = 66
    private const val EVENT_WIDTH = 90
    private const val INDENT = 3

    // A line of a title or an author takes the space of two lines of text
    private const val LARGE_LINE = 2

    private val headings = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val indented = setOf("ul", "ol", "blockquote", "dd")
    private val blocks = headings + indented + setOf(
        "p", "div", "li", "pre", "table", "thead", "tbody", "tfoot", "tr", "dl", "dt", "hr",
    )

    /** What is wrong with a slide's title, or null when it fits. */
    fun titleProblem(title: String): String? {
        val lines = wrappedLines(title, TITLE_WIDTH)
        return if (lines > MAX_TITLE_LINES)
            "Title takes about $lines lines on the big screen, and $MAX_TITLE_LINES fit. Shorten it."
        else null
    }

    /**
     * What is wrong with a slide's Markdown text, or null when it fits. A [title] or an [author] of several lines
     * leaves fewer lines for the text, but always some.
     */
    fun textProblem(
        label: String,
        text: String,
        limit: Int = TEXT_LINES,
        width: Int = FULL_WIDTH,
        title: String = "",
        author: String = "",
    ): String? {
        val taken = LARGE_LINE * (extraLines(title, TITLE_WIDTH) + extraLines(author, AUTHOR_WIDTH))
        val room = (limit - taken).coerceAtLeast(MIN_TEXT_LINES)
        val lines = markdownLines(text, width)
        return when {
            lines <= room -> null
            room < limit -> "$label takes about $lines lines on the big screen, and $room fit with a title this long. Shorten either."
            else -> "$label takes about $lines lines on the big screen, and $room fit. Shorten it."
        }
    }

    /** What is wrong with an entry's message to the audience on the entry's slide, or null when it fits. */
    fun entryProblem(title: String, author: String, message: String, chips: List<String>): String? =
        textProblem(
            label = "Message to the audience",
            text = message,
            // The place in the running order isn't known yet: two digits are as many as compos have
            title = (listOf("#00", title) + chips).joinToString(" "),
            author = author,
        )

    /** The lines that Markdown takes on the screen, without the space between its paragraphs. */
    fun markdownLines(source: String, width: Int = FULL_WIDTH): Int =
        if (source.isBlank()) 0 else blockLines(Jsoup.parseBodyFragment(markdownToHtml(source)).body(), width)

    /** The lines that running text takes when it wraps between words. A word longer than a line is broken. */
    fun wrappedLines(text: String, width: Int): Int {
        var lines = 0
        var used = width
        text.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach { word ->
            if (lines > 0 && used + 1 + word.length <= width) {
                used += 1 + word.length
            } else {
                lines += (word.length + width - 1) / width
                used = (word.length - 1) % width + 1
            }
        }
        return lines
    }

    /** Splits a day's events, in order, into pages that fit the screen. Every page has an event, however long. */
    fun <T> schedulePages(events: List<T>, name: (T) -> String): List<List<T>> {
        val pages = mutableListOf<MutableList<T>>()
        var used = 0
        events.forEach { event ->
            val lines = wrappedLines(name(event), EVENT_WIDTH).coerceAtLeast(1)
            if (pages.isEmpty() || used + lines > SCHEDULE_LINES) {
                pages.add(mutableListOf())
                used = 0
            }
            pages.last().add(event)
            used += lines
        }
        return pages
    }

    private fun extraLines(text: String, width: Int): Int = (wrappedLines(text, width) - 1).coerceAtLeast(0)

    private fun blockLines(element: Element, width: Int): Int {
        val tag = element.normalName()
        return when (tag) {
            "hr" -> 1
            // Keeps its own line breaks
            "pre" -> element.wholeText().trimEnd().lines().sumOf { ((it.length + width - 1) / width).coerceAtLeast(1) }
            "tr" -> wrappedLines(element.text(), width).coerceAtLeast(1)
            in headings -> LARGE_LINE * inlineLines(element.childNodes(), width * 2 / 3)
            else -> {
                val inner = if (tag in indented) (width - INDENT).coerceAtLeast(INDENT) else width
                var lines = 0
                val run = mutableListOf<Node>()
                element.childNodes().forEach { node ->
                    if (node is Element && node.normalName() in blocks) {
                        lines += inlineLines(run, inner) + blockLines(node, inner)
                        run.clear()
                    } else {
                        run.add(node)
                    }
                }
                lines += inlineLines(run, inner)
                // An empty list item still shows its bullet
                if (tag == "li") lines.coerceAtLeast(1) else lines
            }
        }
    }

    private fun inlineLines(nodes: List<Node>, width: Int): Int {
        val text = StringBuilder()
        fun collect(node: Node) {
            when {
                node is TextNode -> text.append(node.wholeText.replace('\n', ' '))
                node is Element && node.normalName() == "br" -> text.append('\n')
                else -> node.childNodes().forEach(::collect)
            }
        }
        nodes.forEach(::collect)
        if (text.isBlank()) return 0
        return text.toString().trim().lines().sumOf { wrappedLines(it, width).coerceAtLeast(1) }
    }
}
