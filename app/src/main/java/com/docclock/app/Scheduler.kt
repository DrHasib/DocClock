package com.docclock.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object Scheduler {
    const val EXTRA_TYPE = "type"
    const val EXTRA_ID = "id"
    const val EXTRA_SNOOZE = "snooze"
    private const val ACTION_FIRE = "com.docclock.app.FIRE"

    private fun firePi(ctx: Context, code: Int, type: String, id: Int, snooze: Boolean): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_TYPE, type)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_SNOOZE, snooze)
        return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun showPi(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun set(ctx: Context, whenMs: Long, op: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(whenMs, showPi(ctx)), op)
    }

    private fun cancel(ctx: Context, op: PendingIntent) {
        ctx.getSystemService(AlarmManager::class.java).cancel(op)
    }

    fun scheduleAlarm(ctx: Context, a: AlarmItem) =
        set(ctx, nextTrigger(a), firePi(ctx, a.id, "alarm", a.id, false))

    fun cancelAlarm(ctx: Context, id: Int) =
        cancel(ctx, firePi(ctx, id, "alarm", id, false))

    fun scheduleSnooze(ctx: Context, id: Int, whenMs: Long) =
        set(ctx, whenMs, firePi(ctx, 100000 + id, "alarm", id, true))

    fun cancelSnooze(ctx: Context, id: Int) =
        cancel(ctx, firePi(ctx, 100000 + id, "alarm", id, true))

    fun scheduleTimer(ctx: Context, t: TimerItem) =
        set(ctx, t.endAt, firePi(ctx, 200000 + t.id, "timer", t.id, false))

    fun cancelTimer(ctx: Context, id: Int) =
        cancel(ctx, firePi(ctx, 200000 + id, "timer", id, false))

    fun nextTrigger(a: AlarmItem, from: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = from
            set(Calendar.HOUR_OF_DAY, a.hour)
            set(Calendar.MINUTE, a.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (i in 0..7) {
            val dow = c.get(Calendar.DAY_OF_WEEK) - 1
            val dayOk = a.days == 0 || (((a.days shr dow) and 1) == 1)
            if (dayOk && c.timeInMillis > from) return c.timeInMillis
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis
    }

    fun rescheduleAll(ctx: Context) {
        Store.init(ctx)
        val now = System.currentTimeMillis()
        Store.alarms.toList().filter { it.enabled }.forEach { scheduleAlarm(ctx, it) }
        Store.timers.toList().forEach { t ->
            if (t.state == TIMER_RUNNING) {
                if (t.endAt > now) scheduleTimer(ctx, t) else Store.resetTimer(t.id)
            }
        }
    }
}
