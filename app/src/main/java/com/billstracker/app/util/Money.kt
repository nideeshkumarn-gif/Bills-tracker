package com.billstracker.app.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object Money {
    private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }
    fun format(v: Double): String = inr.format(v)

    private val rupees: NumberFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
        roundingMode = RoundingMode.HALF_UP
    }
    /** Without paise, for headline figures. */
    fun whole(v: Double): String = rupees.format(v)

    /** A share such as 0.28 as "28%". A small but real share is "<1%" rather than "0%". */
    fun percent(share: Double): String = if (share > 0 && share < 0.01) "<1%" else "${(share * 100).roundToInt()}%"

    /** ₹1.2L / ₹12.5K style for chart labels. */
    fun short(v: Double): String = when {
        v >= 1_00_00_000 -> "₹%.1fCr".format(v / 1_00_00_000)
        v >= 1_00_000 -> "₹%.1fL".format(v / 1_00_000)
        v >= 1_000 -> "₹%.1fK".format(v / 1_000)
        else -> "₹%.0f".format(v)
    }
}

object Dates {
    fun startOfDay(t: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = t; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun startOfWeek(): Long = Calendar.getInstance().apply {
        timeInMillis = startOfDay(); firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        if (timeInMillis > System.currentTimeMillis()) add(Calendar.WEEK_OF_YEAR, -1)
    }.timeInMillis

    /** [monthOffset] 0 = this month, -1 = last month. Returns start (inclusive) and end (exclusive). */
    fun monthRange(monthOffset: Int): Pair<Long, Long> {
        val c = Calendar.getInstance().apply {
            timeInMillis = startOfDay(); set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, monthOffset)
        }
        val start = c.timeInMillis
        c.add(Calendar.MONTH, 1)
        return start to c.timeInMillis
    }

    fun monthLabel(monthOffset: Int): String =
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(monthRange(monthOffset).first))

    /** e.g. "23 Nov". */
    fun dayMonth(t: Long): String = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(t))

    fun dayHeader(t: Long): String {
        val today = startOfDay()
        val day = startOfDay(t)
        return when (day) {
            today -> "Today"
            today - 86_400_000L -> "Yesterday"
            else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(t))
        }
    }

    fun time(t: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t))
    /** [minutes] after midnight as a time of day, like "9:00 PM". */
    fun timeOfDay(minutes: Int): String =
        LocalTime.of(minutes / 60, minutes % 60).format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    fun dateTime(t: Long): String = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(t))
    fun iso(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))
}
