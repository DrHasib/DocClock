@file:OptIn(ExperimentalMaterial3Api::class)

package com.docclock.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar

@Composable
fun AlarmScreen() {
    val now by rememberNow(15_000L)
    var editing by remember { mutableStateOf<AlarmItem?>(null) }
    val sorted = Store.alarms.sortedWith(compareBy<AlarmItem>({ it.hour }, { it.minute }))
    val nextMs = Store.alarms.filter { it.enabled }.minOfOrNull { Scheduler.nextTrigger(it, now) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    if (nextMs == null) "No alarms on" else "Next alarm in " + fmtRemaining(nextMs - now),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            if (sorted.isEmpty()) {
                item {
                    Text(
                        "No alarms yet. Tap + to add one.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(sorted, key = { it.id }) { a ->
                AlarmCard(a) { editing = a }
            }
        }
        FloatingActionButton(
            onClick = {
                val c = Calendar.getInstance()
                editing = AlarmItem(id = 0, hour = c.get(Calendar.HOUR_OF_DAY), minute = c.get(Calendar.MINUTE))
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add alarm")
        }
    }

    editing?.let { AlarmEditor(it) { editing = null } }
}

@Composable
fun AlarmCard(a: AlarmItem, onClick: () -> Unit) {
    val ctx = LocalContext.current
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    fmtTime(ctx, a.hour, a.minute),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (a.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                val sub = listOf(a.label, daysSummary(a.days)).filter { it.isNotBlank() }.joinToString(" · ")
                Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = a.enabled, onCheckedChange = { Store.saveAlarm(a.copy(enabled = it)) })
        }
    }
}

@Composable
fun AlarmEditor(initial: AlarmItem, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val isNew = initial.id == 0
    val tp = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = is24h(ctx)
    )
    var label by remember { mutableStateOf(initial.label) }
    var days by remember { mutableIntStateOf(initial.days) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var ringtone by remember { mutableStateOf(initial.ringtone) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(0.95f)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(if (isNew) "New alarm" else "Edit alarm", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                TimePicker(state = tp, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label / note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                Text("Repeat: " + daysSummary(days), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    weekOrder().forEach { d ->
                        val on = ((days shr d) and 1) == 1
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (on) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { days = days xor (1 shl d) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                DAY_LETTERS[d],
                                fontWeight = FontWeight.Bold,
                                color = if (on) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SwitchRow("Vibrate", null, vibrate) { vibrate = it }
                RingtoneRow("Sound", ringtone) { ringtone = it }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (!isNew) {
                        TextButton(onClick = {
                            Store.removeAlarm(initial.id)
                            onDismiss()
                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = {
                        val a = initial.copy(
                            id = if (isNew) Store.nextId() else initial.id,
                            hour = tp.hour,
                            minute = tp.minute,
                            label = label.trim(),
                            days = days,
                            vibrate = vibrate,
                            ringtone = ringtone,
                            enabled = true
                        )
                        Store.saveAlarm(a)
                        val ms = Scheduler.nextTrigger(a) - System.currentTimeMillis()
                        Toast.makeText(ctx, "Alarm set for " + fmtRemaining(ms) + " from now", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }) { Text("Save") }
                }
            }
        }
    }
}
