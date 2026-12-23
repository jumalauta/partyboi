package party.jml

import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.infoscreen.getExampleSlides
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SlideSpaceTest {
    private fun list(n: Int) = (1..n).joinToString("\n") { "- Item $it" }
    private fun errors(slide: party.jml.partyboi.infoscreen.slides.Slide<*>) =
        slide.spaceErrors().mapNotNull { it.getOrNull()?.target }

    @Test
    fun textWrapsBetweenWords() {
        assertEquals(0, SlideSpace.wrappedLines("  ", 10))
        assertEquals(1, SlideSpace.wrappedLines("12345 7890", 10))
        assertEquals(2, SlideSpace.wrappedLines("12345 78901", 10))
        assertEquals(3, SlideSpace.wrappedLines("a".repeat(25), 10))
        assertEquals(3, SlideSpace.wrappedLines("a".repeat(25) + " 789", 10))
        assertEquals(4, SlideSpace.wrappedLines("a".repeat(25) + " 78901", 10))
    }

    @Test
    fun markdownCountsAsItIsShown() {
        assertEquals(0, SlideSpace.markdownLines(" \n "))
        assertEquals(1, SlideSpace.markdownLines("One\nparagraph"))
        assertEquals(2, SlideSpace.markdownLines("Two\n\nparagraphs"))
        assertEquals(2, SlideSpace.markdownLines("A hard  \nbreak"))
        assertEquals(4, SlideSpace.markdownLines("Text\r\n\r\n" + list(3)))
        assertEquals(3, SlideSpace.markdownLines("- One\n  - Nested\n- Two"))
        assertEquals(3, SlideSpace.markdownLines("## Heading\n\nText"))
        assertEquals(3, SlideSpace.markdownLines("```\na\n\nb\n```"))
        // Marks and addresses that don't show take no space
        assertEquals(1, SlideSpace.markdownLines("**a** [link](https://example.com/${"x".repeat(200)})"))
    }

    @Test
    fun theLimitIsTheLastThatFits() {
        assertEquals(emptyList(), errors(TextSlide("Title", list(8))))
        assertEquals(listOf("content"), errors(TextSlide("Title", list(9))))
        assertEquals(emptyList(), errors(QrCodeSlide("Title", "a", list(8))))
        assertEquals(listOf("description"), errors(QrCodeSlide("Title", "a", list(9))))
        assertEquals(emptyList(), errors(WifiSlide("Title", "net", description = list(4))))
        assertEquals(listOf("description"), errors(WifiSlide("Title", "net", description = list(5))))
    }

    @Test
    fun aLongTitleLeavesLessRoom() {
        val twoLines = "word ".repeat(10)
        assertEquals(emptyList(), errors(TextSlide(twoLines, list(6))))
        assertEquals(listOf("content"), errors(TextSlide(twoLines, list(7))))
        assertEquals(listOf("title"), errors(TextSlide("word ".repeat(30), "")))
    }

    @Test
    fun theLongestEntryTitleStillLeavesRoomForAShortMessage() {
        val long = "word ".repeat(26).take(128)
        assertNull(SlideSpace.entryProblem(long, long, "", listOf("AI", "Remote")))
        assertNull(SlideSpace.entryProblem(long, long, list(2), listOf("AI", "Remote")))
        assertNotNull(SlideSpace.entryProblem(long, long, list(3), emptyList()))
    }

    @Test
    fun everyExampleFits() {
        getExampleSlides().forEach { assertEquals(emptyList(), errors(it.slide), it.name) }
        val fullest = getExampleSlides().associate { it.name to it.slide }
        assertEquals(8, SlideSpace.markdownLines((fullest.getValue("Wall of text") as TextSlide).content))
        assertEquals(8, SlideSpace.markdownLines((fullest.getValue("QR Code & text") as QrCodeSlide).description, SlideSpace.BESIDE_CODE_WIDTH))
        assertEquals(4, SlideSpace.markdownLines((fullest.getValue("Wi-Fi & text") as WifiSlide).description, SlideSpace.BESIDE_CODE_WIDTH))
        assertEquals(8, SlideSpace.markdownLines((fullest.getValue("Compo entry") as TextSlide).content))
    }

    @Test
    fun scheduleSplitsIntoPages() {
        fun sizes(events: List<String>) = SlideSpace.schedulePages(events) { it }.map { it.size }
        assertEquals(emptyList(), sizes(emptyList()))
        assertEquals(listOf(12), sizes(List(12) { "Event" }))
        assertEquals(listOf(12, 1), sizes(List(13) { "Event" }))
        // A name of two lines takes the space of two events
        assertEquals(listOf(11, 1), sizes(List(11) { "Event" } + "word ".repeat(25)))
        assertEquals(listOf(1, 1, 1), sizes(listOf("Event", "a".repeat(2000), "Event")))
    }
}
