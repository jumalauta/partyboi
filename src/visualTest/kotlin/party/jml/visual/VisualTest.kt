package party.jml.visual

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.options.ColorScheme
import com.microsoft.playwright.options.FormData
import com.microsoft.playwright.options.LoadState
import com.microsoft.playwright.options.ReducedMotion
import com.microsoft.playwright.options.ScreenshotAnimations
import com.microsoft.playwright.options.RequestOptions
import com.microsoft.playwright.options.WaitUntilState
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import java.io.File
import java.nio.file.Path
import kotlin.test.assertTrue

/**
 * Every screen of the app, at one window width in each width class, through the design system's audit
 * (designsystem/audit/audit.js): whole pixels, boxes in boxes, copy, contrast, tokens, components, targets, overflow,
 * names, type, spacing and the rest. The app runs on a real port (VisualApp) with the content of a party on its second
 * evening (Fixture) and a clock that stands still, in the server and in the browser.
 *
 * A screenshot of each run goes to build/reports/visual, with index.html and findings.txt listing what was found on
 * each screen. Screenshots are for looking at: they are not compared with anything.
 *
 * Only an enforced screen fails the suite (Screen.enforced): one whose page has moved to the design system. The rest
 * are reported, so the report shows the distance still to go. A finding is fixed where it comes from: in a page here,
 * or in the design system itself when a component, token or rule is missing or wrong
 * (designsystem/integrations/README.md).
 *
 * -Dscreen=login runs the screens whose name contains "login"; several, separated by commas.
 */
class VisualTest {
    @TestFactory
    fun `every screen passes the design system's audit`(): List<DynamicTest> {
        val only = System.getProperty("screen")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
        // DS_SCREENS=enforced: only the screens that can fail the suite, as the design system's check of every app asks
        val enforcedOnly = System.getenv("DS_SCREENS") == "enforced"
        val screens = Screens.all().filter { s -> (only == null || only.any { it in s.name }) && (!enforcedOnly || s.enforced) }
        require(screens.isNotEmpty()) { "No ${if (enforcedOnly) "enforced " else ""}screen's name contains ${only?.joinToString(" or ")}" }
        Fixture.content
        return screens.map { screen -> dynamicTest(screen.name) { check(screen) } }
    }

    private fun check(screen: Screen) {
        val problems = mutableListOf<String>()
        for (width in screen.widths) {
            val shot = try {
                shoot(screen, width)
            } catch (error: Throwable) {
                error.printStackTrace()
                val why = (error.message ?: error.toString()).replace(Regex("\\s+"), " ").take(300)
                Shot(screen, width, AuditResult(findings = listOf(Finding("screen", message = "the screen could not be shown: $why"))))
            }
            results += shot
            val label = "${screen.name} at $width px"
            println("${if (shot.result.findings.isEmpty()) "ok  " else if (screen.enforced) "FAIL" else "seen"} $label: ${shot.result.findings.size} findings")
            if (shot.result.findings.isNotEmpty()) problems += "at $width px:\n" + shot.result.findings.lines().joinToString("\n") { "  $it" }
        }
        if (screen.enforced) assertTrue(problems.isEmpty(), "${screen.name} (${screen.path.ifEmpty { "a path made on the way" }})\n" + problems.joinToString("\n"))
    }

    private fun shoot(screen: Screen, width: Int): Shot {
        screen.before?.let { Screens.runOn(it) }
        try {
            // Narrow windows are touch screens: a coarse pointer, no hover, the 44 px target rule (as audit/runner.mjs)
            val touch = width <= 600
            val options = Browser.NewContextOptions()
                .setViewportSize(width, 800)
                .setHasTouch(touch).setIsMobile(touch)
                .setColorScheme(if (screen.scheme == "dark") ColorScheme.DARK else ColorScheme.LIGHT)
                .setReducedMotion(ReducedMotion.REDUCE)
                .setTimezoneId(VisualApp.ZONE)
                .setLocale("en-GB")
            sessions[screen.who]?.let { options.setStorageState(it) }
            return browser.newContext(options).use { context ->
                // The browser's clock stands still at the same moment as the server's: Date.now() and new Date() never move
                context.clock().setFixedTime(VisualApp.now.toEpochMilliseconds())
                val page = context.newPage()
                page.setDefaultTimeout(15_000.0)
                val notes = mutableListOf<Finding>()
                page.onPageError { notes += Finding("script", message = "an error on the page: ${it.lineSequence().first()}") }
                val path = screen.pathOf?.invoke() ?: screen.path
                val response = page.navigate(VisualApp.base + path, Page.NavigateOptions().setWaitUntil(WaitUntilState.LOAD))
                response?.status()?.takeIf { it >= 400 && !screen.errorPage }?.let { notes += Finding("page", message = "the page answered $it") }
                page.settle()
                Prep(page, touch, notes).apply(screen.prepare)
                page.settle()
                if (page.title().startsWith("Error - ") && !screen.errorPage) {
                    val said = page.evaluate("(document.querySelector('.content article, main section.error') ?? document.querySelector('main') ?? document.body).innerText") as String
                    notes += Finding("page", message = "an error page: ${said.replace(Regex("\\s+"), " ").trim().take(200)}")
                }

                page.addScriptTag(Page.AddScriptTagOptions().setPath(AUDIT).setType("module"))
                page.waitForFunction("() => globalThis.dsAudit")
                val result = json.decodeFromString<AuditResult>(page.evaluate("JSON.stringify(dsAudit.audit({ allow: $ALLOW }))") as String)
                // Once the audit has read the page as it is, what differs on every run is written the same, before the
                // window takes the page's height; the picture stops animations. Two runs give the same pictures.
                page.evaluate(STEADY, VisualApp.base.substringAfterLast(":"))

                // The picture shows the whole page in a window as tall as the page, so a bar fixed to the bottom of the
                // window sits under the content and hides none of it. With a menu, a dialog or the navigation open the
                // window stays as it is: resizing closes a menu, and the open layer is in view.
                val layered = page.evaluate("Boolean(document.querySelector(':popover-open, dialog[open], details.dropdown[open], #main-nav-drawer.open'))") as Boolean
                if (!layered) {
                    val height = (page.evaluate("Math.max(document.documentElement.scrollHeight, document.body.scrollHeight)") as Number).toInt()
                    if (height > 800) page.setViewportSize(width, height.coerceAtMost(16_000))
                    page.settle()
                    runCatching { page.waitForFunction("() => [...document.images].every(i => i.complete)", null, Page.WaitForFunctionOptions().setTimeout(5_000.0)) }
                }
                page.screenshot(Page.ScreenshotOptions().setPath(REPORT.resolve(screen.file(width)).toPath()).setAnimations(ScreenshotAnimations.DISABLED))
                Shot(screen, width, result.copy(findings = notes + result.findings))
            }
        } finally {
            screen.after?.let { Screens.runOn(it) }
        }
    }

    /** Fonts loaded and two frames drawn. */
    private fun Page.settle() {
        waitForLoadState(LoadState.LOAD)
        evaluate("document.fonts.ready.then(() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r))))")
    }

    class Shot(val screen: Screen, val width: Int, val result: AuditResult)

    companion object {
        /** One width in each width class: compact, medium, expanded and extra large (the design system's P7.13). */
        val WIDTHS = listOf(500, 900, 1300, 1700)
        val DARK_WIDTHS = listOf(500, 1300)

        /**
         * What the audit leaves alone, each with its reason. The audit cannot tell whose text it reads: a straight quote
         * in an entry's title is the entrant's, the dash between author and title is the app's. A page that moves marks
         * the elements that hold only user text with data-user-text; the old pages' Markdown is named by its place.
         */
        private val ALLOW = """[
            { check: "copy", selector: "[data-user-text], [data-user-text] *", reason: "the user's or the organisers' own text, marked by the page: an entry's title, author and message, a slide's title" },
            { check: "copy", selector: "#generalRules > div, article.compo > div, .two-columns-left > article > :is(header, div, p)", reason: "the organisers' own text as they wrote it: general rules, compo rules and info slides on the old pages, which do not mark it" },
            { check: "copy", selector: ".entry-info", reason: "an entrant's message about their entry, on the old voting and results pages, which do not mark it" },
            { selector: ".screen-preview-container", reason: "a preview of the info screen, which has its own look outside the design system" }
        ]"""

        /**
         * The values that differ on every run, swapped for fixed ones in the page's text before its picture is taken:
         * ids the database makes (UUIDv7), a new sync token (64 letters and digits) and the port the app runs on.
         */
        private const val STEADY = """port => {
            const swaps = [
                [/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/gi, "019852a0-7c00-7d1e-9a3b-5f0c2e8d4b61"],
                [/\b[A-Za-z0-9]{64}\b/g, "q7Hk2VnR9tLwX4cZ8pMs3JfB6yDa1GeU5oKi0NbT7rWh2QvE9xCj4LmS8dFz6uYp"],
                [new RegExp("127\\.0\\.0\\.1:" + port, "g"), "127.0.0.1:8123"],
            ];
            const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
            for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                let text = node.nodeValue;
                for (const [pattern, fixed] of swaps) text = text.replace(pattern, fixed);
                if (text !== node.nodeValue) node.nodeValue = text;
            }
        }"""

        private val AUDIT: Path = File(System.getProperty("designSystemDir") ?: "designsystem", "audit/audit.js").toPath()
        private val REPORT = File(System.getProperty("visualReportDir") ?: "build/reports/visual").apply { deleteRecursively(); mkdirs() }
        private val json = Json { ignoreUnknownKeys = true }
        private val playwright: Playwright by lazy { Playwright.create(Playwright.CreateOptions().setEnv(mapOf("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD" to "1"))) }
        private val browser: Browser by lazy { playwright.chromium().launch(BrowserType.LaunchOptions().setHeadless(true)) }
        private val results = mutableListOf<Shot>()

        /** Each person signs in once; every screen of theirs starts from that session. */
        private val sessions: Map<Who, String> by lazy {
            Fixture.content
            Who.entries.filter { it.userName != null }.associateWith { who ->
                browser.newContext().use { context ->
                    val form = FormData.create().set("name", who.userName!!).set("password", Fixture.PASSWORD)
                    val answer = context.request().post("${VisualApp.base}/login", RequestOptions.create().setMultipart(form).setMaxRedirects(0))
                    check(answer.status() == 302) { "${who.userName} could not sign in: ${answer.status()}" }
                    context.storageState()
                }
            }
        }

        private fun Screen.file(width: Int) = "$name-$width.png"
        /** A finding as a line of the report. Ids the database makes read "#id", so two runs' reports can be compared. */
        private fun Finding.line() = (listOf(check, id, rule, element).filter { it.isNotEmpty() }.joinToString(" ") + ": " + message)
            .replace(Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"), "id")
        private fun List<Finding>.lines() = groupBy { it.line() }.map { (line, same) -> if (same.size > 1) "$line (${same.size} times)" else line }

        /** Findings by check, most common first, at most [limit] lines a check (as the audit's own report()). */
        private fun List<Finding>.digest(limit: Int = 8): List<String> =
            groupBy { it.check }.entries.sortedByDescending { it.value.size }.flatMap { (check, of) ->
                val lines = of.lines()
                listOf("$check: ${of.size}") + lines.take(limit).map { "  $it" } + (if (lines.size > limit) listOf("  and ${lines.size - limit} more") else emptyList())
            }

        private fun List<Finding>.byCheck() =
            groupingBy { it.check }.eachCount().toList().sortedByDescending { it.second }.joinToString { "${it.first} ${it.second}" }
        private fun String.html() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

        /** The report: a table of the screens and what was found on each, then every screen at every width. */
        @JvmStatic
        @AfterAll
        fun report() {
            runCatching { browser.close(); playwright.close() }
            if (results.isEmpty()) return
            val byScreen = results.groupBy { it.screen }
            val widths = results.map { it.width }.distinct().sorted()
            val total = results.sumOf { it.result.findings.size }
            val enforced = byScreen.keys.count { it.enforced }
            val failing = byScreen.filter { (s, shots) -> s.enforced && shots.any { it.result.findings.isNotEmpty() } }.keys
            val byCheck = results.flatMap { it.result.findings }.groupingBy { it.check }.eachCount().toList().sortedByDescending { it.second }
            val heading = "${byScreen.size} screens, ${results.size} runs at ${widths.joinToString()} px. $enforced enforced, " +
                "${failing.size} of them with findings. $total findings: ${byCheck.joinToString { "${it.first} ${it.second}" }}."

            val text = StringBuilder("Visual report: $heading\n")
            val page = StringBuilder(
                """<!doctype html><html lang="en"><meta charset="utf-8"><title>Visual report</title>
<style>body{font:14px/1.5 system-ui,sans-serif;margin:24px;max-width:1600px}h2{margin:40px 0 4px}img{max-width:100%;border:1px solid #ccc}
table{border-collapse:collapse}td,th{padding:2px 12px 2px 0;text-align:left;vertical-align:top}td.n{text-align:right}
.shots{display:grid;grid-template-columns:5fr 9fr 13fr 17fr;gap:16px;align-items:start}pre{white-space:pre-wrap;font-size:12px;margin:4px 0 12px}
.fail{color:#b00020;font-weight:600}</style>
<h1>Visual report</h1><p>${heading.html()}</p>
<table><thead><tr><th>Screen</th><th>Seen as</th><th>Path</th><th>State</th>${widths.joinToString("") { "<th>$it px</th>" }}<th>All</th><th>By check</th></tr></thead><tbody>"""
            )
            for ((screen, shots) in byScreen) {
                val n = shots.sumOf { it.result.findings.size }
                val state = if (screen.enforced) "enforced" else "report only"
                page.append("<tr${if (screen in failing) " class=\"fail\"" else ""}><td><a href=\"#${screen.name}\">${screen.name.html()}</a></td><td>${screen.who.name.lowercase()}</td>" +
                    "<td>${screen.path.ifEmpty { "(made on the way)" }.html()}</td><td>$state</td>" +
                    widths.joinToString("") { w -> "<td class=\"n\">${shots.find { it.width == w }?.result?.findings?.size ?: ""}</td>" } +
                    "<td class=\"n\">$n</td><td>${shots.flatMap { it.result.findings }.byCheck().html()}</td></tr>")
            }
            page.append("</tbody></table>")
            for ((screen, shots) in byScreen) {
                val n = shots.sumOf { it.result.findings.size }
                val state = if (screen.enforced) "enforced" else "report only"
                text.append("\n${screen.name} ($state, seen as ${screen.who.name.lowercase()}${if (screen.scheme == "dark") ", dark" else ""}): $n findings" +
                    (if (n > 0) " (${shots.flatMap { it.result.findings }.byCheck()})" else "") + "\n")
                page.append("<h2 id=\"${screen.name}\">${screen.name.html()}</h2><p>${screen.path.ifEmpty { "A path made on the way" }.html()}, seen as ${screen.who.name.lowercase()}" +
                    "${if (screen.scheme == "dark") ", on a dark device" else ""}. ${state.replaceFirstChar { it.uppercase() }}. $n findings.</p><div class=\"shots\">")
                for (shot in shots) {
                    val lines = shot.result.findings.digest()
                    if (lines.isNotEmpty()) text.append("  at ${shot.width} px:\n" + lines.joinToString("") { "    $it\n" })
                    val allowed = shot.result.allowed.groupBy { "${it.line()} (${it.reason})" }.map { (l, same) -> "allowed: $l${if (same.size > 1) " (${same.size} times)" else ""}" }
                    page.append("<div><a href=\"${screen.file(shot.width)}\"><img loading=\"lazy\" src=\"${screen.file(shot.width)}\" alt=\"${screen.name.html()} at ${shot.width} px\"></a>" +
                        "<pre>${shot.width} px: ${shot.result.findings.size} findings\n${(lines.joinToString("\n") + "\n" + allowed.take(20).joinToString("\n")).html()}</pre></div>")
                }
                page.append("</div>")
            }
            File(REPORT, "findings.txt").writeText(text.toString())
            File(REPORT, "index.html").writeText(page.append("</html>").toString())
            println("Visual report: $heading\nSee ${File(REPORT, "index.html")}")
        }
    }
}
