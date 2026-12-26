package com.example.yks.ui
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.yks.data.*

/** Lesson name in the app language (stored names are Turkish). */
@Composable
fun lessonText(lesson: String): String = if (LocalLang.current == Lang.EN) LESSON_EN[lesson] ?: lesson else lesson

/**
 * Shown when "Start studying" is tapped: TYT / AYT / Exam / Paragraph.
 * TYT and AYT open a second step with that exam's lessons; Exam asks TYT or AYT.
 * onPick gets the stored key ("TYT|Türkçe", "EXAM|AYT", "PARAGRAPH", ...).
 */
@Composable
fun LessonPickerDialog(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val look = LocalLook.current
    var group by remember { mutableStateOf<String?>(null) }   // null = first step; "TYT" / "AYT" / "EXAM" once chosen
    val lessons = when (group) { "TYT" -> TYT_LESSONS; "AYT" -> AYT_LESSONS; else -> emptyList() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = look.solid,
        title = {
            Text(when (group) {
                null -> tr("What are you studying?")
                "EXAM" -> "${tr("Exam")} · ${tr("Which exam?")}"
                else -> "$group · ${tr("Choose a lesson")}"
            }, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (group) {
                    null -> {
                        FilledTonalButton({ group = "TYT" }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text("TYT") }
                        FilledTonalButton({ group = "AYT" }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text("AYT") }
                        FilledTonalButton({ group = "EXAM" }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text(tr("Exam")) }
                        FilledTonalButton({ onPick(LESSON_PARAGRAPH) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text(tr("Paragraph")) }
                    }
                    "EXAM" -> {
                        FilledTonalButton({ onPick("$LESSON_EXAM|TYT") }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text("TYT") }
                        FilledTonalButton({ onPick("$LESSON_EXAM|AYT") }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text("AYT") }
                    }
                    else -> lessons.forEach { lesson ->
                        FilledTonalButton({ onPick("$group|$lesson") }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(50)) { Text(lessonText(lesson)) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ if (group == null) onDismiss() else group = null }) { Text(tr(if (group == null) "Cancel" else "Back")) } }
    )
}