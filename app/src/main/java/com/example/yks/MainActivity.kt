package com.example.yks
import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.SoundEffectConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.yks.data.Review
import com.example.yks.data.daysUntilYks
import com.example.yks.data.studyStreakDays
import com.example.yks.ui.*
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Menu (radial wheel on phones, side rail on tablets). To add one: a line here and a branch in the `when` in App. */
enum class Tab(val title: String, val icon: ImageVector) {
    STATS("Stats", Icons.Default.Home), ADD("Add Exam", Icons.Default.Add), NET("Net Calculator", Icons.Default.List),
    TOPICS("Topics", Icons.Default.CheckCircle), QUESTIONS("Questions", Icons.Default.Check), TODO("To-do", Icons.Default.Edit), CLOCK("Clock", ClockIcon),
    CALENDAR("Calendar", Icons.Default.DateRange), SETTINGS("Settings", Icons.Default.Settings)
}
/** Phone wheel geometry, all in dp. ItemSize stays >= 48dp (minimum touch target). */
private object RadialWheel {
    const val VisibleSize = 160f
    const val CircleSize = 220f
    const val RingRadius = 80f
    const val ItemSize = 48f
    const val HubSize = 88f
    const val IdleHubSize = 64f
    const val DockRange = 115f
}

/** What is on screen; AnimatedContent animates whenever this changes. */
data class Screen(val tab: Tab, val examId: Long? = null, val topicId: String? = null, val logged: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            App(vm)
        }
    }
}

/** Thin UI shell: all state lives in [AppViewModel]. */
@Composable
private fun App(vm: AppViewModel) {
    val studyMap = remember(vm.sessions) { studySecondsByDay(vm.sessions) }
    val lessonMap = remember(vm.sessions) { studySecondsByDayLesson(vm.sessions) }
    val examDays = remember(vm.exams) { examsByDay(vm.exams) }
    val solvedDays = remember(vm.solved) { solvedPerDay(vm.solved) }
    val topicNames = remember(vm.topicSections) {
        vm.topicSections.flatMap { s -> s.topics.map { it.id to it.name } }.toMap()
    }
    val topicMistakes = remember(vm.mistakes) { topicMistakes(vm.mistakes) }
    val today = LocalDate.now()
    val weeklyStudy = remember(studyMap, today) { weeklyTotals(studyMap, today) }
    val weeklySolved = remember(solvedDays, today) { weeklyTotals(solvedDays.mapValues { it.value.values.sum().toLong() }, today) }
    val streakDays = remember(vm.sessions, vm.solved, today) { studyStreakDays(vm.sessions, vm.solved, today) }
    val daysToYks = remember(vm.yksDateEpochDay, today) { daysUntilYks(LocalDate.ofEpochDay(vm.yksDateEpochDay), today) }

    // The app has its own dark switch, so the status bar icons must follow it and not the phone's setting.
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(activity, vm.dark) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { vm.dark }
        activity?.enableEdgeToEdge(style, style)
    }

    BackHandler(enabled = vm.tab != Tab.STATS || vm.openExamId != null || vm.showLogged) { vm.back() }

    AppTheme(
        hue = vm.hue,
        dark = vm.dark,
        lang = vm.lang,
        bgHue = vm.bgHue,
        bgTint = vm.bgTint,
        glassOpacity = vm.glassOpacity
    ) {
        Shell(vm.title, vm.canGoBack, { vm.back() },
            vm.tab, { vm.selectTab(it) },
            Screen(vm.tab, vm.openExamId, vm.openTopicKey, vm.inLogged),
            barVisible = vm.tab == Tab.STATS && vm.openExamId == null && !vm.inLogged && vm.mistakes.isNotEmpty(),
            bar = { LoggedCount(vm.loggedRows.size, vm.mistakes.count { it.review == Review.SKIPPED }) { vm.openLogged() } }) { s ->
            when (s.tab) {
                Tab.STATS -> {
                    val ex = vm.exams.firstOrNull { it.id == s.examId }
                    if (s.logged && !vm.loggedLoaded) ListSkeleton()
                    else if (s.logged) LoggedScreen(
                        vm.mistakes,
                        { vm.names[it] ?: it },
                        vm.topicSections,
                        { r, review -> vm.setReview(r, review) },
                        { r -> vm.unlog(r) },
                        { r, path -> vm.setLoggedPhoto(r, path) },
                        { r, topicId, reason -> vm.setLoggedMeta(r, topicId, reason) }
                    )
                    else if (!vm.statsLoaded) StatsSkeleton()
                    else if (ex != null) ExamDetailScreen(ex, onEdit = { label, day -> vm.updateExam(ex, label, day) }) { vm.toDelete = it }
                    else StatsScreen(
                        exams = vm.exams,
                        loggedRows = vm.loggedRows,
                        topicNames = topicNames,
                        streakDays = streakDays,
                        daysToYks = daysToYks,
                        todayStudySeconds = studyMap[today] ?: 0L,
                        dailyStudyMinutesGoal = vm.dailyStudyMinutesGoal,
                        todaySolved = solvedDays[today]?.values?.sum() ?: 0,
                        dailyQuestionGoal = vm.dailyQuestionGoal,
                        weeklyStudy = weeklyStudy,
                        weeklySolved = weeklySolved,
                        onOpen = { vm.openExam(it) },
                        onDelete = { vm.toDelete = it }
                    )
                }
                Tab.ADD -> ExamFlow(vm.slots, vm.exam, vm.topicSections, onExamType = { vm.changeExamType(it) }) { name, type, rows -> vm.saveExam(name, type, rows) }
                Tab.NET -> NetScreen()
                Tab.TOPICS -> if (!vm.topicsLoaded) ListSkeleton() else TopicsScreen(vm.topicSections, vm.done, topicMistakes, s.topicId, { vm.openTopic(it) }) { key, v -> vm.setTopic(key, v) }
                Tab.QUESTIONS -> QuestionsScreen(vm.solved, vm.topicSections, topicMistakes) { day, lesson, count -> vm.saveSolved(day, lesson, count) }
                Tab.TODO -> if (!vm.todoLoaded) ListSkeleton() else TodoScreen(vm.todoNotes, vm::saveNote, vm::toggleNote, vm::deleteNote)
                Tab.CLOCK -> ClockScreen(vm.clock24, studyMap[today] ?: 0L, daysToYks) { vm.pickLesson = true }
                Tab.CALENDAR -> if (!vm.statsLoaded) ListSkeleton() else CalendarScreen(studyMap, lessonMap, examDays, solvedDays)
                Tab.SETTINGS -> SettingsScreen(
                    mode = vm.exam.mode, onMode = { vm.changeMode(it) },
                    hue = vm.hue, onHue = { vm.updateHue(it) },
                    bgHue = vm.bgHue, onBgHue = { vm.updateBgHue(it) },
                    bgTint = vm.bgTint, onBgTint = { vm.updateBgTint(it) },
                    glassOpacity = vm.glassOpacity, onGlassOpacity = { vm.updateGlassOpacity(it) },
                    onPreset = { vm.applyColorPreset(it) },
                    onResetColors = { vm.resetColors() },
                    dark = vm.dark, onDark = { vm.updateDark(it) },
                    lang = vm.lang, onLang = { vm.updateLang(it) },
                    cur = vm.cur, onCur = { vm.updateCur(it) },
                    clock24 = vm.clock24, onClock24 = { vm.updateClock24(it) },
                    dailyQuestionGoal = vm.dailyQuestionGoal, onDailyQuestionGoal = { vm.updateDailyQuestionGoal(it) },
                    dailyStudyMinutesGoal = vm.dailyStudyMinutesGoal, onDailyStudyMinutesGoal = { vm.updateDailyStudyMinutesGoal(it) },
                    yksDateEpochDay = vm.yksDateEpochDay, onYksDateChange = { vm.updateYksDate(it) },
                    backupStatus = vm.backupStatus,
                    onExportBackup = { vm.exportBackup(it) },
                    onImportBackup = { vm.importBackup(it) },
                    updateCheck = vm.updateCheck,
                    pendingApkReady = vm.pendingApkReady,
                    onCheckUpdates = { vm.checkForUpdates() },
                    onInstallUpdate = { vm.installUpdate(it) },
                    onResumePendingInstall = { vm.resumePendingInstall() }
                )
            }
        }
        if (vm.studyActive) StudyScreen(vm.studyStart > 0, vm.studyStart, vm.studyBase, vm::pauseStudy, vm::resumeStudy, vm::stopStudy)   // covers the whole app
        if (vm.pickLesson) LessonPickerDialog(onPick = { vm.pickLesson = false; vm.startStudy(it) }, onDismiss = { vm.pickLesson = false })
        vm.toDelete?.let { e ->
            AlertDialog(onDismissRequest = { vm.toDelete = null }, containerColor = LocalLook.current.solid,
                title = { Text(tr("Delete this exam?")) },
                text = { Text("${e.label} · ${examDay(e.date)} ${tr("and its logged questions will be removed. This can't be undone.")}") },
                confirmButton = { TextButton({ vm.deleteExam(e) }) { Text(tr("Delete")) } },
                dismissButton = { TextButton({ vm.toDelete = null }) { Text(tr("Cancel")) } })
        }
        if (vm.pendingExamType != null) {
            AlertDialog(onDismissRequest = { vm.pendingExamType = null }, containerColor = LocalLook.current.solid,
                title = { Text(tr("Switch exam type?")) },
                text = { Text(tr("The answers you entered for this exam will be erased.")) },
                confirmButton = { TextButton({ vm.confirmExamType() }) { Text(tr("Switch")) } },
                dismissButton = { TextButton({ vm.pendingExamType = null }) { Text(tr("Cancel")) } })
        }
        vm.pendingImport?.payload?.let { b ->
            AlertDialog(onDismissRequest = { vm.pendingImport = null }, containerColor = LocalLook.current.solid,
                title = { Text(tr("Replace all data?")) },
                text = { Text("${tr("Backup from")} ${examDay(b.exportedAt)} · ${b.exams.size} ${tr("exams")}\n\n${tr("Everything in the app now will be replaced. This can't be undone.")}") },
                confirmButton = { TextButton({ vm.confirmImport() }) { Text(tr("Replace")) } },
                dismissButton = { TextButton({ vm.pendingImport = null }) { Text(tr("Cancel")) } })
        }
    }
}


@Composable
private fun LoggedCount(logged: Int, skipped: Int, onClick: () -> Unit) {
    Glass(Modifier.fillMaxWidth(), radius = 22.dp, onClick = onClick) {
        Text("${tr("Logged questions")}: $logged" + if (skipped > 0) " · ${tr("Skipped")}: $skipped" else "", Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge)
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun Shell(
    title: String, canGoBack: Boolean, onBack: () -> Unit, tab: Tab, onTab: (Tab) -> Unit, screen: Screen,
    barVisible: Boolean, bar: @Composable () -> Unit, content: @Composable (Screen) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp                                                    // tablet / landscape
        CompositionLocalProvider(LocalWide provides wide) {
            Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal)).padding(horizontal = 12.dp)) {
                if (wide) Glass(Modifier.systemBarsPadding().padding(vertical = 8.dp).padding(end = 12.dp).fillMaxHeight(), radius = 32.dp) {   // side rail
                    DockRail(tab, onTab)
                }
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    val density = LocalDensity.current
                    var islandHeight by remember { mutableStateOf(60.dp) }
                    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    CompositionLocalProvider(LocalTopRoom provides statusBar + islandHeight + 12.dp) {
                        AnimatedContent(screen, Modifier.widthIn(max = 900.dp).fillMaxSize(), transitionSpec = {   // menu content (centred, max 900dp on tablets)
                            (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                slideInVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { it / 28 } +
                                scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.985f)) togetherWith
                                (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.992f))
                        }, label = "screen") { s ->
                            Box(when (s.tab) {
                                Tab.CLOCK -> Modifier.padding(top = LocalTopRoom.current - 12.dp).navigationBarsPadding()   // fixed layout
                                Tab.ADD -> Modifier.padding(top = LocalTopRoom.current - 12.dp)   // the optic form reaches the bottom of the screen
                                Tab.TODO -> Modifier   // list and editor differ, so the screen decides
                                else -> Modifier.blurEdges()
                            }.fillMaxSize()) { content(s) }
                        }
                    }
                    Glass(   // top island: active menu
                        Modifier.fillMaxWidth().statusBarsPadding()
                            .onSizeChanged { islandHeight = with(density) { it.height.toDp() } }.padding(top = 8.dp)
                            .pointerInput(Unit) {},   // keeps taps on the title from reaching the content behind it
                        radius = 28.dp
                    ) {
                        Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AnimatedVisibility(canGoBack) { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back")) } }
                            if (!canGoBack) Spacer(Modifier.width(12.dp))
                            Crossfade(title, animationSpec = tween(240, easing = FastOutSlowInEasing), label = "title") {
                                Text(tr(it), style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(barVisible, Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                        enter = fadeIn(tween(200)) + slideInVertically(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) { it },
                        exit = fadeOut(tween(140)) + slideOutVertically(tween(200)) { it }) {
                        Box(Modifier.padding(bottom = 8.dp, end = menuGap(12.dp)).widthIn(max = 900.dp)) { bar() }          // logged questions bar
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

/**
 * Idle, only the hub shows, as a round button that blocks nothing else. Tapping it opens the wheel around it;
 * picking a tab, tapping outside, tapping the hub or Back closes it again.
 */
@Composable
private fun PhoneRadialMenu(tab: Tab, onTab: (Tab) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val openness = animateFloatAsState(if (open) 1f else 0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), label = "wheel-open")
    val ringShown by remember { derivedStateOf { openness.value > 0.01f } }
    if (open) BackHandler { open = false }   // composed on opening, so it wins over the current screen's own handler
    val pick = remember(onTab) { { item: Tab -> open = false; onTab(item) } }
    val tabs = remember { Tab.values().toList() }
    val step = 360f / tabs.size
    val activeIndex = tabs.indexOf(tab)
    val rotation = remember { mutableFloatStateOf(-activeIndex * step) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var spinJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(tab) {
        spinJob?.cancel()
        rotation.floatValue = -activeIndex * step
    }
    // Derived so the hub/crossfade only recompose when the focused tab actually changes, not every spin frame.
    val focusedIndex by remember(tabs.size) { derivedStateOf { radialSelectedIndex(tabs.size, rotation.floatValue) } }
    val focused = tabs[focusedIndex]
    val look = LocalLook.current
    val menuLabel = "${tr("Menu")}: ${tr(tab.title)}"
    val backdrop = remember { radialBackdropGeometry(visibleSize = RadialWheel.VisibleSize, circleSize = RadialWheel.CircleSize) }
    val wheelCenter = backdrop.circleSize / 2f
    val itemSize = RadialWheel.ItemSize
    val ringRadius = RadialWheel.RingRadius
    val hubSize = RadialWheel.HubSize
    val finger = remember { mutableStateOf(Offset.Zero) }   // dp, kept after release so icons settle smoothly
    var touching by remember { mutableStateOf(false) }
    val engage = animateFloatAsState(if (touching) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
    val dockRange = RadialWheel.DockRange
    // Remembered so a spin only recomposes the tabs whose selected state actually changed.
    val onSelect = remember(tabs, pick, step) {
        { index: Int, item: Tab ->
            spinJob?.cancel()
            rotation.floatValue = -index * step
            pick(item)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (open) Box(Modifier.fillMaxSize().pointerInput(Unit) {   // a touch anywhere else closes the wheel
            awaitEachGesture { awaitFirstDown().consume(); open = false }
        })
        // Touch handling exists only while open; when idle, touches beside the hub reach the screen below.
        val wheelTouch = if (!open) Modifier else Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        finger.value = down.position / density
                        touching = true
                        try {
                            var pressed = true
                            while (pressed) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    break
                                }
                                finger.value = change.position / density
                                pressed = change.pressed
                            }
                        } finally {
                            touching = false
                        }
                    }
                }
                .pointerInput(tabs.size, activeIndex, pick, view, backdrop) {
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
                            var lastRotation = rotation.floatValue
                            animate(
                                initialValue = lastRotation,
                                targetValue = lastRotation + coast,
                                animationSpec = tween(durationMillis = 420, easing = LinearOutSlowInEasing)
                            ) { value, _ ->
                                repeat(radialCrossedSlotCount(lastRotation, value, tabs.size)) {
                                    view.playSoundEffect(SoundEffectConstants.CLICK)
                                }
                                lastRotation = value
                                rotation.floatValue = value
                            }
                        }
                        val index = radialSelectedIndex(tabs.size, rotation.floatValue)
                        animate(
                            initialValue = rotation.floatValue,
                            targetValue = -index * step,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy)
                        ) { value, _ -> rotation.floatValue = value }
                        pick(tabs[index])
                    }
                },
                onDragCancel = {
                    spinJob?.cancel()
                    rotation.floatValue = -activeIndex * step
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
                rotation.floatValue += delta
                previousAngle = angle
                previousEventTime = change.uptimeMillis
                hasPreviousDragSample = true
                change.consume()
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).size(backdrop.visibleSize.dp)
                // clip right/bottom at the wheel box (the inner square), so the circle ends there
                .drawWithContent { clipRect(left = -size.width, top = -size.height) { this@drawWithContent.drawContent() } }
                .then(wheelTouch)
        ) {
            if (ringShown) Glass(
                Modifier.offset(x = backdrop.contentOffset.dp, y = backdrop.contentOffset.dp)
                    .requiredSize(backdrop.circleSize.dp)
                    .graphicsLayer { alpha = openness.value; scaleX = openness.value; scaleY = openness.value },
                radius = (backdrop.circleSize / 2f).dp,
                solid = false
            ) {}
            if (ringShown) tabs.forEachIndexed { index, item ->
                RadialItem(
                    index = index, item = item, itemCount = tabs.size, rotation = rotation, finger = finger, engage = engage, openness = openness,
                    selected = index == focusedIndex, wheelCenter = wheelCenter, itemSize = itemSize,
                    ringRadius = ringRadius, dockRange = dockRange, visibleSize = backdrop.visibleSize,
                    onSelect = onSelect
                )
            }
            Glass(
                Modifier.offset(
                    x = (wheelCenter - hubSize / 2f).dp,
                    y = (wheelCenter - hubSize / 2f).dp
                ).size(hubSize.dp).graphicsLayer {
                    val s = (RadialWheel.IdleHubSize + (hubSize - RadialWheel.IdleHubSize) * openness.value) / hubSize
                    scaleX = s; scaleY = s
                }.semantics { contentDescription = menuLabel; role = Role.Button },
                radius = (hubSize / 2f).dp,
                solid = !open,   // readable over whatever is behind it
                onClick = { open = !open }
            ) {
                Crossfade(focused, Modifier.fillMaxSize(), tween(160, easing = FastOutSlowInEasing), label = "hub") { item ->
                    Column(
                        Modifier.fillMaxSize().padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(if (open) 24.dp else 34.dp), tint = look.accent)
                        if (open) Text(
                            tr(item.title),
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
}

private data class RadialItemLayout(val size: Float, val influence: Float, val dx: Float, val dy: Float)
private data class RadialItemFlags(val visible: Boolean, val showBubble: Boolean)

private fun radialItemLayout(
    index: Int, itemCount: Int, rotation: Float, finger: Offset, engage: Float,
    wheelCenter: Float, itemSize: Float, ringRadius: Float, dockRange: Float, scale: Float
): RadialItemLayout {
    val angle = radialItemAngle(index, itemCount, rotation)
    val fingerAngle = atan2(finger.y - wheelCenter, finger.x - wheelCenter) * 180f / PI.toFloat()
    // no magnification while the finger rests on the hub
    val onRing = hypot(finger.x - wheelCenter, finger.y - wheelCenter) > RadialWheel.HubSize / 2f
    val distance = dockAngleBetween(fingerAngle, angle) * PI.toFloat() / 180f * ringRadius
    val amount = if (onRing) engage else 0f
    val influence = dockInfluence(distance, dockRange) * amount
    val size = maxOf(scale, 1f + 0.6f * influence)
    val shifted = (angle + dockShift(distance, dockRange, 7f) * amount) * PI.toFloat() / 180f
    val radius = ringRadius + 0.5f * itemSize * 0.6f * influence
    return RadialItemLayout(size, influence, cos(shifted) * radius, sin(shifted) * radius)
}

@Composable
private fun RadialItem(
    index: Int, item: Tab, itemCount: Int, rotation: State<Float>, finger: State<Offset>, engage: State<Float>, openness: State<Float>,
    selected: Boolean, wheelCenter: Float, itemSize: Float, ringRadius: Float, dockRange: Float,
    visibleSize: Float, onSelect: (Int, Tab) -> Unit
) {
    val look = LocalLook.current
    val scale = animateFloatAsState(if (selected) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "radial-item-scale")
    val flags by remember(index, itemCount) {
        derivedStateOf {
            val l = radialItemLayout(index, itemCount, rotation.value, finger.value, engage.value,
                wheelCenter, itemSize, ringRadius, dockRange, 1f)
            RadialItemFlags(
                visible = radialItemVisible(RadialOffset(l.dx, l.dy), wheelCenter, visibleSize),
                showBubble = l.influence > 0.7f
            )
        }
    }
    if (!flags.visible) return
    if (flags.showBubble) {
        // Name bubble; position is translated in the layer so finger movement never recomposes this subtree.
        Box(
            Modifier.requiredWidth(120.dp).zIndex(10f).graphicsLayer {
                val l = radialItemLayout(index, itemCount, rotation.value, finger.value, engage.value,
                    wheelCenter, itemSize, ringRadius, dockRange, scale.value)
                translationX = (wheelCenter + l.dx - 60f).dp.toPx()
                translationY = (wheelCenter + l.dy - itemSize * l.size / 2f - 34f).dp.toPx()
                alpha = engage.value
            },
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
    }
    Glass(
        Modifier.zIndex(if (selected) 2f else 1f)
            .size(itemSize.dp)
            .graphicsLayer {
                val l = radialItemLayout(index, itemCount, rotation.value, finger.value, engage.value,
                    wheelCenter, itemSize, ringRadius, dockRange, scale.value)
                val o = openness.value   // items slide out from behind the hub
                translationX = (wheelCenter + l.dx * o - itemSize / 2f).dp.toPx()
                translationY = (wheelCenter + l.dy * o - itemSize / 2f).dp.toPx()
                scaleX = l.size * o
                scaleY = l.size * o
                alpha = o
            },
        radius = (itemSize / 2f).dp,
        onClick = { onSelect(index, item) }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(item.icon, contentDescription = tr(item.title), tint = if (selected) look.accent else look.text.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun NavItem(t: Tab, selected: Boolean, rail: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val look = LocalLook.current
    val c by animateColorAsState(if (selected) look.accent else look.text.copy(alpha = 0.6f), tween(200, easing = FastOutSlowInEasing), label = "c")
    val bg by animateColorAsState(if (selected) look.accent.copy(alpha = 0.18f) else look.accent.copy(alpha = 0f), tween(200, easing = FastOutSlowInEasing), label = "bg")
    val sc by animateFloatAsState(if (selected) 1.15f else 1f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), label = "sc")
    val m = modifier.clip(RoundedCornerShape(24.dp)).background(bg).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp)
    if (rail) Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(t.icon, t.title, Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, tint = c)
        Text(tr(t.title), style = MaterialTheme.typography.labelSmall, color = c, maxLines = 1, softWrap = false)
    } else Row(m, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(t.icon, t.title, Modifier.graphicsLayer { scaleX = sc; scaleY = sc }, tint = c)
        AnimatedVisibility(selected) { Text(tr(t.title), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = c, maxLines = 1, softWrap = false) }
    }
}
