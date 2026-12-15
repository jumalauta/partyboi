package party.jml.partyboi.triggers

import kotlinx.html.*
import party.jml.partyboi.system.toLocalTimeString
import party.jml.partyboi.templates.dsIcon

/**
 * The triggers of an event, a slide or the timer: what each does, whether it is on, and how it went once it ran,
 * under its name as the row's longer text. One that hasn't run yet can be turned off and on: its tick box is saved
 * as soon as it changes, by a form of its own after the table. [back] is the page the form returns to when scripts
 * are off.
 */
fun FlowContent.dsTriggers(triggers: List<TriggerRow>, back: String) {
    table(classes = "lead wrap") {
        thead {
            tr {
                th { scope = ThScope.col; +"Action" }
                th { scope = ThScope.col; +"On" }
                th { scope = ThScope.col; span(classes = "visually-hidden") { +"Save" } }
            }
        }
        tbody {
            triggers.forEach { trigger ->
                tr {
                    th {
                        scope = ThScope.row
                        +trigger.description
                        when (trigger) {
                            is SuccessfulTriggerRow -> { +" "; small { +"Done at ${trigger.executionTime.toLocalTimeString()}" } }
                            is FailedTriggerRow -> {
                                +" "
                                small {
                                    dsIcon("alert-circle")
                                    +"Failed at ${trigger.executionTime.toLocalTimeString()}: ${trigger.error}"
                                }
                            }
                            else -> {}
                        }
                    }
                    td {
                        if (trigger is PendingTriggerRow) {
                            label {
                                input(type = InputType.checkBox, name = "enabled") {
                                    attributes["form"] = "trigger-${trigger.triggerId}"
                                    checked = trigger.enabled
                                }
                                span(classes = "visually-hidden") { +"Run “${trigger.description}”" }
                            }
                        } else {
                            +"–"
                        }
                    }
                    td {
                        if (trigger is PendingTriggerRow) {
                            // Sends the change when scripts are off
                            button(type = ButtonType.submit) {
                                attributes["form"] = "trigger-${trigger.triggerId}"
                                attributes["data-ds-autosave-save"] = ""
                                +"Save"
                            }
                        }
                    }
                }
            }
        }
    }
    triggers.filterIsInstance<PendingTriggerRow>().forEach { trigger ->
        form(action = "/admin/triggers/${trigger.triggerId}/enabled", method = FormMethod.post) {
            id = "trigger-${trigger.triggerId}"
            attributes["data-ds-autosave"] = "send"
            attributes["data-ds-autosave-saved"] = "Trigger saved."
            hiddenInput(name = "back") { value = back }
        }
    }
}
