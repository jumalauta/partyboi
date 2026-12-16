package party.jml.partyboi.voting

import party.jml.partyboi.auth.User
import party.jml.partyboi.settings.AutomaticVoteKeys

/** The rules that decide who can vote, as the pages that explain them need them. */
data class VotingRules(
    val automatic: AutomaticVoteKeys,
    val verifiedEmailsOnly: Boolean,
    val tickets: Boolean,
    val emailServiceConfigured: Boolean,
)

/**
 * How a user who can't vote yet gets the right, under the party's rules, in their own terms. [toProfile] is true
 * when the next step is on their profile.
 */
data class HowToVote(val text: String, val toProfile: Boolean = false) {
    companion object {
        fun of(user: User, rules: VotingRules): HowToVote {
            val ticket = "You can also enter the vote key from a ticket."
            val byEmail = byEmail(user, rules)
            return when {
                byEmail != null && rules.tickets -> byEmail.copy(text = "${byEmail.text} $ticket")
                byEmail != null -> byEmail
                rules.tickets -> HowToVote("Enter the vote key from your ticket. If you have no ticket, ask the organizers.")
                else -> HowToVote("The organizers give voting rights. Ask them at the party.")
            }
        }

        /** What the user can do themselves under a rule that works by email, or null under any other rule. */
        private fun byEmail(user: User, rules: VotingRules): HowToVote? {
            if (!rules.automatic.needsEmail || !rules.emailServiceConfigured) return null
            val email = user.email?.takeIf { it.isNotBlank() }
            return when (rules.automatic) {
                AutomaticVoteKeys.PER_VERIFIED_EMAIL -> when {
                    email == null -> HowToVote(
                        "Add your email address to your profile and confirm it with the link we send you.",
                        toProfile = true,
                    )
                    !user.emailVerified -> HowToVote("Confirm your email address with the link we sent to $email.")
                    else -> null
                }

                AutomaticVoteKeys.PER_EMAIL -> {
                    val open = "Voting is open to the email addresses registered for the party"
                    when {
                        email == null -> HowToVote(
                            "$open. Add yours to your profile" +
                                    (if (rules.verifiedEmailsOnly) " and confirm it with the link we send you." else "."),
                            toProfile = true,
                        )
                        rules.verifiedEmailsOnly && !user.emailVerified ->
                            HowToVote("$open. Confirm yours with the link we sent to $email.")
                        else -> HowToVote(
                            "$open, and $email isn’t one of them. Use the one you registered with, or ask the organizers.",
                            toProfile = true,
                        )
                    }
                }

                else -> null
            }
        }
    }
}
