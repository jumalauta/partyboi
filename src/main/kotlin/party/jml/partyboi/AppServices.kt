package party.jml.partyboi

import arrow.core.getOrElse
import io.ktor.server.application.*
import io.ktor.util.logging.*
import party.jml.partyboi.assets.AssetsRepository
import party.jml.partyboi.auth.JmlCaptchaService
import party.jml.partyboi.auth.RecaptchaService
import party.jml.partyboi.auth.SessionRepository
import party.jml.partyboi.auth.UserService
import party.jml.partyboi.compos.CompoRepository
import party.jml.partyboi.compos.ManualResultRepository
import party.jml.partyboi.compos.admin.CompoRunService
import party.jml.partyboi.compos.admin.ResultsRunService
import party.jml.partyboi.data.PersistentCachedValue
import party.jml.partyboi.data.PropertyRepository
import party.jml.partyboi.db.DatabasePool
import party.jml.partyboi.db.Migrations
import party.jml.partyboi.db.getDatabasePool
import party.jml.partyboi.email.EmailServiceFacade
import party.jml.partyboi.entries.EntryRepository
import party.jml.partyboi.entries.FileRepository
import party.jml.partyboi.entries.PreviewRepository
import party.jml.partyboi.ffmpeg.DockerFileShare
import party.jml.partyboi.ffmpeg.FfmpegService
import party.jml.partyboi.ffmpeg.TrackerToolsService
import party.jml.partyboi.infoscreen.InfoScreenService
import party.jml.partyboi.messages.MessageRepository
import party.jml.partyboi.partytemplate.PartyTemplateService
import party.jml.partyboi.schedule.EventRepository
import party.jml.partyboi.schedule.EventRepositoryImpl
import party.jml.partyboi.schedule.EventSignalEmitter
import party.jml.partyboi.schedule.ScheduleTimeZones
import party.jml.partyboi.settings.SettingsService
import party.jml.partyboi.signals.SignalService
import party.jml.partyboi.sync.ReconciliationService
import party.jml.partyboi.sync.SyncService
import party.jml.partyboi.system.ErrorRepository
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.timer.CountdownService
import party.jml.partyboi.triggers.TriggerRepository
import party.jml.partyboi.voting.VoteKeyRepository
import party.jml.partyboi.voting.VoteService
import party.jml.partyboi.workqueue.WorkQueueService
import kotlin.time.Clock

interface AppServices {
    val db: DatabasePool
    val config: ConfigReader
    val devMode: Boolean
    /** The one clock for "now" on the server: the real one, or a fixed moment in the visual tests. Read it through [TimeService.now]. */
    val clock: Clock
    val properties: PropertyRepository
    val settings: SettingsService
    val time: TimeService
    val users: UserService
    val sessions: SessionRepository
    val compos: CompoRepository
    val manualResults: ManualResultRepository
    val entries: EntryRepository
    val files: FileRepository
    val votes: VoteService
    val voteKeys: VoteKeyRepository
    val compoRun: CompoRunService
    val resultsRun: ResultsRunService
    val screen: InfoScreenService
    val countdown: CountdownService
    val previews: PreviewRepository
    val events: EventRepository
    val scheduleTimeZones: ScheduleTimeZones
    val triggers: TriggerRepository
    val signals: SignalService
    val assets: AssetsRepository
    val errors: ErrorRepository
    val email: EmailServiceFacade
    val messages: MessageRepository
    val workQueue: WorkQueueService
    val dockerFileShare: DockerFileShare
    val ffmpeg: FfmpegService
    val trackerTools: TrackerToolsService
    val eventSignalEmitter: EventSignalEmitter
    val sync: SyncService
    val reconciliation: ReconciliationService
    val recaptcha: RecaptchaService
    val jmlCaptcha: JmlCaptchaService
    val partyTemplates: PartyTemplateService
}

class AppServicesImpl(
    override val db: DatabasePool,
    override val config: ConfigReader,
    override val devMode: Boolean = false,
    override val clock: Clock = Clock.System,
) : AppServices {
    override val properties = PropertyRepository(this)
    override val settings = SettingsService(this)
    override val time = TimeService(this)
    override val users = UserService(this)
    override val sessions = SessionRepository(db)
    override val compos = CompoRepository(this)
    override val manualResults = ManualResultRepository(this)
    override val entries = EntryRepository(this)
    override val files = FileRepository(this)
    override val votes = VoteService(this)
    override val voteKeys = VoteKeyRepository(this)
    override val compoRun = CompoRunService(this)
    override val resultsRun = ResultsRunService(this)
    override val previews = PreviewRepository(this)
    override val events = EventRepositoryImpl(this)
    override val scheduleTimeZones = ScheduleTimeZones(this)
    override val triggers = TriggerRepository(this)
    override val signals = SignalService(this)
    override val screen = InfoScreenService(this)
    override val countdown = CountdownService(this)
    override val assets = AssetsRepository(this)
    override val errors = ErrorRepository(this)
    override val email = EmailServiceFacade(this)
    override val messages = MessageRepository(this)
    override val workQueue = WorkQueueService(this)
    override val dockerFileShare = DockerFileShare(this)
    override val ffmpeg = FfmpegService(this)
    override val trackerTools = TrackerToolsService(this)
    override val eventSignalEmitter = EventSignalEmitter(this)
    override val sync = SyncService(this)
    override val reconciliation = ReconciliationService(this)
    override val recaptcha = RecaptchaService(this)
    override val jmlCaptcha = JmlCaptchaService(this)
    override val partyTemplates = PartyTemplateService(this)

    companion object {
        var globalInstance: AppServicesImpl? = null
    }
}

suspend fun Application.services(): AppServices {
    return AppServicesImpl.globalInstance ?: run {
        val db = getDatabasePool()
        Migrations.migrate(db).getOrElse { it.throwError() }
        val app = AppServicesImpl(db, config(), developmentMode)
        AppServicesImpl.globalInstance = app
        app
    }
}

abstract class Logging {
    val log = KtorSimpleLogger(this.javaClass.name)
}

abstract class Service(val app: AppServices) : Logging() {
    inline fun <reified T> property(key: String, value: T, private: Boolean = false): PersistentCachedValue<T> =
        app.properties.createPersistentCachedValue("${this::class.simpleName}.$key", private, value)
}

