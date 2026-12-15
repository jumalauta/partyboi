package party.jml.partyboi.timer

import kotlinx.html.*
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.form.Form
import party.jml.partyboi.form.dsForm
import party.jml.partyboi.infoscreen.admin.AdminScreenPage
import party.jml.partyboi.infoscreen.slides.TimerSlide
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.system.TimeService
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.triggers.OpenCloseSubmitting
import party.jml.partyboi.triggers.TriggerRow
import party.jml.partyboi.triggers.dsTriggers

/**
 * The countdown timer on the info screen: starting one, running it, and what happened when it ended. The column
 * refreshes when the timer changes, here or elsewhere.
 */
object AdminTimerPage {
    fun render(
        state: TimerState,
        triggers: List<TriggerRow>,
        compos: List<Compo>,
        startForm: Form<StartTimer>? = null,
        messageForm: Form<TimerMessage>? = null,
    ) = DsPage("Timer") {
        h1 { +"Timer" }
        div(classes = "split") {
            div(classes = "page") {
                id = "timer"
                attributes["data-ds-refresh"] = "/signals/${SignalType.timer}"
                when (state.phase) {
                    TimerPhase.IDLE -> dsForm(
                        url = "/admin/screen/timer",
                        form = startForm ?: Form(StartTimer::class, StartTimer.Empty, initial = true),
                        submitLabel = "Start timer",
                        errorSummary = "The timer can’t start yet",
                        options = mapOf(
                            "endAction" to StartTimer.ActionOptions,
                            "compoId" to compos,
                        ),
                    )
                    TimerPhase.RUNNING, TimerPhase.PAUSED -> running(state, triggers, messageForm)
                    TimerPhase.FINISHED -> finished(state, triggers, compos)
                }
            }
            with(AdminScreenPage) { screenPreview() }
        }
        if (state.phase == TimerPhase.RUNNING || state.phase == TimerPhase.PAUSED) {
            dialog {
                id = "stop-timer"
                attributes["aria-labelledby"] = "stop-timer-title"
                h2 { id = "stop-timer-title"; +"Stop the timer?" }
                stopQuestion(inDialog = true)
            }
        }
    }

    private fun FlowContent.running(state: TimerState, triggers: List<TriggerRow>, messageForm: Form<TimerMessage>?) {
        val paused = state.phase == TimerPhase.PAUSED
        val now = TimeService.now()
        val remaining = state.remainingMs ?: state.endsAt?.let { (it - now).inWholeMilliseconds } ?: 0
        time(classes = "large") {
            attributes["datetime"] = duration(remaining)
            if (!paused) {
                state.endsAt?.let { attributes["data-ds-countdown"] = it.toString() }
                attributes["data-ds-now"] = now.toString()
                attributes["data-ds-countdown-said"] = "Time is up."
            }
            +TimerSlide.formatRemaining(remaining)
        }
        if (paused) p { +"Paused. The screen shows the time left." }
        form(action = if (paused) "/admin/screen/timer/resume" else "/admin/screen/timer/pause", method = FormMethod.post) {
            div {
                button(type = ButtonType.submit) {
                    +(if (paused) "Resume" else "Pause")
                }
                button(type = ButtonType.submit) {
                    attributes["formaction"] = "/admin/screen/timer/add-time"
                    +"Add a minute"
                }
                a(href = "/admin/screen/timer/stop", classes = "button") {
                    attributes["data-ds-dialog"] = "stop-timer"
                    +"Stop timer"
                }
            }
        }
        dsForm(
            url = "/admin/screen/timer/message",
            form = messageForm ?: Form(TimerMessage::class, TimerMessage(state.message), initial = true),
            submitLabel = "Save message",
            errorSummary = "The message can’t be saved yet",
            idPrefix = "timer-",
            submitButton = { button(type = ButtonType.submit) { +"Save message" } },
        )
        if (triggers.isNotEmpty()) {
            section {
                attributes["aria-labelledby"] = "ends-title"
                h2 { id = "ends-title"; +"When it ends" }
                dsTriggers(triggers, back = "/admin/screen/timer")
            }
        }
    }

    private fun FlowContent.finished(state: TimerState, triggers: List<TriggerRow>, compos: List<Compo>) {
        time(classes = "large") {
            attributes["datetime"] = "PT0S"
            +"0:00"
        }
        p { +"Time is up. The screen shows the timer until the slides come back." }
        if (state.message.isNotBlank()) {
            dl {
                dt { +"Message" }
                dd { attributes["data-user-text"] = ""; +state.message }
            }
        }
        if (triggers.isNotEmpty()) {
            section {
                attributes["aria-labelledby"] = "ended-title"
                h2 { id = "ended-title"; +"When it ended" }
                dsTriggers(triggers, back = "/admin/screen/timer")
            }
        }
        form(action = "/admin/screen/timer/dismiss", method = FormMethod.post) {
            div {
                button(type = ButtonType.submit, classes = "primary") { +"Back to the slides" }
                // A timer that closed submitting usually means the compo runs next
                closedCompos(triggers, compos).forEach { compo ->
                    a(href = "/admin/compos/${compo.id}/run", classes = "button") {
                        attributes["data-user-text"] = ""
                        +"${compo.displayName} entry slides"
                    }
                }
            }
        }
    }

    fun renderStop() = DsPage("Stop the timer?", task = true) {
        h1 { +"Stop the timer?" }
        stopQuestion(inDialog = false)
    }

    private fun FlowContent.stopQuestion(inDialog: Boolean) {
        p { +"Its end actions won’t run, and the slides come back on the screen." }
        form(action = "/admin/screen/timer/stop", method = FormMethod.post) {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Stop timer" }
                if (inDialog) button(type = ButtonType.button) { attributes["data-ds-dialog-close"] = ""; +"Keep running" }
                else a(href = "/admin/screen/timer", classes = "button") { +"Keep running" }
            }
        }
    }

    /** A length as HTML writes a duration, such as PT4M30S. */
    private fun duration(ms: Long): String {
        val total = (ms.coerceAtLeast(0) + 999) / 1000
        val hours = total / 3600
        val minutes = (total % 3600) / 60
        val seconds = total % 60
        return "PT" + (if (hours > 0) "${hours}H" else "") + (if (minutes > 0) "${minutes}M" else "") + "${seconds}S"
    }

    private fun closedCompos(triggers: List<TriggerRow>, compos: List<Compo>): List<Compo> =
        triggers
            .mapNotNull { it.getAction().getOrNull() as? OpenCloseSubmitting }
            .filter { !it.open }
            .mapNotNull { action -> compos.find { it.id == action.compoId } }
}
