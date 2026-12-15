package party.jml.partyboi.templates

import arrow.core.raise.either
import io.ktor.http.*
import kotlinx.html.*
import party.jml.partyboi.data.NotFound
import party.jml.partyboi.data.Notice
import party.jml.partyboi.system.AppResult
import java.util.*

/*
 * The design system's Reorder: a handle on each item that opens a menu of moves, drags, and takes Alt with the
 * arrow keys. The items' hidden inputs belong to the order's form, which the route reads with [reorder].
 */

/**
 * The handle of item [itemId] in the order's form [form]: its hidden input, the button that drags and opens the
 * menu, and the menu, whose moves are the form's submit buttons when scripts are off. [index] and [count] say which
 * moves are unavailable at the ends.
 */
fun FlowContent.reorderHandle(form: String, itemId: UUID, name: String, index: Int, count: Int) {
    hiddenInput(name = "order") {
        attributes["form"] = form
        value = itemId.toString()
    }
    button(type = ButtonType.button) {
        id = "handle-$itemId"
        attributes["aria-label"] = "Move $name"
        attributes["aria-haspopup"] = "menu"
        attributes["aria-controls"] = "move-$itemId"
        attributes["popovertarget"] = "move-$itemId"
        attributes["data-ds-reorder-handle"] = ""
        dsIcon("grip-vertical")
    }
    div {
        id = "move-$itemId"
        attributes["role"] = "menu"
        attributes["aria-label"] = "Move $name"
        attributes["popover"] = "manual"
        listOf("up" to "Move up", "down" to "Move down", "first" to "Move to the top", "last" to "Move to the bottom")
            .forEach { (move, words) ->
                button(type = ButtonType.submit) {
                    attributes["form"] = form
                    attributes["role"] = "menuitem"
                    attributes["name"] = move
                    attributes["value"] = itemId.toString()
                    val atEnd = if (move == "up" || move == "first") index == 0 else index == count - 1
                    if (atEnd) attributes["aria-disabled"] = "true"
                    +words
                }
            }
    }
}

private val MOVES = listOf("up", "down", "first", "last")

private fun uuidOrNull(text: String?): UUID? = text?.let { runCatching { UUID.fromString(it) }.getOrNull() }

/** The item a reorder form's move names, such as up=<id>, sent by its menu with scripts off. */
fun reorderedId(params: Parameters): UUID? = MOVES.firstNotNullOfOrNull { uuidOrNull(params[it]) }

/**
 * The order a reorder form asks for: the items' ids as the form lists them, then the move it names, if any, with
 * the words that say where the item went. The form lists every item once. An item added or removed meanwhile
 * means the user moved an old list, so nothing is changed.
 */
fun reorder(params: Parameters, current: List<UUID>): AppResult<Pair<List<UUID>, Pair<UUID, String>?>> = either {
    val order = params.getAll("order").orEmpty().map { uuidOrNull(it) ?: raise(NotFound()) }.toMutableList()
    if (order.any { it !in current }) raise(NotFound())
    if (order.size != current.size || order.toSet() != current.toSet()) raise(Notice("Someone changed the list meanwhile"))
    val move = MOVES.firstNotNullOfOrNull { name -> params[name]?.let { name to (uuidOrNull(it) ?: raise(NotFound())) } }
    val moved = move?.let { (name, id) ->
        val at = order.indexOf(id).takeIf { it >= 0 } ?: raise(NotFound())
        val to = when (name) {
            "up" -> at - 1
            "down" -> at + 1
            "first" -> 0
            else -> order.lastIndex
        }.coerceIn(0, order.lastIndex)
        order.removeAt(at)
        order.add(to, id)
        id to when (name) {
            "up" -> "up"
            "down" -> "down"
            "first" -> "to the top"
            else -> "to the bottom"
        }
    }
    order to moved
}
