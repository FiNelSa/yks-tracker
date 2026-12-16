package com.example.yks.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.yks.data.Section

private fun Section.doneCount(done: Set<String>) = topics.count { it.id in done }

/** Folder view: one row per subject. Tap a subject (openId) to see its topics as a checklist. */
@Composable
fun TopicsScreen(sections: List<Section>, done: Set<String>, openId: String?, onOpen: (String) -> Unit, onToggle: (String, Boolean) -> Unit) {
    val open = sections.firstOrNull { it.id == openId }
    val (tyt, ayt) = remember(sections) { sections.partition { !it.name.startsWith("AYT") } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (open == null) {
            item(key = "tyt-heading", contentType = "heading") { Text("TYT", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(tyt, key = { _, s -> s.id }, contentType = { _, _ -> "folder" }) { i, s -> Folder(s, done, i, onOpen) }
            item(key = "ayt-heading", contentType = "heading") { Text(tr("AYT Sayısal (draft topic list)"), style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(ayt, key = { _, s -> s.id }, contentType = { _, _ -> "folder" }) { i, s -> Folder(s, done, i + tyt.size, onOpen) }
        } else {
            item(key = "topic-progress", contentType = "progress") { Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text("${open.doneCount(done)} / ${open.topics.size} ${tr("covered")}")
                AnimBar(if (open.topics.isEmpty()) 0f else open.doneCount(done) / open.topics.size.toFloat(),
                    Modifier.fillMaxWidth().padding(top = 8.dp))
            } } }
            if (open.topics.isEmpty()) item(key = "no-topics", contentType = "empty-state") { Text(tr("No topics listed yet")) }
            items(open.topics, key = { it.id }, contentType = { "topic" }) { t ->
                Glass(Modifier.fillMaxWidth(), radius = 18.dp, onClick = { onToggle(t.id, t.id !in done) }) {
                    Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(t.id in done, { onToggle(t.id, it) }); Text(t.name)
                    }
                }
            }
        }
    }
}

@Composable private fun Folder(s: Section, done: Set<String>, index: Int, onOpen: (String) -> Unit) {
    val n = s.doneCount(done)
    Glass(Modifier.fillMaxWidth().appear(index), onClick = { onOpen(s.id) }) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium)
                AnimBar(if (s.topics.isEmpty()) 0f else n / s.topics.size.toFloat(), Modifier.fillMaxWidth().padding(top = 8.dp, end = 16.dp))
            }
            Text("$n/${s.topics.size}  ›")
        }
    }
}
