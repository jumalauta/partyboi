package party.jml.visual

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import party.jml.partyboi.infoscreen.InfoScreenPage
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.getRenderedExampleSlides
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.TimerSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The fullest slides that SlideSpace allows, in a browser with the default theme on a 1920 x 1080 screen: none runs
 * off the screen, and running text takes no more lines than SlideSpace says. Pictures go to build/reports/visual-slides.
 */
class SlideFitTest {
    @Test
    fun `the fullest slides fit the screen`() {
        val app = VisualApp.app
        val paragraphs = (1..8).joinToString("\n\n") { "Paragraph $it" }
        val longTitle = "Wonderful ".repeat(13).take(128)
        val slides = getRenderedExampleSlides(app).filter { it.name != "__INIT__" }.map { it.name to it.content } + listOf(
            "Eight paragraphs" to TextSlide("Title", paragraphs),
            "Three title lines" to TextSlide("Wonderful ".repeat(9), "One\n\nTwo\n\nThree\n\nFour"),
            "Longest entry" to TextSlide("#12 $longTitle", "- One\n- Two", TextSlide.CompoEntryVariant, listOf("AI", "Remote"), longTitle),
            "Eight paragraphs beside a code" to QrCodeSlide("Title", "https://example.com", paragraphs),
            "Fullest Wi-Fi" to WifiSlide("Title", "Harbour Lights 2026", "a".repeat(63), description = "One\n\nTwo\n\nThree\n\nFour"),
            "Fullest timer" to TimerSlide("One\n\nTwo\n\nThree\n\nFour", remainingMs = 60_000),
        ).map { (name, slide) ->
            assertTrue(name == "Longest entry" || slide.spaceErrors().none { it.isSome() }, "$name is within the limits")
            name to InfoScreenPage.renderContent(slide, app)
        }
        val pictures = File(System.getProperty("visualReportDir") ?: "build/reports/visual").resolveSibling("visual-slides").apply { mkdirs() }

        Playwright.create().use { playwright ->
            playwright.chromium().launch(BrowserType.LaunchOptions().setHeadless(true)).use { browser ->
                val page = browser.newPage(Browser.NewPageOptions().setViewportSize(1920, 1080))
                page.navigate(VisualApp.base + "/screen")
                val problems = slides.flatMap { (name, html) ->
                    page.evaluate(
                        """async html => {
                            document.querySelector("#screen1").innerHTML = html;
                            await document.fonts.ready;
                            await Promise.all([...document.images].map(i => i.decode().catch(() => {})));
                        }""", html
                    )
                    page.screenshot(Page.ScreenshotOptions().setPath(pictures.resolve("${name.replace(Regex("\\W+"), "-")}.png").toPath()))
                    val height = (page.evaluate("document.querySelector('#screen1 article').getBoundingClientRect().height") as Number).toDouble()
                    println("$name: $height px")
                    if (height > 1080) listOf("$name is $height px high") else emptyList()
                }
                assertEquals(emptyList(), problems)

                val shown = """selector => [...document.querySelectorAll(selector)].map(p =>
                    Math.round(p.getBoundingClientRect().height / parseFloat(getComputedStyle(p).fontSize) / 1.14))"""
                listOf("Wall of text" to SlideSpace.FULL_WIDTH, "QR Code & text" to SlideSpace.BESIDE_CODE_WIDTH).forEach { (name, width) ->
                    page.evaluate("html => { document.querySelector('#screen1').innerHTML = html }", slides.first { it.first == name }.second)
                    val lines = (page.evaluate(shown, "#screen1 p") as List<*>).map { (it as Number).toInt() }
                    val texts = (page.evaluate("[...document.querySelectorAll('#screen1 p')].map(p => p.textContent)") as List<*>).map { it as String }
                    println("$name: $lines lines shown")
                    texts.zip(lines).forEach { (text, count) ->
                        val calculated = SlideSpace.wrappedLines(text, width)
                        assertTrue(calculated - count in 0..1, "$name: $calculated lines calculated, $count shown")
                    }
                }
            }
        }
    }
}
