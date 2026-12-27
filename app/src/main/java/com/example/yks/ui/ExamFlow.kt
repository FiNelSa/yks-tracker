package com.example.yks.ui
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.yks.data.*
import kotlinx.coroutines.launch

data class Slot(val sectionId: String, val sectionName: String, val number: Int)

/** "AYT Sayısal" is the same in both languages. */
@Composable internal fun examTypeLabel(t: ExamType): String = when (t) {
    ExamType.TYT -> "TYT"
    ExamType.AYT_SAY -> "AYT Sayısal"
}

enum class InputMode(val label: String) { SWIPE("Swipe"), BUTTONS("Buttons"), OPTIC("Optic form") }

/** Exam progress lives here (owned by the app shell) so switching tabs mid-exam loses nothing. */
class ExamState(initialMode: InputMode = InputMode.SWIPE, n: Int = 0) {
    val answers = mutableStateListOf<Outcome?>().apply { repeat(n) { add(null) } }   // index = slot, null = not answered yet
    val reviews = mutableStateMapOf<Int, Review>()
    val photos = mutableStateMapOf<Int, String>()    // slot index -> app-private photo path (only for answers being logged)
    val reasons = mutableStateMapOf<Int, String>()   // slot index -> mistake reason
    val topicIds = mutableStateMapOf<Int, String>()  // slot index -> topic id
    val reviewed = mutableStateListOf<Int>()         // slots in the order they were reviewed, so Undo can go back
    var confirmed by mutableStateOf(false)            // optic form: "Continue to review" pressed
    var editing by mutableStateOf(false)              // "Edit answers" pressed: the optic form is open on a finished sheet
    var name by mutableStateOf("")                   // exam name typed on the final screen
    var examType by mutableStateOf(ExamType.TYT)     // TYT / AYT Sayısal
    var mode by mutableStateOf(initialMode); internal set
    var persist: (InputMode) -> Unit = {}
    fun changeMode(m: InputMode) { mode = m; persist(m) }

    /** Wrong and blank questions, in order. */
    fun toReview(): List<Int> = answers.indices.filter { answers[it] == Outcome.WRONG || answers[it] == Outcome.BLANK }
    fun nextToReview(): Int? = toReview().firstOrNull { it !in reviews }
    fun review(slot: Int, r: Review) { reviews[slot] = r; reviewed += slot }

    /** Reopens the question reviewed last. Returns its photo, which is no longer needed. */
    fun undoReview(): String? {
        val slot = reviewed.removeLastOrNull() ?: return null
        reviews.remove(slot); topicIds.remove(slot); reasons.remove(slot)
        return photos.remove(slot)
    }

    /** Answers are final: questions that are correct now lose their review. Returns the photos no longer needed. */
    fun finishAnswers(): List<String> {
        confirmed = true
        editing = false
        val correct = answers.indices.filter { answers[it] == Outcome.CORRECT }
        correct.forEach { reviews.remove(it); reasons.remove(it); topicIds.remove(it) }
        reviewed.removeAll(correct)
        return correct.mapNotNull { photos.remove(it) }
    }

    fun fillEmpty(slots: List<Int>, outcome: Outcome) = slots.forEach { if (answers[it] == null) answers[it] = outcome }

    fun resize(n: Int) {
        if (answers.size == n) return
        answers.clear()
        repeat(n) { answers.add(null) }
        reviews.clear()
        photos.clear()
        reasons.clear()
        topicIds.clear()
        reviewed.clear()
        confirmed = false
        editing = false
    }
    fun reset() {
        for (i in answers.indices) answers[i] = null
        reviews.clear(); photos.clear(); reasons.clear(); topicIds.clear()
        reviewed.clear(); confirmed = false; editing = false; name = ""; examType = ExamType.TYT
    }
}

/** Optic-form pages: the four booklets in answer-sheet order (TYT and AYT Sayısal). */
private val OPTIC_PAGES = listOf(
    "Turkish" to setOf("tr"), "Social" to setOf("hist", "geo", "phil", "rel"),
    "Math" to setOf("math", "amath"), "Science" to setOf("phy", "chem", "bio", "aphy", "achem", "abio"))

private data class OpticSection(val id: String, val name: String, val indices: List<Int>)
private data class OpticPage(val title: String, val sections: List<OpticSection>, val indices: List<Int>)

/**
 * Step 1: answer every question (swipe, buttons, or the optic form). Step 2: each wrong/blank -> log / skip.
 * Swipe: up=correct, right=wrong, left=blank; right=log, left=skip. Step 2 uses buttons unless the mode is Swipe.
 */
@Composable
fun ExamFlow(
    slots: List<Slot>,
    st: ExamState,
    sections: List<Section> = emptyList(),
    onExamType: (ExamType) -> Unit = { st.examType = it },
    onDone: (String, ExamType, List<Pair<Slot, QuestionResult>>) -> Unit
) {
    val a = st.answers
    val next = a.indexOfFirst { it == null }
    val optic = st.mode == InputMode.OPTIC || st.editing
    val swipe = st.mode == InputMode.SWIPE
    val complete = next == -1 && !st.editing && (!optic || st.confirmed)
    val form = optic && !complete   // fills the whole screen; everything else is a fixed layout
    val toReview = if (complete) st.toReview() else emptyList()
    val reviewing = if (complete) st.nextToReview() else null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var topicSlot by rememberSaveable { mutableIntStateOf(-1) }
    var photoSlot by rememberSaveable { mutableIntStateOf(-1) }
    fun topicsOf(i: Int) = sections.firstOrNull { it.id == slots.getOrNull(i)?.sectionId }?.topics.orEmpty()
    var photoError by remember { mutableStateOf(false) }
    val attach = rememberQuestionPhotoAttach(
        onPhoto = { path ->
            val target = photoSlot.takeIf { it >= 0 }
            if (target != null) {
                val old = st.photos.put(target, path)
                if (old != null && old != path) scope.launch { QuestionPhotos.delete(context, old) }
            } else {
                scope.launch { QuestionPhotos.delete(context, path) }
            }
            photoSlot = -1
            photoError = false
        },
        onError = { photoError = true }
    )
    // Logging happens immediately; topic and photo are asked afterwards, so skipping them never blocks review.
    fun logQuestion(i: Int) {
        st.review(i, Review.LOGGED)
        photoError = false
        if (topicsOf(i).isEmpty()) photoSlot = i else topicSlot = i
    }
    fun skipQuestion(i: Int) {
        st.review(i, Review.SKIPPED)
    }
    fun discard(photos: List<String>) {
        if (photos.isNotEmpty()) scope.launch { photos.forEach { QuestionPhotos.delete(context, it) } }
    }

    val controls = @Composable {
        Spacer(Modifier.height(LocalTopRoom.current + 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExamType.values().forEach { t ->
                FilterChip(st.examType == t, { onExamType(t) }, { Text(examTypeLabel(t)) })
            }
        }
        Spacer(Modifier.height(6.dp))
        if (!st.editing) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            InputMode.values().forEach { m -> FilterChip(st.mode == m, { st.changeMode(m) }, { Text(tr(m.label)) }) }
        }
        Spacer(Modifier.height(12.dp))
    }
    // Each exam type gets a form of its own. A reused pager mixes old and new pages for a moment and crashes.
    if (form) key(slots) { OpticForm(slots, st, { discard(st.finishAnswers()) }, controls) }
    else Column(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        controls()
        when {
            !complete -> {
                val s = slots[next]
                Text("${tr("Step 1")} · ${a.count { it != null } + 1}/${slots.size}", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(16.dp))
                val title = "${s.sectionName} #${s.number}"
                if (swipe) {
                    SwipeCard(next, setOf(Dir.UP, Dir.LEFT, Dir.RIGHT), { d ->
                        a[next] = when (d) { Dir.UP -> Outcome.CORRECT; Dir.RIGHT -> Outcome.WRONG; Dir.LEFT -> Outcome.BLANK }
                    }) { QCard(title, tr("↑ correct   → wrong   ← blank")) }
                } else {
                    QCard(title, tr("Tap the result"))
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Button({ a[next] = Outcome.CORRECT }, Modifier.weight(1f)) { Text(tr("Correct")) }
                        Button({ a[next] = Outcome.WRONG }, Modifier.weight(1f)) { Text(tr("Wrong")) }
                        Button({ a[next] = Outcome.BLANK }, Modifier.weight(1f)) { Text(tr("Blank")) }
                    }
                }
                if (a.any { it != null }) TextButton({ a[a.indexOfLast { it != null }] = null }) { Text(tr("Undo last")) }
            }
            reviewing != null -> {
                val i = reviewing; val s = slots[i]
                Text("${tr("Step 2")} · ${toReview.count { it in st.reviews } + 1}/${toReview.size} ${tr("to review")}", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(16.dp))
                val title = "${s.sectionName} #${s.number} (${tr(a[i]!!.name.lowercase())})"
                if (swipe) {
                    SwipeCard(i, setOf(Dir.LEFT, Dir.RIGHT), { d ->
                        if (d == Dir.RIGHT) logQuestion(i) else skipQuestion(i)
                    }) { QCard(title, tr("→ log   ← skip for later")) }
                } else {
                    QCard(title, tr("Log it now or skip for later"))
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Button({ logQuestion(i) }, Modifier.weight(1f)) { Text(tr("Log")) }
                        OutlinedButton({ skipQuestion(i) }, Modifier.weight(1f)) { Text(tr("Skip")) }
                    }
                }
                CorrectionRow(st) { discard(listOfNotNull(st.undoReview())) }
            }
            else -> {
                val c = a.count { it == Outcome.CORRECT }; val w = a.count { it == Outcome.WRONG }
                Text("${tr("Net")}: ${num(net(c, w))}", style = MaterialTheme.typography.headlineMedium)
                Text("$c ${tr("correct")} · $w ${tr("wrong")} · ${a.count { it == Outcome.BLANK }} ${tr("blank")}")
                CorrectionRow(st) { discard(listOfNotNull(st.undoReview())) }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(st.name, { st.name = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Exam name")) }, placeholder = { Text(tr("e.g. TYT mock 3")) })
                Spacer(Modifier.height(12.dp))
                Button({ onDone(st.name.trim(), st.examType, slots.indices.map { slots[it] to QuestionResult(examId = 0, sectionId = slots[it].sectionId,
                    number = slots[it].number, outcome = a[it]!!, review = st.reviews[it] ?: Review.NONE,
                    topicId = if (st.reviews[it] == Review.LOGGED) st.topicIds[it] else null,
                    reason = if (st.reviews[it] == Review.LOGGED) st.reasons[it] else null,
                    photoPath = if (st.reviews[it] == Review.LOGGED) st.photos[it] else null) }) },
                    enabled = st.name.isNotBlank()) { Text(tr("Save exam")) }
            }
        }
    }

    if (topicSlot in slots.indices) {
        val i = topicSlot
        fun next() { topicSlot = -1; photoSlot = i }
        TopicPickerDialog("${slots[i].sectionName} #${slots[i].number}", topicsOf(i), onPick = { st.topicIds[i] = it; next() }, onSkip = { next() })
    }

    val target = photoSlot.takeIf { it in slots.indices }
    if (target != null) {
        val s = slots[target]
        QuestionPhotoDialog(
            title = "${tr("Add photo")} · ${s.sectionName} #${s.number}",
            busy = attach.busy,
            error = if (photoError) tr("Couldn't load that photo. Try another.") else null,
            onCamera = { photoError = false; attach.takePhoto() },
            onGallery = { photoError = false; attach.pickFromGallery() },
            primaryDismissLabel = "Skip for now",
            onPrimaryDismiss = { photoSlot = -1; photoError = false }
        )
    }
}

/** Ways back after the last question: reopen the previous review, or change any answer. */
@Composable
private fun CorrectionRow(st: ExamState, onUndo: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (st.reviewed.isNotEmpty()) TextButton(onUndo) { Text(tr("Undo last")) }
    TextButton({ st.editing = true }) { Text(tr("Edit answers")) }
}

/**
 * Answer sheet: swipe sideways between Turkish / Social / Math / Science; tap C, W or B per question, or fill the rest of a page at once.
 * The questions scroll up behind [controls] and the lesson names to the top of the screen.
 */
@Composable
private fun OpticForm(slots: List<Slot>, st: ExamState, onFinish: () -> Unit, controls: @Composable () -> Unit) {
    val look = LocalLook.current
    val pages = remember(slots) {
        OPTIC_PAGES.mapNotNull { (title, ids) ->
            val grouped = slots.indices.filter { slots[it].sectionId in ids }.groupBy { slots[it].sectionId }
            if (grouped.isEmpty()) null else {
                val sections = grouped.map { (id, indices) -> OpticSection(id, slots[indices.first()].sectionName, indices) }
                OpticPage(title, sections, sections.flatMap { it.indices })
            }
        }
    }
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val left = st.answers.count { it == null }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().pointerInput(Unit) {}, horizontalAlignment = Alignment.CenterHorizontally) {   // taps never reach the questions behind
                controls()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    pages.forEachIndexed { i, p ->
                        val sel = pager.currentPage == i
                        Text(tr(p.title), Modifier.weight(1f).clickable { scope.launch { pager.animateScrollToPage(i) } }.padding(vertical = 8.dp, horizontal = 2.dp),
                            style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            color = if (sel) look.accent else look.text.copy(alpha = 0.6f))
                    }
                }
            }
        },
        containerColor = Color.Transparent, contentColor = LocalContentColor.current, contentWindowInsets = WindowInsets(0.dp)
    ) { room ->
        val head = room.calculateTopPadding()
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize().blurEdges(top = head + 20.dp),
                key = { pages[it].title }
            ) { pageIndex ->
                val page = pages[pageIndex]
                val hasEmpty = page.indices.any { st.answers[it] == null }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(16.dp, head + 12.dp, 16.dp, bottomRoom())) {
                    item(key = "answered", contentType = "status") {
                        Text("${page.indices.count { st.answers[it] != null }} / ${page.indices.size} ${tr("answered")} · ${tr("swipe sideways to change lesson")}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    item(key = "bulk-actions", contentType = "actions") {
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ st.fillEmpty(page.indices, Outcome.BLANK) }, Modifier.weight(1f), hasEmpty, contentPadding = PaddingValues(4.dp)) { Text(tr("Rest blank"), maxLines = 1) }
                            OutlinedButton({ st.fillEmpty(page.indices, Outcome.CORRECT) }, Modifier.weight(1f), hasEmpty, contentPadding = PaddingValues(4.dp)) { Text(tr("Rest correct"), maxLines = 1) }
                            OutlinedButton({ st.fillEmpty(page.indices, Outcome.WRONG) }, Modifier.weight(1f), hasEmpty, contentPadding = PaddingValues(4.dp)) { Text(tr("Rest wrong"), maxLines = 1) }
                        }
                    }
                    page.sections.forEach { section ->
                        item(key = "section-${section.id}", contentType = "section-heading") {
                            Text(section.name, style = MaterialTheme.typography.titleMedium)
                        }
                        section.indices.forEach { index ->
                            val slot = slots[index]
                            item(key = "question-${slot.sectionId}-${slot.number}", contentType = "question") {
                                val answer = st.answers[index]
                                Glass(Modifier.fillMaxWidth(), radius = 18.dp) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${slot.number}", Modifier.width(40.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            Bubble(tr("C"), answer == Outcome.CORRECT) { st.answers[index] = Outcome.CORRECT }
                                            Bubble(tr("W"), answer == Outcome.WRONG) { st.answers[index] = Outcome.WRONG }
                                            Bubble(tr("B"), answer == Outcome.BLANK) { st.answers[index] = Outcome.BLANK }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Button(onFinish, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth().padding(end = menuGap(28.dp)), enabled = left == 0) {
                Text(if (left == 0) tr("Continue to review") else "$left ${tr("unanswered")}")
            }
        }
    }
}

@Composable private fun Bubble(label: String, selected: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val bg by animateColorAsState(if (selected) look.accent else look.accent.copy(alpha = 0f), tween(150), label = "bubble")
    Box(Modifier.size(38.dp).clip(CircleShape).background(bg).border(1.5.dp, look.accent, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) (if (look.dark) Color.Black else Color.White) else look.text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable private fun QCard(title: String, hint: String) =
    AppleCard(Modifier.fillMaxWidth().height(240.dp)) {
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Text(hint, color = LocalLook.current.label2)
        }
    }
