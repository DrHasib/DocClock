package com.docclock.app

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

fun fmt(format: String, vararg args: Any): String = String.format(Locale.US, format, *args)

fun is24h(ctx: Context): Boolean = when (Store.settings.hourFormat) {
    1 -> false
    2 -> true
    else -> DateFormat.is24HourFormat(ctx)
}

fun fmtTime(ctx: Context, h: Int, m: Int): String =
    if (is24h(ctx)) fmt("%02d:%02d", h, m)
    else fmt("%d:%02d %s", if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")

val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
val DAY_LETTERS = listOf("S", "M", "T", "W", "T", "F", "S")

fun daysSummary(mask: Int): String = when (mask) {
    0 -> "Once"
    127 -> "Every day"
    62 -> "Weekdays"
    65 -> "Weekends"
    else -> (0..6).filter { ((mask shr it) and 1) == 1 }.joinToString(", ") { DAY_NAMES[it] }
}

/** Day indexes (0 = Sunday) in the order they should be displayed. */
fun weekOrder(): List<Int> {
    val first = when (Store.settings.weekStart) {
        1 -> 6
        2 -> 0
        3 -> 1
        else -> Calendar.getInstance().firstDayOfWeek - 1
    }
    return (0..6).map { (first + it) % 7 }
}

fun fmtRemaining(ms: Long): String {
    val mins = (maxOf(0L, ms) + 59_999L) / 60_000L
    val d = mins / 1440
    val h = (mins % 1440) / 60
    val m = mins % 60
    val sb = StringBuilder()
    if (d > 0) sb.append("$d d ")
    if (h > 0) sb.append("$h h ")
    if (m > 0 || (d == 0L && h == 0L)) sb.append("$m min")
    return sb.toString().trim()
}

fun fmtCountdown(ms: Long): String {
    val total = (maxOf(0L, ms) + 999L) / 1000L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) fmt("%d:%02d:%02d", h, m, s) else fmt("%02d:%02d", m, s)
}

fun fmtLength(ms: Long): String {
    val t = ms / 1000
    val h = t / 3600
    val m = (t % 3600) / 60
    val s = t % 60
    val parts = ArrayList<String>()
    if (h > 0) parts.add("$h h")
    if (m > 0) parts.add("$m min")
    if (s > 0) parts.add("$s s")
    return if (parts.isEmpty()) "0 s" else parts.joinToString(" ")
}

fun fmtStopwatch(ms: Long): String {
    val v = maxOf(0L, ms)
    val h = v / 3_600_000L
    val m = (v / 60_000L) % 60
    val s = (v / 1000L) % 60
    val cs = (v / 10L) % 100
    return if (h > 0) fmt("%d:%02d:%02d.%02d", h, m, s, cs) else fmt("%02d:%02d.%02d", m, s, cs)
}

fun ringtoneTitle(ctx: Context, uri: String): String {
    if (uri.isBlank()) return "Default"
    return try {
        RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx) ?: "Custom"
    } catch (e: Exception) {
        "Custom"
    }
}

@Suppress("DEPRECATION")
fun Intent.pickedRingtone(): Uri? =
    if (Build.VERSION.SDK_INT >= 33) {
        getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
    } else {
        getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }

@Composable
fun rememberNow(intervalMs: Long): State<Long> =
    produceState(System.currentTimeMillis(), intervalMs) {
        while (true) {
            value = System.currentTimeMillis()
            delay(intervalMs)
        }
    }
