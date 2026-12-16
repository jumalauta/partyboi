package party.jml.partyboi.voting.admin

import party.jml.partyboi.voting.VoteKey
import party.jml.partyboi.voting.VoteKeyType

/** A kind of vote key, as the admin pages group them. */
val VoteKeyType.adminGroup: String
    get() = when (this) {
        VoteKeyType.TICKET -> "From a ticket"
        VoteKeyType.USER -> "Given at registration"
        VoteKeyType.IP -> "Given to a network address"
        VoteKeyType.EMAIL -> "By email address"
        VoteKeyType.MANUAL -> "Given by an admin"
        VoteKeyType.OTHER -> "Added to the database by hand"
    }

/** Where one vote key came from, for an admin. */
fun VoteKey.forAdmin(): String = when (keyType) {
    VoteKeyType.TICKET -> "From the ticket ${id ?: ""}".trim()
    VoteKeyType.USER -> "Given at registration"
    VoteKeyType.IP -> "Given to the network address ${id ?: ""}".trim()
    VoteKeyType.EMAIL -> "By the email address ${id ?: ""}".trim()
    VoteKeyType.MANUAL -> "Given by an admin"
    VoteKeyType.OTHER -> "Added to the database by hand"
}
