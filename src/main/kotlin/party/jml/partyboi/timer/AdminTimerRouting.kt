package party.jml.partyboi.timer

import arrow.core.Option
import arrow.core.raise.either
import io.ktor.server.application.*
import io.ktor.server.routing.*
import party.jml.partyboi.AppServices
import party.jml.partyboi.auth.adminRouting
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.data.ValidationError
import party.jml.partyboi.data.processForm
import party.jml.partyboi.form.DropdownOption
import party.jml.partyboi.form.Field
import party.jml.partyboi.infoscreen.SlideSpace
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.Large
import party.jml.partyboi.signals.Signal
import party.jml.partyboi.system.AppResult
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Redirection
import party.jml.partyboi.templates.respondEither
import party.jml.partyboi.templates.respondToForm
import party.jml.partyboi.triggers.Action
import party.jml.partyboi.triggers.CloseVotingForAllCompos
import party.jml.partyboi.triggers.OpenCloseSubmitting
import party.jml.partyboi.validation.Min
import party.jml.partyboi.validation.Validateable
import java.util.*

fun Application.configureAdminTimerRouting(app: AppServices) {
    suspend fun renderTimerPage(
        startForm: Form<StartTimer>? = null,
        messageForm: Form<TimerMessage>? = null,
    ): AppResult<DsPage> = either {
        val state = app.countdown.currentState()
        val triggers =
            if (state.phase == TimerPhase.IDLE) emptyList()
            else app.triggers.getTriggersForSignal(Signal.timerEnded(state.timerId)).bind()
        AdminTimerPage.render(
            state = state,
            triggers = triggers,
            compos = app.compos.getAllCompos().bind(),
            startForm = startForm,
            messageForm = messageForm,
        )
    }

    adminRouting {
        get("/admin/screen/timer") {
            call.respondEither { renderTimerPage().bind() }
        }

        post("/admin/screen/timer") {
            call.processForm<StartTimer>(
                {
                    app.countdown.start(it.minutes, it.message, it.toActions())
                        .map { Redirection("/admin/screen/timer") }
                        .bind()
                },
                { form -> renderTimerPage(startForm = form).bind() },
            )
        }

        post("/admin/screen/timer/message") {
            call.processForm<TimerMessage>(
                {
                    app.countdown.updateMessage(it.message)
                        .map { Redirection("/admin/screen/timer") }
                        .bind()
                },
                { form -> renderTimerPage(messageForm = form).bind() },
            )
        }

        // The running timer's commands: forms that return to the timer
        post("/admin/screen/timer/pause") {
            call.respondToForm(app, app.countdown.pause().map { "Timer paused" }, "/admin/screen/timer", refused = "Not paused")
        }
        post("/admin/screen/timer/resume") {
            call.respondToForm(app, app.countdown.resume().map { "Timer running again" }, "/admin/screen/timer", refused = "Not resumed")
        }
        post("/admin/screen/timer/add-time") {
            call.respondToForm(app, app.countdown.addTime(1).map { "A minute added" }, "/admin/screen/timer", refused = "Not added")
        }
        // Stopping without the script: the dialog's question as a page of its own
        get("/admin/screen/timer/stop") {
            call.respondEither { AdminTimerPage.renderStop() }
        }
        post("/admin/screen/timer/stop") {
            call.respondToForm(app, app.countdown.stop().map { "Timer stopped" }, "/admin/screen/timer", refused = "Not stopped")
        }
        post("/admin/screen/timer/dismiss") {
            call.respondToForm(app, app.countdown.dismiss().map { "The slides are back on the screen" }, "/admin/screen/timer", refused = "Not changed")
        }
    }
}

data class StartTimer(
    @Field("Minutes")
    @Min(1)
    val minutes: Int,
    @Field("Message", description = "Shown on the screen with the time left. Up to ${SlideSpace.TIMER_LINES} lines, about ${SlideSpace.FULL_WIDTH} characters each.")
    @Large
    val message: String,
    @Field("When it ends")
    val endAction: String,
    @Field("Compo to close", description = "Only when the timer closes submitting.")
    val compoId: UUID,
) : Validateable<StartTimer> {
    override fun validationErrors(): List<Option<ValidationError.Message>> = listOf(
        cond(
            "endAction",
            endAction,
            EndAction.entries.none { it.name == endAction },
            "Choose what happens when it ends",
        ),
        cond(
            "compoId",
            compoId.toString(),
            endAction == EndAction.CLOSE_SUBMITTING.name && compoId == UUIDv7.Empty,
            "Choose the compo to close",
        ),
        problem("message", message, messageProblem(message)),
    )

    fun toActions(): List<Action> = when (EndAction.valueOf(endAction)) {
        EndAction.NONE -> emptyList()
        EndAction.CLOSE_SUBMITTING -> listOf(OpenCloseSubmitting(compoId, false))
        EndAction.CLOSE_VOTING_ALL -> listOf(CloseVotingForAllCompos)
    }

    enum class EndAction { NONE, CLOSE_SUBMITTING, CLOSE_VOTING_ALL }

    companion object {
        val Empty = StartTimer(15, "", EndAction.NONE.name, UUIDv7.Empty)

        val ActionOptions = listOf(
            DropdownOption(EndAction.NONE.name, "Nothing happens"),
            DropdownOption(EndAction.CLOSE_SUBMITTING.name, "Submitting closes for a compo"),
            DropdownOption(EndAction.CLOSE_VOTING_ALL.name, "Voting closes for every compo"),
        )
    }
}

data class TimerMessage(
    @Field("Message", description = "Shown on the screen with the time left. Up to ${SlideSpace.TIMER_LINES} lines, about ${SlideSpace.FULL_WIDTH} characters each.")
    @Large
    val message: String,
) : Validateable<TimerMessage> {
    override fun validationErrors(): List<Option<ValidationError.Message>> =
        listOf(problem("message", message, messageProblem(message)))
}

private fun messageProblem(message: String): String? =
    SlideSpace.textProblem("Message", message, SlideSpace.TIMER_LINES)
