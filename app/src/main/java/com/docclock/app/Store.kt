package com.docclock.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

object Store {
    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context
    private var ready = false

    val alarms = mutableStateListOf<AlarmItem>()
    val timers = mutableStateListOf<TimerItem>()
    val stopwatches = mutableStateListOf<StopwatchItem>()

    var settings by mutableStateOf(AppSettings())
        private set

    fun init(context: Context) {
        if (ready) return
        app = context.applicationContext
        prefs = app.getSharedPreferences("docclock", Context.MODE_PRIVATE)
        alarms.addAll(readList("alarms") { it.toAlarm() })
        timers.addAll(readList("timers") { it.toTimer() })
        stopwatches.addAll(readList("stopwatches") { it.toStopwatch() })
        settings = try {
            prefs.getString("settings", null)?.let { JSONObject(it).toSettings() } ?: AppSettings()
        } catch (e: Exception) {
            AppSettings()
        }
        ready = true
    }

    private fun <T> readList(key: String, f: (JSONObject) -> T): List<T> {
        val s = prefs.getString(key, null) ?: return emptyList()
        return try {
            val a = JSONArray(s)
            (0 until a.length()).map { f(a.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun nextId(): Int {
        val n = prefs.getInt("nextId", 1)
        prefs.edit().putInt("nextId", n + 1).apply()
        return n
    }

    // ---------------- settings ----------------
    fun updateSettings(f: (AppSettings) -> AppSettings) {
        settings = f(settings)
        prefs.edit().putString("settings", settings.toJson().toString()).apply()
    }

    // ---------------- alarms ----------------
    private fun persistAlarms() {
        val a = JSONArray()
        alarms.forEach { a.put(it.toJson()) }
        prefs.edit().putString("alarms", a.toString()).apply()
    }

    fun alarm(id: Int): AlarmItem? = alarms.firstOrNull { it.id == id }

    fun saveAlarm(a: AlarmItem) {
        val i = alarms.indexOfFirst { it.id == a.id }
        if (i >= 0) alarms[i] = a else alarms.add(a)
        persistAlarms()
        if (a.enabled) Scheduler.scheduleAlarm(app, a) else Scheduler.cancelAlarm(app, a.id)
    }

    fun removeAlarm(id: Int) {
        Scheduler.cancelAlarm(app, id)
        Scheduler.cancelSnooze(app, id)
        alarms.removeAll { it.id == id }
        persistAlarms()
    }

    // ---------------- timers ----------------
    private fun persistTimers() {
        val a = JSONArray()
        timers.forEach { a.put(it.toJson()) }
        prefs.edit().putString("timers", a.toString()).apply()
    }

    private fun putTimer(t: TimerItem) {
        val i = timers.indexOfFirst { it.id == t.id }
        if (i >= 0) timers[i] = t else timers.add(t)
        persistTimers()
    }

    fun timer(id: Int): TimerItem? = timers.firstOrNull { it.id == id }

    fun addTimer(totalMs: Long, note: String) {
        val t = TimerItem(nextId(), totalMs, note)
        putTimer(t)
        startTimer(t.id)
    }

    fun startTimer(id: Int) {
        val t = timer(id) ?: return
        val rem = if (t.remainingMs <= 0L) t.totalMs else t.remainingMs
        val n = t.copy(state = TIMER_RUNNING, endAt = System.currentTimeMillis() + rem, remainingMs = rem)
        putTimer(n)
        Scheduler.scheduleTimer(app, n)
    }

    fun pauseTimer(id: Int) {
        val t = timer(id) ?: return
        if (t.state != TIMER_RUNNING) return
        Scheduler.cancelTimer(app, id)
        putTimer(t.copy(state = TIMER_PAUSED, remainingMs = maxOf(0L, t.endAt - System.currentTimeMillis()), endAt = 0L))
    }

    fun resetTimer(id: Int) {
        val t = timer(id) ?: return
        Scheduler.cancelTimer(app, id)
        putTimer(t.copy(state = TIMER_IDLE, endAt = 0L, remainingMs = t.totalMs))
    }

    fun removeTimer(id: Int) {
        Scheduler.cancelTimer(app, id)
        timers.removeAll { it.id == id }
        persistTimers()
    }

    fun setTimerNote(id: Int, note: String) {
        val t = timer(id) ?: return
        putTimer(t.copy(note = note))
    }

    fun markTimerRinging(id: Int) {
        val t = timer(id) ?: return
        putTimer(t.copy(state = TIMER_RINGING, endAt = 0L, remainingMs = 0L))
    }

    // ---------------- stopwatches ----------------
    private fun persistStopwatches() {
        val a = JSONArray()
        stopwatches.forEach { a.put(it.toJson()) }
        prefs.edit().putString("stopwatches", a.toString()).apply()
    }

    private fun putSw(s: StopwatchItem) {
        val i = stopwatches.indexOfFirst { it.id == s.id }
        if (i >= 0) stopwatches[i] = s else stopwatches.add(s)
        persistStopwatches()
    }

    fun stopwatch(id: Int): StopwatchItem? = stopwatches.firstOrNull { it.id == id }

    fun addStopwatch(note: String) {
        putSw(StopwatchItem(nextId(), note, true, System.currentTimeMillis(), 0L))
    }

    fun toggleStopwatch(id: Int) {
        val s = stopwatch(id) ?: return
        val now = System.currentTimeMillis()
        putSw(
            if (s.running) s.copy(running = false, accumulated = s.accumulated + (now - s.startedAt), startedAt = 0L)
            else s.copy(running = true, startedAt = now)
        )
    }

    fun resetStopwatch(id: Int) {
        val s = stopwatch(id) ?: return
        putSw(s.copy(running = false, startedAt = 0L, accumulated = 0L))
    }

    fun removeStopwatch(id: Int) {
        stopwatches.removeAll { it.id == id }
        persistStopwatches()
    }

    fun setStopwatchNote(id: Int, note: String) {
        val s = stopwatch(id) ?: return
        putSw(s.copy(note = note))
    }
}
