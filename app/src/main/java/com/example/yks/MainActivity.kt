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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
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
internal enum class Tab(val title: String, val icon: ImageVector) {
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
    const val DockRange = 115f
}

/** What is on screen; AnimatedContent animates whenever this changes. */
internal data class Screen(val tab: Tab, val examDate: Long? = null, val topicId: String? = null, val logged: Boolean = false)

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
    val context = LocalContext.current
    val studyMap = remember(vm.sessions) { studySecondsByDay(vm.sessions) }
    val lessonMap = remember(vm.sessions) { studySecondsByDayLesson(vm.sessions) }
    val examDays = remember(vm.exams) { examsByDay(vm.exams) }
    val solvedDays = remember(vm.solved) { solvedPerDay(vm.solved) }

    LaunchedEffect(vm.tab, vm.reload, vm.showLogged, vm.lang) { vm.load() }
    BackHandler(enabled = vm.tab != Tab.STATS || vm.openDate != null || vm.showLogged) { vm.back() }

    AppTheme(vm.hue, vm.dark, vm.lang) {
        Shell(vm.title, vm.canGoBack, { vm.back() },
            vm.tab, { vm.selectTab(it) },
            Screen(vm.tab, vm.openDate, vm.openTopicKey, vm.inLogged),
            barVisible = vm.tab == Tab.STATS && vm.openDate == null && !vm.inLogged && vm.logged > 0,
            bar = { LoggedCount(vm.logged) { vm.openLogged() } }) { s ->
            when (s.tab) {
                Tab.STATS -> {
                    val ex = vm.exams.firstOrNull { it.date == s.examDate }
                    if (s.logged && !vm.loggedLoaded) ListSkeleton()
                    else if (s.logged) LoggedScreen(vm.loggedRows, { vm.names[it] ?: it }) { r -> vm.unlog(r) }
                    else if (!vm.statsLoaded) StatsSkeleton()
                    else if (ex != null) ExamDetailScreen(ex) { vm.toDelete = it }
                    else StatsScreen(vm.exams, { vm.openExam(it) }) { vm.toDelete = it }
                }
                Tab.ADD -> ExamFlow(vm.slots, vm.exam) { name, type, rows -> vm.saveExam(name, type, rows) }
                Tab.NET -> NetScreen()
                Tab.TOPICS -> if (!vm.topicsLoaded) ListSkeleton() else TopicsScreen(vm.topicSections, vm.done, s.topicId, { vm.openTopic(it) }) { key, v -> vm.setTopic(key, v) }
                Tab.QUESTIONS -> QuestionsScreen(vm.solved) { day, lesson, count -> vm.saveSolved(day, lesson, count) }
                Tab.TODO -> if (!vm.todoLoaded) ListSkeleton() else TodoScreen(vm.todoNotes, vm::saveNote, vm::toggleNote, vm::deleteNote)
                Tab.CLOCK -> ClockScreen(vm.clock24, studyMap[LocalDate.now()] ?: 0L) { vm.pickLesson = true }
                Tab.CALENDAR -> if (!vm.statsLoaded) ListSkeleton() else CalendarScreen(studyMap, lessonMap, examDays, solvedDays)
                Tab.SETTINGS -> SettingsScreen(vm.exam.mode, { vm.changeMode(it) },
                    vm.hue, { vm.updateHue(it) },
                    vm.dark, { vm.updateDark(it) },
                    vm.lang, { vm.updateLang(it) },
                    vm.cur, { vm.updateCur(it) },
                    vm.clock24, { vm.updateClock24(it) },
                    vm.updateCheck, { vm.checkForUpdates() },
                    { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) })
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp                                                    // tablet / landscape
        CompositionLocalProvider(LocalWide provides wide) {
            Row(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 12.dp)) {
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
    val backdrop = radialBackdropGeometry(visibleSize = RadialWheel.VisibleSize, circleSize = RadialWheel.CircleSize)
    val wheelCenter = backdrop.circleSize / 2f
    val itemSize = RadialWheel.ItemSize
    val ringRadius = RadialWheel.RingRadius
    val hubSize = RadialWheel.HubSize
    var finger by remember { mutableStateOf(Offset.Zero) }          // dp, kept after release so icons settle smoothly
    var touching by remember { mutableStateOf(false) }
    val engage by animateFloatAsState(if (touching) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "dock")
    val fingerAngle = atan2(finger.y - wheelCenter, finger.x - wheelCenter) * 180f / PI.toFloat()
    // no magnification while the finger rests on the hub
    val onRing = hypot(finger.x - wheelCenter, finger.y - wheelCenter) > hubSize / 2f
    val dockRange = RadialWheel.DockRange

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).size(backdrop.visibleSize.dp)
                // clip right/bottom at the wheel box (the inner square), so the circle ends there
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
                val distance = dockAngleBetween(fingerAngle, angle) * PI.toFloat() / 180f * ringRadius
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
                val radius = ringRadius + 0.5f * itemSize * 0.6f * influence       // grow outward, like rising from the Dock
                val offset = Offset(cos(shifted) * radius, sin(shifted) * radius)
                if (!radialItemVisible(RadialOffset(offset.x, offset.y), wheelCenter, backdrop.visibleSize)) return@forEachIndexed   // clipped by the corner box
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
                        .clickable(role = Role.Button) {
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
