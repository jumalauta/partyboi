package party.jml.partyboi.form

import io.ktor.util.logging.*
import kotlinx.datetime.LocalDate
import kotlinx.html.*
import party.jml.partyboi.data.UserError
import party.jml.partyboi.data.randomShortId
import party.jml.partyboi.system.displayDate
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.validation.Validateable

/*
 * Forms on the design system (its components/README.md, "Form and Field" and "Error message and Error summary"),
 * for the pages that have moved to DsPage. The Pico versions in FormComponents.kt stay until the last page moves.
 *
 * A field is a div whose label names its control with for. Inside it: the label, the hint (small), the error
 * (strong) and the control. The server validates every submit, and the errors show at once: in a summary at the
 * top of the form and at each field, in the same words.
 */

/** Whether the form has anything to report: an error at a field, or one that belongs to no field. */
val Form<*>.hasErrors: Boolean
    get() = errors.isNotEmpty() || error != null

/**
 * A whole form from its data class. [errorSummary] is the summary's heading, saying what didn't happen, such as
 * "The account wasn’t created". [autocomplete] gives a field's autocomplete value by its name: personal data
 * takes its real value, and every other field "off". [unavailable] gives the fields that can't be used now, by
 * name, with the reason: such a field is disabled, and the reason is its hint.
 */
fun <T : Validateable<T>> FlowContent.dsForm(
    url: String,
    form: Form<T>,
    submitLabel: String,
    errorSummary: String,
    options: Map<String, List<DropdownOptionSupport>> = emptyMap(),
    autocomplete: Map<String, String> = emptyMap(),
    dayOptions: Map<String, List<LocalDate>> = emptyMap(),
    unavailable: Map<String, String> = emptyMap(),
    formId: String? = null,
    submitButton: (DIV.() -> Unit)? = null,
    actions: (DIV.() -> Unit)? = null,
    idPrefix: String = "",
    more: (FORM.() -> Unit)? = null,
) {
    form(action = url, method = FormMethod.post, encType = FormEncType.multipartFormData) {
        formId?.let { id = it }
        attributes["novalidate"] = ""
        dsErrorSummary(form, errorSummary, idPrefix)
        form.forEach { data ->
            val days = dayOptions[data.key]
            if (days != null) dsDayTime(data, days, "$idPrefix${data.key}")
            else dsField(data, options[data.key], autocomplete[data.key] ?: "off", idPrefix, unavailable[data.key])
        }
        // Fields the form lays out itself, such as a group of choices, after the ones it describes
        more?.invoke(this)
        div {
            submitButton?.invoke(this) ?: button(type = ButtonType.submit, classes = "primary") { +submitLabel }
            actions?.invoke(this)
        }
    }
}

/**
 * The summary of a refused form: the first thing in it. A field's error links to the field. An error that belongs
 * to no field, such as a wrong name or password, is a line with no link. One the user can't act on is said
 * plainly, with an id for the error log.
 */
fun FlowContent.dsErrorSummary(form: Form<*>, heading: String, idPrefix: String = "") {
    if (!form.hasErrors) return
    div {
        attributes["data-ds-error-summary"] = ""
        attributes["tabindex"] = "-1"
        attributes["aria-labelledby"] = "errors-title"
        h2 {
            id = "errors-title"
            dsIcon("alert-circle")
            +heading
        }
        ul {
            form.error?.let { error ->
                li {
                    if (error is UserError) {
                        +error.message
                    } else {
                        val id = randomShortId()
                        KtorSimpleLogger("dsErrorSummary").error(
                            "Error $id: ${error.javaClass.simpleName} ${error.message}", error.throwable
                        )
                        +"Something went wrong on the server. Its error log has it as $id."
                    }
                }
            }
            val described = mutableSetOf<String>()
            form.forEach { data ->
                described += data.key
                data.error?.let { message -> li { a(href = "#$idPrefix${data.key}") { +message } } }
            }
            // The fields a form lays out itself, by their names
            form.errors.filter { it.target != null && it.target !in described }.distinctBy { it.target }.forEach { error ->
                li { a(href = "#$idPrefix${error.target}") { +error.message } }
            }
        }
    }
}

/** A list of this many choices or fewer is a radio group, never a select (the design system's P10.6). */
const val RADIO_GROUP_LIMIT = 8

/** A list longer than this is a select the user can type to filter: the design system's Combobox. */
const val COMBOBOX_FROM = 20

/** How many characters wide a text box or a list is, in the design system's field.css. */
const val TEXT_BOX_CHARS = 30

/**
 * One field, in the control its data asks for. A field that is [unavailable] is disabled, and that reason takes the
 * place of its hint.
 */
fun FlowContent.dsField(
    fieldData: Form.FieldData,
    options: List<DropdownOptionSupport>?,
    autocomplete: String = "off",
    idPrefix: String = "",
    unavailable: String? = null,
) {
    val data = if (unavailable != null) fieldData.copy(description = unavailable) else fieldData
    // A second form on a page gives its fields a prefix, so every id on the page is its own.
    val key = "$idPrefix${data.key}"
    when {
        data.type == InputType.hidden -> hiddenInput(name = data.key) { value = data.value }
        options != null && options.size <= RADIO_GROUP_LIMIT ->
            dsRadioGroup(data, options.map { it.toDropdownOption() }, key, allDisabled = unavailable != null)
        data.type == InputType.checkBox -> label {
            input(type = InputType.checkBox, name = data.key) {
                id = key
                checked = data.value.isNotEmpty()
                if (unavailable != null) disabled = true
                data.error?.let {
                    attributes["aria-invalid"] = "true"
                    attributes["aria-describedby"] = "$key-error"
                }
            }
            // A choice that needs a word more says it inside its words (the design system's Checkbox)
            span {
                +data.label
                unavailable?.let { small { +it } }
            }
        }
        else -> div {
            label { htmlFor = key; +data.label }
            val describedBy = listOfNotNull(
                data.description?.let { "$key-hint" },
                data.error?.let { "$key-error" },
            ).joinToString(" ")
            data.description?.let { small { id = "$key-hint"; +it } }
            data.error?.let { dsFieldError(key, it) }
            fun CommonAttributeGroupFacade.common() {
                id = key
                if (describedBy.isNotEmpty()) attributes["aria-describedby"] = describedBy
                if (data.error != null) attributes["aria-invalid"] = "true"
                if (unavailable != null) attributes["disabled"] = "disabled"
            }
            when {
                options != null -> select {
                    name = data.key
                    common()
                    if (options.size > COMBOBOX_FROM) attributes["data-ds-combobox"] = ""
                    val all = options.map { it.toDropdownOption() }
                    // Options longer than a text box make a list that fills its row, so the chosen one shows whole
                    if (all.any { it.label.length > TEXT_BOX_CHARS }) classes = setOf("full")
                    all.forEach { opt ->
                        option {
                            value = opt.value
                            selected = opt.value == data.value
                            opt.dataFields?.forEach { (key, v) -> if (v != null) attributes["data-$key"] = v }
                            +opt.label
                        }
                    }
                }
                data.type == InputType.file -> fileInput(name = data.key) { common() }
                data.presentation == FieldPresentation.large || data.presentation == FieldPresentation.monospace ->
                    textArea {
                        name = data.key
                        common()
                        attributes["autocomplete"] = autocomplete
                        if (data.presentation == FieldPresentation.monospace) attributes["spellcheck"] = "false"
                        +data.value
                    }
                else -> input(name = data.key) {
                    common()
                    // A number is a text box with the numeric keypad (the design system's "Numbers")
                    if (data.type == InputType.number) {
                        type = InputType.text
                        attributes["inputmode"] = "numeric"
                        // Width is an instruction: a number takes a short box.
                        attributes["size"] = "5"
                    } else if (data.type == InputType.dateTime) {
                        // A moment with no list of days: the browser's own box for a date and a time
                        type = InputType.dateTimeLocal
                    } else {
                        type = if (data.presentation == FieldPresentation.secret) InputType.password else data.type
                        // A web address is long: its box fills the row, so the answer shows whole
                        if (data.type == InputType.url) classes = classes + "full"
                    }
                    value = data.value
                    attributes["autocomplete"] = autocomplete
                    data.suggestedValue?.let { attributes["data-suggested-value"] = it }
                }
            }
        }
    }
}

/**
 * A moment on one of a few days, such as when an event starts: one question, in a fieldset whose legend is the
 * question. The day is a select of the party's days, the time the browser's own time box beside it (the design
 * system's "Dates and times"). Both share the field's name, and the server joins them. The select carries the
 * field's id, so the error summary's link lands on the question. An empty value, such as an unset end time,
 * selects the suggested day.
 */
private fun FlowContent.dsDayTime(data: Form.FieldData, days: List<LocalDate>, key: String) {
    val selectedDay = data.value.substringBefore('T').ifEmpty { data.suggestedValue?.substringBefore('T') ?: "" }
    val describedBy = listOfNotNull(data.description?.let { "$key-hint" }, data.error?.let { "$key-error" }).joinToString(" ")
    fun CommonAttributeGroupFacade.common() {
        if (describedBy.isNotEmpty()) attributes["aria-describedby"] = describedBy
        if (data.error != null) attributes["aria-invalid"] = "true"
    }
    fieldSet(classes = "row") {
        legend { +data.label }
        data.description?.let { small { id = "$key-hint"; +it } }
        data.error?.let { dsFieldError(key, it) }
        div {
            label { htmlFor = key; +"Day" }
            select {
                id = key
                name = data.key
                common()
                days.forEach { day ->
                    option {
                        value = day.toString()
                        selected = day.toString() == selectedDay
                        +day.displayDate()
                    }
                }
            }
        }
        div {
            label { htmlFor = "$key-time"; +"Time" }
            input(type = InputType.time, name = data.key) {
                id = "$key-time"
                common()
                value = if (data.value.contains('T')) data.value.substringAfter('T').take(5) else ""
            }
        }
    }
}

/**
 * A short single choice: a fieldset whose legend is the question, the hint and error under it, and a radio button
 * for each choice. Short labels sit on a line as chips. The first radio button carries the field's id, so the
 * error summary's link lands on the group.
 */
private fun FlowContent.dsRadioGroup(data: Form.FieldData, options: List<DropdownOption>, key: String, allDisabled: Boolean = false) {
    // A choice that needs a word more takes a line of its own, never a chip
    val chips = options.all { it.label.length <= 12 && it.description == null }
    fieldSet(classes = if (chips) "row" else null) {
        val describedBy = listOfNotNull(
            data.description?.let { "$key-hint" },
            data.error?.let { "$key-error" },
        ).joinToString(" ")
        if (describedBy.isNotEmpty()) attributes["aria-describedby"] = describedBy
        legend { +data.label }
        data.description?.let { small { id = "$key-hint"; +it } }
        data.error?.let { dsFieldError(key, it) }
        options.forEachIndexed { i, opt ->
            label {
                radioInput(name = data.key) {
                    if (i == 0) id = key
                    value = opt.value
                    checked = opt.value == data.value
                    if (allDisabled || opt.disabled) disabled = true
                    if (data.error != null) attributes["aria-invalid"] = "true"
                }
                span {
                    +opt.label
                    // A space, so the words read apart where the line between them isn't seen
                    opt.description?.let { +" "; small { +it } }
                }
            }
        }
    }
}

/** A field's error: an icon and the words, which a screen reader hears as an error. */
fun FlowContent.dsFieldError(key: String, message: String) {
    strong {
        id = "$key-error"
        dsIcon("alert-circle")
        span {
            span(classes = "visually-hidden") { +"Error: " }
            +message
        }
    }
}
