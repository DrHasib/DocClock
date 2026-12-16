@file:OptIn(ExperimentalMaterial3Api::class)

package com.docclock.app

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TimerScreen() {
    val now by rememberNow(100L)
    var showAdd by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<Int?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (Store.timers.isEmpty()) {
                item {
                    Text(
                        "No timers yet. Tap + to start one. You can run as many as you like.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            items(Store.timers, key = { it.id }) { t ->
                TimerCard(t, now) { noteFor = t.id }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add timer")
        }
    }

    if (showAdd) AddTimerDialog { showAdd = false }

    noteFor?.let { id ->
        Store.timer(id)?.let { t ->
            NoteDialog(
                title = "Timer note",
                initial = t.note,
                onSave = {
                    Store.setTimerNote(id, it)
                    noteFor = null
                },
                onDismiss = { noteFor = null }
            )
        }
    }
}

@Composable
fun TimerCard(t: TimerItem, now: Long, onEditNote: () -> Unit) {
    val ctx = LocalContext.current
    val remaining = when (t.state) {
        TIMER_RUNNING -> maxOf(0L, t.endAt - now)
        TIMER_RINGING -> 0L
        else -> t.remainingMs
    }
    val progress = if (t.totalMs > 0) remaining.toFloat() / t.totalMs.toFloat() else 0f
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEditNote)
            ) {
                Text(
                    if (t.note.isBlank()) "Add note" else t.note,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (t.note.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.Edit, contentDescription = "Edit note", modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(fmtCountdown(remaining), fontSize = 52.sp, fontWeight = FontWeight.Medium)
            Text(
                "of " + fmtLength(t.totalMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (t.state == TIMER_RINGING) {
                    Button(onClick = { RingService.dismiss(ctx, "timer:" + t.id) }) { Text("Dismiss") }
                } else {
                    IconButton(onClick = { Store.resetTimer(t.id) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset")
                    }
                    IconButton(onClick = { Store.removeTimer(t.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                    FilledIconButton(onClick = {
                        if (t.state == TIMER_RUNNING) Store.pauseTimer(t.id) else Store.startTimer(t.id)
                    }) {
                        Icon(
                            if (t.state == TIMER_RUNNING) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (t.state == TIMER_RUNNING) "Pause" else "Start"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddTimerDialog(onDismiss: () -> Unit) {
    var h by remember { mutableStateOf("") }
    var m by remember { mutableStateOf("5") }
    var s by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val total = ((h.toLongOrNull() ?: 0L) * 3600L + (m.toLongOrNull() ?: 0L) * 60L + (s.toLongOrNull() ?: 0L)) * 1000L
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New timer") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Hrs", h, Modifier.weight(1f)) { h = it }
                    NumField("Min", m, Modifier.weight(1f)) { m = it }
                    NumField("Sec", s, Modifier.weight(1f)) { s = it }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = total > 0L,
                onClick = {
                    Store.addTimer(total, note.trim())
                    onDismiss()
                }
            ) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
