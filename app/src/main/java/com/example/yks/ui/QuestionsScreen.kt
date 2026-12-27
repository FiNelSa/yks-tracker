package com.example.yks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.yks.data.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** All-time solved questions per lesson key. Zero rows are ignored. */
fun solvedTotals(rows: List<SolvedQuestion>): Map<String, Int> =
    rows.filter { it.count > 0 }.groupBy { it.lesson }.mapValues { (_, l) -> l.sumOf { it.count } }

/** Solved questions per calendar day, then per lesson key. Zero rows are ignored. */
fun solvedPerDay(rows: List<SolvedQuestion>): Map<LocalDate, Map<String, Int>> =
    rows.filter { it.count > 0 }.groupBy { LocalDate.ofEpochDay(it.day) }
        .mapValues { (_, dayRows) -> dayRows.associate { it.lesson to it.count } }

/** Inset-grouped daily solved-question tracker. Each lesson also shows its topics with the most exam mistakes. */
@Composable
fun QuestionsScreen(solved: List<SolvedQuestion>, sections: List<Section>, mistakes: Map<String, MistakeCount>, onSet: (Long, String, Int) -> Unit) {
    val look = LocalLook.current
    var editing by remember { mutableStateOf<String?>(null) }
    val totals = remember(solved) { solvedTotals(solved) }
    val weakTopics = remember(sections, mistakes) { sections.associate { it.id to it.mistakes(mistakes) } }
    fun weak(key: String) = weakTopics[lessonSection(key)].orEmpty()
    val tytKeys = remember { TYT_LESSONS.map { "TYT|$it" } }
    val aytKeys = remember { AYT_LESSONS.map { "AYT|$it" } }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = LocalTopRoom.current, bottom = bottomRoom()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "hint", contentType = "heading") {
            Text(
                tr("Tap a lesson to log solved questions"),
                Modifier.padding(start = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = look.label2
            )
        }
        item(key = "tyt-heading", contentType = "heading") { AppleSectionHeader("TYT") }
        item(key = "tyt-group", contentType = "lesson-group") {
            AppleCard(Modifier.fillMaxWidth().appear(0)) {
                tytKeys.forEachIndexed { i, key ->
                    if (i > 0) AppleDivider(Modifier.padding(start = 16.dp))
                    LessonRow(key, totals[key] ?: 0, weak(key)) { editing = key }
                }
            }
        }
        item(key = "ayt-heading", contentType = "heading") { AppleSectionHeader("AYT") }
        item(key = "ayt-group", contentType = "lesson-group") {
            AppleCard(Modifier.fillMaxWidth().appear(1)) {
                aytKeys.forEachIndexed { i, key ->
                    if (i > 0) AppleDivider(Modifier.padding(start = 16.dp))
                    LessonRow(key, totals[key] ?: 0, weak(key)) { editing = key }
                }
            }
        }
        item(key = "other-heading", contentType = "heading") { AppleSectionHeader(tr("Other")) }
        item(key = "other-group", contentType = "lesson-group") {
            AppleCard(Modifier.fillMaxWidth().appear(2)) {
                LessonRow(LESSON_PARAGRAPH, totals[LESSON_PARAGRAPH] ?: 0, emptyList()) { editing = LESSON_PARAGRAPH }
            }
        }
    }

    editing?.let { key ->
        SolvedDialog(key, solved, onSave = { day, lesson, count ->
            onSet(day, lesson, count)
            editing = null
        }, onDismiss = { editing = null })
    }
}

@Composable
private fun LessonRow(lesson: String, total: Int, weak: List<Pair<String, MistakeCount>>, onOpen: () -> Unit) {
    val look = LocalLook.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        Arrangement.spacedBy(6.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(lessonLabel(lesson), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(look.fill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text("$total ${tr("questions")}", style = MaterialTheme.typography.labelMedium, color = if (total > 0) look.accent else look.label2)
                }
                Text("›", color = look.label2, style = MaterialTheme.typography.titleMedium)
            }
        }
        weak.take(3).forEach { (topic, count) ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                Text(topic, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = look.label2)
                MistakeCountText(count)
            }
        }
        if (weak.size > 3) Text("+${weak.size - 3} ${tr("more")}", style = MaterialTheme.typography.bodySmall, color = look.label2)
    }
}

@Composable
private fun SolvedDialog(lesson: String, solved: List<SolvedQuestion>, onSave: (Long, String, Int) -> Unit, onDismiss: () -> Unit) {
    val look = LocalLook.current
    val today = remember { LocalDate.now() }
    var day by remember { mutableStateOf(today) }
    val existing = solved.firstOrNull { it.day == day.toEpochDay() && it.lesson == lesson }?.count ?: 0
    var text by remember(day) { mutableStateOf(if (existing > 0) existing.toString() else "") }
    val locale = if (LocalLang.current == Lang.TR) Locale("tr") else Locale.ENGLISH
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", locale) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = look.solid,
        title = { Text(lessonLabel(lesson)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = look.accent) }
                    Text(if (day == today) tr("Today") else day.format(formatter), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
                    IconButton({ day = day.plusDays(1) }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = look.accent) }
                }
                OutlinedTextField(
                    text, { v -> text = v.filter { it.isDigit() }.take(5) },
                    Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text(tr("Questions solved")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = { TextButton({ onSave(day.toEpochDay(), lesson, text.toIntOrNull() ?: 0) }) { Text(tr("Save")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel")) } }
    )
}
