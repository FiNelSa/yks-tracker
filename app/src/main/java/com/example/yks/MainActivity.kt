package com.example.yks
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.SoundEffectConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.content.edit
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.*
import java.time.LocalDate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import androidx.room.withTransaction
import com.example.yks.data.*
import com.example.yks.ui.*
import org.json.JSONException
import java.io.IOException
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Menu (radial wheel on phones, side rail on tablets). To add one: a line here and a branch in the `when` below. */
private enum class Tab(val title: String, val icon: ImageVector) {
    STATS("Stats", Icons.Default.Home), ADD("Add Exam", Icons.Default.Add), NET("Net Calculator", Icons.Default.List),
    TOPICS("Topics", Icons.Default.CheckCircle), TODO("To-do", Icons.Default.Edit), CLOCK("Clock", ClockIcon),
    CALENDAR("Calendar", Icons.Default.DateRange), SETTINGS("Settings", Icons.Default.Settings)
}
/** What is on screen; AnimatedContent animates whenever this changes. */
private data class Screen(val tab: Tab, val examDate: Long? = null, val topicId: String? = null, val logged: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = Room.databaseBuilder(this, AppDb::class.java, "yks.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
        val prefs = getSharedPreferences("yks", MODE_PRIVATE)
        val order = listOf("tr", "hist", "geo", "phil", "rel", "math", "phy", "chem", "bio")   // Turkish, Social, Math, Science

        setContent {
            var hue by remember { mutableStateOf(prefs.getFloat("hue", 210f)) }
            var dark by remember { mutableStateOf(prefs.getBoolean("dark", false)) }
            var lang by remember { mutableStateOf(Lang.valueOf(prefs.getString("lang", "EN")!!)) }
            var cur by remember { mutableStateOf(prefs.getString("cur", "maarif")!!) }   // "maarif" or "classic"
            val tyt = remember(lang, cur) { Curriculum.sections(this@MainActivity, "TYT", cur, lang.code) }
            val topicSections = remember(lang, cur) { tyt + Curriculum.sections(this@MainActivity, "AYT_SAY", cur, lang.code) }
            val names = remember(tyt) { tyt.associate { it.id to it.name } }
            val slots = remember(tyt) { tyt.sortedBy { order.indexOf(it.id) }.flatMap { s -> (1..s.questions).map { Slot(s.id, s.name, it) } } }
            var tab by remember { mutableStateOf(Tab.STATS) }
            var openDate by remember { mutableStateOf<Long?>(null) }
            var openTopic by remember { mutableStateOf<String?>(null) }
            var exams by remember { mutableStateOf<List<ExamStat>>(emptyList()) }
            var logged by remember { mutableStateOf(0) }
            var reload by remember { mutableStateOf(0) }
            var toDelete by remember { mutableStateOf<ExamStat?>(null) }
            var showLogged by remember { mutableStateOf(false) }
            var statsLoaded by remember { mutableStateOf(false) }
            var topicsLoaded by remember { mutableStateOf(false) }
            var loggedLoaded by remember { mutableStateOf(false) }
            var todoLoaded by remember { mutableStateOf(false) }
            var loggedRows by remember { mutableStateOf<List<LoggedRow>>(emptyList()) }
            var todoNotes by remember { mutableStateOf<List<TodoNote>>(emptyList()) }
            var done by remember { mutableStateOf<Set<String>>(emptySet()) }
            // A study session survives closing the app: active = a session exists, studyStart > 0 = running (0 = paused), studyBase = seconds already banked
            var studyActive by remember { mutableStateOf(prefs.getBoolean("studyActive", false)) }
            var studyStart by remember { mutableStateOf(prefs.getLong("studyStart", 0L)) }
            var studyBase by remember { mutableStateOf(prefs.getLong("studyBase", 0L)) }
            var studyLesson by remember { mutableStateOf(prefs.getString("studyLesson", "") ?: "") }   // what the running session is spent on
            var pickLesson by remember { mutableStateOf(false) }
            var sessions by remember { mutableStateOf<List<StudySession>>(emptyList()) }
            var clock24 by remember { mutableStateOf(prefs.getBoolean("clock24", false)) }
            var updateCheck by remember { mutableStateOf<UpdateCheckResult?>(null) }
            val st = remember { ExamState(InputMode.valueOf(prefs.getString("mode", "SWIPE")!!), slots.size).also { s ->
                s.persist = { prefs.edit { putString("mode", it.name) } } } }

            LaunchedEffect(tab, reload, showLogged, lang) {
                val dao = db.dao()
                if (tab == Tab.STATS || tab == Tab.CALENDAR) {
                    exams = dao.examSectionStats().groupBy { it.examId }.values.map { rows ->
                        val first = rows.first()
                        ExamStat(first.examId, first.label, first.date, rows.mapNotNull { row ->
                            row.sectionId?.let { id ->
                                SectionStat(names[id] ?: id, row.total, row.correct, row.wrong, row.blank)
                            }
                        })
                    }
                    logged = dao.loggedCount()
                    if (!statsLoaded) { delay(450); statsLoaded = true }   // first load only, so the skeleton doesn't just flash
                }
                if (tab == Tab.CLOCK || tab == Tab.CALENDAR) sessions = dao.sessions()
                if (tab == Tab.TOPICS) { done = dao.doneTopics().toSet(); if (!topicsLoaded) { delay(250); topicsLoaded = true } }
                if (tab == Tab.TODO) { todoNotes = dao.todoNotes(); todoLoaded = true }
                if (tab == Tab.STATS && showLogged) { loggedRows = dao.logged(); loggedLoaded = true }
            }
            val open = exams.firstOrNull { it.date == openDate }.takeIf { tab == Tab.STATS }
            val topic = topicSections.firstOrNull { it.id == openTopic }.takeIf { tab == Tab.TOPICS }
            val inLogged = tab == Tab.STATS && showLogged
            BackHandler(enabled = tab != Tab.STATS || open != null || inLogged) {
                when { inLogged -> showLogged = false; open != null -> openDate = null; topic != null -> openTopic = null; else -> tab = Tab.STATS }
            }

            val studyMap = remember(sessions) { studySecondsByDay(sessions) }
            val lessonMap = remember(sessions) { studySecondsByDayLesson(sessions) }
            val examDays = remember(exams) { examsByDay(exams) }
            val saveStudy = { prefs.edit {
                putBoolean("studyActive", studyActive)
                putLong("studyStart", studyStart)
                putLong("studyBase", studyBase)
                putString("studyLesson", studyLesson)
            } }
            // Each stretch between pauses is saved as its own session row, so pauses never count as study time.
            val commitStretch = {
                val start = studyStart; val end = System.currentTimeMillis()
                if (start > 0 && end - start >= 2000) {
                    studyBase += (end - start) / 1000
                    lifecycleScope.launch { db.dao().insertSession(StudySession(startMs = start, endMs = end, lesson = studyLesson)); reload++ }
                }
            }
            val startStudy: (String) -> Unit = { lesson -> studyLesson = lesson; studyActive = true; studyBase = 0L; studyStart = System.currentTimeMillis(); saveStudy() }
            val pauseStudy = { commitStretch(); studyStart = 0L; saveStudy() }
            val resumeStudy = { studyStart = System.currentTimeMillis(); saveStudy() }
            val stopStudy = { commitStretch(); studyActive = false; studyStart = 0L; studyBase = 0L; saveStudy() }
            val checkForUpdates: () -> Unit = {
                updateCheck = UpdateCheckResult.Checking
                lifecycleScope.launch {
                    updateCheck = try {
                        @Suppress("DEPRECATION")
                        val currentVersion = packageManager.getPackageInfo(packageName, 0).versionName
                        if (currentVersion == null) {
                            UpdateCheckResult.InvalidVersion
                        } else {
                            evaluateUpdate(currentVersion, fetchLatestRelease())
                        }
                    } catch (e: IOException) {
                        UpdateCheckResult.Failed
                    } catch (e: JSONException) {
                        UpdateCheckResult.Failed
                    }
                }
            }

            AppTheme(hue, dark, lang) {
                Shell(if (inLogged) "Logged questions" else open?.label ?: topic?.name ?: tab.title,
                    open != null || topic != null || inLogged,
                    { if (inLogged) showLogged = false else if (open != null) openDate = null else openTopic = null },
                    tab, { tab = it; showLogged = false; if (it != Tab.TOPICS) openTopic = null },
                    Screen(tab, open?.date, topic?.id, inLogged),
                    barVisible = tab == Tab.STATS && open == null && !inLogged && logged > 0,
                    bar = { LoggedCount(logged) { loggedLoaded = false; showLogged = true } }) { s ->
                    when (s.tab) {
                        Tab.STATS -> {
                            val ex = exams.firstOrNull { it.date == s.examDate }
                            if (s.logged && !loggedLoaded) ListSkeleton()
                            else if (s.logged) LoggedScreen(loggedRows, { names[it] ?: it }) { r ->
                                lifecycleScope.launch {
                                    db.dao().unlog(r.id); loggedRows = loggedRows.filter { it.id != r.id }; reload++
                                } }
                            else if (!statsLoaded) StatsSkeleton()
                            else if (ex != null) ExamDetailScreen(ex) { toDelete = it }
                            else StatsScreen(exams, { openDate = it.date }) { toDelete = it }
                        }
                        Tab.ADD -> ExamFlow(slots, st) { name, rows -> lifecycleScope.launch {
                            val id = db.dao().insertExam(Exam(type = "TYT", date = System.currentTimeMillis(), label = name))
                            db.dao().insertResults(rows.map { it.second.copy(examId = id) })
                            st.reset(); tab = Tab.STATS } }
                        Tab.NET -> NetScreen()
                        Tab.TOPICS -> if (!topicsLoaded) ListSkeleton() else TopicsScreen(topicSections, done, s.topicId, { openTopic = it }) { key, v ->
                            done = if (v) done + key else done - key
                            lifecycleScope.launch { db.dao().setTopic(TopicProgress(key, v)) } }
                        Tab.TODO -> if (!todoLoaded) ListSkeleton() else TodoScreen(
                            notes = todoNotes,
                            onSave = { note -> lifecycleScope.launch {
                                val dao = db.dao()
                                if (note.id == 0L) dao.insertTodoNote(note) else dao.updateTodoNote(note)
                                todoNotes = dao.todoNotes()
                            } },
                            onToggle = { note, checked -> lifecycleScope.launch {
                                val dao = db.dao()
                                dao.setTodoNoteDone(note.id, checked)
                                todoNotes = dao.todoNotes()
                            } },
                            onDelete = { note -> lifecycleScope.launch {
                                val dao = db.dao()
                                dao.deleteTodoNote(note)
                                todoNotes = dao.todoNotes()
                            } }
                        )
                        Tab.CLOCK -> ClockScreen(clock24, studyMap[LocalDate.now()] ?: 0L) { pickLesson = true }
                        Tab.CALENDAR -> if (!statsLoaded) ListSkeleton() else CalendarScreen(studyMap, lessonMap, examDays)
                        Tab.SETTINGS -> SettingsScreen(st.mode, { st.changeMode(it) },
                            hue, { hue = it; prefs.edit { putFloat("hue", it) } },
                            dark, { dark = it; prefs.edit { putBoolean("dark", it) } },
                            lang, { lang = it; prefs.edit { putString("lang", it.name) } },
                            cur, { cur = it; openTopic = null; prefs.edit { putString("cur", it) } },
                            clock24, { clock24 = it; prefs.edit { putBoolean("clock24", it) } },
                            updateCheck, checkForUpdates,
                            { url -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) })
                    }
                }
                if (studyActive) StudyScreen(studyStart > 0, studyStart, studyBase, pauseStudy, resumeStudy, stopStudy)   // covers the whole app
                if (pickLesson) LessonPickerDialog(onPick = { pickLesson = false; startStudy(it) }, onDismiss = { pickLesson = false })
                toDelete?.let { e ->
                    AlertDialog(onDismissRequest = { toDelete = null }, containerColor = LocalLook.current.solid,
                        title = { Text(tr("Delete this exam?")) },
                        text = { Text("${e.label} · ${examDay(e.date)} ${tr("and its logged questions will be removed. This can't be undone.")}") },
                        confirmButton = { TextButton({
                            lifecycleScope.launch {
                                db.withTransaction { db.dao().deleteResults(e.id); db.dao().deleteExam(e.id) }
                                toDelete = null; openDate = null; reload++
                            } }) { Text(tr("Delete")) } },
                        dismissButton = { TextButton({ toDelete = null }) { Text(tr("Cancel")) } })
                }
            }
        }
    }
}

@Composable
private fun LoggedCount(logged: Int, onClick: () -> Unit) {
    Glass(Modifier.fillMaxWidth(), radius = 22.dp, onClick = onClick) {
        Text("${tr("Logged questions")}: $logged", Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge)
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun Shell(
    title: String, canGoBack: Boolean, onBack: () -> Unit, tab: Tab, onTab: (Tab) -> Unit, screen: Screen,
    barVisible: Boolean, bar: @Composable () -> Unit, content: @Composable (Screen) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val wide = maxWidth >= 600.dp                                                    // tablet / landscape
        CompositionLocalProvider(LocalWide provides wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                if (wide) Glass(Modifier.padding(vertical = 8.dp).padding(end = 12.dp).fillMaxHeight(), radius = 32.dp) {   // side rail
                    DockRail(tab, onTab)
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Glass(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 28.dp) {            // top island: active menu
                        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedVisibility(canGoBack) { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
                            if (!canGoBack) Spacer(Modifier.width(12.dp))
                            Crossfade(title, label = "title") { Text(tr(it), style = MaterialTheme.typography.titleLarge) }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {   // menu content (centred, max 900dp on tablets)
                        AnimatedContent(screen, Modifier.widthIn(max = 900.dp).fillMaxSize(), transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120))
                        }, label = "screen") { content(it) }
                    }
                    AnimatedVisibility(barVisible, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }) {
                        Box(Modifier.padding(bottom = 8.dp).widthIn(max = 900.dp)) { bar() }          // logged questions bar
                    }
                }
            }
            if (!wide) PhoneRadialMenu(tab, onTab)
        }
    }
}

/** Tablet side rail as a vertical Dock: slide a finger along it and the icons swell. */
@Composable
private fun DockRail(tab: Tab, onTab: (Tab) -> Unit) {
    var fingerY by remember { mutableFloatStateOf(0f) }
    var touching by remember { mutableStateOf(false) }
    val engage by animateFloatAsState(if (touching) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "rail-dock")
    val centers = remember { mutableStateMapOf<Tab, Float>() }
    Column(
        Modifier.padding(8.dp).width(96.dp).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                fingerY = down.position.y
                touching = true
                try {
                    do {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                        if (change != null) fingerY = change.position.y
                    } while (change?.pressed == true)
                } finally {
                    touching = false
                }
            }
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Tab.values().forEach { t ->
            NavItem(t, t == tab, true, Modifier.fillMaxWidth()
                .onGloballyPositioned { centers[t] = it.positionInParent().y + it.size.height / 2f }
                .graphicsLayer {
                    val distance = (centers[t] ?: 0f) - fingerY
                    val s = 1f + 0.3f * dockInfluence(distance, 130.dp.toPx()) * engage
                    scaleX = s; scaleY = s
                    translationY = dockShift(distance, 130.dp.toPx(), 10.dp.toPx()) * engage
                }) { onTab(t) }
        }
    }
}

@Composable
private fun PhoneRadialMenu(tab: Tab, onTab: (Tab) -> Unit) {
    val tabs = remember { Tab.values().toList() }
    val step = 360f / tabs.size
    val activeIndex = tabs.indexOf(tab)
    var rotation by remember { mutableFloatStateOf(-activeIndex * step) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var spinJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(tab) {
        spinJob?.cancel()
        rotation = -activeIndex * step
    }
    val focusedIndex = radialSelectedIndex(tabs.size, rotation)
    val focused = tabs[focusedIndex]
    val look = LocalLook.current
    val backdrop = radialBackdropGeometry(visibleSize = 176f, circleSize = 240f)
    val wheelCenter = backdrop.circleSize / 2f
    val itemSize = 56f
    val hubSize = 88f
    var finger by remember { mutableStateOf(Offset.Zero) }          // dp, kept after release so icons settle smoothly
    var touching by remember { mutableStateOf(false) }
    val engage by animateFloatAsState(if (touching) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
    val fingerAngle = atan2(finger.y - wheelCenter, finger.x - wheelCenter) * 180f / PI.toFloat()
    // no magnification while the finger rests on the hub
    val onRing = hypot(finger.x - wheelCenter, finger.y - wheelCenter) > hubSize / 2f
    val dockRange = 115f

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.BottomEnd).size(backdrop.visibleSize.dp)
                // clip only right/bottom, so grown icons and the name bubble can rise above the wheel
                .drawWithContent { clipRect(left = -size.width, top = -size.height) { this@drawWithContent.drawContent() } }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        finger = down.position / density
                        touching = true
                        try {
                            var pressed = true
                            while (pressed) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    break
                                }
                                finger = change.position / density
                                pressed = change.pressed
                            }
                        } finally {
                            touching = false
                        }
                    }
                }
                .pointerInput(tabs.size, activeIndex, onTab, view, backdrop) {
            var previousAngle = 0f
            var previousEventTime = 0L
            var hasPreviousDragSample = false
            var angularVelocity = 0f
            fun angleAt(point: Offset): Float =
                (atan2(
                    point.y - size.height * wheelCenter / backdrop.visibleSize,
                    point.x - size.width * wheelCenter / backdrop.visibleSize
                ) * 180f / PI).toFloat()

            detectDragGestures(
                onDragStart = {
                    spinJob?.cancel()
                    previousAngle = angleAt(it)
                    previousEventTime = 0L
                    hasPreviousDragSample = false
                    angularVelocity = 0f
                },
                onDragEnd = {
                    spinJob?.cancel()
                    val releaseVelocity = if (hasPreviousDragSample) {
                        val sampleAgeMillis = (SystemClock.uptimeMillis() - previousEventTime).coerceAtLeast(0L)
                        radialReleaseVelocity(angularVelocity, sampleAgeMillis)
                    } else {
                        0f
                    }
                    val coast = radialCoastDegrees(releaseVelocity, tabs.size)
                    spinJob = scope.launch {
                        if (coast != 0f) {
                            var lastRotation = rotation
                            animate(
                                initialValue = rotation,
                                targetValue = rotation + coast,
                                animationSpec = tween(durationMillis = 420, easing = LinearOutSlowInEasing)
                            ) { value, _ ->
                                repeat(radialCrossedSlotCount(lastRotation, value, tabs.size)) {
                                    view.playSoundEffect(SoundEffectConstants.CLICK)
                                }
                                lastRotation = value
                                rotation = value
                            }
                        }
                        val index = radialSelectedIndex(tabs.size, rotation)
                        animate(
                            initialValue = rotation,
                            targetValue = -index * step,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy)
                        ) { value, _ -> rotation = value }
                        onTab(tabs[index])
                    }
                },
                onDragCancel = {
                    spinJob?.cancel()
                    rotation = -activeIndex * step
                }
            ) { change, _ ->
                val angle = angleAt(change.position)
                val delta = radialAngleDelta(previousAngle, angle)
                if (hasPreviousDragSample) {
                    val elapsedMillis = change.uptimeMillis - previousEventTime
                    if (elapsedMillis > 0) {
                        val sampleVelocity = delta * 1000f / elapsedMillis
                        angularVelocity = angularVelocity * 0.25f + sampleVelocity * 0.75f
                    }
                }
                rotation += delta
                previousAngle = angle
                previousEventTime = change.uptimeMillis
                hasPreviousDragSample = true
                change.consume()
            }
            }
        ) {
            Glass(
                Modifier.offset(x = backdrop.contentOffset.dp, y = backdrop.contentOffset.dp)
                    .requiredSize(backdrop.circleSize.dp),
                radius = (backdrop.circleSize / 2f).dp
            ) {}
            tabs.forEachIndexed { index, item ->
                val angle = radialItemAngle(index, tabs.size, rotation)
                // arc distance (dp) between this icon and the finger along the ring
                val distance = dockAngleBetween(fingerAngle, angle) * PI.toFloat() / 180f * 80f
                val amount = if (onRing) engage else 0f
                val influence = dockInfluence(distance, dockRange) * amount
                val selected = index == focusedIndex
                val scale by animateFloatAsState(
                    if (selected) 1.15f else 1f,
                    spring(Spring.DampingRatioMediumBouncy),
                    label = "radial-item-scale"
                )
                val size = maxOf(scale, 1f + 0.6f * influence)
                val shifted = (angle + dockShift(distance, dockRange, 7f) * amount) * PI.toFloat() / 180f
                val radius = 80f + 0.5f * itemSize * 0.6f * influence       // grow outward, like rising from the Dock
                val offset = Offset(cos(shifted) * radius, sin(shifted) * radius)
                if (influence > 0.7f) Box(                                   // name bubble
                    Modifier.offset(
                        x = (wheelCenter + offset.x - 60f).dp,
                        y = (wheelCenter + offset.y - itemSize * size / 2f - 34f).dp
                    ).requiredWidth(120.dp).zIndex(10f).graphicsLayer { alpha = engage },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr(item.title), Modifier.background(look.solid, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium, color = look.text, maxLines = 1)
                        Canvas(Modifier.size(12.dp, 6.dp)) {
                            drawPath(Path().apply { moveTo(0f, 0f); lineTo(this@Canvas.size.width, 0f); lineTo(this@Canvas.size.width / 2f, this@Canvas.size.height); close() }, look.solid)
                        }
                    }
                }
                Box(
                    Modifier.zIndex(size).offset(
                        x = (wheelCenter + offset.x - itemSize / 2f).dp,
                        y = (wheelCenter + offset.y - itemSize / 2f).dp
                    )
                        .size(itemSize.dp).graphicsLayer { scaleX = size; scaleY = size }
                        .clip(CircleShape)
                        .background(if (selected) look.accent.copy(alpha = 0.2f) else look.glassLo)
                        .clickable {
                            spinJob?.cancel()
                            rotation = -index * step
                            onTab(item)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(item.icon, contentDescription = tr(item.title), tint = if (selected) look.accent else look.text.copy(alpha = 0.7f))
                }
            }
            Glass(
                Modifier.offset(
                    x = (wheelCenter - hubSize / 2f).dp,
                    y = (wheelCenter - hubSize / 2f).dp
                ).size(hubSize.dp),
                radius = (hubSize / 2f).dp
            ) {
                Column(
                    Modifier.fillMaxSize().padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(focused.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = look.accent)
                    Text(
                        tr(focused.title),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun NavItem(t: Tab, selected: Boolean, rail: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    val c by animateColorAsState(if (selected) look.accent else look.text.copy(alpha = 0.6f), tween(250), label = "c")
    val bg by animateColorAsState(if (selected) look.accent.copy(alpha = 0.18f) else look.accent.copy(alpha = 0f), tween(250), label = "bg")
    val sc by animateFloatAsState(if (selected) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "sc")
    val m = modifier.clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp)
    if (rail) Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(t.icon, t.title, Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, tint = c)
        Text(tr(t.title), style = MaterialTheme.typography.labelSmall, color = c, maxLines = 1, softWrap = false)
    } else Row(m, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(t.icon, t.title, Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, tint = c)
        AnimatedVisibility(selected) { Text(tr(t.title), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = c, maxLines = 1, softWrap = false) }
    }
}
