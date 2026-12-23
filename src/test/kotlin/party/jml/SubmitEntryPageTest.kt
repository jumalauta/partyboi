package party.jml

import arrow.core.raise.either
import arrow.core.some
import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import it.skrape.selects.text
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.entries.Entry
import party.jml.partyboi.entries.EntryUpdate
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals

class SubmitEntryPageTest : PartyboiTester {
    @Test
    fun testSubmitEntry() = test {
        var compoId: UUID = UUIDv7.Empty

        setupServices {
            either {
                val secretCompo = compos.add(NewCompo("Secret", "")).bind()
                val demoCompo = compos.add(NewCompo("Demo", "")).bind()
                val musicCompo = compos.add(NewCompo("Music", "")).bind()

                compos.setVisible(demoCompo.id, true).bind()
                compos.setVisible(musicCompo.id, true).bind()

                compoId = demoCompo.id
            }
        }

        it.login()

        // Check that the compo choice has the right options and the flag checkboxes exist
        it.get("/entries/submit") {
            findAll("label:has(input[name='compoId']) > span").text.toBe("Demo Music")
            findFirst("input[name='remote']") {}
            findFirst("input[name='aiGenerated']") {}
        }

        // Submit bad form
        it.post("/entries", formData {
            append("file", "", headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"file\"; filename=\"\"")
            })
        }) {
            findFirst("#title-error") { text.toBe("Error: Enter title") }
            findFirst("#author-error") { text.toBe("Error: Enter author") }
        }

        // Submit a good entry
        val goodEntry = NewEntry(
            title = "Per Celer",
            author = "Matt Current",
            file = FileUpload.createTestData("mc-perceler.dat", 4096),
            compoId = compoId,
            screenComment = "Hello to audience",
            orgComment = "Hello to orgs",
            userId = UUIDv7.Empty,
            remote = true,
            aiGenerated = true,
        )
        it.post("/entries", goodEntry) {
            it.redirectsTo(Regex("/entries/.*"))
        }

        // Check that the uploaded entry is in the table of the user's entries, with its flags in its byline
        it.get("/entries") {
            findFirst("main tbody tr") {
                findFirst("th") { text.toBe("Per Celer Matt Current, remote, AI generated") }
                findFirst("td") { text.toBe("Demo") }
            }
        }
    }

//    @Test
//    fun testEditEntry() = test {
//        var entry: Entry? = null
//
//        setupServices {
//            either {
//                val wildCompo = compos.add(NewCompo("Wild", "")).bind()
//                compos.setVisible(wildCompo.id, true).bind()
//
//                users.addUser(UserCredentials("user", "password", "password"), "0.0.0.0")
//                val user = users.getUser("user").bind()
//
//                entry = entries.add(
//                    NewEntry(
//                        title = "Turbo Färjan Race 2000",
//                        author = "Jumalauta",
//                        file = FileUpload.createTestData("jml-tfr2000.dat", 4096),
//                        compoId = wildCompo.id,
//                        screenComment = "Hello to audience",
//                        orgComment = "Hello to orgs",
//                        userId = user.id,
//                    )
//                ).bind()
//            }
//        }
//
//        it.login()
//
//        // Entry page shows correct data
//        it.get("/entries/${entry!!.id}") {
//            findFirst("article fieldset") {
//                findFirst("select[name='compoId'] option[selected]") { text.toBe("Wild") }
//                findFirst("input[name='title']") { attribute("value").toBe("Turbo Färjan Race 2000") }
//                findFirst("input[name='author']") { attribute("value").toBe("Jumalauta") }
//                findFirst("textarea[name='screenComment']") { text.toBe("Hello to audience") }
//                findFirst("textarea[name='orgComment']") { text.toBe("Hello to orgs") }
//            }
//
//            findFirst(".fileversions") {
//                findFirst("td") { text.toBe("1") }
//                findSecond("td") { text.toBe("jml-tfr2000.dat") }
//                findThird("td") { text.toBe("${4.1.toDecimals(1)} kB") }
//            }
//        }
//
//        // Downloading and hosting the file works
//        it.get("/entries/${entry!!.id}/download/1") {}
//
//        // Update entry
//        val updated = EntryUpdate(
//            id = entry!!.id,
//            title = "Mega Turbo Färjan 2000 Deluxe Plus Nitro",
//            author = "Jumalauta Game Committee",
//            file = FileUpload.createTestData("jml-mtf2kdpn.dat", 6000),
//            compoId = entry!!.compoId,
//            userId = entry!!.userId,
//            screenComment = "Turbo!!!",
//            orgComment = "Yeah!!!"
//        )
//        it.post("/entries/${entry!!.id}", updated) {
//            it.redirectsTo("/")
//        }
//
//        // Check that fields contain the new data
//        it.get("/entries/${entry!!.id}") {
//            findFirst("article fieldset") {
//                findFirst("select[name='compoId'] option[selected]") { text.toBe("Wild") }
//                findFirst("input[name='title']") { attribute("value").toBe(updated.title) }
//                findFirst("input[name='author']") { attribute("value").toBe(updated.author) }
//                findFirst("textarea[name='screenComment']") { text.toBe(updated.screenComment) }
//                findFirst("textarea[name='orgComment']") { text.toBe(updated.orgComment) }
//            }
//
//            findFirst(".fileversions") {
//                findSecond("tr") {
//                    findFirst("td") { text.toBe("2") }
//                    findSecond("td") { text.toBe("jml-mtf2kdpn.dat") }
//                    findThird("td") { text.toBe("${6.0.toDecimals(1)} kB") }
//                }
//                findThird("tr") {
//                    findFirst("td") { text.toBe("1") }
//                    findSecond("td") { text.toBe("jml-tfr2000.dat") }
//                    findThird("td") { text.toBe("${4.1.toDecimals(1)} kB") }
//                }
//            }
//        }
//    }

    @Test
    fun testSubmittingToFileFreeCompo() = test {
        var entry: Entry? = null
        setupServices {
            val app = this
            either {
                val wildCompo = compos.add(NewCompo("Wild", "")).bind()
                compos.setVisible(wildCompo.id, true).bind()
                compos.update(wildCompo.copy(requireFile = false)).bind()

                val user = addTestUser(app).bind()
                entry = entries.add(
                    NewEntry(
                        title = "Porvari nukkuu erinomaisesti",
                        author = "Kokoomusnuoret",
                        file = FileUpload.Empty,
                        compoId = wildCompo.id,
                        screenComment = "Hello to audience",
                        orgComment = "Hello to orgs",
                        userId = user.id,
                    )
                ).bind()
            }
        }

        it.login()

        // Update entry
        val e = entry!!
        val updated = EntryUpdate(
            id = e.id,
            title = "Mega Turbo Färjan 2000 Deluxe Plus Nitro",
            author = "Jumalauta Game Committee",
            file = FileUpload.Empty,
            compoId = e.compoId,
            userId = e.userId,
            screenComment = "Turbo!!!",
            orgComment = "Yeah!!!"
        )

        it.post("/entries/${e.id}", updated) {
            it.redirectsTo("/entries/${e.id}")
        }
    }

//    @Test
//    fun testScreenshots() = test {
//        var entry: Entry? = null
//
//        setupServices {
//            either {
//                val gfxCompo = compos.add(NewCompo("Graphics", "")).bind()
//                compos.setVisible(gfxCompo.id, true).bind()
//
//                users.addUser(UserCredentials("user", "password", "password"), "0.0.0.0")
//                val user = users.getUser("user").bind()
//
//                entry = entries.add(
//                    NewEntry(
//                        title = "Final Dog",
//                        author = "Naettiii",
//                        file = FileUpload.fromResource(this, "/images/image.zip")!!,
//                        compoId = gfxCompo.id,
//                        screenComment = "Hello to audience",
//                        orgComment = "Hello to orgs",
//                        userId = user.id,
//                    )
//                ).bind()
//            }
//        }
//
//        it.login()
//
//        // Test that the screenshot is shown on the entry page
//        val screenshotUrl = "/entries/${entry!!.id}/screenshot.jpg"
//        it.get("/entries/${entry!!.id}") {
//            findFirst("figure img") { attribute("src").to(screenshotUrl) }
//        }
//
//        // Screenshot can be downloaded
//        val originalScreenshotHash = "599cf1dbe77dfb63ea5526311d89c38c" // hash of resized final.png inside image.zip
//        it.getBinary(screenshotUrl) {
//            md5(it).toBe(originalScreenshotHash)
//        }
//
//        // Screenshot can be changed
//        it.post(
//            "/entries/${entry!!.id}/screenshot",
//            NewScreenshot(FileUpload.fromResource(this, "/images/final2.png")!!)
//        ) {}
//
//        it.getBinary(screenshotUrl) {
//            md5(it).toBeNot(originalScreenshotHash)
//        }
//    }

    @Test
    fun testOnesEntriesListInTheOrderTheyWereMade() = test {
        setupServices {
            either {
                val user = addTestUser(this@setupServices).bind()
                val compo = compos.add(NewCompo("Demo", "")).bind()
                compos.allowSubmit(compo.id, true).bind()
                val made = listOf("Zebra Crossing", "Afterglow", "Midnight Ferry").map { title ->
                    entries.add(
                        NewEntry(
                            title = title,
                            author = "Matt Current",
                            file = FileUpload.createTestData("$title.dat", 256),
                            compoId = compo.id,
                            screenComment = "",
                            orgComment = "",
                            userId = user.id,
                        )
                    ).bind()
                }
                // An edit writes the first entry's row anew at the end of the table, where a list in no set order
                // would put it last
                entries.setQualified(made.first().id, true).bind()
            }
        }
        it.login()
        it.get("/entries") {
            val titles = findAll("main tbody tr th a").map { link -> link.text }
            assertEquals(listOf("Zebra Crossing", "Afterglow", "Midnight Ferry"), titles)
        }
    }

    // An entry whose message was written before the limit is refused until the message is shortened
    @Test
    fun testMessageTooLongForTheScreenIsRefused() = test {
        var app: AppServices? = null
        var entry: Entry? = null
        val list = (1..9).joinToString("\n") { n -> "- Item $n" }
        setupServices {
            app = this
            either {
                val user = addTestUser(this@setupServices).bind()
                val compo = compos.add(NewCompo("Wild", "")).bind()
                compos.update(compo.copy(requireFile = false)).bind()
                compos.allowSubmit(compo.id, true).bind()
                compos.setVisible(compo.id, true).bind()
                entry = entries.add(
                    NewEntry(
                        title = "Old",
                        author = "Matt Current",
                        file = FileUpload.Empty,
                        compoId = compo.id,
                        screenComment = list,
                        orgComment = "",
                        userId = user.id,
                    )
                ).bind()
            }
        }
        it.login()
        val refusal = "Error: Message to the audience takes about 9 lines on the big screen, and 8 fit. Shorten it."
        val update = EntryUpdate.fromEntry(entry!!).copy(title = "New")

        it.post("/entries/${entry!!.id}", update) { _ ->
            findFirst("#screenComment-error") { text.toBe(refusal) }
        }
        assertEquals("Old", app!!.entries.getById(entry!!.id).getOrNull()!!.title)

        it.post("/entries/${entry!!.id}", update.copy(screenComment = "Short")) { _ -> }
        assertEquals("New", app!!.entries.getById(entry!!.id).getOrNull()!!.title)

        it.post("/entries", NewEntry.Empty.copy(title = "Another", author = "Me", compoId = entry!!.compoId, screenComment = list)) { _ ->
            findFirst("#screenComment-error") { text.toBe(refusal) }
        }
        assertEquals(1, app!!.entries.getAllEntries().getOrNull()!!.size)
    }
}
