package party.jml

import arrow.core.raise.either
import it.skrape.matchers.toBe
import it.skrape.matchers.toBeEmpty
import party.jml.partyboi.AppServices
import party.jml.partyboi.compos.GeneralRules
import party.jml.partyboi.compos.NewCompo
import party.jml.partyboi.system.AppResult
import java.util.*
import kotlin.test.Test

class CompoPageTest : PartyboiTester {
    @Test
    fun testEmptyCompoPage() = test {
        setupServices { setupCompos(this, addCompos = false) }

        it.get("/compos") {
            relaxed = true
            this.findAll("#generalRules").toBeEmpty
            this.findFirst("#noCompos") { text.toBe("No compos are published yet.") }
        }
    }

    @Test
    fun testCompoPageForSubmitting() = test {
        setupServices {
            val self = this
            either {
                setupCompos(self).bind()
                compos.generalRules.set(GeneralRules("Make no harm.")).bind()
            }
        }

        it.get("/compos") {
            relaxed = true
            findFirst("#generalRules") { text.toBe("General rules Make no harm.") }
            findFirst("section[id^=compo-row-]") {
                findFirst("h2") { text.toBe("Demo") }
                findFirst(".prose") { text.toBe("Make a demo about it") }
                findFirst("a[href^='/entries/submit/']") { text.toBe("Submit an entry") }
                findFirst("a[href='/vote']").isNotPresent
                findFirst("a[href^='/results']").isNotPresent
            }
            findSecond("section[id^=compo-row-]").isNotPresent
        }
    }

    @Test
    fun testCompoPageAfterSubmittingClosed() = test {
        setupServices {
            val self = this
            either {
                val demoCompoId = setupCompos(self).bind()
                compos.allowSubmit(demoCompoId!!, false)
            }
        }

        it.get("/compos") {
            relaxed = true
            findFirst("section[id^=compo-row-] a[href^='/entries/submit/']").isNotPresent
        }
    }

    @Test
    fun testCompoPageWhenVotingOpened() = test {
        setupServices {
            val self = this
            either {
                val demoCompoId = setupCompos(self).bind()
                compos.allowSubmit(demoCompoId!!, false)
                compos.allowVoting(demoCompoId, true)
            }
        }

        it.get("/compos") {
            findFirst("section[id^=compo-row-] a[href='/vote']") { text.toBe("Vote") }
        }
    }

    @Test
    fun testCompoPageWhenResultsPublished() = test {
        setupServices {
            val self = this
            either {
                val demoCompoId = setupCompos(self).bind()
                compos.allowSubmit(demoCompoId!!, false)
                compos.publishResults(demoCompoId, true)
            }
        }

        it.get("/compos") {
            findFirst("section[id^=compo-row-] a[href^='/results']") { text.toBe("Results") }
        }
    }

    private suspend fun setupCompos(app: AppServices, addCompos: Boolean = true): AppResult<UUID?> = either {
        if (addCompos) {
            val demoCompo = app.compos.add(NewCompo("Demo", "Make a demo about it")).bind()
            app.compos.setVisible(demoCompo.id, true).bind()
            app.compos.add(NewCompo("Secret", "This will be reveled maybe later")).bind()
            demoCompo.id
        } else {
            null
        }
    }
}