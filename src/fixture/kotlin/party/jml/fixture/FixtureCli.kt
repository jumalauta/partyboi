package party.jml.fixture

import arrow.core.getOrElse
import io.ktor.server.application.serverConfig
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import io.ktor.server.engine.applicationEnvironment
import io.ktor.server.engine.connector
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import party.jml.partyboi.AppServicesImpl
import party.jml.partyboi.auth.UserCredentials
import party.jml.partyboi.config
import party.jml.partyboi.db.Migrations
import party.jml.partyboi.db.exec
import party.jml.partyboi.db.getDatabasePool
import party.jml.partyboi.db.queryOf
import party.jml.partyboi.module
import party.jml.partyboi.settings.AutomaticVoteKeys
import java.io.File
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import kotlin.time.Clock

/**
 * `./fixture`: sets up a local Partyboi as the party in [Party], at the stage asked for. It starts the app on the
 * database and files the app itself would use, replaces what they hold with the party, and then stops, or with --serve
 * goes on serving it. `./fixture --help` says how.
 */
fun main(args: Array<String>) {
    val cli = try {
        Cli.parse(args.toList())
    } catch (e: IllegalArgumentException) {
        System.err.println("${e.message}\n\nSee ./fixture --help")
        exitProcess(2)
    }
    if (cli == null) {
        println(HELP)
        return
    }

    val config = ApplicationConfig("application.yaml").mergeWith(cli.overrides())
    val db = "${config.property("db.database").getString()} at ${config.property("db.host").getString()}:${config.property("db.port").getString()}"
    val dbHost = config.property("db.host").getString()
    if (dbHost !in setOf("localhost", "127.0.0.1", "::1")) {
        System.err.println("The database is at $dbHost. The fixture replaces everything in it, so it only runs on this machine's own database.")
        exitProcess(1)
    }
    val files = config.property("files.path").getString()
    if (!cli.yes) {
        print("This replaces everything in the database $db, and the files in $files. Go on? [y/N] ")
        System.out.flush()
        if (readlnOrNull()?.trim()?.lowercase() !in setOf("y", "yes")) {
            println("Nothing was changed.")
            return
        }
    }

    println(if (cli.stage == Stage.EMPTY) "Setting up a new install…" else "Setting up Harbour Lights 2026: ${cli.stage.id}, ${cli.describeVoting()}…")
    val server = embeddedServer(Netty, serverConfig(applicationEnvironment { this.config = config }) {
        developmentMode = true // the session cookie travels over plain HTTP, and admin/password is allowed
        watchPaths = emptyList()
        module {
            runBlocking {
                val pool = getDatabasePool()
                Migrations.migrate(pool).getOrElse { it.throwError() }
                AppServicesImpl.globalInstance = AppServicesImpl(pool, config(), devMode = true)
            }
            module()
        }
    }) {
        connector {
            host = "127.0.0.1"
            port = if (cli.serve) cli.port else 0
        }
    }.start(wait = false)

    val app = AppServicesImpl.globalInstance ?: error("The app did not start")
    val party = runBlocking {
        val content = Party.build(app, PartyOptions(cli.stage, cli.partyStart(), cli.rule, cli.tickets))
        // The organisers' own account, as the app makes it when it starts (ADMIN_USERNAME, ADMIN_PASSWORD)
        val admin = UserCredentials(app.config.adminUsername, app.config.adminPassword, app.config.adminPassword, "")
        app.db.use {
            exec(queryOf("INSERT INTO appuser(name, password, is_admin, origin) VALUES (?, ?, true, ?) ON CONFLICT DO NOTHING",
                admin.name, admin.hashedPassword(), app.config.instanceId))
        }
        // The media jobs the entries' files queued (FFmpeg on audio and video) can't succeed: the files are made-up
        // bytes, and their durations are set already
        app.db.use { exec(queryOf("TRUNCATE TABLE task")) }
        content
    }

    println()
    println(cli.stage.description)
    if (cli.stage != Stage.EMPTY) {
        println("Party days: ${cli.partyStart()} and the two days after it. ${party.entries.size} entries, ${party.users.values.count { it.votingEnabled }} of ${party.users.size} people can vote.")
    }
    println("Sign in as ${app.config.adminUsername} / ${app.config.adminPassword}" +
        when (cli.stage) {
            Stage.EMPTY -> "."
            Stage.READY -> ", or as ${Who.ADMIN.userName} (an organiser) with the password ${Party.PASSWORD}."
            else -> ", or as one of the party's people with the password ${Party.PASSWORD}: " +
                "${Who.ADMIN.userName} (an organiser), ${Who.ENTRANT.userName} (an entrant who can vote), ${Who.NEWCOMER.userName} (just registered)."
        })
    party.unusedVoteKey?.let { println("A ticket no one has used yet: $it") }

    if (cli.serve) {
        // From here on the work queue handles what people upload (it was off while the party was set up)
        thread(isDaemon = true, name = "work-queue") { runBlocking { app.workQueue.start() } }
        println()
        println("Partyboi runs at http://127.0.0.1:${cli.port}/" + if (cli.email) ", with a mock email service: http://127.0.0.1:${cli.port}/test/mock-emails" else ", with no email service")
        println("Ctrl+C stops it.")
        Thread.currentThread().join()
    } else {
        server.stop(1000, 2000)
        println()
        println("If the app is running, restart it so that it reads the new data:")
        println("  docker compose -f docker-compose-dev.yml restart appserver")
        exitProcess(0)
    }
}

private class Cli(
    val stage: Stage,
    val rule: AutomaticVoteKeys,
    val tickets: Boolean,
    val start: LocalDate?,
    val serve: Boolean,
    val port: Int,
    val email: Boolean,
    val yes: Boolean,
) {
    val zone = TimeZone.of("Europe/Helsinki")

    /** The party's first day: the stage falls on today, unless --start says otherwise. */
    fun partyStart(): LocalDate = start ?: Clock.System.todayIn(zone).minus(DatePeriod(days = stage.dayOfParty))

    fun describeVoting(): String {
        val byRule = RULES.entries.first { it.value.second == rule }.value.first
        return "voting rights to $byRule" + if (tickets) ", and from printed tickets" else ", no printed tickets"
    }

    /** The app's own configuration (application.yaml), on docker compose's dev database and files unless told otherwise. */
    fun overrides() = MapApplicationConfig(
        "db.database" to (System.getenv("DB_DATABASE") ?: "partyboi"),
        "files.path" to File(System.getenv("FILES") ?: "data/container/files").absolutePath,
        "files.sharedPath" to File(System.getenv("SHARED_FILES") ?: "data/container/shared").absolutePath,
        "instance.name" to (System.getenv("INSTANCE_NAME") ?: "Harbour Lights 2026"),
        // No real mail ever leaves: the party's addresses are made up
        "email.brevo.apiKey" to "",
        "email.mock" to email.toString(),
        // Off while the party is set up; main() starts it for --serve
        "workQueue.enabled" to "false",
    ).apply {
        // The module above starts the app; the one application.yaml names would start it a second time
        put("ktor.application.modules", emptyList())
    }

    companion object {
        val RULES = linkedMapOf(
            "none" to ("no one automatically" to AutomaticVoteKeys.DISABLED),
            "everyone" to ("everyone who registers" to AutomaticVoteKeys.PER_USER),
            "network" to ("the first from each network address" to AutomaticVoteKeys.PER_IP_ADDRESS),
            "confirmed" to ("everyone who confirms their email address" to AutomaticVoteKeys.PER_VERIFIED_EMAIL),
            "list" to ("the addresses on the list, once confirmed" to AutomaticVoteKeys.PER_EMAIL),
        )

        /** The command line, or null for --help. */
        fun parse(args: List<String>): Cli? {
            if (args.isEmpty() || "--help" in args || "-h" in args) return null
            var stage: Stage? = null
            var rule = AutomaticVoteKeys.DISABLED
            var tickets = true
            var start: LocalDate? = null
            var serve = false
            var port = 8130
            var email = true
            var yes = false
            val rest = args.iterator()
            fun value(option: String): String = if (rest.hasNext()) rest.next() else throw IllegalArgumentException("$option needs a value.")
            while (rest.hasNext()) {
                when (val arg = rest.next()) {
                    "--rule" -> value(arg).let { rule = RULES[it]?.second ?: throw IllegalArgumentException("No rule \"$it\". The rules: ${RULES.keys.joinToString()}.") }
                    "--no-tickets" -> tickets = false
                    "--start" -> value(arg).let { start = runCatching { LocalDate.parse(it) }.getOrElse { _ -> throw IllegalArgumentException("--start takes a date such as 2026-07-24, not \"$it\".") } }
                    "--serve" -> serve = true
                    "--port" -> value(arg).let { port = it.toIntOrNull() ?: throw IllegalArgumentException("--port takes a number, not \"$it\".") }
                    "--no-email" -> email = false
                    "--yes", "-y" -> yes = true
                    else -> {
                        if (arg.startsWith("-")) throw IllegalArgumentException("No option $arg.")
                        if (stage != null) throw IllegalArgumentException("One stage only: ${stage!!.id} or $arg?")
                        stage = Stage.of(arg) ?: throw IllegalArgumentException("No stage \"$arg\". The stages: ${Stage.entries.joinToString { it.id }}.")
                    }
                }
            }
            return Cli(stage ?: throw IllegalArgumentException("Name a stage: ${Stage.entries.joinToString { it.id }}."), rule, tickets, start, serve, port, email, yes)
        }
    }
}

private val HELP = """
Usage: ./fixture <stage> [options]

Sets up a local Partyboi as a demoparty, Harbour Lights 2026, at the stage you name: 30 people, eight compos, 40
entries with their files, a schedule, slides and votes. It replaces everything in the database and the files folder.

Stages:
${Stage.entries.joinToString("\n") { "  %-10s %s".format(it.id, it.description) }}

Options:
  --rule <rule>    Who gets voting rights automatically:
${Cli.RULES.entries.joinToString("\n") { (id, rule) -> "                     %-10s %s".format(id, rule.first) + if (id == "none") " (the default)" else "" }}
  --no-tickets     The party prints no vote keys on tickets. By default it does, and most people have used theirs.
  --start <date>   The party's first day, such as 2026-07-24. By default the stage falls on today.
  --serve          Go on serving the party afterwards.
  --port <port>    The port with --serve. The default is 8130.
  --no-email       With --serve, no email service. By default a mock one keeps the mail in memory.
  -y, --yes        Don't ask before replacing the data.

The database and files are those of the dev environment (docker-compose-dev.yml): the database partyboi at
localhost:5432, and the files in data/container/files. DB_HOST, DB_PORT, DB_DATABASE, DB_USER, DB_PASSWORD, FILES
and SHARED_FILES choose others. Only a database on this machine is allowed.

Examples:
  ./fixture entries                                 then restart the dev app
  ./fixture voting --rule confirmed --no-tickets --serve
  DB_PORT=5436 ./fixture midparty --serve --yes
""".trimIndent()
