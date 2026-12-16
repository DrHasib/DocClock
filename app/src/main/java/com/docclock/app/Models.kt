package com.docclock.app

import org.json.JSONObject

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val days: Int = 0, // bit0 = Sunday ... bit6 = Saturday, 0 = once
    val enabled: Boolean = true,
    val vibrate: Boolean = true,
    val ringtone: String = ""
)

const val TIMER_IDLE = 0
const val TIMER_RUNNING = 1
const val TIMER_PAUSED = 2
const val TIMER_RINGING = 3

data class TimerItem(
    val id: Int,
    val totalMs: Long,
    val note: String = "",
    val state: Int = 0,
    val endAt: Long = 0L,
    val remainingMs: Long = totalMs
)

data class StopwatchItem(
    val id: Int,
    val note: String = "",
    val running: Boolean = false,
    val startedAt: Long = 0L,
    val accumulated: Long = 0L
)

data class AppSettings(
    val theme: Int = 0,          // 0 system, 1 light, 2 dark
    val hourFormat: Int = 0,     // 0 system, 1 12h, 2 24h
    val weekStart: Int = 0,      // 0 system, 1 Sat, 2 Sun, 3 Mon
    val snoozeMin: Int = 10,
    val maxSnooze: Int = 3,      // 0 = unlimited
    val silenceMin: Int = 5,
    val gradual: Boolean = false,
    val alarmRingtone: String = "",
    val volumeAction: Int = 0,   // 0 snooze, 1 dismiss, 2 nothing
    val timerRingtone: String = "",
    val timerVibrate: Boolean = true
)

fun AlarmItem.toJson(): JSONObject = JSONObject()
    .put("id", id).put("hour", hour).put("minute", minute).put("label", label)
    .put("days", days).put("enabled", enabled).put("vibrate", vibrate).put("ringtone", ringtone)

fun JSONObject.toAlarm() = AlarmItem(
    getInt("id"), getInt("hour"), getInt("minute"), optString("label", ""),
    optInt("days", 0), optBoolean("enabled", true), optBoolean("vibrate", true), optString("ringtone", "")
)

fun TimerItem.toJson(): JSONObject = JSONObject()
    .put("id", id).put("totalMs", totalMs).put("note", note)
    .put("state", state).put("endAt", endAt).put("remainingMs", remainingMs)

fun JSONObject.toTimer() = TimerItem(
    getInt("id"), getLong("totalMs"), optString("note", ""),
    optInt("state", 0), optLong("endAt", 0L), optLong("remainingMs", 0L)
)

fun StopwatchItem.toJson(): JSONObject = JSONObject()
    .put("id", id).put("note", note).put("running", running)
    .put("startedAt", startedAt).put("accumulated", accumulated)

fun JSONObject.toStopwatch() = StopwatchItem(
    getInt("id"), optString("note", ""), optBoolean("running", false),
    optLong("startedAt", 0L), optLong("accumulated", 0L)
)

fun AppSettings.toJson(): JSONObject = JSONObject()
    .put("theme", theme).put("hourFormat", hourFormat).put("weekStart", weekStart)
    .put("snoozeMin", snoozeMin).put("maxSnooze", maxSnooze).put("silenceMin", silenceMin)
    .put("gradual", gradual).put("alarmRingtone", alarmRingtone).put("volumeAction", volumeAction)
    .put("timerRingtone", timerRingtone).put("timerVibrate", timerVibrate)

fun JSONObject.toSettings(): AppSettings {
    val d = AppSettings()
    return AppSettings(
        theme = optInt("theme", d.theme),
        hourFormat = optInt("hourFormat", d.hourFormat),
        weekStart = optInt("weekStart", d.weekStart),
        snoozeMin = optInt("snoozeMin", d.snoozeMin),
        maxSnooze = optInt("maxSnooze", d.maxSnooze),
        silenceMin = optInt("silenceMin", d.silenceMin),
        gradual = optBoolean("gradual", d.gradual),
        alarmRingtone = optString("alarmRingtone", d.alarmRingtone),
        volumeAction = optInt("volumeAction", d.volumeAction),
        timerRingtone = optString("timerRingtone", d.timerRingtone),
        timerVibrate = optBoolean("timerVibrate", d.timerVibrate)
    )
}
