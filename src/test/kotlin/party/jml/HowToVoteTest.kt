package party.jml

import party.jml.partyboi.auth.User
import party.jml.partyboi.settings.AutomaticVoteKeys
import party.jml.partyboi.voting.HowToVote
import party.jml.partyboi.voting.VotingRules
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class HowToVoteTest {
    private fun user(email: String? = null, verified: Boolean = false) =
        User(UUID.randomUUID(), "john", "", isAdmin = false, votingEnabled = false, email = email, emailVerified = verified)

    private fun rules(rule: AutomaticVoteKeys, tickets: Boolean = false, verifiedOnly: Boolean = true, email: Boolean = true) =
        VotingRules(automatic = rule, verifiedEmailsOnly = verifiedOnly, tickets = tickets, emailServiceConfigured = email)

    private val organizers = HowToVote("The organizers give voting rights. Ask them at the party.")
    private val ticket = HowToVote("Enter the vote key from your ticket. If you have no ticket, ask the organizers.")

    @Test
    fun `rules a user can do nothing about send them to the organizers`() {
        listOf(AutomaticVoteKeys.DISABLED, AutomaticVoteKeys.PER_USER, AutomaticVoteKeys.PER_IP_ADDRESS).forEach {
            assertEquals(organizers, HowToVote.of(user(), rules(it)))
            assertEquals(ticket, HowToVote.of(user(), rules(it, tickets = true)))
        }
    }

    @Test
    fun `confirmed-email rule`() {
        val rule = rules(AutomaticVoteKeys.PER_VERIFIED_EMAIL)
        assertEquals(
            HowToVote("Add your email address to your profile and confirm it with the link we send you.", toProfile = true),
            HowToVote.of(user(), rule),
        )
        assertEquals(
            HowToVote("Confirm your email address with the link we sent to john@doe.com."),
            HowToVote.of(user("john@doe.com"), rule),
        )
        assertEquals(
            HowToVote("Confirm your email address with the link we sent to john@doe.com. You can also enter the vote key from a ticket."),
            HowToVote.of(user("john@doe.com"), rules(AutomaticVoteKeys.PER_VERIFIED_EMAIL, tickets = true)),
        )
    }

    @Test
    fun `email list rule`() {
        val open = "Voting is open to the email addresses registered for the party"
        assertEquals(
            HowToVote("$open. Add yours to your profile and confirm it with the link we send you.", toProfile = true),
            HowToVote.of(user(), rules(AutomaticVoteKeys.PER_EMAIL)),
        )
        assertEquals(
            HowToVote("$open. Add yours to your profile.", toProfile = true),
            HowToVote.of(user(), rules(AutomaticVoteKeys.PER_EMAIL, verifiedOnly = false)),
        )
        assertEquals(
            HowToVote("$open. Confirm yours with the link we sent to john@doe.com."),
            HowToVote.of(user("john@doe.com"), rules(AutomaticVoteKeys.PER_EMAIL)),
        )
        assertEquals(
            HowToVote("$open, and john@doe.com isn’t one of them. Use the one you registered with, or ask the organizers.", toProfile = true),
            HowToVote.of(user("john@doe.com", verified = true), rules(AutomaticVoteKeys.PER_EMAIL)),
        )
    }

    @Test
    fun `an email rule without an email service is the organizers' to give`() {
        assertEquals(organizers, HowToVote.of(user("john@doe.com"), rules(AutomaticVoteKeys.PER_VERIFIED_EMAIL, email = false)))
    }
}
