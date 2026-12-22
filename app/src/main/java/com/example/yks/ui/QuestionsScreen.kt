package com.example.yks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Daily solved-question tracker: one row per lesson (like Topics folders) with its total; tap to enter a day's count. */
@Composable
fun QuestionsScreen(solved: List<SolvedQuestion>, onSet: (Long, String, Int) -> Unit) {
    var editing by remember { mutableStateOf<String?>(null) }
    val totals = remember(solved) { solvedTotals(solved) }
    val tytKeys = remember { TYT_LESSONS.map { "TYT|$it" } }
    val aytKeys = remember { AYT_LESSONS.map { "AYT|$it" } }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "hint", contentType = "heading") { Text(tr("Tap a lesson to log solved questions"), style = MaterialTheme.typography.bodySmall) }
        item(key = "tyt-heading", contentType = "heading") { Text("TYT", style = MaterialTheme.typography.titleMedium) }
        itemsIndexed(tytKeys, key = { _, k -> k }, contentType = { _, _ -> "lesson" }) { i, key ->
            LessonRow(key, totals[key] ?: 0, i) { editing = key }
        }
        item(key = "ayt-heading", contentType = "heading") { Text("AYT", style = MaterialTheme.typography.titleMedium) }
        itemsIndexed(aytKeys, key = { _, k -> k }, contentType = { _, _ -> "lesson" }) { i, key ->
            LessonRow(key, totals[key] ?: 0, tytKeys.size + i) { editing = key }
        }
        item(key = "other-heading", contentType = "heading") { Text(tr("Other"), style = MaterialTheme.typography.titleMedium) }
        item(key = "paragraph", contentType = "lesson") {
            LessonRow(LESSON_PARAGRAPH, totals[LESSON_PARAGRAPH] ?: 0, tytKeys.size + aytKeys.size) { editing = LESSON_PARAGRAPH }
        }
    }
    editing?.let { key ->
        SolvedDialog(key, solved, onSave = { day, lesson, count ->
            onSet(day, lesson, count)
            editing = null
        }, onDismiss = { editing = null })
    }
}

@Composable private fun LessonRow(lesson: String, total: Int, index: Int, onOpen: () -> Unit) {
    Glass(Modifier.fillMaxWidth().appear(index), onClick = onOpen) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(lessonLabel(lesson), style = MaterialTheme.typography.titleMedium)
                Text("$total ${tr("questions")}", style = MaterialTheme.typography.bodySmall)
            }
            Text("›")
        }
    }
}

@Composable private fun SolvedDialog(lesson: String, solved: List<SolvedQuestion>, onSave: (Long, String, Int) -> Unit, onDismiss: () -> Unit) {
    val today = remember { LocalDate.now() }
    var day by remember { mutableStateOf(today) }
    val existing = solved.firstOrNull { it.day == day.toEpochDay() && it.lesson == lesson }?.count ?: 0
    var text by remember(day) { mutableStateOf(if (existing > 0) existing.toString() else "") }
    val locale = if (LocalLang.current == Lang.TR) Locale("tr") else Locale.ENGLISH
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", locale) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLook.current.solid,
        title = { Text(lessonLabel(lesson)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ day = day.minusDays(1) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                    Text(if (day == today) tr("Today") else day.format(formatter), Modifier.weight(1f), textAlign = TextAlign.Center)
                    IconButton({ day = day.plusDays(1) }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null) }
                }
                OutlinedTextField(
                    text, { v -> text = v.filter { it.isDigit() }.take(5) },
                    Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Questions solved")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = { TextButton({ onSave(day.toEpochDay(), lesson, text.toIntOrNull() ?: 0) }) { Text(tr("Save")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel")) } }
    )
}
