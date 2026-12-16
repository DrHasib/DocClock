@file:OptIn(ExperimentalMaterial3Api::class)

package com.docclock.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun StopwatchScreen() {
    val now by rememberNow(50L)
    var showAdd by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<Int?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showAdd = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add Stopwatch")
            }
        }
        if (Store.stopwatches.isEmpty()) {
            item {
                Text(
                    "No stopwatches yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(Store.stopwatches, key = { it.id }) { sw ->
            StopwatchCard(sw, now) { noteFor = sw.id }
        }
    }

    if (showAdd) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New stopwatch") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Store.addStopwatch(note.trim())
                    showAdd = false
                }) { Text("Start") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    noteFor?.let { id ->
        Store.stopwatch(id)?.let { sw ->
            NoteDialog(
                title = "Stopwatch note",
                initial = sw.note,
                onSave = {
                    Store.setStopwatchNote(id, it)
                    noteFor = null
                },
                onDismiss = { noteFor = null }
            )
        }
    }
}

@Composable
fun StopwatchCard(sw: StopwatchItem, now: Long, onEditNote: () -> Unit) {
    val elapsed = sw.accumulated + if (sw.running) maxOf(0L, now - sw.startedAt) else 0L
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEditNote)
            ) {
                Text(
                    if (sw.note.isBlank()) "Add note" else sw.note,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (sw.note.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.Edit, contentDescription = "Edit note", modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(fmtStopwatch(elapsed), fontSize = 44.sp, fontWeight = FontWeight.Medium)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { Store.resetStopwatch(sw.id) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset")
                }
                IconButton(onClick = { Store.removeStopwatch(sw.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                }
                FilledIconButton(onClick = { Store.toggleStopwatch(sw.id) }) {
                    Icon(
                        if (sw.running) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (sw.running) "Pause" else "Start"
                    )
                }
            }
        }
    }
}
