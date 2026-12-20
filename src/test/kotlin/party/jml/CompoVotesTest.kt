package party.jml

import arrow.core.raise.either
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.entries.NewEntry
import party.jml.partyboi.form.FileUpload
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompoVotesTest : PartyboiTester {
    @Test
    fun testTheVotesOfACompoAsBallots() = test {
        var app: AppServices? = null
        var demoId = UUID.randomUUID()
        var photoId = UUID.randomUUID()
        setupServices {
            app = this
            either {
                addTestAdmin(this@setupServices).bind()
                val alice = addTestUser(this@setupServices, "alice").bind().copy(votingEnabled = true)
                val bob = addTestUser(this@setupServices, "bob").bind().copy(votingEnabled = true)
                val carol = addTestUser(this@setupServices, "carol").bind().copy(votingEnabled = true)

                val demo = compos.add(NewCompo("Demo", "")).bind()
                demoId = demo.id
                val (a, b, c, d) = listOf("Aurora", "Breakwater", "Cinder", "Driftwood").map { title ->
                    entries.add(
                        NewEntry(
                            title = title,
                            author = "Group $title",
                            file = FileUpload.createTestData("$title.dat", 256),
                            compoId = demo.id,
                            screenComment = "",
                            orgComment = "",
                            userId = alice.id,
                        )
                    ).bind()
                }
                val photo = compos.add(NewCompo("Photo", "")).bind()
                photoId = photo.id
                compos.update(photo.copy(manualResults = true)).bind()

                compos.allowSubmit(demo.id, false).bind()
                compos.allowVoting(demo.id, true).bind()
                // Alice votes on all three, Bob skips Breakwater, and Carol votes only on Breakwater and on Driftwood,
                // which is disqualified afterwards: a vote in the compo, so her other two count as 3.
                votes.castVote(alice, a.id, 5).bind(); votes.castVote(alice, b.id, 4).bind(); votes.castVote(alice, c.id, 2).bind()
                votes.castVote(bob, a.id, 4).bind(); votes.castVote(bob, c.id, 5).bind()
                votes.castVote(carol, b.id, 1).bind(); votes.castVote(carol, d.id, 5).bind()
                compos.allowVoting(demo.id, false).bind()
                entries.setQualified(d.id, false).bind()
            }
        }
        // The party is set up at the first request: the ids are known after it
        it.login("admin")
        val path = "/results/$demoId/votes"
        val visitor = TestHtmlClient(createClient { install(HttpCookies) })

        // Before the results are published only admins see the votes
        visitor.client.get(path).apply { assertEquals(HttpStatusCode.NotFound, status) }
        it.get(path) {
            findFirst("h1") { text.toBe("How the votes were given in Demo") }
            findAll("[role=note] p") {
                assertTrue(any { it.text == "Only admins see these votes until the results are published." }, map { it.text }.toString())
            }
        }
        it.get("/results") {
            findAll("a[href='$path']") { assertEquals(1, size) }
            relaxed = true
            findAll("a[href='/results/$photoId/votes']") { assertEquals(0, size) }
        }
        // A compo whose results are entered by hand has no votes to show
        it.client.get("/results/$photoId/votes").apply { assertEquals(HttpStatusCode.NotFound, status) }

        app!!.compos.publishResults(demoId, true)
        visitor.get(path) {
            findAll("thead th") {
                assertEquals(listOf("Voter", "1 Aurora", "2 Cinder", "3 Breakwater"), map { it.text })
            }
            // The key to the numbered columns, in the order of the results
            findAll("#entries-key li") { assertEquals(listOf("Aurora 12 points", "Cinder 10 points", "Breakwater 8 points"), map { it.text }) }
            val rows = findAll("tbody tr").map { row -> row.findAll("td").map { it.text } }
            assertEquals(3, rows.size, "one ballot for each voter")
            // Each column adds up to the entry's points, skipped entries counted as 3
            val points = rows.map { cells -> cells.map { it.substringBefore(",").toInt() } }
            assertEquals(listOf(12, 10, 8), (0..2).map { col -> points.sumOf { it[col] } })
            findAll("td.assumed") {
                assertEquals(3, size, "Bob's Breakwater, and Carol's Aurora and Cinder")
                assertTrue(all { it.text == "3, not given" }, map { it.text }.toString())
            }
            assertEquals(6, rows.flatten().count { !it.contains("not given") })
            findAll("main p") {
                assertTrue(any { it.text == "3 people voted. Each row is one voter’s ballot, in random order." })
                assertTrue(any { it.text == "A shaded 3 is an entry the voter skipped: it counts as 3 points." })
            }
            // No voter is named, and the disqualified entry has no column
            findFirst("main") {
                listOf("alice", "bob", "carol", "Driftwood").forEach { assertFalse(text.contains(it), it) }
            }
        }
        visitor.client.get("/results/${UUID.randomUUID()}/votes").apply { assertEquals(HttpStatusCode.NotFound, status) }
    }
}
