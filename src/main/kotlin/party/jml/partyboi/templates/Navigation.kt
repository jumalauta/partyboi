package party.jml.partyboi.templates

import kotlinx.html.*
import party.jml.partyboi.auth.User
import party.jml.partyboi.templates.components.icon

/** A destination. [icon] names the design system's icon for it, which the new layout shows beside the label. */
data class NavItem(
    val url: String,
    val label: String,
    val button: Boolean = false,
    val icon: String = "file",
)

object Navigation {
    val guestItems = listOf(
        NavItem("/login", "Login"),
        NavItem("/register", "Register", button = true),
    )

    val publicItems = listOf(
        NavItem("/", "Info", icon = "home"),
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

    val adminGroups: List<Pair<String, List<NavItem>>> = listOf(
        "Admin" to listOf(
            NavItem("/admin/settings", "Settings", icon = "settings"),
            NavItem("/admin/voting", "Vote keys", icon = "key"),
            NavItem("/admin/users", "Users", icon = "users"),
            NavItem("/admin/compos", "Compos", icon = "trophy"),
            NavItem("/admin/schedule", "Schedule", icon = "calendar"),
            NavItem("/admin/screen", "Info screen", icon = "device-tv"),
            NavItem("/admin/assets", "Assets", icon = "photo"),
            NavItem("/sync", "Synchronization", icon = "arrows-exchange"),
        ),
        "Debug" to listOf(
            NavItem("/admin/tasks", "Tasks", icon = "list-check"),
            NavItem("/admin/errors", "Error log", icon = "bug"),
        ),
    )

    /**
     * The destination the user is in: the one whose address is the path, or else the longest that starts the
     * path, so a compo's own page marks Compos. "/" marks only the front page.
     */
    fun current(path: String, items: List<NavItem>): NavItem? =
        items.firstOrNull { it.url == path }
            ?: items.filter { it.url != "/" && path.startsWith(it.url + "/") }.maxByOrNull { it.url.length }

    val accountItems = listOf(
        NavItem("/profile", "Profile"),
        NavItem("/logout", "Logout")
    )
}

fun UL.renderItems(path: String, items: List<NavItem>, subLinks: List<NavItem>) {
    items.forEach {
        val isExactMatch = it.url == path
        val isPartialMatch = it.url != "/" && path.startsWith(it.url)
        li {
            a(
                href = it.url,
                classes = "secondary"
            ) {
                if (isExactMatch || (isPartialMatch && subLinks.isEmpty())) {
                    attributes["aria-current"] = "page"
                }
                if (it.button) {
                    role = "button"
                }
                +it.label
            }
            if (isPartialMatch && subLinks.isNotEmpty()) {
                ul {
                    renderItems(path, subLinks, emptyList())
                }
            }
        }
    }
}

fun UL.navigationDropdown(path: String, label: String, items: List<NavItem>) {
    li {
        details(classes = "dropdown") {
            summary { +label }
            ul {
                attributes.put("dir", "rtl")
                renderItems(path, items, emptyList())
            }
        }
    }
}

fun SECTION.navigation(user: User?, path: String, subLinks: List<NavItem>) {
    aside(classes = "main-nav") {
        id = "main-nav-drawer"
        attributes["aria-label"] = "Site navigation"

        button(classes = "mobile-nav-close mobile-only flat-button") {
            attributes["aria-label"] = "Close navigation"
            span {
                icon("xmark")
            }
        }

        nav(classes = "page-nav") {
            details {
                attributes["open"] = ""
                summary { +"Navigation" }
                ul {
                    renderItems(path, Navigation.publicItems, subLinks)
                    if (user != null) {
                        renderItems(path, Navigation.userItems(user), subLinks)
                    }
                }
            }
            if (user?.isAdmin == true) {
                Navigation.adminGroups.forEach { (label, items) ->
                    details {
                        attributes["open"] = ""
                        summary { +label }
                        ul { renderItems(path, items, subLinks) }
                    }
                }
            }
        }
    }
}
