@file:OptIn(ExperimentalMaterial3Api::class)

package com.docclock.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun openIntent(ctx: Context, i: Intent) {
    try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(ctx, "Could not open this screen on your phone", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s = Store.settings

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .verticalScroll(rememberScrollState())
        ) {
            SectionTitle("Appearance")
            PickerRow("Theme", listOf("Follow system", "Light", "Dark"), s.theme) { v ->
                Store.updateSettings { it.copy(theme = v) }
            }
            PickerRow("Time format", listOf("Follow system", "12-hour", "24-hour"), s.hourFormat) { v ->
                Store.updateSettings { it.copy(hourFormat = v) }
            }
            PickerRow("Week starts on", listOf("Follow system", "Saturday", "Sunday", "Monday"), s.weekStart) { v ->
                Store.updateSettings { it.copy(weekStart = v) }
            }

            SectionTitle("Alarm")
            val snoozeVals = listOf(5, 10, 15, 20, 30)
            PickerRow(
                "Snooze length",
                snoozeVals.map { "$it minutes" },
                snoozeVals.indexOf(s.snoozeMin).coerceAtLeast(0)
            ) { i -> Store.updateSettings { it.copy(snoozeMin = snoozeVals[i]) } }

            val maxVals = listOf(0, 1, 2, 3, 5)
            PickerRow(
                "Maximum snoozes",
                listOf("Unlimited", "1 time", "2 times", "3 times", "5 times"),
                maxVals.indexOf(s.maxSnooze).coerceAtLeast(0)
            ) { i -> Store.updateSettings { it.copy(maxSnooze = maxVals[i]) } }

            val silenceVals = listOf(1, 5, 10, 15, 30)
            PickerRow(
                "Stop ringing automatically after",
                silenceVals.map { if (it == 1) "1 minute" else "$it minutes" },
                silenceVals.indexOf(s.silenceMin).coerceAtLeast(0)
            ) { i -> Store.updateSettings { it.copy(silenceMin = silenceVals[i]) } }

            SwitchRow("Gradually increase volume", "Starts quiet and gets louder over about 30 seconds", s.gradual) { v ->
                Store.updateSettings { it.copy(gradual = v) }
            }
            RingtoneRow("Default alarm sound", s.alarmRingtone) { v ->
                Store.updateSettings { it.copy(alarmRingtone = v) }
            }
            PickerRow(
                "Volume buttons while ringing",
                listOf("Snooze", "Dismiss", "Do nothing"),
                s.volumeAction
            ) { v -> Store.updateSettings { it.copy(volumeAction = v) } }

            SectionTitle("Timer")
            RingtoneRow("Timer sound", s.timerRingtone) { v ->
                Store.updateSettings { it.copy(timerRingtone = v) }
            }
            SwitchRow("Vibrate when timer ends", null, s.timerVibrate) { v ->
                Store.updateSettings { it.copy(timerVibrate = v) }
            }

            SectionTitle("Make alarms reliable")
            Text(
                "On Xiaomi, Oppo, Vivo, Realme, Samsung and similar phones, set this app's battery usage to \"Unrestricted\" and allow Autostart, otherwise alarms can be late or missed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            ActionRow("Battery optimization", "Open the battery optimization list") {
                openIntent(ctx, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
            ActionRow("App info", "Battery, autostart and permissions for Doc Clock") {
                openIntent(
                    ctx,
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                )
            }
            ActionRow("Notification settings", "Make sure notifications are allowed") {
                openIntent(
                    ctx,
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                )
            }
            if (Build.VERSION.SDK_INT >= 34) {
                ActionRow("Full-screen alerts", "Allow alarms to appear over the lock screen") {
                    openIntent(
                        ctx,
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName))
                    )
                }
            }

            SectionTitle("About")
            ListItem(
                headlineContent = { Text("Doc Clock") },
                supportingContent = { Text("Version 1.0") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
    }
}
