package com.example.yks.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.yks.data.ExamType
import com.example.yks.data.LoggedRow
import com.example.yks.data.lostNet
import com.example.yks.data.net
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

data class SectionStat(val name: String, val total: Int, val correct: Int, val wrong: Int, val blank: Int) {
    val netScore get() = net(correct, wrong)
    val lost get() = lostNet(wrong, blank)
}
data class ExamStat(val id: Long, val label: String, val date: Long, val sections: List<SectionStat>, val type: ExamType) {
    val correct get() = sections.sumOf { it.correct }
    val wrong get() = sections.sumOf { it.wrong }
    val blank get() = sections.sumOf { it.blank }
    val netScore get() = net(correct, wrong)
}
data class NetSummary(val type: ExamType, val latest: Double, val best: Double, val average: Double, val count: Int, val history: List<ExamStat>)

/**
 * One summary per exam type, because TYT nets go up to 120 and AYT nets only to 80. [exams] is newest first;
 * a summary's history holds its last 12 exams, oldest first.
 */
fun netSummaries(exams: List<ExamStat>): List<NetSummary> =
    exams.groupBy { it.type }.toSortedMap().map { (type, list) ->
        val nets = list.map { it.netScore }
        NetSummary(type, nets.first(), nets.max(), nets.average(), nets.size, list.take(12).reversed())
    }

@Composable
fun examDay(ms: Long): String {
    val locale = if (LocalLang.current == Lang.TR) Locale("tr") else Locale.ENGLISH
    val formatter = remember(locale) { SimpleDateFormat("d MMM yyyy, HH:mm", locale) }
    return formatter.format(Date(ms))
}

@Composable
fun StatsScreen(
    exams: List<ExamStat>,
    loggedRows: List<LoggedRow> = emptyList(),
    topicNames: Map<String, String> = emptyMap(),
    streakDays: Int = 0,
    daysToYks: Long = 0L,
    todayStudySeconds: Long = 0L,
    dailyStudyMinutesGoal: Int = 120,
    todaySolved: Int = 0,
    dailyQuestionGoal: Int = 100,
    weeklyStudy: List<Pair<LocalDate, Long>> = emptyList(),
    weeklySolved: List<Pair<LocalDate, Long>> = emptyList(),
    onOpen: (ExamStat) -> Unit,
    onDelete: (ExamStat) -> Unit
) {
    val weakest = remember(exams) {
        exams.asSequence().flatMap { it.sections }.groupBy { it.name }.map { (n, l) ->
            SectionStat(n, l.sumOf { it.total }, l.sumOf { it.correct }, l.sumOf { it.wrong }, l.sumOf { it.blank })
        }.sortedByDescending { it.lost }.take(5).toList()
    }
    val summaries = remember(exams) { netSummaries(exams) }
    val topReasons = remember(loggedRows) {
        loggedRows.mapNotNull { it.reason }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
    }
    val topTopics = remember(loggedRows, topicNames) {
        loggedRows.mapNotNull { r -> r.topicId?.let { topicNames[it] ?: it.substringAfter(':') } }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
    }

    val look = LocalLook.current
    val weekly: LazyListScope.() -> Unit = {
        if ((weeklyStudy + weeklySolved).any { it.second > 0 }) item(key = "weekly", contentType = "weekly") {
            AppleSectionHeader(tr("Last 8 weeks"))
            AppleCard(Modifier.fillMaxWidth()) {
                WeeklyChart(tr("Study time"), weeklyStudy) { durText(it) }
                AppleDivider(Modifier.padding(horizontal = 16.dp))
                WeeklyChart(tr("Solved questions"), weeklySolved) { "$it ${tr("questions")}" }
            }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = LocalTopRoom.current, bottom = bottomRoom()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "overview-pulse", contentType = "overview-pulse") {
            val studyMins = (todayStudySeconds / 60L).toInt()
            AppleCard(Modifier.fillMaxWidth().appear(0)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column {
                            Text(tr("YKS countdown"), style = MaterialTheme.typography.labelMedium, color = look.label2)
                            Text("$daysToYks ${tr("days left")}", style = MaterialTheme.typography.titleLarge)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(tr("Streak"), style = MaterialTheme.typography.labelMedium, color = look.label2)
                            Text("$streakDays ${tr("days")}", style = MaterialTheme.typography.titleLarge, color = look.accent)
                        }
                    }
                    AppleDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(tr("Today's study"), style = MaterialTheme.typography.bodySmall, color = look.label2)
                            Text("$studyMins / $dailyStudyMinutesGoal ${tr("min")}", style = MaterialTheme.typography.labelMedium)
                        }
                        AppleProgressBar(studyMins.toFloat() / dailyStudyMinutesGoal.coerceAtLeast(1), color = look.accent)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(tr("Today's questions"), style = MaterialTheme.typography.bodySmall, color = look.label2)
                            Text("$todaySolved / $dailyQuestionGoal", style = MaterialTheme.typography.labelMedium)
                        }
                        AppleProgressBar(todaySolved.toFloat() / dailyQuestionGoal.coerceAtLeast(1), color = look.accent2)
                    }
                }
            }
        }
        if (exams.isEmpty()) {
            weekly()
            item(key = "empty-state", contentType = "empty-state") {
                AppleCard(Modifier.fillMaxWidth()) {
                    Text(
                        tr("No exams yet. Open Add Exam and go through your first mock."),
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = look.label2
                    )
                }
            }
            return@LazyColumn
        }
        item(key = "summary", contentType = "summary") {
            AppleCard(Modifier.fillMaxWidth().appear(1)) {
                summaries.forEachIndexed { idx, s ->
                    if (idx > 0) AppleDivider(Modifier.padding(horizontal = 16.dp))
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${examTypeLabel(s.type)} · ${tr("Latest net")}", style = MaterialTheme.typography.labelMedium, color = look.label2)
                        CountUp(s.latest)
                        Text(
                            "${tr("Best")} ${num(s.best)} · ${tr("Average")} ${num(s.average)} · ${s.count} ${tr("exams")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = look.label2
                        )
                        if (s.history.size > 1) MiniChart("${examTypeLabel(s.type)} ${tr("Net")}", s.history.map { e ->
                            val day = shortDay(Instant.ofEpochMilli(e.date).atZone(ZoneId.systemDefault()).toLocalDate())
                            ChartPoint(day, "${e.label} · $day", e.netScore, num(e.netScore))
                        }, bars = false, Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        weekly()
        if (topReasons.isNotEmpty() || topTopics.isNotEmpty()) {
            item(key = "mistake-insights", contentType = "mistake-insights") {
                AppleSectionHeader(tr("Mistake breakdown"))
                AppleCard(Modifier.fillMaxWidth().appear(1)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        topReasons.forEachIndexed { idx, (reason, count) ->
                            if (idx > 0) AppleDivider()
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text(tr(reason), style = MaterialTheme.typography.bodyMedium)
                                Text("$count", style = MaterialTheme.typography.labelLarge, color = look.accent)
                            }
                        }
                        if (topTopics.isNotEmpty()) {
                            AppleDivider()
                            Text(tr("Weakest topics"), style = MaterialTheme.typography.labelMedium, color = look.label2)
                            topTopics.forEachIndexed { idx, (topic, count) ->
                                if (idx > 0) AppleDivider()
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text(topic, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Text("$count", style = MaterialTheme.typography.labelLarge, color = look.accent2)
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "weakest-heading", contentType = "heading") {
            AppleSectionHeader(tr("Where you lose the most net"))
            Text(tr("A wrong costs 1.25, a blank costs 1.0"), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall, color = look.label2)
        }
        item(key = "weakest-card", contentType = "weakest-card") {
            AppleCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    weakest.forEachIndexed { idx, s ->
                        if (idx > 0) AppleDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween) {
                            Text(s.name, style = MaterialTheme.typography.bodyMedium)
                            Text("-${num(s.lost)}  (${s.wrong}${tr("w")} · ${s.blank}${tr("b")})", style = MaterialTheme.typography.labelMedium, color = look.danger)
                        }
                    }
                }
            }
        }
        item(key = "exams-heading", contentType = "heading") { AppleSectionHeader(tr("Exams")) }
        itemsIndexed(exams, key = { _, e -> e.id }, contentType = { _, _ -> "exam" }) { i, e ->
            AppleCard(Modifier.fillMaxWidth().appear(i + 1), onClick = { onOpen(e) }) {
                Row(
                    Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp).fillMaxWidth(),
                    Arrangement.SpaceBetween, Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.label, style = MaterialTheme.typography.titleMedium)
                        Text("${examTypeLabel(e.type)} · ${examDay(e.date)}", style = MaterialTheme.typography.bodySmall, color = look.label2)
                    }
                    Text(num(e.netScore), style = MaterialTheme.typography.titleMedium, color = look.accent)
                    IconButton({ onDelete(e) }) { Icon(Icons.Default.Delete, tr("Delete this exam"), tint = look.label2) }
                }
            }
        }
    }
}

@Composable
private fun WeeklyChart(title: String, weeks: List<Pair<LocalDate, Long>>, text: @Composable (Long) -> String) =
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = LocalLook.current.label2)
        MiniChart(title, weeks.map { (monday, total) ->
            ChartPoint(shortDay(monday), "${shortDay(monday)} – ${shortDay(monday.plusDays(6))}", total.toDouble(), text(total))
        }, bars = true)
    }

@Composable
fun ExamDetailScreen(e: ExamStat, onEdit: (String, LocalDate) -> Unit, onDelete: (ExamStat) -> Unit) {
    val look = LocalLook.current
    var editing by remember { mutableStateOf(false) }
    if (editing) EditExamDialog(e, onEdit) { editing = false }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = LocalTopRoom.current, bottom = bottomRoom()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "summary", contentType = "summary") {
            AppleCard(Modifier.fillMaxWidth().appear(0)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(examDay(e.date), style = MaterialTheme.typography.labelMedium, color = look.label2)
                    CountUp(e.netScore, prefix = tr("Net") + " ")
                    Text("${e.correct} ${tr("correct")} · ${e.wrong} ${tr("wrong")} · ${e.blank} ${tr("blank")}", style = MaterialTheme.typography.bodySmall, color = look.label2)
                }
            }
        }
        item(key = "sections-card", contentType = "sections-card") {
            AppleCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Cols(tr("Section"), tr("C"), tr("W"), tr("B"), tr("Net"), bold = true)
                    e.sections.forEach { s ->
                        AppleDivider(Modifier.padding(vertical = 8.dp))
                        Cols(s.name, "${s.correct}", "${s.wrong}", "${s.blank}", num(s.netScore))
                    }
                }
            }
        }
        item(key = "delete-exam", contentType = "actions") {
            OutlinedButton({ editing = true }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Edit, null)
                Spacer(Modifier.width(8.dp))
                Text(tr("Edit name and date"))
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton({ onDelete(e) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Delete, null, tint = look.danger)
                Spacer(Modifier.width(8.dp))
                Text(tr("Delete this exam"), color = look.danger)
            }
        }
    }
}

@Composable
private fun EditExamDialog(e: ExamStat, onSave: (String, LocalDate) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(e.label) }
    var day by remember { mutableStateOf(Instant.ofEpochMilli(e.date).atZone(ZoneId.systemDefault()).toLocalDate()) }
    var pickDay by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLook.current.solid,
        title = { Text(tr("Edit name and date"), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Exam name")) })
                OutlinedButton({ pickDay = true }, Modifier.fillMaxWidth()) { Text("${tr("Date")}: ${dayText(day)}") }
            }
        },
        confirmButton = { TextButton({ onSave(name.trim(), day); onDismiss() }, enabled = name.isNotBlank()) { Text(tr("Save")) } },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel")) } }
    )
    if (pickDay) DayPickerDialog(day, { day = it }, { pickDay = false })
}

@Composable private fun Cols(a: String, b: String, c: String, d: String, e: String, bold: Boolean = false) {
    val w = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(a, Modifier.weight(3f), fontWeight = w)
        listOf(b, c, d).forEach { Text(it, Modifier.weight(1f), fontWeight = w) }
        Text(e, Modifier.weight(1.5f), fontWeight = w)
    }
}
