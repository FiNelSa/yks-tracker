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
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun dayText(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMM yyyy", LocalLang.current.locale))

@Composable
fun shortDay(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMM", LocalLang.current.locale))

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
