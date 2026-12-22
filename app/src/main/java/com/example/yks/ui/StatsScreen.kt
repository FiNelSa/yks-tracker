package com.example.yks.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.yks.data.LoggedRow
import com.example.yks.data.lostNet
import com.example.yks.data.net
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SectionStat(val name: String, val total: Int, val correct: Int, val wrong: Int, val blank: Int) {
    val netScore get() = net(correct, wrong)
    val lost get() = lostNet(wrong, blank)
}
data class ExamStat(val id: Long, val label: String, val date: Long, val sections: List<SectionStat>) {
    val correct get() = sections.sumOf { it.correct }
    val wrong get() = sections.sumOf { it.wrong }
    val blank get() = sections.sumOf { it.blank }
    val netScore get() = net(correct, wrong)
}
private fun f(d: Double) = "%.2f".format(d)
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
    onOpen: (ExamStat) -> Unit,
    onDelete: (ExamStat) -> Unit
) {
    val weakest = remember(exams) {
        exams.asSequence().flatMap { it.sections }.groupBy { it.name }.map { (n, l) ->
            SectionStat(n, l.sumOf { it.total }, l.sumOf { it.correct }, l.sumOf { it.wrong }, l.sumOf { it.blank })
        }.sortedByDescending { it.lost }.take(5).toList()
    }
    val topReasons = remember(loggedRows) {
        loggedRows.mapNotNull { it.reason }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
    }
    val topTopics = remember(loggedRows, topicNames) {
        loggedRows.mapNotNull { r -> r.topicId?.let { topicNames[it] ?: it.substringAfter(':') } }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "overview-pulse", contentType = "overview-pulse") {
            val studyMins = (todayStudySeconds / 60L).toInt()
            Glass(Modifier.fillMaxWidth().appear(0)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column {
                            Text(tr("YKS countdown"), style = MaterialTheme.typography.labelLarge)
                            Text("$daysToYks ${tr("days left")}", style = MaterialTheme.typography.titleLarge)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(tr("Streak"), style = MaterialTheme.typography.labelLarge)
                            Text("$streakDays ${tr("days")}", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    Text("${tr("Today's study")}: $studyMins / $dailyStudyMinutesGoal ${tr("min")}", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { (studyMins.toFloat() / dailyStudyMinutesGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${tr("Today's questions")}: $todaySolved / $dailyQuestionGoal", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { (todaySolved.toFloat() / dailyQuestionGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (exams.isEmpty()) {
            item(key = "empty-state", contentType = "empty-state") { Text(tr("No exams yet. Open Add Exam and go through your first mock.")) }
            return@LazyColumn
        }
        item(key = "summary", contentType = "summary") {
            Glass(Modifier.fillMaxWidth().appear(1)) { Column(Modifier.padding(16.dp)) {
                Text(tr("Latest net"), style = MaterialTheme.typography.labelLarge)
                CountUp(exams.first().netScore)
                Text("${tr("Best")} ${f(exams.maxOf { it.netScore })} · ${tr("Average")} ${f(exams.map { it.netScore }.average())} · ${exams.size} ${tr("exams")}")
            } }
        }
        if (topReasons.isNotEmpty() || topTopics.isNotEmpty()) {
            item(key = "mistake-insights", contentType = "mistake-insights") {
                Glass(Modifier.fillMaxWidth().appear(1)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Mistake breakdown"), style = MaterialTheme.typography.titleMedium)
                        topReasons.forEach { (reason, count) ->
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text(tr(reason))
                                Text("$count")
                            }
                        }
                        if (topTopics.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(tr("Weakest topics"), style = MaterialTheme.typography.labelLarge)
                            topTopics.forEach { (topic, count) ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text(topic, modifier = Modifier.weight(1f))
                                    Text("$count")
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "weakest-heading", contentType = "heading") {
            Text(tr("Where you lose the most net"), style = MaterialTheme.typography.titleMedium)
            Text(tr("A wrong costs 1.25, a blank costs 1.0"), style = MaterialTheme.typography.bodySmall)
        }
        items(items = weakest, key = { stat: SectionStat -> stat.name }, contentType = { _: SectionStat -> "weakest-section" }) { s -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(s.name); Text("-${f(s.lost)}  (${s.wrong}${tr("w")} · ${s.blank}${tr("b")})")
        } }
        item(key = "exams-heading", contentType = "heading") { Text(tr("Exams"), style = MaterialTheme.typography.titleMedium) }
        itemsIndexed(exams, key = { _, e -> e.id }, contentType = { _, _ -> "exam" }) { i, e ->
            Glass(Modifier.fillMaxWidth().appear(i + 1), onClick = { onOpen(e) }) {
                Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp).fillMaxWidth(),
                    Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(e.label); Text(examDay(e.date), style = MaterialTheme.typography.bodySmall) }
                    Text(f(e.netScore), style = MaterialTheme.typography.titleMedium)
                    IconButton({ onDelete(e) }) { Icon(Icons.Default.Delete, "Delete exam") }
                }
            }
        }
    }
}

@Composable
fun ExamDetailScreen(e: ExamStat, onDelete: (ExamStat) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "summary", contentType = "summary") {
            Glass(Modifier.fillMaxWidth().appear(0)) { Column(Modifier.padding(16.dp)) {
                Text(examDay(e.date), style = MaterialTheme.typography.labelLarge)
                CountUp(e.netScore, prefix = tr("Net") + " ")
                Text("${e.correct} ${tr("correct")} · ${e.wrong} ${tr("wrong")} · ${e.blank} ${tr("blank")}")
            } }
        }
        item(key = "section-heading", contentType = "heading") { Spacer(Modifier.height(4.dp)); Cols(tr("Section"), tr("C"), tr("W"), tr("B"), tr("Net"), bold = true) }
        itemsIndexed(e.sections, key = { _, s -> s.name }, contentType = { _, _ -> "section" }) { i, s -> Box(Modifier.appear(i + 1)) { Cols(s.name, "${s.correct}", "${s.wrong}", "${s.blank}", f(s.netScore)) } }
        item(key = "delete-exam", contentType = "actions") {
            Spacer(Modifier.height(12.dp))
            OutlinedButton({ onDelete(e) }, Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Delete, null); Spacer(Modifier.width(8.dp)); Text(tr("Delete this exam"))
            }
        }
    }
}

@Composable private fun Cols(a: String, b: String, c: String, d: String, e: String, bold: Boolean = false) {
    val w = if (bold) FontWeight.Bold else FontWeight.Normal
    Row(Modifier.fillMaxWidth()) {
        Text(a, Modifier.weight(3f), fontWeight = w)
        listOf(b, c, d).forEach { Text(it, Modifier.weight(1f), fontWeight = w) }
        Text(e, Modifier.weight(1.5f), fontWeight = w)
    }
}
