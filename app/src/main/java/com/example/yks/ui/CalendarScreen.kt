package com.example.yks.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.yks.data.LESSON_EXAM
import com.example.yks.data.LESSON_PARAGRAPH
import com.example.yks.data.StudySession
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Study seconds per calendar day; a session that runs past midnight is split between the two days. */
fun studySecondsByDay(sessions: List<StudySession>): Map<LocalDate, Long> {
    val zone = ZoneId.systemDefault(); val out = HashMap<LocalDate, Long>()
    for (s in sessions) {
        var start = Instant.ofEpochMilli(s.startMs).atZone(zone)
        val end = Instant.ofEpochMilli(s.endMs).atZone(zone)
        while (start.isBefore(end)) {
            val dayEnd = start.toLocalDate().plusDays(1).atStartOfDay(zone)
            val stop = if (end.isBefore(dayEnd)) end else dayEnd
            out[start.toLocalDate()] = (out[start.toLocalDate()] ?: 0L) + Duration.between(start, stop).seconds
            start = stop
        }
    }
    return out
}

/** Same split as above, but per lesson key (see StudyLessons.kt). */
fun studySecondsByDayLesson(sessions: List<StudySession>): Map<LocalDate, Map<String, Long>> {
    val zone = ZoneId.systemDefault(); val out = HashMap<LocalDate, MutableMap<String, Long>>()
    for (s in sessions) {
        var start = Instant.ofEpochMilli(s.startMs).atZone(zone)
        val end = Instant.ofEpochMilli(s.endMs).atZone(zone)
        while (start.isBefore(end)) {
            val dayEnd = start.toLocalDate().plusDays(1).atStartOfDay(zone)
            val stop = if (end.isBefore(dayEnd)) end else dayEnd
            val day = out.getOrPut(start.toLocalDate()) { HashMap() }
            day[s.lesson] = (day[s.lesson] ?: 0L) + Duration.between(start, stop).seconds
            start = stop
        }
    }
    return out
}

@Composable fun lessonLabel(key: String): String = when {
    key == LESSON_EXAM -> tr("Exam")
    key.startsWith("$LESSON_EXAM|") -> "${tr("Exam")} · ${key.substringAfter('|')}"
    key == LESSON_PARAGRAPH -> tr("Paragraph")
    key.contains('|') -> "${key.substringBefore('|')} · ${lessonText(key.substringAfter('|'))}"
    else -> tr("Other")
}

fun examsByDay(exams: List<ExamStat>): Map<LocalDate, List<ExamStat>> =
    exams.groupBy { Instant.ofEpochMilli(it.date).atZone(ZoneId.systemDefault()).toLocalDate() }

@Composable fun durText(sec: Long): String {
    val h = sec / 3600; val m = sec % 3600 / 60
    return if (h > 0) "$h${tr("h")} $m${tr("min")}" else "$m${tr("min")}"
}
@Composable private fun durShort(sec: Long): String {
    val h = sec / 3600; val m = sec % 3600 / 60
    return if (h > 0) "$h${tr("h")}${"%02d".format(m)}" else "$m${tr("min")}"
}

/** Month grid: each day shows its study time (darker = more), solved questions and a dot if an exam was taken. Tap a day for details. */
@Composable
fun CalendarScreen(study: Map<LocalDate, Long>, lessons: Map<LocalDate, Map<String, Long>>, exams: Map<LocalDate, List<ExamStat>>,
                   questions: Map<LocalDate, Map<String, Int>>) {
    val locale = if (LocalLang.current == Lang.TR) Locale("tr") else Locale.ENGLISH
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    if (LocalWide.current) {
        Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1.5f).verticalScroll(rememberScrollState()).padding(top = LocalTopRoom.current, bottom = bottomRoom())) {
                MonthPanel(month, { month = it }, selected, { selected = it }, study, questions, exams, locale)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = LocalTopRoom.current, bottom = bottomRoom())) {
                DayPanel(selected, study[selected] ?: 0L, lessons[selected].orEmpty(), questions[selected].orEmpty(), exams[selected].orEmpty(), locale)
            }
        }
    } else {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = LocalTopRoom.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MonthPanel(month, { month = it }, selected, { selected = it }, study, questions, exams, locale)
            DayPanel(selected, study[selected] ?: 0L, lessons[selected].orEmpty(), questions[selected].orEmpty(), exams[selected].orEmpty(), locale)
            Spacer(Modifier.height(bottomRoom()))
        }
    }
}

@Composable
private fun MonthPanel(month: YearMonth, onMonth: (YearMonth) -> Unit, selected: LocalDate, onSelect: (LocalDate) -> Unit,
                       study: Map<LocalDate, Long>, questions: Map<LocalDate, Map<String, Int>>, exams: Map<LocalDate, List<ExamStat>>, locale: Locale) {
    val offset = month.atDay(1).dayOfWeek.value - 1               // weeks start on Monday
    val days = month.lengthOfMonth(); val rows = (offset + days + 6) / 7
    val today = LocalDate.now()
    val total = remember(study, month) { study.filterKeys { YearMonth.from(it) == month }.values.sum() }
    val look = LocalLook.current
    AppleCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                IconButton({ onMonth(month.minusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = look.accent) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.uppercase(locale) }} ${month.year}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("${tr("Study time")}: ${durText(total)}", style = MaterialTheme.typography.bodySmall, color = look.label2)
                }
                IconButton({ onMonth(month.plusMonths(1)) }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = look.accent) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp)) {
                DayOfWeek.values().forEach { d ->
                    Text(
                        d.getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
                        Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = look.label2
                    )
                }
            }
            repeat(rows) { r ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { c ->
                        val n = r * 7 + c - offset + 1
                        if (n in 1..days) {
                            val date = month.atDay(n)
                            DayCell(date, study[date] ?: 0L, questions[date]?.values?.sum() ?: 0, exams[date]?.size ?: 0, date == selected, date == today, { onSelect(date) }, Modifier.weight(1f))
                        } else Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, secs: Long, questionCount: Int, examCount: Int, selected: Boolean, today: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(14.dp)
    val heat = (secs / (4f * 3600f)).coerceIn(0f, 1f)                 // 4h of study = darkest
    Column(modifier.padding(2.dp).aspectRatio(0.78f).clip(shape).background(look.accent.copy(alpha = 0.06f + 0.34f * heat))
        .then(if (selected) Modifier.border(2.dp, look.accent, shape) else if (today) Modifier.border(1.dp, look.accent.copy(alpha = 0.7f), shape) else Modifier)
        .clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelLarge, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal)
        Text(if (secs >= 60) durShort(secs) else "", fontSize = 9.sp, maxLines = 1, softWrap = false)
        Text(if (questionCount > 0) "$questionCount ${tr("Q")}" else "", fontSize = 9.sp, maxLines = 1, softWrap = false)
        Box(Modifier.size(6.dp).background(if (examCount > 0) look.accent2 else Color.Transparent, CircleShape))
    }
}

@Composable
private fun DayPanel(day: LocalDate, secs: Long, lessonSecs: Map<String, Long>, solved: Map<String, Int>, dayExams: List<ExamStat>, locale: Locale) {
    val look = LocalLook.current
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEEE, d MMMM", locale) }
    AppleCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(day.format(dayFormatter), style = MaterialTheme.typography.titleMedium)
            AppleDivider()
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(tr("Study time"), color = look.label2)
                Text(durText(secs), style = MaterialTheme.typography.titleMedium, color = look.accent)
            }
            val byLesson = lessonSecs.entries.filter { it.value >= 60 }.sortedByDescending { it.value }
            if (byLesson.isNotEmpty()) {
                AppleDivider()
                Text(tr("By lesson"), style = MaterialTheme.typography.labelMedium, color = look.label2)
                byLesson.forEach { e ->
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(lessonLabel(e.key), style = MaterialTheme.typography.bodyMedium)
                        Text(durText(e.value), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            AppleDivider()
            Text(tr("Solved questions"), style = MaterialTheme.typography.labelMedium, color = look.label2)
            val solvedByLesson = solved.entries.filter { it.value > 0 }.sortedByDescending { it.value }
            if (solvedByLesson.isEmpty()) Text(tr("No questions solved on this day"), style = MaterialTheme.typography.bodySmall, color = look.label2)
            solvedByLesson.forEach { e ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(lessonLabel(e.key), style = MaterialTheme.typography.bodyMedium)
                    Text("${e.value}", style = MaterialTheme.typography.labelMedium, color = look.accent)
                }
            }
            AppleDivider()
            Text(tr("Exams"), style = MaterialTheme.typography.labelMedium, color = look.label2)
            if (dayExams.isEmpty()) Text(tr("No exams on this day"), style = MaterialTheme.typography.bodySmall, color = look.label2)
            dayExams.forEach { e ->
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(e.label, style = MaterialTheme.typography.bodyMedium)
                    Text("${tr("Net")} ${num(e.netScore)}", style = MaterialTheme.typography.labelMedium, color = look.accent2)
                }
            }
        }
    }
}