package party.jml.visual

import arrow.core.getOrElse
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.engine.applicationEnvironment
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.application.serverConfig
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import party.jml.partyboi.AppServices
import party.jml.partyboi.AppServicesImpl
import party.jml.partyboi.config
import party.jml.partyboi.db.Migrations
import party.jml.partyboi.db.getDatabasePool
import party.jml.partyboi.module
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The whole app on a real port, so a browser can load its pages, stylesheets, fonts and scripts: the same module and
 * configuration as the tests (tests.yaml, the database from DB_HOST, DB_PORT and the rest), with its files in
 * build/visual-data and a clock that stands still on the second evening of the party.
 */
object VisualApp {
    const val INSTANCE_NAME = "Harbour Lights 2026"
    const val ZONE = "Europe/Helsinki"
    val zone: TimeZone = TimeZone.of(ZONE)

    /** The party runs from Friday to Sunday. */
    val partyStart = LocalDate(2026, 7, 24)

    /** Saturday evening, during the panel, between the intro compo and the PC demo deadline. */
    val now: Instant = LocalDateTime(2026, 7, 25, 20, 40).toInstant(zone)

    /**
     * How far a screen has moved the clock on, to show what only time brings, such as a timer that has ended. The
     * screen's after puts it back.
     */
    @Volatile
    var ahead: kotlin.time.Duration = kotlin.time.Duration.ZERO

    /** The app's clock (AppServices.clock): it never moves, so countdowns and "now" read the same on every run. */
    val clock = object : Clock {
        override fun now(): Instant = VisualApp.now + ahead
    }

    /** The app's services. Starts the app on first use. */
    val app: AppServices get() = base.let { AppServicesImpl.globalInstance ?: error("The app has not started") }

    /** The address of the running app, such as http://127.0.0.1:53312. Starts it on first use. */
    val base: String by lazy { start() }

    private fun start(): String {
        val data = File(System.getProperty("visualDataDir") ?: "build/visual-data").apply { deleteRecursively(); mkdirs() }
        val overrides = MapApplicationConfig(
            "instance.name" to INSTANCE_NAME,
            "files.path" to data.resolve("files").absolutePath,
            "files.sharedPath" to data.resolve("shared").absolutePath,
        ).apply {
            // The module below starts the app; the one tests.yaml names would start it a second time, with the system clock
            put("ktor.application.modules", emptyList())
        }
        val environment = applicationEnvironment { config = ApplicationConfig("tests.yaml").mergeWith(overrides) }
        val server = embeddedServer(Netty, serverConfig(environment) {
            // As in the tests: the session cookie is not marked secure, so it travels over plain HTTP
            developmentMode = true
            watchPaths = emptyList()
            module {
                // The services first, with the fixed clock; the app's own module finds them and uses them
                runBlocking {
                    val db = getDatabasePool()
                    Migrations.migrate(db).getOrElse { it.throwError() }
                    AppServicesImpl.globalInstance = AppServicesImpl(db, config(), devMode = true, clock = clock)
                }
                module()
            }
        }) {
            connector {
                host = "127.0.0.1"
                port = 0
            }
        }.start(wait = false)
        Runtime.getRuntime().addShutdownHook(Thread { server.stop(0, 0) })
        val port = runBlocking { server.engine.resolvedConnectors().first().port }
        return "http://127.0.0.1:$port"
    }
}
