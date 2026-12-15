package party.jml.partyboi.compos

/**
 * Where a compo is in the party: taking entries, voting and showing its results come one after another, and only
 * one at a time. A compo with results entered by hand has no entries or voting.
 */
enum class CompoPhase(val value: String, val label: String) {
    CLOSED("closed", "Not open"),
    ENTRIES("entries", "Taking entries"),
    VOTING("voting", "Voting"),
    RESULTS("results", "Results out");

    companion object {
        fun of(compo: Compo): CompoPhase = when {
            compo.publicResults -> RESULTS
            compo.allowVote -> VOTING
            compo.allowSubmit -> ENTRIES
            else -> CLOSED
        }

        fun fromValue(value: String?): CompoPhase? = entries.find { it.value == value }

        fun choicesFor(compo: Compo): List<CompoPhase> =
            if (compo.manualResults) listOf(CLOSED, RESULTS) else entries
    }
}
