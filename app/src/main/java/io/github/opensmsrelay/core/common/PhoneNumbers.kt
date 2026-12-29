package io.github.opensmsrelay.core.common

private val PHONE_NUMBER = Regex("^\\+?[0-9 ()./-]+$")

// Country codes never start with another country code, so the first digits give the length.
private val TWO_DIGIT_COUNTRY_CODES = setOf(
    20, 27, 30, 31, 32, 33, 34, 36, 39, 40, 41, 43, 44, 45, 46, 47, 48, 49, 51, 52, 53, 54, 55,
    56, 57, 58, 60, 61, 62, 63, 64, 65, 66, 81, 82, 84, 86, 90, 91, 92, 93, 94, 95, 98
)

private const val MIN_LENGTH_WITH_TRUNK_ZERO = 7
private const val MIN_LENGTH_WITHOUT_TRUNK_ZERO = 10

/**
 * True if both values are the same phone number, ignoring formatting and whether the number is
 * written locally or internationally: "076 123 4567" is the same as "+94761234567".
 */
fun isSamePhoneNumber(first: String, second: String): Boolean {
    val a = normalizePhoneNumber(first) ?: return false
    val b = normalizePhoneNumber(second) ?: return false
    if (a == b) return true
    return when {
        a.startsWith("+") && !b.startsWith("+") -> isLocalFormOf(local = b, international = a)
        b.startsWith("+") && !a.startsWith("+") -> isLocalFormOf(local = a, international = b)
        else -> false
    }
}

/** Digits with an optional leading "+", or null if the value is not a phone number. */
private fun normalizePhoneNumber(value: String): String? {
    val trimmed = value.trim()
    if (!PHONE_NUMBER.matches(trimmed)) return null
    val digits = trimmed.filter { it in '0'..'9' }
    return when {
        digits.isEmpty() -> null
        trimmed.startsWith("+") -> "+$digits"
        digits.startsWith("00") -> "+${digits.drop(2)}"
        else -> digits
    }
}

private fun isLocalFormOf(local: String, international: String): Boolean {
    val digits = international.drop(1)
    if (local == digits) return true // Country code written without the "+"
    val subscriber = local.removePrefix("0")
    val minLength =
        if (local.startsWith("0")) MIN_LENGTH_WITH_TRUNK_ZERO else MIN_LENGTH_WITHOUT_TRUNK_ZERO
    return subscriber.length >= minLength &&
        digits.drop(countryCodeLength(digits)) == subscriber
}

private fun countryCodeLength(digits: String): Int = when {
    digits.startsWith("1") || digits.startsWith("7") -> 1
    digits.take(2).toIntOrNull() in TWO_DIGIT_COUNTRY_CODES -> 2
    else -> 3
}
