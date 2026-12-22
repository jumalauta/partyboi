package party.jml

import arrow.core.raise.either
import arrow.core.right
import it.skrape.matchers.toBe
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import party.jml.partyboi.AppServices
import party.jml.partyboi.schedule.NewEvent
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import kotlin.test.Test
import kotlin.test.assertEquals

class InfoPageTest : PartyboiTester {
    @Test
    fun testEmptyInfoPage() = test {
        setupServices { Unit.right() }
        // Nothing from the organisers yet: the schedule is the page
        it.get("/") {
            findFirst("main > section > header h2") { text.toBe("Schedule") }
            findFirst("main > section > p") { text.toBe("The schedule will be published soon.") }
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
            findFirst(".split.text > div > .sheet.stack > section") { text.toBe("Hello, world! Nice to be here!") }
            findAll(".split.text > div > .sheet.stack > section").size.toBe(1)
            // No events yet: said once, where the schedule will be, and nothing is coming up
            findAll("aside").size.toBe(1)
            findFirst("aside section > p") { text.toBe("The schedule will be published soon.") }
        }
    }

    // A Wi-Fi slide on the info page gives the network's name and password in words
    @Test
    fun testWifiNugget() = test {
        setupServices {
            either {
                val open = screen.addSlide("default", WifiSlide("Wi-Fi", "Winterfarjan", description = "Join us")).bind()
                screen.showOnInfo(open.id, true).bind()
                val locked = screen.addSlide("default", WifiSlide("Crew Wi-Fi", "Crewnet", "secret123")).bind()
                screen.showOnInfo(locked.id, true).bind()
            }
        }

        it.get("/") {
            findAll(".split.text > div > .sheet.stack > section").size.toBe(2)
            findFirst(".split.text > div > .sheet.stack > section h2") { text.toBe("Wi-Fi") }
            assertEquals(
                listOf("Winterfarjan", "None: the network is open", "Crewnet", "secret123"),
                findAll(".split.text > div > .sheet.stack > section dd").map { it.text },
            )
        }
    }

    /** A text from the organisers, with which the page has both what's coming up and the whole schedule. */
    private suspend fun AppServices.addInfoText() = either {
        val slide = screen.addSlide("default", TextSlide("Welcome", "Nice to have you here")).bind()
        screen.showOnInfo(slide.id, true).bind()
    }

    @Test
    fun testScheduleWithoutTexts() = test {
        setupServices {
            events.add(NewEvent(name = "Opening", startTime = Clock.System.now().plus(1.hours), visible = true))
        }

        // The whole schedule is the page, with nothing that repeats it
        it.get("/") {
            findAll("main h2").joinToString(" | ") { it.text }.toBe("Schedule")
            findAll("main dd").joinToString(" | ") { it.text }.toBe("Opening")
        }
    }

    @Test
    fun testSchedule() = test {
        setupServices {
            either {
                addInfoText().bind()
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

        // Only what is past: nothing coming up, and the way to the whole schedule
        it.get("/") {
            findFirst("aside.brief section > p") { text.toBe("Nothing more on the schedule.") }
            findFirst("aside.brief header a") { attribute("href").toBe("#schedule") }
            findAll("aside:not(.brief) dd").joinToString(" | ") { it.text }.toBe("Foodwave")
        }
    }

    @Test
    fun testComingUp() = test {
        val zone = TimeZone.currentSystemDefault()
        val today = Clock.System.todayIn(zone)
        fun at(days: Int, hour: Int) = LocalDateTime(today.plus(days, DateTimeUnit.DAY), LocalTime(hour, 0)).toInstant(zone)
        fun date(days: Int) = today.plus(days, DateTimeUnit.DAY).displayDate()

        setupServices {
            either {
                addInfoText().bind()
                events.add(NewEvent(name = "Opening", startTime = at(-1, 18), visible = true)).bind()
                events.add(NewEvent(name = "Hidden meeting", startTime = at(1, 9), visible = false)).bind()
                events.add(NewEvent(name = "Prizegiving", startTime = at(3, 12), visible = true)).bind()
                events.add(NewEvent(name = "Demo compo", startTime = at(2, 22), visible = true)).bind()
                events.add(NewEvent(name = "Breakfast", startTime = at(1, 10), visible = true)).bind()
                events.add(NewEvent(name = "Closing", startTime = at(4, 14), visible = true)).bind()
            }
        }

        // The next three that are public, in the order they start, under their days as counted from today
        it.get("/") {
            findFirst("aside.brief > section h2") { text.toBe("Coming up") }
            findAll("aside.brief > section .sheet h3").joinToString(" | ") { it.text }.toBe("Tomorrow | ${date(2)} | ${date(3)}")
            findAll("aside.brief > section dt").joinToString(" | ") { it.text }.toBe("10:00 | 22:00 | 12:00")
            findAll("aside.brief > section dd").joinToString(" | ") { it.text }.toBe("Breakfast | Demo compo | Prizegiving")
            findFirst("aside.brief header a") { attribute("href").toBe("#schedule") }

            // The whole schedule follows, past events too, with every day under its date
            findFirst("aside:not(.brief) #schedule h2") { text.toBe("Schedule") }
            findFirst("aside:not(.brief) header a") { attribute("href").toBe("/schedule.ics") }
            findAll("aside:not(.brief) dd").joinToString(" | ") { it.text }.toBe("Opening | Breakfast | Demo compo | Prizegiving | Closing")
            findAll("aside:not(.brief) h3").joinToString(" | ") { it.text }.toBe((listOf(-1) + (1..4)).joinToString(" | ") { date(it) })
            val ids = findAll("[id]").map { it.attribute("id") }
            assertEquals(ids.distinct(), ids)
        }

        // The whole schedule is a page of Info's
        it.get("/schedule") {
            findFirst("nav [aria-current=page]") { text.toBe("Info") }
        }
    }

    @Test
    fun testComingUpSaysWhatFollows() = test {
        val zone = TimeZone.currentSystemDefault()
        val today = Clock.System.todayIn(zone)
        val tomorrow = today.plus(1, DateTimeUnit.DAY)
        fun at(days: Int, hour: Int) = LocalDateTime(today.plus(days, DateTimeUnit.DAY), LocalTime(hour, 0)).toInstant(zone)

        setupServices {
            either {
                addInfoText().bind()
                events.add(NewEvent(name = "Breakfast", startTime = at(1, 10), visible = true)).bind()
                events.add(NewEvent(name = "Seminar", startTime = at(1, 12), visible = true)).bind()
                events.add(NewEvent(name = "Pixel graphics compo", startTime = at(1, 14), visible = true)).bind()
                events.add(NewEvent(name = "Tracked music compo", startTime = at(1, 16), visible = true)).bind()
                events.add(NewEvent(name = "Organisers' dinner", startTime = at(1, 20), visible = false)).bind()
                events.add(NewEvent(name = "Demo compo", startTime = at(1, 22), visible = true)).bind()
                events.add(NewEvent(name = "Voting closes", startTime = at(2, 11), visible = true)).bind()
            }
        }

        // Tomorrow is shown in part: how many of its public events follow, with the way to that day. A day the list
        // doesn't reach says nothing.
        it.get("/") {
            findAll("aside.brief > section dd").joinToString(" | ") { it.text }.toBe("Breakfast | Seminar | Pixel graphics compo")
            findAll("aside.brief > section .sheet a").size.toBe(1)
            findFirst("aside.brief > section .sheet section p a") {
                text.toBe("2 more tomorrow")
                attribute("href").toBe("#day-$tomorrow")
            }
            findFirst("aside:not(.brief) #day-$tomorrow") { text.toBe(tomorrow.displayDate()) }
        }

        // The schedule's own page has the same anchors, for links from elsewhere
        it.get("/schedule") {
            findFirst("#day-$tomorrow") { text.toBe(tomorrow.displayDate()) }
        }
    }
}
