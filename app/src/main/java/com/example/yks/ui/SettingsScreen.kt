package com.example.yks.ui
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import java.time.LocalDate

@Composable
fun SettingsScreen(
    mode: InputMode, onMode: (InputMode) -> Unit, hue: Float, onHue: (Float) -> Unit, dark: Boolean, onDark: (Boolean) -> Unit,
    lang: Lang, onLang: (Lang) -> Unit, cur: String, onCur: (String) -> Unit, clock24: Boolean, onClock24: (Boolean) -> Unit,
    dailyQuestionGoal: Int = 100, onDailyQuestionGoal: (Int) -> Unit = {},
    dailyStudyMinutesGoal: Int = 120, onDailyStudyMinutesGoal: (Int) -> Unit = {},
    yksDateEpochDay: Long = LocalDate.of(LocalDate.now().year + 1, 6, 20).toEpochDay(),
    onYksDateChange: (Long) -> Unit = {},
    backupStatus: String? = null,
    onExportBackup: (Uri) -> Unit = {},
    onImportBackup: (Uri) -> Unit = {},
    updateCheck: UpdateCheckResult?,
    pendingApkReady: Boolean = false,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: (String) -> Unit,
    onResumePendingInstall: () -> Unit = {}
) {
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }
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
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Goals & countdown"), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${tr("Daily question goal")}: $dailyQuestionGoal")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ onDailyQuestionGoal(dailyQuestionGoal - 10) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-") }
                    OutlinedButton({ onDailyQuestionGoal(dailyQuestionGoal + 10) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+") }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${tr("Daily study goal")}: $dailyStudyMinutesGoal ${tr("min")}")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ onDailyStudyMinutesGoal(dailyStudyMinutesGoal - 15) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-") }
                    OutlinedButton({ onDailyStudyMinutesGoal(dailyStudyMinutesGoal + 15) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+") }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${tr("YKS date")}: ${LocalDate.ofEpochDay(yksDateEpochDay)}")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ onYksDateChange(yksDateEpochDay - 1) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("-") }
                    OutlinedButton({ onYksDateChange(yksDateEpochDay + 1) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text("+") }
                }
            }
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Backup & restore"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ exportLauncher.launch("yks-tracker-backup-${LocalDate.now()}.json") }) {
                    Text(tr("Export backup"))
                }
                OutlinedButton({ importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Text(tr("Import backup"))
                }
            }
            if (backupStatus != null) {
                Text(tr(backupStatus), style = MaterialTheme.typography.bodySmall)
            }
        } }
        Glass(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
            Text(tr("Updates"), style = MaterialTheme.typography.titleMedium)
            val isBusy = updateCheck == UpdateCheckResult.Checking || updateCheck is UpdateCheckResult.Downloading
            Button(
                onClick = onCheckUpdates,
                enabled = !isBusy,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                if (updateCheck == UpdateCheckResult.Checking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(tr(if (updateCheck == UpdateCheckResult.Checking) "Checking..." else "Check for updates"))
            }
            if (pendingApkReady) {
                TextButton(onClick = onResumePendingInstall) {
                    Text(tr("Install downloaded update"))
                }
            }
            when (val state = updateCheck) {
                UpdateCheckResult.UpToDate -> Text(tr("You're up to date."), Modifier.padding(top = 8.dp))
                is UpdateCheckResult.Downloading -> {
                    Text(
                        if (state.percent != null) "${tr("Downloading update...")} ${state.percent}%" else tr("Downloading update..."),
                        Modifier.padding(top = 8.dp)
                    )
                    if (state.percent != null) {
                        LinearProgressIndicator(
                            progress = { state.percent / 100f },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    Text("${tr("Update available")}: ${state.version}", Modifier.padding(top = 8.dp))
                    TextButton(onClick = { onInstallUpdate(state.apkUrl) }) {
                        Text(tr("Download update"))
                    }
                }
                UpdateCheckResult.InvalidVersion ->
                    Text(
                        tr("Couldn't check for updates. Check your connection and try again."),
                        Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                is UpdateCheckResult.Failed ->
                    Text(
                        state.message?.takeIf { it.isNotBlank() }
                            ?.let { "${tr("Update failed")}: $it" }
                            ?: tr("Couldn't check for updates. Check your connection and try again."),
                        Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.error
                    )
                else -> Unit
            }
        } }
    }
}
