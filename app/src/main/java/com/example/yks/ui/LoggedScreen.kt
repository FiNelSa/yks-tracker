package com.example.yks.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.yks.data.LoggedRow

/** Every logged question with its exam, lesson and number. The trash icon removes it from this list (the exam's score is untouched). */
@Composable
fun LoggedScreen(rows: List<LoggedRow>, lessonName: (String) -> String, onDelete: (LoggedRow) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (rows.isEmpty()) item(key = "empty-state", contentType = "empty-state") { Text(tr("No logged questions.")) }
        itemsIndexed(rows, key = { _, r -> r.id }, contentType = { _, _ -> "logged-question" }) { i, r ->
            Glass(Modifier.fillMaxWidth().animateItem().appear(i), radius = 20.dp) {
                Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp).fillMaxWidth(),
                    Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${lessonName(r.sectionId)} · ${tr("Q")}${r.number}", style = MaterialTheme.typography.titleMedium)
                        Text("${r.label} · ${examDay(r.date)}", style = MaterialTheme.typography.bodySmall)
                        Text(tr(r.outcome.name.lowercase()), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton({ onDelete(r) }) { Icon(Icons.Default.Delete, "Remove from logged") }
                }
            }
        }
    }
}
