package party.jml.partyboi.templates.components

import kotlinx.html.*
import org.intellij.markdown.flavours.commonmark.CommonMarkFlavourDescriptor
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.MarkdownParser
import org.jsoup.Jsoup
import org.jsoup.safety.Safelist

/**
 * Markdown as HTML. On a design system page pass classes = "prose": running text at the prose size and measure. It is
 * always someone's own writing, the organisers' or an entrant's, so it is marked data-user-text: the visual tests'
 * copy check leaves it as written.
 */
fun FlowContent.markdown(source: String, classes: String? = null) {
    div(classes = classes) {
        attributes["data-user-text"] = ""
        unsafe { raw(markdownToHtml(source)) }
    }
}

/** Markdown as HTML that is safe to show, whoever wrote it. */
fun markdownToHtml(source: String): String {
    val fixedSource = source.replace("\r\n", "\n").trim()
    val flavour = CommonMarkFlavourDescriptor()
    val parser = MarkdownParser(flavour)
    val ast = parser.buildMarkdownTreeFromString(fixedSource)
    val html = HtmlGenerator(fixedSource, ast, flavour).generateHtml()
    val safelist = Safelist.relaxed()
        .addAttributes("a", "target")
        .removeProtocols("a", "href", "ftp", "javascript")
    return Jsoup.clean(html, safelist)
}