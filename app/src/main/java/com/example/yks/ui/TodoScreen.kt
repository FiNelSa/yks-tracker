package com.example.yks.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.yks.data.TodoNote

@Composable
fun TodoScreen(
    notes: List<TodoNote>,
    onSave: (TodoNote) -> Unit,
    onToggle: (TodoNote, Boolean) -> Unit,
    onDelete: (TodoNote) -> Unit
) {
    var draft by remember { mutableStateOf<NoteDraft?>(null) }
    var noteToDelete by remember { mutableStateOf<TodoNote?>(null) }
    BackHandler(enabled = draft != null) { draft = null }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (draft == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Notes"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    draft = NoteDraft(id = null, header = "", body = "", done = false, createdAt = System.currentTimeMillis())
                }) {
                    Icon(Icons.Default.Add, contentDescription = tr("Add note"))
                }
            }
            if (notes.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(tr("No notes yet"), style = MaterialTheme.typography.titleMedium)
                    Text(tr("Tap + to write a note"), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onEdit = { draft = NoteDraft(note.id, note.header, note.body, note.done, note.createdAt) },
                            onToggle = { onToggle(note, it) },
                            onDelete = { noteToDelete = note },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        } else {
            val current = draft!!
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { draft = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"))
                }
                Text(
                    tr(if (current.id == null) "New note" else "Edit note"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            OutlinedTextField(
                value = current.header,
                onValueChange = { draft = current.copy(header = it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Title")) },
                singleLine = true
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = current.body,
                onValueChange = { draft = current.copy(body = it) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = { Text(tr("Note")) },
                minLines = 3
            )
            Button(
                onClick = {
                    onSave(
                        TodoNote(
                            id = current.id ?: 0L,
                            header = current.header.trim(),
                            body = current.body,
                            done = current.done,
                            createdAt = current.createdAt
                        )
                    )
                    draft = null
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = current.header.isNotBlank() || current.body.isNotBlank()
            ) {
                Text(tr("Save note"))
            }
        }
    }

    noteToDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text(tr("Delete note?")) },
            text = { Text(tr("This note will be deleted permanently.")) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(note)
                    noteToDelete = null
                }) { Text(tr("Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) { Text(tr("Cancel")) }
            }
        )
    }
}

@Composable
private fun NoteCard(
    note: TodoNote,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val decoration = if (note.done) TextDecoration.LineThrough else null
    Glass(modifier.fillMaxWidth(), radius = 20.dp, onClick = onEdit) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = note.done, onCheckedChange = onToggle)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    text = note.header.ifBlank { tr("Untitled note") },
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = decoration
                )
                if (note.body.isNotBlank()) {
                    Text(
                        text = note.body,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = decoration
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = tr("Delete note"))
            }
        }
    }
}

private data class NoteDraft(
    val id: Long?,
    val header: String,
    val body: String,
    val done: Boolean,
    val createdAt: Long
)
