package io.github.opensmsrelay.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Long.toReadableDateTime(): String {
    val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return format.format(Date(this))
}

fun String.truncate(maxLength: Int, suffix: String = "…"): String =
    if (length > maxLength) take(maxLength) + suffix else this

private val EMAIL_PATTERN = Regex(
    pattern = "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,63}$",
    option = RegexOption.IGNORE_CASE
)

fun String.isValidEmail(): Boolean =
    length <= 254 && EMAIL_PATTERN.matches(this)

fun String.isValidSmtpPort(): Boolean =
    toIntOrNull()?.let { it in 1..65535 } ?: false

fun String.parseEmailList(): List<String> =
    split(",").map { it.trim() }.filter { it.isNotEmpty() }

fun String.parsePhoneList(): List<String> =
    split(",").map { it.trim() }.filter { it.isNotEmpty() }

fun String.csvEscape(): String = "\"${replace("\"", "\"\"")}\""
