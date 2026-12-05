package com.dawrak.app.utils

import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Africa/Cairo timezone and Egyptian locale formatting utilities.
 */
object CairoTimeUtils {

    val CAIRO_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun nowMillis(): Long = System.currentTimeMillis()

    fun dateKeyFromMillis(epochMillis: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = CAIRO_TIME_ZONE
        }
        return formatter.format(Date(epochMillis))
    }

    fun upcomingDateKeys(daysCount: Int = 7, fromMillis: Long = nowMillis()): List<String> {
        val cal = Calendar.getInstance(CAIRO_TIME_ZONE).apply {
            timeInMillis = fromMillis
        }
        return List(daysCount) { offset ->
            val clone = cal.clone() as Calendar
            clone.add(Calendar.DAY_OF_YEAR, offset)
            dateKeyFromMillis(clone.timeInMillis)
        }
    }

    fun dateAndTimeToMillis(dateKey: String, hour: Int, minute: Int): Long {
        val parts = dateKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance(CAIRO_TIME_ZONE).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun dayOfWeekFromDateKey(dateKey: String): Int {
        val millis = dateAndTimeToMillis(dateKey, 12, 0)
        val cal = Calendar.getInstance(CAIRO_TIME_ZONE).apply { timeInMillis = millis }
        return cal.get(Calendar.DAY_OF_WEEK) // 1 = Sun .. 7 = Sat
    }

    fun formatTime(epochMillis: Long, isArabic: Boolean): String {
        if (epochMillis <= 0L) return "--:--"
        val locale = if (isArabic) Locale("ar", "EG") else Locale.US
        val formatter = SimpleDateFormat("h:mm a", locale).apply {
            timeZone = CAIRO_TIME_ZONE
        }
        return formatter.format(Date(epochMillis))
    }

    fun formatDateLabel(dateKey: String, isArabic: Boolean): String {
        val millis = dateAndTimeToMillis(dateKey, 12, 0)
        val locale = if (isArabic) Locale("ar", "EG") else Locale.US
        val formatter = SimpleDateFormat("EEE, d MMM", locale).apply {
            timeZone = CAIRO_TIME_ZONE
        }
        return formatter.format(Date(millis))
    }

    fun formatDateTime(epochMillis: Long, isArabic: Boolean): String {
        if (epochMillis <= 0L) return "--"
        val locale = if (isArabic) Locale("ar", "EG") else Locale.US
        val formatter = SimpleDateFormat("d MMM, h:mm a", locale).apply {
            timeZone = CAIRO_TIME_ZONE
        }
        return formatter.format(Date(epochMillis))
    }

    fun formatWorkingHours(openHour: Int, openMinute: Int, closeHour: Int, closeMinute: Int, isArabic: Boolean): String {
        val today = dateKeyFromMillis(nowMillis())
        val openStr = formatTime(dateAndTimeToMillis(today, openHour, openMinute), isArabic)
        val closeStr = formatTime(dateAndTimeToMillis(today, closeHour, closeMinute), isArabic)
        return "$openStr - $closeStr"
    }

    fun formatTicketNumber(sequence: Long, prefix: Char = 'A'): String {
        val safeSeq = sequence.coerceAtLeast(1L)
        return "$prefix-${safeSeq.toString().padStart(3, '0')}"
    }

    /**
     * Generates a non-sequential 6-character uppercase salon code (e.g. K7M4P9).
     */
    fun generateUniqueSalonCode(prefixLetters: String = ""): String {
        val cleanPrefix = prefixLetters.uppercase().filter { it in 'A'..'Z' }.take(2)
        val sb = StringBuilder(cleanPrefix)
        while (sb.length < 6) {
            sb.append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }

    fun generateStaffInviteCode(): String {
        val sb = StringBuilder("INV-")
        repeat(5) {
            sb.append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
        }
        return sb.toString()
    }
}
