package party.jml

import arrow.core.raise.either
import io.ktor.client.request.forms.*
import io.ktor.http.*
import it.skrape.matchers.toBe
import kotlin.test.Test

class AdminAssetsTest : PartyboiTester {
    @Test
    fun testAssetsPageRequiresAdmin() = test {
        setupServices { either { addTestUser(this@setupServices).bind() } }
        it.login()
        it.get("/admin/assets", HttpStatusCode.Forbidden) {
            findFirst("h1") { text.toBe("This page isn’t open to you") }
        }
    }

    @Test
    fun testAssetsPageLoads() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.get("/admin/assets", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Assets") }
        }
    }

    @Test
    fun testUploadSingleFile() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.post("/admin/assets", formData {
            append("files", ByteArray(128), headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"files\"; filename=\"test.dat\"")
            })
        }) {
            it.redirectsTo("/admin/assets")
        }
        it.get("/admin/assets", HttpStatusCode.OK) {
            relaxed = true
            findFirst("tbody th a") { attribute("href").toBe("/assets/test.dat") }
        }
    }

    @Test
    fun testUploadMultipleFiles() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.post("/admin/assets", formData {
            append("files", ByteArray(64), headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"files\"; filename=\"alpha.dat\"")
            })
            append("files", ByteArray(64), headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"files\"; filename=\"beta.dat\"")
            })
        }) {
            it.redirectsTo("/admin/assets")
        }
        it.get("/admin/assets", HttpStatusCode.OK) {
            relaxed = true
            findAll("tbody th a") {
                val names = map { it.text }
                assert("alpha.dat" in names) { "Expected alpha.dat in $names" }
                assert("beta.dat" in names) { "Expected beta.dat in $names" }
            }
        }
    }

    @Test
    fun testUploadNoFilesShowsError() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.post("/admin/assets", formData {
            append("files", "", headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"files\"; filename=\"\"")
            })
        }) {
            findFirst("[data-ds-error-summary] li") { text.toBe("Choose a file to upload") }
        }
    }

    @Test
    fun testDeleteFileAndFolderAskFirst() = test {
        setupServices { either { addTestAdmin(this@setupServices).bind() } }
        it.login("admin")
        it.post("/admin/assets", formData {
            append("files", ByteArray(32), headers {
                append("Content-Type", "application/octet-stream")
                append("Content-Disposition", "form-data; name=\"files\"; filename=\"gone.dat\"")
            })
        }) { it.redirectsTo("/admin/assets") }

        // Without the script, the delete button opens the question as a page of its own
        it.get("/admin/assets/delete/gone.dat", HttpStatusCode.OK) {
            relaxed = true
            findFirst("h1") { text.toBe("Delete gone.dat?") }
            findFirst("form[action='/admin/assets/delete/gone.dat'] button.destructive") { text.toBe("Delete file") }
        }
        it.post("/admin/assets/delete/gone.dat", formData { }) { it.redirectsTo("/admin/assets") }
        it.get("/admin/assets", HttpStatusCode.OK) {
            relaxed = true
            // The page opens with what was done, and the file is no longer listed
            findFirst("main > [role=note]:first-child") { assert(text.startsWith("gone.dat")) { "the page should say gone.dat was deleted: $text" } }
            findAll("main table") { forEach { table -> assert(!table.text.contains("gone.dat")) { "gone.dat should be deleted" } } }
        }

        // A folder that isn't there has no question to ask
        it.get("/admin/assets/delete-folder/nothing-here", HttpStatusCode.NotFound) { relaxed = true }
    }
}
