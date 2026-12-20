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
        // Nothing from the organisers yet: what's coming up is the page
        it.get("/") {
            findFirst("main > section > header h2") { text.toBe("Coming up") }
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
            findFirst(".split > div .sheet > section") { text.toBe("Hello, world! Nice to be here!") }
            findAll(".split > div .sheet > section").size.toBe(1)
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
            findAll(".split > div .sheet > section").size.toBe(2)
            findFirst(".split > div .sheet > section h2") { text.toBe("Wi-Fi") }
            assertEquals(
                listOf("Winterfarjan", "None: the network is open", "Crewnet", "secret123"),
                findAll(".split > div .sheet > section dd").map { it.text },
            )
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

        // Only what is past: nothing coming up, and the way to the whole schedule
        it.get("/") {
            findFirst("main > section > p") { text.toBe("Nothing more on the schedule.") }
            findFirst("main > section header a") { attribute("href").toBe("/schedule") }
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
            findFirst("main > section h2") { text.toBe("Coming up") }
            findAll("main > section .sheet h3").joinToString(" | ") { it.text }.toBe("Tomorrow | ${date(2)} | ${date(3)}")
            findAll("main > section dt").joinToString(" | ") { it.text }.toBe("10:00 | 22:00 | 12:00")
            findAll("main > section dd").joinToString(" | ") { it.text }.toBe("Breakfast | Demo compo | Prizegiving")
            findFirst("main > section header a") { attribute("href").toBe("/schedule") }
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
            findAll("main > section dd").joinToString(" | ") { it.text }.toBe("Breakfast | Seminar | Pixel graphics compo")
            findAll("main > section .sheet a").size.toBe(1)
            findFirst("main > section .sheet section p a") {
                text.toBe("2 more tomorrow")
                attribute("href").toBe("/schedule#day-$tomorrow")
            }
        }

        // The link finds its day on the whole schedule
        it.get("/schedule") {
            findFirst("#day-$tomorrow") { text.toBe(tomorrow.displayDate()) }
        }
    }
}
