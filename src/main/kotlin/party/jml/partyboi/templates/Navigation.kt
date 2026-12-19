package party.jml.partyboi.templates

import party.jml.partyboi.auth.User
import party.jml.partyboi.data.UUIDv7
import party.jml.partyboi.infoscreen.InfoScreenState
import party.jml.partyboi.infoscreen.SlideSetRow
import party.jml.partyboi.infoscreen.slides.TimerSlide

/**
 * A destination. [icon] names the design system's icon for it, which the new layout shows beside the label. A path
 * that [also] matches is in this destination too, though its address doesn't start with [url].
 */
data class NavItem(
    val url: String,
    val label: String,
    val icon: String = "file",
    val also: Regex? = null,
    /** A state said after the label, such as "On screen": one that changes, never a normal one. */
    val state: String? = null,
)

object Navigation {
    val publicItems = listOf(
        // The whole schedule is a page of Info's, which leads to it
        NavItem("/", "Info", icon = "home", also = Regex("^/schedule$")),
        NavItem("/compos", "Compos", icon = "trophy"),
        NavItem("/results", "Results", icon = "list-numbers"),
    )

    // Voting is one destination: without voting rights it opens the page that registers a vote key. The bar on a
    // phone has room for a short label only.
    fun userItems(user: User) = listOf(
        NavItem("/entries", "Entries", icon = "files"),
        if (user.votingEnabled) {
            NavItem("/vote", "Voting", icon = "checkbox")
        } else {
            NavItem("/vote/register", "Voting", icon = "checkbox")
        },
    )

    /**
     * The admin's groups. The info screen's views are a group of their own, one click apart while the screen runs
     * (the owner's decision of 2026-12-15): each slide set, then the compo slides and the timer.
     */
    fun adminGroups(screenViews: List<NavItem>): List<Pair<String, List<NavItem>>> = listOf(
        "Admin" to listOf(
            NavItem("/admin/settings", "Settings", icon = "settings"),
            NavItem("/admin/voting", "Voting rights", icon = "key"),
            NavItem("/admin/users", "Users", icon = "users"),
            NavItem("/admin/compos", "Compos", icon = "trophy"),
            NavItem("/admin/schedule", "Schedule", icon = "calendar"),
            NavItem("/admin/assets", "Assets", icon = "photo"),
            NavItem("/sync", "Synchronization", icon = "arrows-exchange"),
        ),
        "Info screen" to screenViews,
        "Debug" to listOf(
            NavItem("/admin/tasks", "Tasks", icon = "list-check"),
            NavItem("/admin/errors", "Error log", icon = "bug"),
        ),
    )

    /**
     * The info screen's views: the default set first, the others by name, the set shown at once (ad hoc), then
     * the compos' slides and the timer. Running a compo's slides is a page of the compo's, but a view of the screen.
     * The view whose address is [onScreen] says "On screen": testers couldn't tell which set the hall was seeing.
     */
    fun screenViews(slideSets: List<SlideSetRow>, onScreen: String? = null): List<NavItem> {
        val (adhoc, sets) = slideSets.partition { it.id == SlideSetRow.ADHOC }
        val ordered = sets.sortedWith(compareBy({ it.id != SlideSetRow.DEFAULT }, { it.name.lowercase() })) + adhoc
        val views = ordered.map { NavItem("/admin/screen/${it.id}", it.name, icon = if (it.id == SlideSetRow.ADHOC) "speakerphone" else "playlist") } +
            NavItem(COMPO_SLIDES, "Compo slides", icon = "trophy", also = Regex("^/admin/compos/[^/]+/run(-results)?$")) +
            NavItem(TIMER, "Timer", icon = "hourglass")
        return views.map { if (it.url == onScreen) it.copy(state = "On screen") else it }
    }

    const val COMPO_SLIDES = "/admin/screen/compos"
    const val TIMER = "/admin/screen/timer"

    /**
     * The address of the view the screen shows now: a slide set's, the ad hoc message's, or for a slide that is in
     * no set, the timer's or the compos' slides'. Null while the screen has shown nothing yet.
     */
    fun onScreen(state: InfoScreenState): String? = when {
        state.id == UUIDv7.Empty -> null
        state.slideSet != null -> "/admin/screen/${state.slideSet}"
        state.slide is TimerSlide -> TIMER
        else -> COMPO_SLIDES
    }

    /**
     * The destination the user is in: the one whose address is the path, or one that claims the path, or else the
     * longest that starts the path, so a compo's own page marks Compos. "/" marks only the front page.
     */
    fun current(path: String, items: List<NavItem>): NavItem? =
        items.firstOrNull { it.url == path }
            ?: items.firstOrNull { it.also?.matches(path) == true }
            ?: items.filter { it.url != "/" && path.startsWith(it.url + "/") }.maxByOrNull { it.url.length }
}
