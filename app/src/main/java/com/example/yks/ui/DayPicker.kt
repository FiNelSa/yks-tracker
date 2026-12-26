package com.example.yks.ui

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

/** Building a formatter costs far more than using it, and lists show a date in every row, so each one is built once. */
private val formatters = ConcurrentHashMap<Pair<String, Lang>, DateTimeFormatter>()
private fun formatter(pattern: String, lang: Lang): DateTimeFormatter =
    formatters.getOrPut(pattern to lang) { DateTimeFormatter.ofPattern(pattern, lang.locale) }

@Composable
fun dayText(day: LocalDate): String = day.format(formatter("d MMM yyyy", LocalLang.current))

@Composable
fun shortDay(day: LocalDate): String = day.format(formatter("d MMM", LocalLang.current))

/** Day and time of an exam or backup, in the phone's time zone. */
fun examDay(ms: Long, lang: Lang): String =
    formatter("d MMM yyyy, HH:mm", lang).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))
@Composable fun examDay(ms: Long): String = examDay(ms, LocalLang.current)

/** Calendar dialog for one day. The Material picker counts in UTC, so days are converted there and back in UTC. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerDialog(day: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr("Cancel")) } }
    ) {
        DatePicker(state = state, showModeToggle = false)
    }
}
