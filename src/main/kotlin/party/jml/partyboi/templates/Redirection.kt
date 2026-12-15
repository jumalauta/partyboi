package party.jml.partyboi.templates

import io.ktor.http.*
import kotlinx.html.HEAD
import kotlinx.html.link
import party.jml.partyboi.auth.User

// Icon URLs are plain paths (not BuildInfo.asset) — the logo changes with the theme or an
// asset upload, independent of builds; the routes revalidate with ETags.
fun HEAD.faviconLinks() {
    link(rel = "icon", href = "/logo.svg", type = "image/svg+xml")
    link(rel = "icon", href = "/favicon-32x32.png", type = "image/png") { attributes["sizes"] = "32x32" }
    link(rel = "apple-touch-icon", href = "/apple-touch-icon.png")
    link(rel = "manifest", href = "/site.webmanifest")
}

class Redirection(val location: String) : Renderable {
    override fun getContent(user: User?, path: String): String {
        return ""
    }

    override fun statusCode(): HttpStatusCode {
        return HttpStatusCode.Found
    }

    override fun headers(): Map<String, String> {
        return mapOf("Location" to location)
    }
}
