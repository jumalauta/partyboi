package party.jml.partyboi.infoscreen

import arrow.core.left
import arrow.core.raise.either
import arrow.core.right
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotliquery.TransactionalSession
import party.jml.partyboi.AppServices
import party.jml.partyboi.Service
import party.jml.partyboi.data.Forbidden
import party.jml.partyboi.data.UUIDSerializer
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.infoscreen.slides.ScheduleSlide
import party.jml.partyboi.infoscreen.slides.Slide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import java.util.*
import kotlin.concurrent.schedule
import kotlin.io.path.readText


class InfoScreenService(app: AppServices) : Service(app) {
    private val repository = InfoScreenRepository(app)
    private val state = property("state", InfoScreenState.Empty).toState()
    private var autoRunTimer: Timer? = null
    private val autoRunOn = property("autoRunOn", false)

    // Per-slide-set round-robin offsets into the visible image slides, so the throttled
    // image window keeps advancing across restarts and slide set switches.
    private val imageCursors = property("imageCursors", emptyMap<String, Int>())

    init {
        runBlocking {
            repository.getAdHoc().map { row -> row?.let { state.emit(InfoScreenState.fromRow(it)) } }
            if (autoRunOn.getOrNull() == true) {
                startAutoRunScheduler()
            }
        }
    }

    suspend fun getSlideSets(): AppResult<List<SlideSetRow>> = repository.getSlideSets()
    suspend fun upsertSlideSet(
        id: String,
        name: String,
        icon: String,
        tx: TransactionalSession? = null
    ): AppResult<Unit> =
        repository.upsertSlideSet(id, name, icon, tx)

    // Create a new slide set with a unique URL-friendly id derived from the name.
    // Returns the id of the created slide set so the caller can redirect to it.
    suspend fun createSlideSet(name: String): AppResult<String> = either {
        val taken = repository.getSlideSets().bind().map { it.id }.toSet() + reservedSlideSetIds
        val base = name.slugify().ifBlank { "slideset" }
        val id = generateSequence(0) { it + 1 }
            .map { if (it == 0) base else "$base-${it + 1}" }
            .first { it !in taken }
        repository.upsertSlideSet(id, name, "tv").bind()
        id
    }

    // Delete a slide set and all its slides (FK cascades). The built-in ad-hoc and
    // default sets are protected because other code paths assume they always exist.
    suspend fun deleteSlideSet(id: String): AppResult<Unit> =
        if (id == SlideSetRow.ADHOC || id == SlideSetRow.DEFAULT) {
            Forbidden().left()
        } else {
            repository.deleteSlideSet(id)
        }

    fun currentState(): Pair<InfoScreenState, Boolean> = Pair(state.value, autoRunTimer != null)
    fun currentSlide(): Slide<*> = state.value.slide

    fun waitForNext(): Flow<InfoScreenState> = state.waitForNext()

    suspend fun getAddHoc() = repository.getAdHoc()

    suspend fun addAdHoc(screen: TextSlide): AppResult<Unit> = either {
        val newState = InfoScreenState.fromRow(repository.setAdHoc(screen).bind())
        stopSlideSet()
        state.emit(newState)
    }

    suspend fun getSlide(slideId: UUID): AppResult<SlideRow> = repository.getSlide(slideId)
    suspend fun getAllSlides(): AppResult<List<SlideRow>> = repository.getAllSlides()

    suspend fun getSlideSet(slideSet: String): AppResult<List<SlideRow>> = repository.getSlideSetSlides(slideSet)

    suspend fun addSlide(
        slideSet: String,
        slide: Slide<*>,
        makeVisible: Boolean = false,
        tx: TransactionalSession? = null
    ) =
        repository.add(slideSet, slide, makeVisible = makeVisible, readOnly = false, tx = tx)

    // Keep exactly one generated schedule slide in the set while any public event
    // exists (the slide decides at display time which days to show), and remove it
    // when none do. Idempotent, so it is safe to call after any event change; also
    // collapses leftover per-date rows from older versions.
    suspend fun syncScheduleSlides(slideSet: String = SlideSetRow.DEFAULT): AppResult<Unit> = either {
        val hasPublicEvents = app.events.getPublic().bind().isNotEmpty()
        val scheduleRows = repository.getSlideSetSlides(slideSet).bind()
            .filter { it.getSlide() is ScheduleSlide }
        if (hasPublicEvents) {
            scheduleRows.drop(1).forEach { repository.delete(it.id).bind() }
            if (scheduleRows.isEmpty()) {
                repository.add(slideSet, ScheduleSlide(), makeVisible = true, readOnly = false).bind()
            }
        } else {
            scheduleRows.forEach { repository.delete(it.id).bind() }
        }
    }

    // The party days the schedule slide still has to show, in date order.
    private suspend fun scheduleDays(): AppResult<List<LocalDate>> = either {
        val dates = ScheduleSlide.eventDates(app).bind()
        ScheduleSlide.relevantDays(dates, app.time.now(), app.time.timeZone())
    }

    suspend fun update(id: UUID, slide: Slide<*>) = either {
        val updatedRow = repository.update(id, slide).bind()
        if (state.value.id == id) {
            showSlide(updatedRow)
        }
        updatedRow
    }

    suspend fun delete(id: UUID) = repository.delete(id)

    // With every slide gone the screen holds none of them, and auto run has nothing to run
    suspend fun deleteAll() = repository.deleteAll().onRight {
        stopSlideSet()
        state.emit(InfoScreenState.Empty)
    }

    suspend fun setVisible(id: UUID, visible: Boolean) = repository.setVisible(id, visible)

    suspend fun showOnInfo(id: UUID, visible: Boolean) = repository.showOnInfo(id, visible)

    suspend fun setRunOrder(id: UUID, order: Int) = repository.setRunOrder(id, order)

    suspend fun setMaxImageSlides(id: String, value: Int?, tx: TransactionalSession? = null) =
        repository.setMaxImageSlides(id, value, tx)

    suspend fun stopSlideSet() {
        autoRunTimer?.cancel()
        autoRunTimer = null
        autoRunOn.set(false)
    }

    suspend fun startSlideSet(slideSetName: String): AppResult<Unit> =
        nextSlide(slideSetName, currentId = null).map { firstScreen ->
            showSlide(firstScreen)
            startAutoRunScheduler()
        }

    suspend fun startAutoRunScheduler() {
        // Cancel any running scheduler first, otherwise the old Timer's thread is leaked and both keep
        // advancing the slides. Store the Timer (not just the task) so it can be fully cancelled, and
        // run it on a daemon thread so a leftover scheduler can never keep the JVM alive.
        autoRunTimer?.cancel()
        autoRunTimer = Timer("infoscreen-autorun", true).apply {
            schedule(10000, 10000) {
                runBlocking {
                    showNext()
                }
            }
        }
        autoRunOn.set(true)
    }

    suspend fun showInMemorySlide(slide: Slide<*>) {
        if (slide is AutoRunHalting && slide.haltAutoRun()) {
            stopSlideSet()
        }
        val newState = InfoScreenState.fromSlide(slide)
        state.emit(newState)
        return app.signals.emit(Signal.slideShown(newState.id))
    }

    suspend fun showStoredSlide(slideId: UUID) = either {
        // Give the manually chosen slide a full slot: restarting the scheduler pushes
        // the next automatic advance a whole period away, so a tick landing right
        // after the click cannot replace the slide almost immediately.
        if (autoRunTimer != null) {
            startAutoRunScheduler()
        }
        showSlide(repository.getSlide(slideId).bind())
    }

    suspend fun showNext() {
        val current = state.value
        val slideSet = current.slideSet ?: return
        val nextSchedule = (current.slide as? ScheduleSlide)?.let { nextScheduleSlide(it) }
        if (nextSchedule != null) {
            state.emit(current.copy(slide = nextSchedule))
            return app.signals.emit(Signal.slideShown(current.id))
        }
        nextSlide(slideSet, current.id).fold(
            { stopSlideSet() },
            {
                showSlide(it)
            }
        )
    }

    // Mid-schedule: the shown day's next page, then the next remaining party day, all on the
    // same row, before control goes back to the rotation (null). `it > shownDay` also skips a
    // day that rolled into the past while it was on screen.
    private suspend fun nextScheduleSlide(shown: ScheduleSlide): ScheduleSlide? {
        val shownDay = shown.date ?: return null
        val days = scheduleDays().getOrNull().orEmpty()
        val pageCount = if (shownDay in days) ScheduleSlide.pages(app, shownDay).getOrNull()?.size ?: 0 else 0
        return if (shown.page + 1 < pageCount) shown.copy(page = shown.page + 1)
        else days.firstOrNull { it > shownDay }?.let { ScheduleSlide(it) }
    }

    suspend fun showNextSlideFromSet(slideSetName: String): AppResult<Unit> =
        if (state.value.slideSet == slideSetName) {
            showNext().right()
        } else {
            nextSlide(slideSetName, currentId = null).map { showSlide(it) }
        }

    // Picks the next slide of a set, throttling image slides to the set's maxImageSlides
    // per rotation pass. Manual paths (showStoredSlide, the presentation stepping routes)
    // bypass this on purpose: an admin's explicit choice always wins.
    private suspend fun nextSlide(slideSet: String, currentId: UUID?): AppResult<SlideRow> = either {
        val slides = repository.getSlideSetSlides(slideSet).bind()
        val maxImageSlides = repository.getSlideSet(slideSet).bind().maxImageSlides
        val cursors = imageCursors.get().bind()
        val cursor = cursors[slideSet] ?: 0
        val result = SlideRotation.next(slides, currentId, maxImageSlides, cursor).bind()
        if (result.cursor != cursor) {
            imageCursors.set(cursors + (slideSet to result.cursor)).bind()
        }
        result.slide
    }

    fun getThemeInfo(): ThemeInfo {
        return try {
            if (app.assets.exists(ThemeInfo.FILE_NAME)) {
                val content = app.assets.getFile(ThemeInfo.FILE_NAME).readText(Charsets.UTF_8)
                Json.decodeFromString<ThemeInfo>(content)
            } else {
                ThemeInfo.default
            }
        } catch (e: Exception) {
            ThemeInfo.default.copy(
                injectBody = "<!-- ERROR: $e -->",
            )
        }
    }

    private suspend fun showSlide(row: SlideRow) {
        val slide = row.getSlide()
        if (slide is AutoRunHalting && slide.haltAutoRun()) {
            stopSlideSet()
        }
        // A stored schedule slide is dateless; resolve the first relevant day here so
        // the emitted state always carries a concrete date for showNext() to step from.
        val resolved =
            if (slide is ScheduleSlide && slide.date == null)
                scheduleDays().getOrNull()?.firstOrNull()?.let { ScheduleSlide(it) } ?: slide
            else slide
        state.emit(InfoScreenState(slideSet = row.slideSet, id = row.id, slide = resolved))
        return app.signals.emit(Signal.slideShown(row.id))
    }
}

// Slide set ids that look like URLs handled by other routes under /admin/screen/.
// Generated slugs must avoid these to keep redirects working.
private val reservedSlideSetIds = setOf("new", "adhoc", "default", "slideset", "slides", "timer", "compos")

private fun String.slugify(): String =
    lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

@Serializable
data class InfoScreenState(
    val slideSet: String?,
    @Serializable(with = UUIDSerializer::class)
    val id: UUID,
    val slide: Slide<*>,
) {
    companion object {
        val fromRow: (SlideRow) -> InfoScreenState = { row ->
            InfoScreenState(
                slideSet = row.slideSet,
                id = row.id,
                slide = row.getSlide(),
            )
        }

        val fromSlide: (Slide<*>) -> InfoScreenState = { slide ->
            InfoScreenState(
                slideSet = null,
                id = UUID.randomUUID(),
                slide = slide,
            )
        }

        val Empty = InfoScreenState("adhoc", UUIDv7.Empty, TextSlide.Empty)
    }
}

interface AutoRunHalting {
    fun haltAutoRun(): Boolean
}

interface NonEditable

/** A kind of slide: the design system's icon for it, and its name, such as "Text slide". */
data class SlideType(
    val icon: String,
    val description: String,
)

@Serializable
data class ThemeInfo(
    val name: String,
    val width: Int,
    val height: Int,
    val injectBody: String? = null,
) {
    companion object {
        const val FILE_NAME = "screen/theme.json"

        val default = ThemeInfo(
            name = "Default theme",
            width = 1920,
            height = 1080,
            injectBody = "<!-- Default theme -->"
        )
    }
}