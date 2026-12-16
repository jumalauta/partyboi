package party.jml.partyboi.form

import party.jml.partyboi.assets.Asset
import kotlin.enums.enumEntries

/** Something a field's choices can be made of: an option's value and the words that name it. */
interface DropdownOptionSupport {
    fun toDropdownOption(): DropdownOption
}

data class DropdownOption(
    val value: String,
    val label: String,
    val dataFields: Map<String, String?>? = null,
    /** A word more on the choice, in a radio group: what it changes, or why it can't be chosen. */
    val description: String? = null,
    /** The choice can't be chosen now. Its [description] says why. */
    val disabled: Boolean = false,
) : DropdownOptionSupport {
    override fun toDropdownOption(): DropdownOption = this

    companion object {
        val fromString: (String) -> DropdownOption = { DropdownOption(it, it) }
        val fromAsset: (Asset) -> DropdownOption = { DropdownOption(it.fullName, it.displayName) }
        inline fun <reified T : Enum<T>> fromEnum(toLabel: (T) -> String) =
            enumEntries<T>().map { DropdownOption(it.name, toLabel(it)) }
    }
}
