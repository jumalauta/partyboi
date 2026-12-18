package party.jml.partyboi.data

import org.apache.commons.lang3.RandomStringUtils
import java.net.URI
import java.util.Locale.getDefault

fun String.nonEmptyString(): String? = this.ifEmpty { null }

fun String?.nonEmptyStringOrNull(): String? = if (this.isNullOrEmpty()) null else this

fun String.toFilenameToken(removeSpaces: Boolean, maxLength: Int = 32): String? =
    this
        .lowercase()
        .replace(" ", if (removeSpaces) "" else "_")
        .replace('ä', 'a')
        .replace('ö', 'o')
        .replace('å', 'a')
        .replace(Regex("\\W+"), "-")
        .take(maxLength)
        .nonEmptyString()

fun String.toSceneOrgToken(maxLength: Int = 64): String? =
    this
        .lowercase()
        .replace('ä', 'a')
        .replace('ö', 'o')
        .replace('å', 'a')
        .replace(Regex("[^a-z0-9_]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_')
        .take(maxLength)
        .trim('_')
        .nonEmptyString()

fun randomShortId() = randomStringId(3) + "-" + randomStringId(3)

fun randomStringId(length: Int): String = RandomStringUtils.secure().next(length, true, false).uppercase()

fun randomToken(): String = RandomStringUtils.secure().next(64, true, true)

fun String.toLabel(): String {
    val tokens = split(Regex("(?<=[a-z])(?=[A-Z])"))
    tokens.joinToString(" ") { it.lowercase() }
    return replaceFirstChar { if (it.isLowerCase()) it.titlecase(getDefault()) else it.toString() }
}

// The HTML standard's "valid email address", the rule of the browser's own `type="email"` field, so the server
// refuses no address the field takes: one @, no spaces, and a domain of letters, digits and hyphens in dotted parts.
// Any ending is fine (.party, .studio), and so are + and ' before the @. The confirmation mail is the real check.
private val emailAddress = Regex(
    "^[a-zA-Z0-9.!#\$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?" +
        "(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)*$"
)

fun String.isValidEmailAddress(): Boolean = emailAddress.matches(this)

private val emailLocalChar = Regex("[a-zA-Z0-9.!#\$%&'*+/=?^_`{|}~-]")
private val emailDomainChar = Regex("[a-zA-Z0-9.-]")

/**
 * Why this isn't an email address, in words that point at the mistake, or null when it is one. The rule is
 * [isValidEmailAddress]'s: these only explain a refusal.
 */
fun String.emailAddressProblem(): String? {
    if (isValidEmailAddress()) return null
    val at = count { it == '@' }
    val local = substringBefore('@')
    val domain = substringAfter('@')
    val wrongChar = (local.firstOrNull { !emailLocalChar.matches(it.toString()) && !it.isWhitespace() }
        ?: domain.firstOrNull { !emailDomainChar.matches(it.toString()) && !it.isWhitespace() && it != '@' })
    return when {
        any { it.isWhitespace() } -> "An email address can’t have spaces"
        at == 0 -> "An email address needs an @, like name@example.com"
        at > 1 -> "An email address has only one @"
        local.isEmpty() -> "Add the part before the @, like name@example.com"
        domain.isEmpty() -> "Add the part after the @, like name@example.com"
        wrongChar != null -> "An email address can’t have “$wrongChar”"
        else -> "After the @, dots and hyphens go only between letters or digits, like name@mail.example.com"
    }
}

fun String.isValidUri(): Boolean =
    try {
        val uri = URI.create(this)
        uri.scheme != null && uri.host != null
    } catch (_: Exception) {
        false
    }
