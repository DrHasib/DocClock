package com.docclock.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val type = intent.getStringExtra(Scheduler.EXTRA_TYPE) ?: return
        val id = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        val snooze = intent.getBooleanExtra(Scheduler.EXTRA_SNOOZE, false)
        if (type == "alarm") {
            val a = Store.alarm(id) ?: return
            if (!snooze) {
                if (!a.enabled) return
                if (a.days == 0) {
                    Store.saveAlarm(a.copy(enabled = false))
                } else {
                    Scheduler.scheduleAlarm(context, a)
                }
            }
            RingService.ring(context, "alarm", id)
        } else {
            val t = Store.timer(id) ?: return
            if (t.state != TIMER_RUNNING) return
            Store.markTimerRinging(id)
            RingService.ring(context, "timer", id)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        Scheduler.rescheduleAll(context)
    }
}
