package com.example.yks.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
private fun fmt(d: Double) = String.format(java.util.Locale("tr"), "%.2f", d)

@Composable
fun NetScreen() {
    if (LocalWide.current) Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1.8f).verticalScroll(rememberScrollState())) { Subjects() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Result() }
    } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Result()
        Subjects()
        Spacer(Modifier.height(180.dp))   // room to scroll above the radial menu
    }
}

@Composable
private fun Subjects() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    DERSLER.forEachIndexed { i, ders ->
        if (i == 0 || i == 4) Text(if (i == 0) "TYT" else "AYT", color = LocalLook.current.accent, fontWeight = FontWeight.Bold)
        SubjectCard(i, ders)
    }
}

/** Reads only its own two entries, so typing in one subject doesn't recompose the other seven cards. */
@Composable
private fun SubjectCard(i: Int, ders: Ders) {
    val correct = value("d$i"); val wrong = value("y$i")
    val score = net(correct, wrong)
    val color = Color.hsv(ders.hue, 0.7f, 0.75f)
    Glass(Modifier.fillMaxWidth(), radius = 20.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${ders.name}  (${ders.max} ${tr("questions")})", fontWeight = FontWeight.SemiBold)
                Text("Net ${fmt(score)}", fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(tr("Correct"), "d$i", ders.max - wrong, Modifier.weight(1f))
                Field(tr("Wrong"), "y$i", ders.max - correct, Modifier.weight(1f))
            }
            LinearProgressIndicator(progress = { (score / ders.max).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(), color = color, trackColor = color.copy(alpha = 0.15f))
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
    modifier = modifier, label = { Text(label) }, singleLine = true,
    textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

@Composable
private fun Result() {
    val nets = DERSLER.indices.map { net(value("d$it"), value("y$it")) }
    Glass(Modifier.fillMaxWidth(), radius = 24.dp) {
        val diploma = entries["obp"]?.toDoubleOrNull()
        val score = sayScore(nets, diploma)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(tr("Estimated SAY score"))
                TextButton(onClick = { entries.clear() }) { Text(tr("Clear")) }
            }
            Text(fmt(score), style = MaterialTheme.typography.displayMedium, color = LocalLook.current.accent, fontWeight = FontWeight.Bold)
            Text("${tr("Estimated rank")}: ${sayRank(score)?.let { "~%,d".format(it) } ?: "—"}")
            Text("TYT net: ${fmt(nets.take(4).sum())}    AYT net: ${fmt(nets.drop(4).sum())}", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(entries["obp"] ?: "", { s -> entries["obp"] = s.replace(',', '.').filter { it.isDigit() || it == '.' }.take(5) },
                Modifier.fillMaxWidth(), label = { Text(tr("Diploma grade (50–100, optional)")) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Text(tr("Rough estimate from 2026 data. Real score and rank change every year."), style = MaterialTheme.typography.bodySmall)
            Text("Net = ${tr("Correct")} − ${tr("Wrong")} ÷ 4", style = MaterialTheme.typography.bodySmall)
        }
    }
}
