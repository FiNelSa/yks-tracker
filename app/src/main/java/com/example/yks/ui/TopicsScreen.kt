package com.example.yks.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.yks.data.Section

private fun Section.doneCount(done: Set<String>) = topics.count { it.id in done }

/** Inset-grouped folder view: one row per subject. Tap a subject to open its checklist. */
@Composable
fun TopicsScreen(
    sections: List<Section>,
    done: Set<String>,
    mistakes: Map<String, MistakeCount>,
    openId: String?,
    onOpen: (String) -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    val look = LocalLook.current
    val open = sections.firstOrNull { it.id == openId }
    val (tyt, ayt) = remember(sections) { sections.partition { !it.name.startsWith("AYT") } }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = LocalTopRoom.current, bottom = bottomRoom()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (open == null) {
            item(key = "tyt-heading", contentType = "heading") { AppleSectionHeader("TYT") }
            item(key = "tyt-card", contentType = "folder-group") {
                AppleCard(Modifier.fillMaxWidth().appear(0)) {
                    tyt.forEachIndexed { i, s ->
                        if (i > 0) AppleDivider(Modifier.padding(start = 16.dp))
                        FolderRow(s, done, mistakes, onOpen)
                    }
                }
            }
            item(key = "ayt-heading", contentType = "heading") {
                AppleSectionHeader(tr("AYT Sayısal (draft topic list)"))
            }
            item(key = "ayt-card", contentType = "folder-group") {
                AppleCard(Modifier.fillMaxWidth().appear(1)) {
                    ayt.forEachIndexed { i, s ->
                        if (i > 0) AppleDivider(Modifier.padding(start = 16.dp))
                        FolderRow(s, done, mistakes, onOpen)
                    }
                }
            }
        } else {
            item(key = "topic-progress", contentType = "progress") {
                AppleCard(Modifier.fillMaxWidth().appear(0)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(tr("covered").replaceFirstChar { it.uppercase(LocalLang.current.locale) }, style = MaterialTheme.typography.labelMedium, color = look.label2)
                            Text("${open.doneCount(done)} / ${open.topics.size}", style = MaterialTheme.typography.labelLarge, color = look.accent)
                        }
                        AppleProgressBar(
                            if (open.topics.isEmpty()) 0f else open.doneCount(done) / open.topics.size.toFloat(),
                            color = look.accent
                        )
                    }
                }
            }
            if (open.topics.isEmpty()) {
                item(key = "no-topics", contentType = "empty-state") {
                    AppleCard(Modifier.fillMaxWidth()) {
                        Text(tr("No topics listed yet"), Modifier.padding(16.dp), color = look.label2)
                    }
                }
            } else {
                item(key = "topics-list", contentType = "topic-list") {
                    AppleCard(Modifier.fillMaxWidth()) {
                        open.topics.forEachIndexed { i, t ->
                            if (i > 0) AppleDivider(Modifier.padding(start = 52.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggle(t.id, t.id !in done) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = t.id in done, onCheckedChange = { onToggle(t.id, it) })
                                Text(t.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                MistakeCountText(mistakes[t.id] ?: MistakeCount(), Modifier.padding(end = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(s: Section, done: Set<String>, mistakes: Map<String, MistakeCount>, onOpen: (String) -> Unit) {
    val look = LocalLook.current
    val n = s.doneCount(done)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen(s.id) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(s.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                MistakeCountText(s.mistakeTotal(mistakes), Modifier.padding(horizontal = 10.dp))
                Text("$n/${s.topics.size}  ›", style = MaterialTheme.typography.labelMedium, color = look.label2)
            }
            AppleProgressBar(
                if (s.topics.isEmpty()) 0f else n / s.topics.size.toFloat(),
                height = 6.dp,
                color = look.accent
            )
        }
    }
}
