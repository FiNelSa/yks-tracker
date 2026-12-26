package com.example.yks.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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

    val look = LocalLook.current
    if (draft == null) {
        LazyColumn(
            Modifier.fillMaxSize().blurEdges().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = LocalTopRoom.current, bottom = bottomRoom())
        ) {
            item(key = "header", contentType = "heading") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AppleSectionHeader(tr("Notes"), modifier = Modifier.weight(1f))
                    FilledTonalIconButton(onClick = {
                        draft = NoteDraft(id = null, header = "", body = "", done = false, createdAt = System.currentTimeMillis())
                    }) {
                        Icon(Icons.Default.Add, contentDescription = tr("Add note"), tint = look.accent)
                    }
                }
            }
            if (notes.isEmpty()) item(key = "empty-state", contentType = "empty-state") {
                Box(Modifier.fillMaxWidth().fillParentMaxHeight(0.6f), contentAlignment = Alignment.Center) {
                    AppleCard(Modifier.fillMaxWidth(0.85f)) {
                        Column(
                            Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(tr("No notes yet"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Tap + to write a note"), style = MaterialTheme.typography.bodySmall, color = look.label2)
                        }
                    }
                }
            }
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
    } else {
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = LocalTopRoom.current, bottom = 12.dp).navigationBarsPadding()) {
            val current = draft!!
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                IconButton(onClick = { draft = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back"), tint = look.accent)
                }
                Text(
                    tr(if (current.id == null) "New note" else "Edit note"),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            AppleCard(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = current.header,
                        onValueChange = { draft = current.copy(header = it) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        label = { Text(tr("Title")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = current.body,
                        onValueChange = { draft = current.copy(body = it) },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        label = { Text(tr("Note")) },
                        minLines = 3
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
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
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, end = menuGap(28.dp)),
                enabled = current.header.isNotBlank() || current.body.isNotBlank()
            ) {
                Text(tr("Save note"))
            }
        }
    }

    noteToDelete?.let { note ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            containerColor = look.solid,
            title = { Text(tr("Delete note?")) },
            text = { Text(tr("This note will be deleted permanently.")) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(note)
                    noteToDelete = null
                }) { Text(tr("Delete"), color = look.danger) }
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
    val look = LocalLook.current
    val decoration = if (note.done) TextDecoration.LineThrough else null
    AppleCard(modifier.fillMaxWidth(), radius = 20.dp, onClick = onEdit) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = note.done, onCheckedChange = onToggle)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    text = note.header.ifBlank { tr("Untitled note") },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (note.done) look.label2 else look.text,
                    textDecoration = decoration
                )
                if (note.body.isNotBlank()) {
                    Text(
                        text = note.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = look.label2,
                        textDecoration = decoration
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = tr("Delete note"), tint = look.label2)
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
