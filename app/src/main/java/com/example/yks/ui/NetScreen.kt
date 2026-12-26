package com.example.yks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.yks.data.*

private class Ders(val name: String, val max: Int, val hue: Float)
private val DERSLER = listOf(
    Ders("Türkçe", 40, 330f), Ders("Sosyal Bilimler", 20, 35f), Ders("Temel Matematik", 40, 215f), Ders("Fen Bilimleri", 20, 120f),
    Ders("Matematik", 40, 215f), Ders("Fizik", 14, 250f), Ders("Kimya", 13, 190f), Ders("Biyoloji", 13, 120f),
)
private val entries = mutableStateMapOf<String, String>()   // kept while the app is open

private fun value(key: String) = entries[key]?.toIntOrNull() ?: 0

@Composable
fun NetScreen() {
    if (LocalWide.current) Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.8f).verticalScroll(rememberScrollState()).padding(top = LocalTopRoom.current, bottom = bottomRoom())) { Subjects() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = LocalTopRoom.current, bottom = bottomRoom())) { Result() }
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = LocalTopRoom.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Result()
        Subjects()
        Spacer(Modifier.height(bottomRoom()))
    }
}

@Composable
private fun Subjects() = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    DERSLER.forEachIndexed { i, ders ->
        if (i == 0 || i == 4) AppleSectionHeader(if (i == 0) "TYT" else "AYT")
        SubjectCard(i, ders)
    }
}

/** Reads only its own two entries, so typing in one subject doesn't recompose the other seven cards. */
@Composable
private fun SubjectCard(i: Int, ders: Ders) {
    val look = LocalLook.current
    val correct = value("d$i"); val wrong = value("y$i")
    val score = net(correct, wrong)
    val color = Color.hsv(ders.hue, if (look.dark) 0.58f else 0.72f, if (look.dark) 0.92f else 0.76f)
    AppleCard(Modifier.fillMaxWidth(), radius = 20.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${ders.name}  (${ders.max} ${tr("questions")})", style = MaterialTheme.typography.titleMedium)
                Text("${tr("Net")} ${num(score)}", style = MaterialTheme.typography.labelLarge, color = color)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(tr("Correct"), "d$i", ders.max - wrong, Modifier.weight(1f))
                Field(tr("Wrong"), "y$i", ders.max - correct, Modifier.weight(1f))
            }
            AppleProgressBar((score / ders.max).toFloat().coerceIn(0f, 1f), height = 6.dp, color = color)
        }
    }
}

@Composable
private fun Field(label: String, key: String, max: Int, modifier: Modifier) = OutlinedTextField(
    value = entries[key] ?: "",
    onValueChange = { s ->
        val digits = s.filter { it.isDigit() }.take(3)
        entries[key] = digits.toIntOrNull()?.coerceAtMost(max)?.toString() ?: ""
    },
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    label = { Text(label) }, singleLine = true,
    textStyle = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

@Composable
private fun Result() {
    val look = LocalLook.current
    val nets = DERSLER.indices.map { net(value("d$it"), value("y$it")) }
    AppleCard(Modifier.fillMaxWidth(), radius = 24.dp) {
        val diploma = entries["obp"]?.toDoubleOrNull()
        val score = sayScore(nets, diploma)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(tr("Estimated SAY score"), style = MaterialTheme.typography.labelLarge, color = look.label2)
                TextButton(onClick = { entries.clear() }) { Text(tr("Clear")) }
            }
            Text(num(score), style = MaterialTheme.typography.displaySmall, color = look.accent)
            Text("${tr("Estimated rank")}: ${sayRank(score)?.let { String.format(LocalLang.current.locale, "~%,d", it) } ?: "—"}", style = MaterialTheme.typography.bodyMedium)
            AppleDivider()
            Text("TYT net: ${num(nets.take(4).sum())}    AYT net: ${num(nets.drop(4).sum())}", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                entries["obp"] ?: "",
                { s -> entries["obp"] = s.replace(',', '.').filter { it.isDigit() || it == '.' }.take(5) },
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                label = { Text(tr("Diploma grade (50–100, optional)")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Text(tr("Rough estimate from 2026 data. Real score and rank change every year."), style = MaterialTheme.typography.bodySmall, color = look.label2)
            Text("Net = ${tr("Correct")} − ${tr("Wrong")} ÷ 4", style = MaterialTheme.typography.bodySmall, color = look.label2)
        }
    }
}
