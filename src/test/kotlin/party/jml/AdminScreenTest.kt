package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import party.jml.partyboi.AppServices
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.infoscreen.slides.ImageSlide
import party.jml.partyboi.infoscreen.slides.QrCodeSlide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.infoscreen.slides.WifiSlide
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdminScreenTest : PartyboiTester {
    @Test
    fun testAdminScreenPageRequiresAdmin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/admin/screen/default", HttpStatusCode.Forbidden) {
            findFirst("h1") { text.toBe("This page isn’t open to you") }
        }
    }

    @Test
    fun testAdminScreenPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/admin/screen/default", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Default") }
        }
    }

    // GETting the new-text-slide form shows the create form without creating a slide;
    // only POSTing the populated form persists it, visible by default.
    @Test
    fun testCreateTextSlideDefersUntilSubmit() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either { addTestAdmin(this@setupServices).bind() }
        }
        it.login("admin")

        it.get("/admin/screen/default/new/textslide", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("New text slide") }
        }
        assertEquals(0, app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.size)

        it.post("/admin/screen/default/new/textslide", formData {
            append("title", "Hello")
            append("content", "World")
        }) { _ -> }

        val rows = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!
        assertEquals(1, rows.size)
        val slide = rows[0].getSlide() as TextSlide
        assertEquals("Hello", slide.title)
        assertEquals("World", slide.content)
        assertEquals(true, rows[0].visible)
    }

    // Image picker: the GET lists every image asset that's not already referenced by
    // an ImageSlide in this slide set; assets used elsewhere are excluded.
    @Test
    fun testImagePickerListsUnusedImages() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                assets.write(FileUpload.fromByteArray("x.png", ByteArray(8))).bind()
                assets.write(FileUpload.fromByteArray("y.png", ByteArray(8))).bind()
                screen.addSlide("default", ImageSlide("x.png"), makeVisible = true).bind()
            }
        }
        it.login("admin")

        val body = it.client.get("/admin/screen/default/new/imageslide").bodyAsText()
        assertTrue("y.png" in body, "Expected unused image y.png in picker")
        assertTrue("x.png" !in body, "Expected used image x.png to be excluded")
    }

    // POSTing the picker creates one visible ImageSlide per checked assetImage value.
    @Test
    fun testImagePickerCreatesSlidesForSelectedImages() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either { addTestAdmin(this@setupServices).bind() }
        }
        it.login("admin")

        it.client.submitForm("/admin/screen/default/new/imageslide", parameters {
            append("assetImage", "a.png")
            append("assetImage", "b.jpg")
        })

        val rows = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!
        val slides = rows.map { it.getSlide() }.filterIsInstance<ImageSlide>()
        assertEquals(setOf("a.png", "b.jpg"), slides.map { it.assetImage }.toSet())
        assertTrue(rows.all { it.visible }, "All created image slides should be visible")
    }

    // Same flow for QR-code slides.
    @Test
    fun testCreateQrCodeSlideDefersUntilSubmit() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either { addTestAdmin(this@setupServices).bind() }
        }
        it.login("admin")

        it.get("/admin/screen/default/new/qrcodeslide", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("New QR code slide") }
        }
        assertEquals(0, app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.size)

        it.post("/admin/screen/default/new/qrcodeslide", formData {
            append("title", "Wifi")
            append("qrcode", "https://example.com")
            append("description", "Scan me")
        }) { _ -> }

        val rows = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!
        assertEquals(1, rows.size)
        val slide = rows[0].getSlide() as QrCodeSlide
        assertEquals("Wifi", slide.title)
        assertEquals("https://example.com", slide.qrcode)
        assertEquals("Scan me", slide.description)
        assertEquals(true, rows[0].visible)
    }

    // Same flow for Wi-Fi slides. Their title keeps the capitals of "Wi-Fi".
    @Test
    fun testCreateWifiSlide() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either { addTestAdmin(this@setupServices).bind() }
        }
        it.login("admin")

        it.get("/admin/screen/default", HttpStatusCode.OK) {
            relaxed = true
            findFirst("a[href='/admin/screen/default/new/wifislide']") { text.toBe("Wi-Fi slide") }
        }
        it.get("/admin/screen/default/new/wifislide", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("New Wi-Fi slide") }
        }

        it.post("/admin/screen/default/new/wifislide", formData {
            append("title", "Join the party")
            append("network", "Winterfarjan")
            append("password", "")
            append("hidden", "on")
            append("description", "Scan to join")
        }) { _ -> }

        val rows = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!
        assertEquals(1, rows.size)
        assertEquals(WifiSlide("Join the party", "Winterfarjan", "", hidden = true, description = "Scan to join"), rows[0].getSlide())
        assertEquals(true, rows[0].visible)
    }

    // A password too short to be a Wi-Fi password is refused beside its field, and nothing is added or changed.
    // The form comes back as the admin wrote it.
    @Test
    fun testWifiSlideRefusesShortPassword() = test {
        var app: AppServices? = null
        val stored = WifiSlide("Crew Wi-Fi", "Crewnet", "secret123")
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                screen.addSlide(SlideSetRow.DEFAULT, stored).bind()
            }
        }
        it.login("admin")
        val id = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.single().id
        val refusal = "Password needs 8 to 63 characters. Leave it empty for an open network."

        it.post("/admin/screen/default/new/wifislide", formData {
            append("title", "Join the party")
            append("network", "Partynet")
            append("password", "short")
            append("description", "")
        }) { _ ->
            findFirst("h1") { text.toBe("New Wi-Fi slide") }
            findFirst("#password-error") { text.toBe("Error: $refusal") }
            findFirst("input[name=network]") { attribute("value").toBe("Partynet") }
        }
        assertEquals(1, app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.size)

        it.post("/admin/screen/default/$id/wifislide", formData {
            append("title", "Crew Wi-Fi")
            append("network", "Crewnet 2")
            append("password", "short")
            append("description", "")
        }) { _ ->
            findFirst("#password-error") { text.toBe("Error: $refusal") }
            findFirst("input[name=network]") { attribute("value").toBe("Crewnet 2") }
        }
        assertEquals(stored, app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.single().getSlide())
    }

    // The image slide throttle is saved as it changes: the field's form sends its value; an
    // empty value clears the limit and invalid values are refused without changes.
    @Test
    fun testMaxImageSlidesInlineEdit() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either { addTestAdmin(this@setupServices).bind() }
        }
        it.login("admin")

        suspend fun maxImageSlides() = app!!.screen.getSlideSets().getOrNull()!!
            .first { set -> set.id == SlideSetRow.DEFAULT }.maxImageSlides

        it.saveImages("3", HttpStatusCode.NoContent)
        assertEquals(3, maxImageSlides())

        it.get("/admin/screen/default", HttpStatusCode.OK) {
            relaxed = true
            findFirst("input[name=maxImageSlides]") { attribute("value").toBe("3") }
        }

        it.saveImages("-1", HttpStatusCode.BadRequest)
        it.saveImages("abc", HttpStatusCode.BadRequest)
        assertEquals(3, maxImageSlides())

        it.saveImages("", HttpStatusCode.NoContent)
        assertEquals(null, maxImageSlides())
    }

    // The navigation marks the view the screen shows, and every set's page says what the screen does with the way
    // to change it, also while auto run is off and the screen holds one slide.
    @Test
    fun testEverySetSaysWhatTheScreenShows() = test {
        var app: AppServices? = null
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                screen.addSlide(SlideSetRow.DEFAULT, TextSlide("Welcome", "Hello"), makeVisible = true).bind()
                val sponsors = screen.createSlideSet("Sponsors").bind()
                screen.addSlide(sponsors, TextSlide("Thanks", "To our sponsors"), makeVisible = true).bind()
            }
        }
        it.login("admin")
        val screen = app!!.screen

        it.get("/admin/screen/sponsors", HttpStatusCode.OK) {
            relaxed = true
            assertTrue(findAll("nav small").isEmpty(), "nothing is on the screen yet")
            relaxed = false
            findFirst("#slides [role=note] p") { text.toBe("Nothing is on the screen yet.") }
            findFirst("#slides [role=note] button") { text.toBe("Start auto run") }
        }

        // One slide held on the screen, with auto run off
        val welcome = screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.first().id
        screen.showStoredSlide(welcome)
        it.get("/admin/screen/default", HttpStatusCode.OK) {
            findFirst("nav a[href='/admin/screen/default']") { text.toBe("Default On screen") }
            findFirst("nav a[href='/admin/screen/sponsors']") { text.toBe("Sponsors") }
            findFirst("#slides [role=note][data-tone=warning] p") { text.toBe("Auto run is off, so the screen stays on “Welcome”.") }
            findFirst("#slides [role=note] button") { text.toBe("Start auto run") }
        }
        it.get("/admin/screen/sponsors", HttpStatusCode.OK) {
            findFirst("#slides [role=note] p") { text.toBe("The screen stays on “Welcome” from Default, and auto run is off.") }
            findFirst("#slides [role=note] a") {
                text.toBe("Go to Default")
                attribute("href").toBe("/admin/screen/default")
            }
            findFirst("#slides [role=note] button") { text.toBe("Run these slides instead") }
        }

        // Auto run on another set
        it.post("/admin/screen/sponsors/start", formData {}) { _ -> }
        try {
            it.get("/admin/screen/default", HttpStatusCode.OK) {
                findFirst("nav a[href='/admin/screen/sponsors']") { text.toBe("Sponsors On screen") }
                findFirst("nav a[href='/admin/screen/default']") { text.toBe("Default") }
                findFirst("#slides [role=note] p") { text.toBe("The screen runs Sponsors, not these slides.") }
            }
            it.get("/admin/screen/sponsors", HttpStatusCode.OK) {
                relaxed = true
                assertTrue(findAll("#slides [role=note]").isEmpty(), "the set on screen, running, needs no note")
                relaxed = false
                findFirst("#slides > p") { text.toBe("Auto run is on: the shown slides take turns on the screen.") }
            }
        } finally {
            screen.stopSlideSet()
        }
    }

    /** Sends the images-per-round field as its autosave does. */
    private suspend fun TestHtmlClient.saveImages(value: String, expectedStatus: HttpStatusCode) {
        client.submitForm("/admin/screen/slideset/default/images", parameters { append("maxImageSlides", value) }) {
            header("DS-Autosave", "true")
        }.apply { assertEquals(expectedStatus, status) }
    }

    // Too much text is refused beside its field with the text as it was written, and nothing is added or changed
    @Test
    fun testSlidesWithTooMuchTextAreRefused() = test {
        var app: AppServices? = null
        val stored = TextSlide("Welcome", "Hello")
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                screen.addSlide(SlideSetRow.DEFAULT, stored).bind()
            }
        }
        it.login("admin")
        val id = app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.single().id
        val list = (1..9).joinToString("\n") { n -> "- Item $n" }
        val refusal = "takes about 9 lines on the big screen, and 8 fit. Shorten it."

        listOf("default/new/textslide", "default/$id/textslide", "adhoc").forEach { path ->
            it.post("/admin/screen/$path", formData {
                append("title", "Long")
                append("content", list)
            }) { _ ->
                findFirst("#content-error") { text.toBe("Error: Content $refusal") }
                findFirst("textarea[name=content]") { assertTrue(text.contains("Item 9")) }
            }
        }
        it.post("/admin/screen/default/new/qrcodeslide", formData {
            append("title", "Long")
            append("qrcode", "https://example.com")
            append("description", list)
        }) { _ ->
            findFirst("#description-error") { text.toBe("Error: Description $refusal") }
        }

        assertEquals(listOf(stored), app!!.screen.getSlideSet(SlideSetRow.DEFAULT).getOrNull()!!.map { row -> row.getSlide() })
    }
}
