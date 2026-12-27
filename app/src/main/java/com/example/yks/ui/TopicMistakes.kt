package com.example.yks.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.yks.data.LoggedRow
import com.example.yks.data.Outcome
import com.example.yks.data.Section
import com.example.yks.data.Topic

/** Exam questions of one topic that were answered wrong or left blank. */
data class MistakeCount(val wrong: Int = 0, val blank: Int = 0) {
    operator fun plus(o: MistakeCount) = MistakeCount(wrong + o.wrong, blank + o.blank)
    val total get() = wrong + blank
}

/** Counts per topic id. Learned questions still count, because this shows how often a topic went wrong. */
fun topicMistakes(rows: List<LoggedRow>): Map<String, MistakeCount> =
    rows.filter { it.topicId != null }.groupBy { it.topicId!! }.mapValues { (_, l) ->
        val wrong = l.count { it.outcome == Outcome.WRONG }
        MistakeCount(wrong, l.size - wrong)
    }

/** This subject's topics with mistakes, most wrong answers first. */
fun Section.mistakes(counts: Map<String, MistakeCount>): List<Pair<String, MistakeCount>> =
    topics.mapNotNull { t -> counts[t.id]?.let { t.name to it } }
        .sortedWith(compareByDescending<Pair<String, MistakeCount>> { it.second.wrong }.thenByDescending { it.second.blank })

fun Section.mistakeTotal(counts: Map<String, MistakeCount>): MistakeCount =
    topics.fold(MistakeCount()) { sum, t -> sum + (counts[t.id] ?: MistakeCount()) }

/** "3 wrong · 1 blank"; shows nothing without mistakes. */
@Composable
fun MistakeCountText(count: MistakeCount, modifier: Modifier = Modifier) {
    if (count.total == 0) return
    val look = LocalLook.current
    val parts = listOfNotNull(
        if (count.wrong > 0) "${count.wrong} ${tr("wrong")}" else null,
        if (count.blank > 0) "${count.blank} ${tr("blank")}" else null
    )
    Text(parts.joinToString(" · "), modifier, style = MaterialTheme.typography.labelMedium, maxLines = 1,
        color = if (count.wrong > 0) look.danger else look.label2)
}

/** Asks which topic a logged question belongs to. One tap picks; [onSkip] leaves it without a topic. */
@Composable
fun TopicPickerDialog(title: String, topics: List<Topic>, onPick: (String) -> Unit, onSkip: () -> Unit) = AlertDialog(
    onDismissRequest = onSkip,
    containerColor = LocalLook.current.solid,
    title = {
        Column {
            Text(tr("Which topic?"), style = MaterialTheme.typography.titleLarge)
            Text(title, style = MaterialTheme.typography.bodySmall, color = LocalLook.current.label2)
        }
    },
    text = {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            itemsIndexed(topics, key = { _, t -> t.id }) { i, topic ->
                if (i > 0) AppleDivider()
                Text(topic.name, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPick(topic.id) }
                    .padding(horizontal = 4.dp, vertical = 14.dp), style = MaterialTheme.typography.bodyLarge, color = LocalLook.current.text)
            }
        }
    },
    confirmButton = { TextButton(onSkip) { Text(tr("Skip for now")) } }
)
