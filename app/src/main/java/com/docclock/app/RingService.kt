package com.docclock.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.mutableStateListOf
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

data class RingItem(
    val key: String,
    val type: String,
    val id: Int,
    val big: String,
    val small: String,
    val canSnooze: Boolean
)

object RingState {
    val items = mutableStateListOf<RingItem>()
    val snoozeCounts = HashMap<Int, Int>()
}

object Notif {
    const val CHANNEL = "ring"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Alarms and timers", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown while an alarm or timer is ringing"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
    }
}

class RingService : Service() {

    companion object {
        const val ACTION_RING = "com.docclock.app.RING"
        const val ACTION_DISMISS = "com.docclock.app.DISMISS"
        const val ACTION_SNOOZE = "com.docclock.app.SNOOZE"
        const val ACTION_DISMISS_ALL = "com.docclock.app.DISMISS_ALL"
        private const val NOTIF_ID = 4242

        fun ring(ctx: Context, type: String, id: Int) {
            try {
                ContextCompat.startForegroundService(
                    ctx,
                    Intent(ctx, RingService::class.java).setAction(ACTION_RING)
                        .putExtra("type", type).putExtra("id", id)
                )
            } catch (e: Exception) {
                // ignore
            }
        }

        fun dismiss(ctx: Context, key: String) {
            ctx.startService(Intent(ctx, RingService::class.java).setAction(ACTION_DISMISS).putExtra("key", key))
        }

        fun snooze(ctx: Context, key: String) {
            ctx.startService(Intent(ctx, RingService::class.java).setAction(ACTION_SNOOZE).putExtra("key", key))
        }

        fun dismissAll(ctx: Context) {
            ctx.startService(Intent(ctx, RingService::class.java).setAction(ACTION_DISMISS_ALL))
        }
    }

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isFg = false
    private var volume = 1f

    private val ramp = object : Runnable {
        override fun run() {
            volume = minOf(1f, volume + 0.04f)
            player?.setVolume(volume, volume)
            if (volume < 1f) handler.postDelayed(this, 1000)
        }
    }

    private val silence = Runnable {
        RingState.items.toList().forEach { dismissKey(it.key) }
        refresh()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        Notif.ensureChannel(this)
        if (!isFg) startFg()
        when (intent?.action) {
            ACTION_RING -> {
                acquireWake()
                addItem(intent.getStringExtra("type") ?: "", intent.getIntExtra("id", -1))
            }
            ACTION_DISMISS -> dismissKey(intent.getStringExtra("key") ?: "")
            ACTION_SNOOZE -> snoozeKey(intent.getStringExtra("key") ?: "")
            ACTION_DISMISS_ALL -> RingState.items.toList().forEach { dismissKey(it.key) }
        }
        refresh()
        return START_NOT_STICKY
    }

    private fun startFg() {
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, n)
        }
        isFg = true
    }

    private fun acquireWake() {
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "docclock:ring")
                .apply { acquire(40 * 60 * 1000L) }
        }
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun addItem(type: String, id: Int) {
        val key = "$type:$id"
        if (RingState.items.any { it.key == key }) return
        val s = Store.settings
        if (type == "alarm") {
            val a = Store.alarm(id) ?: return
            val count = RingState.snoozeCounts[id] ?: 0
            val canSnooze = s.maxSnooze == 0 || count < s.maxSnooze
            RingState.items.add(
                RingItem(key, "alarm", id, fmtTime(this, a.hour, a.minute), a.label.ifBlank { "Alarm" }, canSnooze)
            )
        } else if (type == "timer") {
            val t = Store.timer(id) ?: return
            RingState.items.add(
                RingItem(key, "timer", id, t.note.ifBlank { "Time's up" }, "Timer · " + fmtLength(t.totalMs), false)
            )
        } else return
        handler.removeCallbacks(silence)
        handler.postDelayed(silence, s.silenceMin * 60_000L)
    }

    private fun dismissKey(key: String) {
        val parts = key.split(":")
        if (parts.size != 2) return
        val id = parts[1].toIntOrNull() ?: return
        if (parts[0] == "timer") {
            Store.resetTimer(id)
        } else {
            RingState.snoozeCounts.remove(id)
        }
        RingState.items.removeAll { it.key == key }
    }

    private fun snoozeKey(key: String) {
        val item = RingState.items.firstOrNull { it.key == key } ?: return
        if (item.type != "alarm") {
            dismissKey(key)
            return
        }
        RingState.snoozeCounts[item.id] = (RingState.snoozeCounts[item.id] ?: 0) + 1
        Scheduler.scheduleSnooze(this, item.id, System.currentTimeMillis() + Store.settings.snoozeMin * 60_000L)
        RingState.items.removeAll { it.key == key }
    }

    private fun refresh() {
        if (RingState.items.isEmpty()) {
            stopSound()
            handler.removeCallbacks(silence)
            releaseWake()
            stopForeground(STOP_FOREGROUND_REMOVE)
            isFg = false
            stopSelf()
        } else {
            startSound()
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
        }
    }

    // ---------------- sound & vibration ----------------

    private fun startSound() {
        if (player != null) return
        val first = RingState.items.firstOrNull() ?: return
        val s = Store.settings
        val custom = if (first.type == "alarm") {
            (Store.alarm(first.id)?.ringtone ?: "").ifBlank { s.alarmRingtone }
        } else {
            s.timerRingtone
        }
        val mp = createPlayer(custom) ?: createPlayer("")
        player = mp
        if (mp != null) {
            volume = if (s.gradual) 0.1f else 1f
            mp.setVolume(volume, volume)
            if (s.gradual) handler.postDelayed(ramp, 1000)
        }
        val wantsVibration = RingState.items.any {
            if (it.type == "alarm") (Store.alarm(it.id)?.vibrate ?: true) else s.timerVibrate
        }
        if (wantsVibration) startVibration()
    }

    private fun createPlayer(uriStr: String): MediaPlayer? {
        val mp = MediaPlayer()
        return try {
            val uri: Uri = if (uriStr.isNotBlank()) {
                Uri.parse(uriStr)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.isLooping = true
            mp.prepare()
            mp.start()
            mp
        } catch (e: Exception) {
            try { mp.release() } catch (e2: Exception) { }
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator = v
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 600), 0), attrs)
    }

    private fun stopSound() {
        handler.removeCallbacks(ramp)
        try {
            player?.stop()
        } catch (e: Exception) { }
        try {
            player?.release()
        } catch (e: Exception) { }
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    // ---------------- notification ----------------

    private fun actionPi(action: String, key: String?, code: Int): PendingIntent {
        val i = Intent(this, RingService::class.java).setAction(action)
        if (key != null) i.putExtra("key", key)
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun buildNotification(): Notification {
        val items = RingState.items
        val title: String
        val text: String
        when {
            items.isEmpty() -> {
                title = "Doc Clock"
                text = ""
            }
            items.size == 1 -> {
                title = items[0].big
                text = items[0].small
            }
            else -> {
                title = "${items.size} alerts"
                text = items.joinToString(", ") { it.big }
            }
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = NotificationCompat.Builder(this, Notif.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (items.size == 1 && items[0].type == "alarm" && items[0].canSnooze) {
            b.addAction(0, "Snooze", actionPi(ACTION_SNOOZE, items[0].key, 11))
        }
        if (items.isNotEmpty()) {
            b.addAction(0, "Dismiss", actionPi(ACTION_DISMISS_ALL, null, 12))
        }
        return b.build()
    }

    override fun onDestroy() {
        stopSound()
        handler.removeCallbacksAndMessages(null)
        releaseWake()
        super.onDestroy()
    }
}
