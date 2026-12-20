package com.example.yks.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.yks.data.UpdateCheckResult

@Composable
fun SettingsScreen(
    mode: InputMode, onMode: (InputMode) -> Unit, hue: Float, onHue: (Float) -> Unit, dark: Boolean, onDark: (Boolean) -> Unit,
    lang: Lang, onLang: (Lang) -> Unit, cur: String, onCur: (String) -> Unit, clock24: Boolean, onClock24: (Boolean) -> Unit,
    updateCheck: UpdateCheckResult?, onCheckUpdates: () -> Unit, onInstallUpdate: (String) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Language"), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Lang.values().forEach { l -> FilterChip(l == lang, { onLang(l) }, { Text(l.label) }) }
            }
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Topic set"), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(cur == "maarif", { onCur("maarif") }, { Text(tr("Maarif topics")) })
                FilterChip(cur == "classic", { onCur("classic") }, { Text(tr("Old YKS topics")) })
            }
            Text(tr("Old YKS = the topic lists before Maarif"), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Appearance"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                listOf(210f, 18f, 145f, 270f, 340f).forEach { h ->
                    Box(Modifier.size(40.dp).background(Look(h, false).accent, CircleShape)
                        .border(if (kotlin.math.abs(h - hue) < 1f) 3.dp else 1.dp, Color.White, CircleShape).clickable { onHue(h) })
                }
            }
            Text(tr("Custom colour"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
            Slider(hue, onHue, valueRange = 0f..360f)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("Dark mode")); Switch(dark, onDark) }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(tr("24-hour clock")); Switch(clock24, onClock24) }
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Add exam input"), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InputMode.values().forEach { m -> FilterChip(m == mode, { onMode(m) }, { Text(tr(m.label)) }) }
            }
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Updates"), style = MaterialTheme.typography.titleMedium)
            Button(
                onClick = onCheckUpdates,
                enabled = updateCheck != UpdateCheckResult.Checking,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                if (updateCheck == UpdateCheckResult.Checking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(tr(if (updateCheck == UpdateCheckResult.Checking) "Checking..." else "Check for updates"))
            }
            when (val state = updateCheck) {
                UpdateCheckResult.UpToDate -> Text(tr("You're up to date."), Modifier.padding(top = 8.dp))
                is UpdateCheckResult.UpdateAvailable -> {
                    Text("${tr("Update available")}: ${state.version}", Modifier.padding(top = 8.dp))
                    TextButton(onClick = { onInstallUpdate(state.apkUrl) }) {
                        Text(tr("Download update"))
                    }
                }
                UpdateCheckResult.InvalidVersion, UpdateCheckResult.Failed ->
                    Text(
                        tr("Couldn't check for updates. Check your connection and try again."),
                        Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                else -> Unit
            }
        } }
    }
}
