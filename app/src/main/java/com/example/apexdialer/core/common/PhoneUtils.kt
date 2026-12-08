package com.example.apexdialer.core.common

import android.telephony.PhoneNumberUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PhoneUtils {
    private val NON_DIALABLE_REGEX = Regex("[^0-9+*#]")

    fun normalizeNumber(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.replace(NON_DIALABLE_REGEX, "")
        return if (hasPlus && !digits.startsWith("+")) "+$digits" else digits
    }

    fun lastDigitsKey(raw: String?, count: Int = 10): String {
        val digits = raw.orEmpty().filter { it.isDigit() }
        return if (digits.length > count) digits.takeLast(count) else digits
    }

    fun formatDisplayNumber(raw: String?): String {
        val clean = normalizeNumber(raw)
        if (clean.isEmpty()) return "Unknown"
        return try {
            PhoneNumberUtils.formatNumber(clean, Locale.getDefault().country) ?: clean
        } catch (_: Throwable) {
            clean
        }
    }

    fun isEmergencyNumber(raw: String?): Boolean {
        val clean = normalizeNumber(raw)
        if (clean.isEmpty()) return false
        val known = setOf("911", "112", "999", "000", "110", "119", "100", "101", "102", "108")
        if (clean in known) return true
        return try {
            @Suppress("DEPRECATION")
            PhoneNumberUtils.isEmergencyNumber(clean)
        } catch (_: Throwable) {
            false
        }
    }

    fun toT9Digits(text: String): String = buildString(text.length) {
        for (ch in text.uppercase(Locale.US)) {
            when (ch) {
                in '0'..'9', '*', '#', '+' -> append(ch)
                'A', 'B', 'C' -> append('2')
                'D', 'E', 'F' -> append('3')
                'G', 'H', 'I' -> append('4')
                'J', 'K', 'L' -> append('5')
                'M', 'N', 'O' -> append('6')
                'P', 'Q', 'R', 'S' -> append('7')
                'T', 'U', 'V' -> append('8')
                'W', 'X', 'Y', 'Z' -> append('9')
            }
        }
    }

    fun matchesT9(name: String, number: String, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val normQuery = normalizeNumber(q)
        val normNum = normalizeNumber(number)
        if (normQuery.isNotEmpty() && normNum.contains(normQuery)) return true
        if (name.contains(q, ignoreCase = true)) return true
        val digitsOnly = q.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return false
        val t9Name = toT9Digits(name)
        if (t9Name.contains(digitsOnly)) return true
        val wordInitials = name.split(' ', '-', '_').filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
        return toT9Digits(wordInitials).contains(digitsOnly)
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "00:00"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatDurationReadable(seconds: Long): String {
        if (seconds <= 0L) return "0s"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return buildString {
            if (hrs > 0) append("${hrs}h ")
            if (mins > 0) append("${mins}m ")
            if (secs > 0 || isEmpty()) append("${secs}s")
        }.trim()
    }

    fun formatTimestamp(epochMs: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - epochMs
        val dayMs = 86_400_000L
        return when {
            diff < dayMs && SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(now)) ==
                SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date(epochMs)) ->
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))
            diff < 7 * dayMs ->
                SimpleDateFormat("EEE, h:mm a", Locale.getDefault()).format(Date(epochMs))
            else ->
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(epochMs))
        }
    }

    fun sanitizeForLogs(message: String): String {
        return message.replace(Regex("\\+?\\d[\\d\\s\\-()]{5,}\\d"), "[REDACTED_NUMBER]")
    }
}

data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String,
    val flag: String
)

object CountryDialCodes {
    val all = listOf(
        CountryDialCode("US", "United States", "+1", "US"),
        CountryDialCode("IN", "India", "+91", "IN"),
        CountryDialCode("GB", "United Kingdom", "+44", "GB"),
        CountryDialCode("CA", "Canada", "+1", "CA"),
        CountryDialCode("AU", "Australia", "+61", "AU"),
        CountryDialCode("DE", "Germany", "+49", "DE"),
        CountryDialCode("FR", "France", "+33", "FR"),
        CountryDialCode("SG", "Singapore", "+65", "SG"),
        CountryDialCode("AE", "United Arab Emirates", "+971", "AE"),
        CountryDialCode("JP", "Japan", "+81", "JP"),
        CountryDialCode("BR", "Brazil", "+55", "BR"),
        CountryDialCode("MX", "Mexico", "+52", "MX")
    )
}
