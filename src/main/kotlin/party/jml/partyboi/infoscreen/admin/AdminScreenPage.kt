package party.jml.partyboi.infoscreen.admin

import java.util.*
import kotlinx.html.*
import party.jml.partyboi.BuildInfo
import party.jml.partyboi.assets.Asset
import party.jml.partyboi.compos.Compo
import party.jml.partyboi.data.nonEmptyString
import party.jml.partyboi.form.*
import party.jml.partyboi.templates.NavItem
import party.jml.partyboi.templates.Navigation
import party.jml.partyboi.infoscreen.*
import party.jml.partyboi.infoscreen.slides.Slide
import party.jml.partyboi.infoscreen.slides.TextSlide
import party.jml.partyboi.signals.SignalType
import party.jml.partyboi.templates.DsPage
import party.jml.partyboi.templates.Renderable
import party.jml.partyboi.templates.dsIcon
import party.jml.partyboi.templates.reorderHandle
import party.jml.partyboi.triggers.TriggerRow
import party.jml.partyboi.triggers.dsTriggers

/**
 * The info screen's admin: its slide sets, the message shown at once (ad hoc), and the compos' slides. Each view
 * shows the screen beside it. The views are the navigation's Info screen group.
 */
object AdminScreenPage {
    fun renderAdHocForm(form: Form<*>) = DsPage("Ad hoc") {
        h1 { +"Ad hoc" }
        div(classes = "split") {
            div {
                p { +"A message shown on the screen at once, in place of the slides." }
                @Suppress("UNCHECKED_CAST")
                dsForm(
                    url = "/admin/screen/adhoc",
                    form = form as Form<TextSlide>,
                    submitLabel = "Show now",
                    errorSummary = "The message can’t be shown yet",
                )
            }
            screenPreview()
        }
    }

    fun renderSlideSet(
        set: SlideSetRow,
        screenState: InfoScreenState,
        isRunning: Boolean,
        slides: List<SlideEditData>,
        onScreen: NavItem? = null,
    ) = DsPage(set.name) {
        val deletable = set.id != SlideSetRow.ADHOC && set.id != SlideSetRow.DEFAULT
        header {
            h1 { attributes["data-user-text"] = ""; +set.name }
            div {
                addSlideMenu(set)
                setMenu(set, deletable)
            }
        }
        div(classes = "split") {
            div {
                slideList(set, screenState, isRunning, slides, onScreen)
                imagesPerRound(set)
            }
            screenPreview()
        }
        slides.filter { !it.readOnly }.forEach { slide ->
            dialog {
                id = "delete-slide-${slide.id}"
                attributes["aria-labelledby"] = "delete-slide-${slide.id}-title"
                h2 { id = "delete-slide-${slide.id}-title"; attributes["data-user-text"] = ""; +"Delete ${slide.getName()}?" }
                deleteSlideQuestion(slide, inDialog = true)
            }
        }
        if (deletable) {
            dialog {
                id = "delete-set"
                attributes["aria-labelledby"] = "delete-set-title"
                h2 { id = "delete-set-title"; attributes["data-user-text"] = ""; +"Delete ${set.name}?" }
                deleteSetQuestion(set, slides.size, inDialog = true)
            }
        }
    }

    private fun FlowContent.addSlideMenu(set: SlideSetRow) {
        button(type = ButtonType.button) {
            attributes["aria-haspopup"] = "menu"
            attributes["aria-controls"] = "add-slide"
            attributes["popovertarget"] = "add-slide"
            dsIcon("plus")
            +"Add slide"
        }
        div {
            id = "add-slide"
            attributes["role"] = "menu"
            attributes["aria-label"] = "Add slide"
            attributes["popover"] = "manual"
            a(href = "/admin/screen/${set.id}/new/textslide") { attributes["role"] = "menuitem"; +"Text slide" }
            a(href = "/admin/screen/${set.id}/new/qrcodeslide") { attributes["role"] = "menuitem"; +"QR code slide" }
            a(href = "/admin/screen/${set.id}/new/wifislide") { attributes["role"] = "menuitem"; +"Wi-Fi slide" }
            a(href = "/admin/screen/${set.id}/new/imageslide") { attributes["role"] = "menuitem"; +"Image slides" }
        }
    }

    private fun FlowContent.setMenu(set: SlideSetRow, deletable: Boolean) {
        button(type = ButtonType.button) {
            attributes["aria-label"] = "More for ${set.name}"
            attributes["aria-haspopup"] = "menu"
            attributes["aria-controls"] = "set-menu"
            attributes["popovertarget"] = "set-menu"
            dsIcon("dots")
        }
        div {
            id = "set-menu"
            attributes["role"] = "menu"
            attributes["aria-label"] = "More for ${set.name}"
            attributes["popover"] = "manual"
            a(href = "/admin/screen/new") { attributes["role"] = "menuitem"; +"New slide set" }
            if (deletable) {
                a(href = "/admin/screen/slideset/${set.id}/delete") {
                    attributes["role"] = "menuitem"
                    attributes["data-ds-dialog"] = "delete-set"
                    +"Delete slide set"
                }
            }
        }
    }

    /**
     * The set's slides in their running order, with what is on the screen now. It refreshes as the screen changes,
     * quietly: during auto run that is every few seconds.
     */
    private fun FlowContent.slideList(
        set: SlideSetRow,
        screenState: InfoScreenState,
        isRunning: Boolean,
        slides: List<SlideEditData>,
        onScreen: NavItem?,
    ) {
        div(classes = "page") {
            id = "slides"
            attributes["data-ds-refresh"] = "/signals/${SignalType.slideShown}"
            autoRun(set, screenState, isRunning, slides, onScreen)
            if (slides.isEmpty()) {
                p { +"No slides yet. Add one with Add slide." }
            } else {
                form(action = "/admin/screen/${set.id}/run-order", method = FormMethod.post) {
                    id = "run-order"
                    attributes["hidden"] = ""
                }
                div {
                    attributes["role"] = "region"
                    attributes["aria-label"] = "Slides"
                    attributes["tabindex"] = "0"
                    table(classes = "lead wrap") {
                        thead {
                            tr {
                                th { scope = ThScope.col; span(classes = "visually-hidden") { +"Order" } }
                                th { scope = ThScope.col; +"Slide" }
                                th { scope = ThScope.col; +"Shown" }
                                th { scope = ThScope.col; +"On info page" }
                                th { scope = ThScope.col; span(classes = "visually-hidden") { +"Actions" } }
                            }
                        }
                        tbody {
                            attributes["data-ds-reorder"] = "run-order"
                            slides.forEachIndexed { index, slide ->
                                slideRow(set, slide, screenState.id == slide.id, index, slides.size)
                            }
                        }
                    }
                }
                slides.filter { !it.readOnly }.forEach { slide ->
                    form(action = "/admin/screen/slides/${slide.id}/state", method = FormMethod.post) {
                        id = "slide-state-${slide.id}"
                        attributes["data-ds-autosave"] = "send"
                        attributes["data-ds-autosave-saved"] = "${slide.getName()} saved."
                    }
                }
                slides.forEach { slide ->
                    form(action = "/admin/screen/${set.id}/${slide.id}/show", method = FormMethod.post) {
                        id = "show-${slide.id}"
                    }
                }
            }
        }
    }

    private fun TBODY.slideRow(set: SlideSetRow, slide: SlideEditData, onScreen: Boolean, index: Int, count: Int) {
        val name = slide.getName()
        val state = "slide-state-${slide.id}"
        tr {
            id = "slide-${slide.id}"
            if (onScreen) attributes["aria-current"] = "true"
            td { reorderHandle("run-order", slide.id, name, index, count) }
            th {
                scope = ThScope.row
                kindIcon(slide.slide.getType())
                +" "
                if (slide.slide is NonEditable) {
                    span { attributes["data-user-text"] = ""; +name }
                } else {
                    a(href = "/admin/screen/${set.id}/${slide.id}") { attributes["data-user-text"] = ""; +name }
                }
                if (onScreen) {
                    +" "
                    small { +"On screen" }
                }
            }
            if (slide.readOnly) {
                td { +"–" }
                td { +"–" }
            } else {
                td {
                    label {
                        input(type = InputType.checkBox, name = "visible") {
                            attributes["form"] = state
                            checked = slide.visible
                        }
                        span(classes = "visually-hidden") { +"Show “$name” in auto run" }
                    }
                }
                td {
                    label {
                        input(type = InputType.checkBox, name = "showOnInfo") {
                            attributes["form"] = state
                            checked = slide.showOnInfoPage
                        }
                        span(classes = "visually-hidden") { +"Show “$name” on the info page" }
                    }
                }
            }
            // Save, for a page without scripts, and the row's menu: one column, so a phone keeps it in view
            td {
                if (!slide.readOnly) {
                    // Sends the tick boxes when scripts are off
                    button(type = ButtonType.submit) {
                        attributes["form"] = state
                        attributes["data-ds-autosave-save"] = ""
                        +"Save"
                    }
                    +" "
                }
                if (!onScreen || !slide.readOnly) {
                    val menu = "slide-menu-${slide.id}"
                    button(type = ButtonType.button) {
                        attributes["aria-label"] = "More for $name"
                        attributes["aria-haspopup"] = "menu"
                        attributes["aria-controls"] = menu
                        attributes["popovertarget"] = menu
                        dsIcon("dots")
                    }
                    div {
                        id = menu
                        attributes["role"] = "menu"
                        attributes["aria-label"] = "More for $name"
                        attributes["popover"] = "manual"
                        if (!onScreen) {
                            button(type = ButtonType.submit) {
                                attributes["role"] = "menuitem"
                                attributes["form"] = "show-${slide.id}"
                                +"Show on screen"
                            }
                        }
                        if (!slide.readOnly) {
                            a(href = "/admin/screen/slides/${slide.id}/delete") {
                                attributes["role"] = "menuitem"
                                attributes["data-ds-dialog"] = "delete-slide-${slide.id}"
                                +"Delete"
                            }
                        }
                    }
                }
            }
        }
    }

    /** The icon of a kind of slide, named by the kind: a kind icon of the design system's. */
    private fun FlowOrPhrasingContent.kindIcon(type: SlideType) {
        svg(classes = "icon kind") {
            attributes["role"] = "img"
            attributes["aria-label"] = type.description
            unsafe { +"""<title>${type.description}</title><use href="${BuildInfo.ds("dist/icons.svg")}#${type.icon}"/>""" }
        }
    }

    /**
     * What the screen does now, said on every set's page with the way to change it. Auto run shows the set's shown
     * slides in turn. While it is off the screen holds one slide, and a slide added to the set never comes up: testers
     * believed their new slide was on the screen, and couldn't tell which set the hall was seeing. A set of slides
     * that wait for the organiser, such as a compo's entries, is stepped through by hand instead.
     */
    private fun FlowContent.autoRun(
        set: SlideSetRow,
        screenState: InfoScreenState,
        isRunning: Boolean,
        slides: List<SlideEditData>,
        onScreen: NavItem?,
    ) {
        val byHand = slides.any { it.slide is AutoRunHalting && it.slide.haltAutoRun() }
        val here = screenState.slideSet == set.id
        val holding = "“${screenState.slide.getName().nonEmptyString() ?: "Untitled slide"}”"
        when {
            byHand -> {
                p { +"These slides stay on the screen until the next one is shown." }
                form(action = "/admin/screen/${set.id}/next", method = FormMethod.post) {
                    div { button(type = ButtonType.submit, classes = "primary") { dsIcon("player-play"); +"Show next slide" } }
                }
            }
            here && isRunning -> {
                p { +"Auto run is on: the shown slides take turns on the screen." }
                form(action = "/admin/screen/${set.id}/stop", method = FormMethod.post) {
                    div { button(type = ButtonType.submit) { +"Pause auto run" } }
                }
            }
            here -> screenNote("warning", "alert-triangle") {
                p { attributes["data-user-text"] = ""; +"Auto run is off, so the screen stays on $holding." }
                startForm(set, "Start auto run")
            }
            slides.isEmpty() -> {}
            else -> screenNote("info", "info-circle") {
                p {
                    attributes["data-user-text"] = ""
                    +when {
                        onScreen == null -> "Nothing is on the screen yet."
                        onScreen.url == Navigation.COMPO_SLIDES -> "The screen shows a compo’s slides, not these."
                        onScreen.url == Navigation.TIMER -> "The screen shows the timer, not these slides."
                        onScreen.url == "/admin/screen/${SlideSetRow.ADHOC}" -> "The screen shows the message $holding, not these slides."
                        isRunning -> "The screen runs ${onScreen.label}, not these slides."
                        else -> "The screen stays on $holding from ${onScreen.label}, and auto run is off."
                    }
                }
                if (onScreen != null) {
                    p { a(href = onScreen.url) { attributes["data-user-text"] = ""; +"Go to ${onScreen.label}" } }
                }
                startForm(set, if (onScreen == null) "Start auto run" else "Run these slides instead")
            }
        }
    }

    private fun FlowContent.screenNote(tone: String, icon: String, content: DIV.() -> Unit) {
        div {
            attributes["data-tone"] = tone
            attributes["role"] = "note"
            dsIcon(icon)
            div { content() }
        }
    }

    private fun FlowContent.startForm(set: SlideSetRow, label: String) {
        form(action = "/admin/screen/${set.id}/start", method = FormMethod.post) {
            div { button(type = ButtonType.submit, classes = "primary") { dsIcon("player-play"); +label } }
        }
    }

    private fun FlowContent.imagesPerRound(set: SlideSetRow) {
        form(action = "/admin/screen/slideset/${set.id}/images", method = FormMethod.post) {
            attributes["data-ds-autosave"] = "send"
            attributes["data-ds-autosave-saved"] = "Images per round saved."
            div {
                label { htmlFor = "max-images"; +"Images per round" }
                small { id = "max-images-hint"; +"How many image slides each round of auto run shows. Leave it empty to show them all." }
                input(type = InputType.text, name = "maxImageSlides") {
                    id = "max-images"
                    attributes["inputmode"] = "numeric"
                    attributes["size"] = "3"
                    attributes["autocomplete"] = "off"
                    attributes["aria-describedby"] = "max-images-hint"
                    value = set.maxImageSlides?.toString() ?: ""
                }
            }
            div { button(type = ButtonType.submit) { attributes["data-ds-autosave-save"] = ""; +"Save" } }
        }
    }

    /** The screen as the hall sees it, scaled to the column. Outside any region that refreshes, so it never reloads. */
    fun FlowContent.screenPreview() {
        aside {
            attributes["aria-labelledby"] = "screen-title"
            h2 { id = "screen-title"; +"On screen" }
            iframe {
                src = "/screen"
                title = "The info screen"
                attributes["width"] = "1920"
                attributes["height"] = "1080"
                attributes["data-ds-scale"] = ""
            }
            p { a(href = "/screen", target = "_blank") { +"Open the screen in a new tab" } }
        }
    }

    fun renderDeleteSlide(slide: SlideEditData) = DsPage("Delete ${slide.getName()}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${slide.getName()}?" }
        deleteSlideQuestion(slide, inDialog = false)
    }

    private fun FlowContent.deleteSlideQuestion(slide: SlideEditData, inDialog: Boolean) {
        p { +"This can’t be undone." }
        form(action = "/admin/screen/slides/${slide.id}/delete", method = FormMethod.post) {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete slide" }
                keep(inDialog, "Keep slide", "/admin/screen/${slide.slideSet}")
            }
        }
    }

    fun renderDeleteSet(set: SlideSetRow, count: Int) = DsPage("Delete ${set.name}?", task = true) {
        h1 { attributes["data-user-text"] = ""; +"Delete ${set.name}?" }
        deleteSetQuestion(set, count, inDialog = false)
    }

    private fun FlowContent.deleteSetQuestion(set: SlideSetRow, count: Int, inDialog: Boolean) {
        p {
            +when (count) {
                0 -> "This can’t be undone."
                1 -> "Its slide is deleted with it. This can’t be undone."
                else -> "Its $count slides are deleted with it. This can’t be undone."
            }
        }
        form(action = "/admin/screen/slideset/${set.id}/delete", method = FormMethod.post) {
            div {
                button(type = ButtonType.submit, classes = "destructive") { +"Delete slide set" }
                keep(inDialog, "Keep slide set", "/admin/screen/${set.id}")
            }
        }
    }

    private fun DIV.keep(inDialog: Boolean, words: String, back: String) {
        if (inDialog) button(type = ButtonType.button) { attributes["data-ds-dialog-close"] = ""; +words }
        else a(href = back, classes = "button") { +words }
    }

    fun renderCompoRunnerPage(compos: List<Compo>) = DsPage("Compo slides") {
        h1 { +"Compo slides" }
        if (compos.isEmpty()) {
            p { +"No compos yet." }
        } else {
            div {
                attributes["role"] = "region"
                attributes["aria-label"] = "Compos"
                attributes["tabindex"] = "0"
                table(classes = "lead") {
                    thead {
                        tr {
                            th { scope = ThScope.col; +"Compo" }
                            th { scope = ThScope.col; span(classes = "visually-hidden") { +"Entries" } }
                            th { scope = ThScope.col; span(classes = "visually-hidden") { +"Results" } }
                        }
                    }
                    tbody {
                        compos.forEach { compo ->
                            tr {
                                th { scope = ThScope.row; attributes["data-user-text"] = ""; +compo.displayName }
                                td { a(href = "/admin/compos/${compo.id}/run") { +"Entry slides" } }
                                td { a(href = "/admin/compos/${compo.id}/run-results") { +"Result slides" } }
                            }
                        }
                    }
                }
            }
        }
    }

    /** "New text slide", "New QR code slide", "New Wi-Fi slide": a word with capitals inside keeps them. */
    private fun newTitle(slide: Slide<*>): String {
        val kind = slide.getType().description
        val keepsCapitals = kind.substringBefore(' ').drop(1).any { it.isUpperCase() }
        return "New " + if (keepsCapitals) kind else kind.replaceFirstChar { it.lowercase() }
    }

    /** The form for a new slide: [form] is an empty slide's, or one the admin sent that was refused. */
    fun renderNewSlideForm(set: SlideSetRow, form: Form<*>): Renderable {
        val slide = form.data as Slide<*>
        return DsPage(newTitle(slide)) {
            breadcrumb(set)
            h1 { +newTitle(slide) }
            @Suppress("UNCHECKED_CAST")
            dsForm(
                url = "/admin/screen/${set.id}/new/${slide.javaClass.simpleName.lowercase()}",
                form = form as Form<TextSlide>,
                submitLabel = "Add slide",
                errorSummary = "The slide can’t be added yet",
            )
        }
    }

    fun renderNewSlideSetForm(form: Form<NewSlideSet>) = DsPage("New slide set", task = true) {
        h1 { +"New slide set" }
        dsForm(
            url = "/admin/screen/new",
            form = form,
            submitLabel = "Add slide set",
            errorSummary = "The slide set can’t be added yet",
        )
    }

    /** Many image slides at once: the images the set doesn't show yet, and a way to upload more. */
    fun renderImageSlidesPicker(set: SlideSetRow, availableImages: List<Asset>, uploadError: String? = null) =
        DsPage("New image slides") {
            breadcrumb(set)
            h1 { +"New image slides" }
            div(classes = "split") {
                div {
                    if (availableImages.isEmpty()) {
                        p { +"Every image is on a slide of this set already. Upload more beside this." }
                    } else {
                        imagePicker(set, availableImages)
                    }
                }
                aside {
                    attributes["aria-labelledby"] = "upload-title"
                    h2 { id = "upload-title"; +"Upload images" }
                    form(
                        action = "/admin/screen/${set.id}/new/imageslide/upload",
                        method = FormMethod.post,
                        encType = FormEncType.multipartFormData,
                    ) {
                        div {
                            label { htmlFor = "files"; +"Images" }
                            uploadError?.let { dsFieldError("files", it) }
                            fileInput(name = "files") {
                                id = "files"
                                multiple = true
                                attributes["accept"] = "image/*"
                                if (uploadError != null) {
                                    attributes["aria-invalid"] = "true"
                                    attributes["aria-describedby"] = "files-error"
                                }
                            }
                        }
                        div { button(type = ButtonType.submit) { +"Upload" } }
                    }
                }
            }
        }

    private fun FlowContent.imagePicker(set: SlideSetRow, availableImages: List<Asset>) {
        // A form of no fields but the table's tick boxes: laid out as a page
        form(action = "/admin/screen/${set.id}/new/imageslide", method = FormMethod.post, classes = "page") {
            p {
                attributes["data-ds-selection-summary"] = "images"
                attributes["data-ds-one"] = "{n} image selected"
                attributes["data-ds-many"] = "{n} images selected"
            }
            div {
                attributes["role"] = "region"
                attributes["aria-label"] = "Images"
                attributes["tabindex"] = "0"
                table(classes = "lead") {
                    attributes["data-ds-table"] = ""
                    attributes["data-ds-key"] = "images"
                    attributes["data-ds-row-click"] = "select"
                    thead {
                        tr {
                            th {
                                label {
                                    input(type = InputType.checkBox) {
                                        attributes["aria-label"] = "Select all images"
                                        attributes["data-ds-select-all"] = ""
                                    }
                                }
                            }
                            th { scope = ThScope.col; span(classes = "visually-hidden") { +"Preview" } }
                            th { scope = ThScope.col; +"Image" }
                        }
                    }
                    tbody {
                        availableImages.forEach { asset ->
                            tr {
                                td {
                                    label {
                                        input(type = InputType.checkBox, name = "assetImage") {
                                            value = asset.fullName
                                            attributes["aria-label"] = "Select ${asset.displayName}"
                                        }
                                    }
                                }
                                td {
                                    a(href = "/assets/${asset.fullName}") {
                                        attributes["data-ds-preview"] = ""
                                        attributes["data-user-text"] = ""
                                        img(src = "/assets/${asset.fullName}", alt = "Preview of ${asset.displayName}") {
                                            attributes["loading"] = "lazy"
                                        }
                                    }
                                }
                                th { scope = ThScope.row; attributes["data-user-text"] = ""; +asset.displayName }
                            }
                        }
                    }
                }
            }
            div {
                button(type = ButtonType.submit, classes = "primary") {
                    attributes["data-ds-needs-selection"] = "images"
                    +"Add slides"
                }
            }
        }
    }

    fun renderSlideForm(
        set: SlideSetRow,
        slide: SlideEditData,
        triggers: List<TriggerRow>,
        assetImages: List<Asset>,
        /** A form the admin sent that was refused, shown as they wrote it with its errors. */
        refused: Form<*>? = null,
    ) = DsPage(slide.getName()) {
        breadcrumb(set)
        h1 { attributes["data-user-text"] = ""; +slide.getName() }
        div(classes = "split") {
            div {
                val form = refused ?: slide.slide.getForm()
                if (slide.readOnly) {
                    p { +"This slide is made from the party’s own data and changes with it, so it can’t be edited here." }
                    dl {
                        form.forEach { data ->
                            if (data.type != InputType.hidden) {
                                dt { +data.label }
                                dd { attributes["data-user-text"] = ""; +data.value.ifBlank { "–" } }
                            }
                        }
                    }
                } else {
                    @Suppress("UNCHECKED_CAST")
                    dsForm(
                        url = "/admin/screen/${set.id}/${slide.id}/${slide.slide.javaClass.simpleName.lowercase()}",
                        form = form as Form<TextSlide>,
                        submitLabel = "Save slide",
                        errorSummary = "The slide can’t be saved yet",
                        options = mapOf("assetImage" to assetImages.map(DropdownOption.fromAsset)),
                    )
                }
            }
            if (triggers.isNotEmpty()) {
                aside {
                    attributes["aria-labelledby"] = "triggers-title"
                    h2 { id = "triggers-title"; +"Triggers" }
                    p { +"Run when the slide is shown." }
                    dsTriggers(triggers, back = "/admin/screen/${set.id}/${slide.id}")
                }
            }
        }
    }

    private fun FlowContent.breadcrumb(set: SlideSetRow) {
        nav {
            attributes["aria-label"] = "Breadcrumb"
            ol { li { a(href = "/admin/screen/${set.id}") { attributes["data-user-text"] = ""; +set.name } } }
        }
    }
}

data class SlideEditData(
    val id: UUID,
    val slideSet: String,
    val visible: Boolean,
    val showOnInfoPage: Boolean,
    val slide: Slide<*>,
    val readOnly: Boolean,
) {
    fun getName(): String =
        slide.getName().nonEmptyString() ?: "Untitled slide"

    companion object {
        val fromRow: (SlideRow) -> SlideEditData = { row ->
            SlideEditData(
                id = row.id,
                slideSet = row.slideSet,
                visible = row.visible,
                showOnInfoPage = row.showOnInfoPage,
                slide = row.getSlide(),
                readOnly = row.readOnly,
            )
        }
    }
}
