package party.jml

import arrow.core.raise.either
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import it.skrape.selects.text
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import party.jml.partyboi.settings.AutomaticVoteKeys
import java.util.*
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResultsTest : PartyboiTester {
    @Test
    fun testResults() = test {
        setupServices {
            val app = this
            either {
                val demoCompo = compos.add(NewCompo("Demo", "")).bind()
                val musicCompo = compos.add(NewCompo("Music", "")).bind()
                val gfxCompo = compos.add(NewCompo("Graphics", "")).bind()

                compos.setVisible(demoCompo.id, true).bind()
                compos.setVisible(musicCompo.id, true).bind()

                settings.automaticVoteKeys.set(AutomaticVoteKeys.PER_USER)
                val users = (0..9).map { addTestUser(app, "user$it") }.bindAll()

                val demos = users.mapIndexed { index, user ->
                    entries.add(
                        NewEntry(
                            title = "Demo #$index",
                            author = "Author #$index",
                            file = FileUpload.createTestData("demo$index.dat", 256),
                            compoId = demoCompo.id,
                            screenComment = if (index == 0) "Runs on Amiga 500" else "",
                            orgComment = "",
                            userId = user.id,
                        )
                    )
                }.bindAll()

                val songs = users.mapIndexed { index, user ->
                    entries.add(
                        NewEntry(
                            title = "Track #$index",
                            author = "Author #$index",
                            file = FileUpload.createTestData("track$index.dat", 256),
                            compoId = musicCompo.id,
                            screenComment = "",
                            orgComment = "",
                            userId = user.id,
                        )
                    )
                }.bindAll()

                compos.allowSubmit(demoCompo.id, false).bind()
                compos.allowSubmit(musicCompo.id, false).bind()

                compos.allowVoting(demoCompo.id, true).bind()
                compos.allowVoting(musicCompo.id, true).bind()

                users.forEachIndexed { userIndex, user ->
                    demos.forEachIndexed { entryIndex, entry ->
                        votes.castVote(user, entry.id, simulatePoints(0, userIndex, entryIndex)).bind()
                    }
                    songs.forEachIndexed { entryIndex, entry ->
                        votes.castVote(user, entry.id, simulatePoints(13, userIndex, entryIndex)).bind()
                    }
                }

                compos.allowVoting(demoCompo.id, false).bind()
                compos.allowVoting(musicCompo.id, false).bind()

                compos.publishResults(demoCompo.id, true).bind()
                compos.publishResults(musicCompo.id, true).bind()
            }
        }

        // One section for each compo with results, its table's rows in the order of the places
        it.get("/results") {
            val sections = findAll("main section")
            assertEquals(2, sections.size, "a compo with no results has no section")
            sections[0].apply {
                findFirst("h2") { text.toBe("Demo") }
                equalResults(
                    findAll("tbody tr").text,
                    "1 Demo #5 Author #5 29 Download Demo #5, DAT, 256 B",
                    "2 Demo #4 Author #4 26 Download Demo #4, DAT, 256 B",
                    "2 Demo #9 Author #9 26 Download Demo #9, DAT, 256 B",
                    "4 Demo #8 Author #8 24 Download Demo #8, DAT, 256 B",
                    "5 Demo #6 Author #6 22 Download Demo #6, DAT, 256 B",
                    "6 Demo #3 Author #3 19 Download Demo #3, DAT, 256 B",
                    "6 Demo #7 Author #7 19 Download Demo #7, DAT, 256 B",
                    "8 Demo #0 Author #0 Runs on Amiga 500 14 Download Demo #0, DAT, 256 B",
                    "8 Demo #1 Author #1 14 Download Demo #1, DAT, 256 B",
                    "8 Demo #2 Author #2 14 Download Demo #2, DAT, 256 B"
                )
                findFirst("a[download]") {
                    assertTrue(attribute("href").startsWith("/entries/download/"))
                }
            }
            sections[1].apply {
                findFirst("h2") { text.toBe("Music") }
                equalResults(
                    findAll("tbody tr").text,
                    "1 Track #6 Author #6 25 Download Track #6, DAT, 256 B",
                    "2 Track #4 Author #4 24 Download Track #4, DAT, 256 B",
                    "2 Track #9 Author #9 24 Download Track #9, DAT, 256 B",
                    "4 Track #2 Author #2 23 Download Track #2, DAT, 256 B",
                    "4 Track #3 Author #3 23 Download Track #3, DAT, 256 B",
                    "4 Track #7 Author #7 23 Download Track #7, DAT, 256 B",
                    "7 Track #8 Author #8 22 Download Track #8, DAT, 256 B",
                    "8 Track #5 Author #5 18 Download Track #5, DAT, 256 B",
                    "9 Track #0 Author #0 14 Download Track #0, DAT, 256 B",
                    "9 Track #1 Author #1 14 Download Track #1, DAT, 256 B"
                )
            }
        }
    }

    @Test
    fun testResultVisibilityAndDownloads() = test {
        var unpublishedCompoId: UUID? = null
        var publishedFileId: UUID? = null
        var unpublishedFileId: UUID? = null
        var unpublishedEntryId: UUID? = null

        setupServices {
            val app = this
            either {
                val published = compos.add(NewCompo("Published", "")).bind()
                val unpublished = compos.add(NewCompo("Secret", "")).bind()
                unpublishedCompoId = unpublished.id

                val user = addTestUser(app, "uploader").bind()
                addTestAdmin(app).bind()

                val entryA = entries.add(
                    NewEntry(
                        title = "Entry A",
                        author = "Author A",
                        file = FileUpload.createTestData("a.dat", 256),
                        compoId = published.id,
                        screenComment = "",
                        orgComment = "",
                        userId = user.id,
                    )
                ).bind()
                val entryB = entries.add(
                    NewEntry(
                        title = "Entry B",
                        author = "Author B",
                        file = FileUpload.createTestData("b.dat", 256),
                        compoId = unpublished.id,
                        screenComment = "",
                        orgComment = "",
                        userId = user.id,
                    )
                ).bind()
                unpublishedEntryId = entryB.id
                publishedFileId = files.getLatest(entryA.id, originalsOnly = true).bind().id
                unpublishedFileId = files.getLatest(entryB.id, originalsOnly = true).bind().id

                compos.publishResults(published.id, true).bind()
            }
        }

        // Anonymous visitors see only the published compo, with nothing dimmed
        // and no admin controls.
        it.get("/results") {
            assertEquals(1, findAll("main section").size)
            findFirst("main section h2") { text.toBe("Published") }
            // No note for admins and no publish button.
            // (findAll throws when nothing matches, which is the expected outcome here.)
            assertEquals(0, runCatching { findAll("main section [role=note]") }.getOrDefault(emptyList()).size)
            assertEquals(0, runCatching { findAll("main section header button") }.getOrDefault(emptyList()).size)
        }

        // Anonymous downloads work exactly for compos with published results.
        assertEquals(HttpStatusCode.OK, it.client.get("/entries/download/$publishedFileId").status)
        assertEquals(HttpStatusCode.NotFound, it.client.get("/entries/download/$unpublishedFileId").status)

        // Preview assets of an unpublished compo respond 404 to anonymous
        // visitors (not a login redirect).
        assertEquals(
            HttpStatusCode.NotFound,
            it.client.get("/entries/$unpublishedEntryId/preview-thumbnail").status,
        )

        // Public results.txt only contains published compos.
        val publicTxt = it.client.get("/results.txt")
        assertEquals(HttpStatusCode.OK, publicTxt.status)
        val publicTxtBody = publicTxt.bodyAsText()
        assertContains(publicTxtBody, "Entry A")
        assertFalse(publicTxtBody.contains("Entry B"))

        // Admins see both compos. The unpublished one says that only admins see it, and both have their
        // button to publish or hide the results in their header.
        it.login("admin", "password")
        it.get("/results") {
            val sections = findAll("main section")
            assertEquals(2, sections.size)
            val unpublished = sections.filter { s -> runCatching { s.findAll("[role=note]") }.getOrDefault(emptyList()).isNotEmpty() }
            assertEquals(1, unpublished.size)
            assertEquals("Secret", unpublished.first().findFirst("h2").text)
            assertEquals("Publish results", unpublished.first().findFirst("header button").text)
            assertEquals("Hide results", sections.first { it !in unpublished }.findFirst("header button").text)
        }


        // The admin results.txt still contains everything.
        val adminTxt = it.client.get("/admin/compos/results.txt")
        assertEquals(HttpStatusCode.OK, adminTxt.status)
        assertContains(adminTxt.bodyAsText(), "Entry B")

        // Publishing through the admin pages' switch makes the compo public.
        it.buttonClick("/admin/compos/$unpublishedCompoId/publishResults/true")
        it.get("/results") {
            assertEquals(0, runCatching { findAll("main section [role=note]") }.getOrDefault(emptyList()).size)
        }

        // The results page's own form hides them again, and goes back to the compo's results.
        val hide = it.client.submitForm("/admin/compos/$unpublishedCompoId/publishResults", parameters { append("publish", "false") })
        assertEquals(HttpStatusCode.Found, hide.status)
        assertEquals("/results#$unpublishedCompoId", hide.headers[HttpHeaders.Location])
        it.get("/results") {
            assertEquals(1, findAll("main section [role=note]").size)
        }
    }

    private fun simulatePoints(c: Int, userIndex: Int, entryIndex: Int): Int {
        if (entryIndex == userIndex) return 5
        return maxOf(1, (c + entryIndex * 2 + userIndex * 3) % (entryIndex + 1) % 5)
    }

    private fun equalResults(actual: String, vararg expected: String) {
        val actualTrimmed = actual
            .split(" ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val expectedJoined = expected.joinToString(" ")
        actualTrimmed.toBe(expectedJoined)
    }
}
