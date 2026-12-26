package com.example.yks.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.yks.data.UpdateCheckResult
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    mode: InputMode, onMode: (InputMode) -> Unit,
    hue: Float, onHue: (Float) -> Unit,
    bgHue: Float = (hue + 28f) % 360f, onBgHue: (Float) -> Unit = {},
    bgTint: Float = 0.48f, onBgTint: (Float) -> Unit = {},
    glassOpacity: Float = 0.55f, onGlassOpacity: (Float) -> Unit = {},
    onPreset: (ColorPreset) -> Unit = { onHue(it.accentHue); onBgHue(it.bgHue); onBgTint(it.bgTint) },
    onResetColors: () -> Unit = {},
    dark: Boolean, onDark: (Boolean) -> Unit,
    lang: Lang, onLang: (Lang) -> Unit,
    cur: String, onCur: (String) -> Unit,
    clock24: Boolean, onClock24: (Boolean) -> Unit,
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
    val look = LocalLook.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }
    val hueBrush = remember {
        Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f % 360f, 0.85f, 0.95f) })
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // --- Appearance & Liquid Glass Studio ---
        AppleSectionHeader(tr("Colors & Liquid Glass"))
        AppleCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live Liquid Glass preview banner
                Glass(Modifier.fillMaxWidth(), radius = 18.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tr("Liquid Glass"), style = MaterialTheme.typography.titleMedium)
                            Text(tr("Live preview"), style = MaterialTheme.typography.bodySmall, color = look.label2)
                        }
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(look.accent)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(tr("Accent"), style = MaterialTheme.typography.labelMedium, color = look.onAccent)
                        }
                    }
                }

                // Curated presets
                Text(tr("Presets"), style = MaterialTheme.typography.labelLarge, color = look.label2)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    APPLE_COLOR_PRESETS.forEach { preset ->
                        val preview = Look(preset.accentHue, dark, preset.bgHue, preset.bgTint, glassOpacity)
                        val selected = abs(hue - preset.accentHue) < 2f && abs(bgTint - preset.bgTint) < 0.05f
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { onPreset(preset) }
                        ) {
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(preview.accent, preview.accent2)))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) look.text else Color.White.copy(alpha = 0.7f),
                                        shape = CircleShape
                                    )
                            )
                            Text(tr(preset.name), style = MaterialTheme.typography.labelSmall, color = if (selected) look.text else look.label2)
                        }
                    }
                }

                AppleDivider()

                // Primary Accent Hue
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(tr("Accent color"), style = MaterialTheme.typography.bodyMedium)
                        Text("${hue.toInt()}°", style = MaterialTheme.typography.bodySmall, color = look.label2)
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(hueBrush))
                    Slider(value = hue, onValueChange = onHue, valueRange = 0f..360f)
                }

                // Secondary Glow Hue
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(tr("Ambient glow color"), style = MaterialTheme.typography.bodyMedium)
                        Text("${bgHue.toInt()}°", style = MaterialTheme.typography.bodySmall, color = look.label2)
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(hueBrush))
                    Slider(value = bgHue, onValueChange = onBgHue, valueRange = 0f..360f)
                }

                // Background Tint Strength
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(tr("Background tint"), style = MaterialTheme.typography.bodyMedium)
                        Text("${(bgTint * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = look.label2)
                    }
                    Slider(value = bgTint, onValueChange = onBgTint, valueRange = 0f..1f)
                }

                // Glass Opacity (Clear <-> Regular <-> Frosted)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(tr("Glass opacity"), style = MaterialTheme.typography.bodyMedium)
                        val modeLabel = when {
                            glassOpacity < 0.30f -> tr("Transparent")
                            glassOpacity < 0.72f -> tr("Regular")
                            else -> tr("Frosted")
                        }
                        Text("$modeLabel · ${(glassOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = look.label2)
                    }
                    Slider(value = glassOpacity, onValueChange = onGlassOpacity, valueRange = 0f..1f)
                }

                AppleDivider()

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(tr("Dark mode"), style = MaterialTheme.typography.bodyLarge)
                    Switch(dark, onDark)
                }
                AppleDivider()
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(tr("24-hour clock"), style = MaterialTheme.typography.bodyLarge)
                    Switch(clock24, onClock24)
                }
                TextButton(onClick = onResetColors, modifier = Modifier.align(Alignment.End)) {
                    Text(tr("Reset colors"))
                }
            }
        }

        // --- Language & Curriculum ---
        AppleSectionHeader(tr("General"))
        AppleCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Language"), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Lang.values().forEach { l -> FilterChip(l == lang, { onLang(l) }, { Text(l.label) }, shape = RoundedCornerShape(50)) }
                    }
                }
                AppleDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Topic set"), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(cur == "maarif", { onCur("maarif") }, { Text(tr("Maarif topics")) }, shape = RoundedCornerShape(50))
                        FilterChip(cur == "classic", { onCur("classic") }, { Text(tr("Old YKS topics")) }, shape = RoundedCornerShape(50))
                    }
                    Text(tr("Old YKS = the topic lists before Maarif"), style = MaterialTheme.typography.bodySmall, color = look.label2)
                }
                AppleDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Add exam input"), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InputMode.values().forEach { m -> FilterChip(m == mode, { onMode(m) }, { Text(tr(m.label)) }, shape = RoundedCornerShape(50)) }
                    }
                }
            }
        }

        // --- Goals & Countdown ---
        AppleSectionHeader(tr("Goals & countdown"))
        AppleCard(Modifier.fillMaxWidth()) {
            val focusManager = LocalFocusManager.current
            var showDatePicker by remember { mutableStateOf(false) }

            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NumberSettingRow(
                    label = tr("Daily question goal"),
                    value = dailyQuestionGoal,
                    onCommit = onDailyQuestionGoal,
                    onDone = { focusManager.clearFocus() }
                )
                AppleDivider()
                NumberSettingRow(
                    label = tr("Daily study goal"),
                    value = dailyStudyMinutesGoal,
                    suffix = tr("min"),
                    onCommit = onDailyStudyMinutesGoal,
                    onDone = { focusManager.clearFocus() }
                )
                AppleDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDatePicker = true }
                        .padding(vertical = 4.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically
                ) {
                    Text(tr("YKS date"), style = MaterialTheme.typography.bodyLarge)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(look.fill)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            LocalDate.ofEpochDay(yksDateEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy", LocalLang.current.locale)),
                            style = MaterialTheme.typography.labelLarge,
                            color = look.accent
                        )
                    }
                }
            }

            if (showDatePicker) {
                val initialMillis = LocalDate.ofEpochDay(yksDateEpochDay)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
                val dateState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(onClick = {
                            dateState.selectedDateMillis?.let { millis ->
                                val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                                onYksDateChange(picked.toEpochDay())
                            }
                            showDatePicker = false
                        }) { Text(tr("Save")) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text(tr("Cancel")) }
                    }
                ) {
                    DatePicker(state = dateState, showModeToggle = false)
                }
            }
        }

        // --- Backup & Restore ---
        AppleSectionHeader(tr("Backup & restore"))
        AppleCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        { exportLauncher.launch("yks-tracker-backup-${LocalDate.now()}.zip") },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("Export backup"), maxLines = 1) }
                    OutlinedButton(
                        { importLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("Import backup"), maxLines = 1) }
                }
                if (backupStatus != null) {
                    Text(tr(backupStatus), style = MaterialTheme.typography.bodySmall, color = look.label2)
                }
            }
        }

        // --- Updates ---
        AppleSectionHeader(tr("Updates"))
        AppleCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val isBusy = updateCheck == UpdateCheckResult.Checking || updateCheck is UpdateCheckResult.Downloading
                Button(
                    onClick = onCheckUpdates,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (updateCheck == UpdateCheckResult.Checking) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = look.onAccent)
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
                    UpdateCheckResult.UpToDate -> Text(tr("You're up to date."), style = MaterialTheme.typography.bodySmall, color = look.label2)
                    is UpdateCheckResult.Downloading -> {
                        Text(
                            if (state.percent != null) "${tr("Downloading update...")} ${state.percent}%" else tr("Downloading update..."),
                            style = MaterialTheme.typography.bodySmall
                        )
                        AppleProgressBar((state.percent ?: 0) / 100f)
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        Text("${tr("Update available")}: ${state.version}", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onInstallUpdate(state.apkUrl) }) {
                            Text(tr("Download update"))
                        }
                    }
                    UpdateCheckResult.InvalidVersion ->
                        Text(
                            tr("Couldn't check for updates. Check your connection and try again."),
                            style = MaterialTheme.typography.bodySmall,
                            color = look.danger
                        )
                    is UpdateCheckResult.Failed ->
                        Text(
                            state.message?.takeIf { it.isNotBlank() }
                                ?.let { "${tr("Update failed")}: $it" }
                                ?: tr("Couldn't check for updates. Check your connection and try again."),
                            style = MaterialTheme.typography.bodySmall,
                            color = look.danger
                        )
                    else -> Unit
                }
            }
        }
        Spacer(Modifier.height(92.dp))
    }
}

@Composable
private fun NumberSettingRow(
    label: String,
    value: Int,
    suffix: String? = null,
    onCommit: (Int) -> Unit,
    onDone: () -> Unit
) {
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) {
        if (!focused && text.toIntOrNull() != value) text = value.toString()
    }
    Row(
        Modifier.fillMaxWidth(),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }
                if (digits.length <= 4) text = digits
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            textStyle = MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.End),
            suffix = suffix?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                val parsed = text.toIntOrNull()
                if (parsed != null) onCommit(parsed) else text = value.toString()
                onDone()
            }),
            modifier = Modifier
                .width(if (suffix != null) 128.dp else 96.dp)
                .onFocusChanged { state ->
                    if (focused && !state.isFocused) {
                        val parsed = text.toIntOrNull()
                        if (parsed != null) onCommit(parsed) else text = value.toString()
                    }
                    focused = state.isFocused
                }
        )
    }
}
