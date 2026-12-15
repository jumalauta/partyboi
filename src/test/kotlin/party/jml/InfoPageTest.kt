package party.jml

import arrow.core.raise.either
import arrow.core.right
import it.skrape.matchers.toBe
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.infoscreen.slides.TextSlide
import kotlin.test.Test

class InfoPageTest : PartyboiTester {
    @Test
    fun testEmptyInfoPage() = test {
        setupServices { Unit.right() }
        it.get("/") {
            findFirst(".split > div") { text.toBe("Nothing to share yet.") }
            findFirst("aside section > p") { text.toBe("The schedule will be published soon.") }
        }
    }

    @Test
    fun testInfoNuggets() = test {
        setupServices {
            either {
                val slide1 = screen.addSlide("default", TextSlide("Hello, world!", "Nice to be here!")).bind()
                screen.showOnInfo(slide1.id, true).bind()
                screen.addSlide("default", TextSlide("Food wave", "Food wave begins at 14:00")).bind()
            }
        }

        it.get("/") {
            findFirst(".split > div .sheet > section") { text.toBe("Hello, world! Nice to be here!") }
            findAll(".split > div .sheet > section").size.toBe(1)
            findFirst("aside section > p") { text.toBe("The schedule will be published soon.") }
        }
    }

    @Test
    fun testSchedule() = test {
        setupServices {
            either {
                events.add(
                    NewEvent(
                        name = "Foodwave",
                        startTime = LocalDateTime(2025, 2, 18, 20, 8).toInstant(TimeZone.currentSystemDefault()),
                        visible = true
                    )
                ).bind()
                events.add(
                    NewEvent(
                        name = "Secret santa",
                        startTime = LocalDateTime(2025, 2, 20, 20, 8).toInstant(TimeZone.currentSystemDefault()),
                        visible = false
                    ),
                ).bind()
            }
        }

        it.get("/") {
            findFirst(".split > div") { text.toBe("Nothing to share yet.") }
            findFirst("aside .sheet") { text.toBe("Tuesday 18.02.2025 20:08 Foodwave") }
        }
    }
}
