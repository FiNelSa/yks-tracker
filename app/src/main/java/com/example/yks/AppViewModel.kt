package com.example.yks

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.room.withTransaction
import com.example.yks.data.AppDb
import com.example.yks.data.BackupManager
import com.example.yks.data.BackupPayload
import com.example.yks.data.BackupSettings
import com.example.yks.data.Curriculum
import com.example.yks.data.Exam
import com.example.yks.data.ExamDao
import com.example.yks.data.ExamSectionStatRow
import com.example.yks.data.ExamType
import com.example.yks.data.LoggedRow
import com.example.yks.data.MIGRATION_1_2
import com.example.yks.data.MIGRATION_2_3
import com.example.yks.data.MIGRATION_3_4
import com.example.yks.data.MIGRATION_4_5
import com.example.yks.data.MIGRATION_5_6
import com.example.yks.data.MIGRATION_6_7
import com.example.yks.data.QuestionPhotos
import com.example.yks.data.QuestionResult
import com.example.yks.data.Review
import com.example.yks.data.Section
import com.example.yks.data.SolvedQuestion
import com.example.yks.data.StudySession
import com.example.yks.data.TodoNote
import com.example.yks.data.TopicProgress
import com.example.yks.data.UpdateCheckResult
import com.example.yks.data.defaultYksDate
import com.example.yks.data.evaluateUpdate
import com.example.yks.data.fetchLatestRelease
import com.example.yks.ui.ExamState
import com.example.yks.ui.ExamStat
import com.example.yks.ui.InputMode
import com.example.yks.ui.Lang
import com.example.yks.ui.SectionStat
import com.example.yks.ui.Slot
import com.example.yks.ui.decodeExamState
import com.example.yks.ui.encodeExamState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A backup that has been read but not applied: importing replaces everything, so the user confirms first. */
class PendingImport(val uri: Uri, val payload: BackupPayload)

/** All app state that used to live inside the MainActivity composable. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, AppDb::class.java, "yks.db")
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build()
    private val prefs = app.getSharedPreferences("yks", Context.MODE_PRIVATE)
    private val tytOrder = listOf("tr", "hist", "geo", "phil", "rel", "math", "phy", "chem", "bio")
    private val aytOrder = listOf("amath", "aphy", "achem", "abio")
    private val dao: ExamDao get() = db.dao()

    var hue by mutableStateOf(prefs.getFloat("hue", 211f)); private set
    var bgHue by mutableStateOf(prefs.getFloat("bgHue", 224f)); private set
    var bgTint by mutableStateOf(prefs.getFloat("bgTint", 0.48f)); private set
    var glassOpacity by mutableStateOf(prefs.getFloat("glassOpacity", 0.55f)); private set
    var dark by mutableStateOf(prefs.getBoolean("dark", false)); private set
    var lang by mutableStateOf(Lang.valueOf(prefs.getString("lang", "EN")!!)); private set
    var cur by mutableStateOf(prefs.getString("cur", "maarif")!!); private set   // "maarif" or "classic"
    var clock24 by mutableStateOf(prefs.getBoolean("clock24", false)); private set
    var dailyQuestionGoal by mutableStateOf(prefs.getInt("dailyQuestionGoal", 100)); private set
    var dailyStudyMinutesGoal by mutableStateOf(prefs.getInt("dailyStudyMinutesGoal", 120)); private set
    var yksDateEpochDay by mutableStateOf(prefs.getLong("yksDateEpochDay", defaultYksDate().toEpochDay())); private set

    val tyt: List<Section> by derivedStateOf { Curriculum.sections(getApplication(), "TYT", cur, lang.code) }
    val ayt: List<Section> by derivedStateOf { Curriculum.sections(getApplication(), "AYT_SAY", cur, lang.code) }
    val topicSections: List<Section> by derivedStateOf { tyt + ayt }
    val names: Map<String, String> by derivedStateOf { (tyt + ayt).associate { it.id to it.name } }
    private val tytSlots: List<Slot> by derivedStateOf {
        tyt.sortedBy { tytOrder.indexOf(it.id) }.flatMap { s -> (1..s.questions).map { Slot(s.id, s.name, it) } }
    }
    private val aytSlots: List<Slot> by derivedStateOf {
        ayt.sortedBy { aytOrder.indexOf(it.id) }.flatMap { s -> (1..s.questions).map { Slot(s.id, s.name, it) } }
    }
    fun slotsFor(type: ExamType): List<Slot> = when (type) {
        ExamType.TYT -> tytSlots
        ExamType.AYT_SAY -> aytSlots
    }

    var tab by mutableStateOf(Tab.STATS); private set
    var openExamId by mutableStateOf<Long?>(null); private set
    var openTopicKey by mutableStateOf<String?>(null); private set
    var showLogged by mutableStateOf(false); private set
    var toDelete by mutableStateOf<ExamStat?>(null)
    /** Asks before switching exam type, because that erases the answers entered so far. */
    var pendingExamType by mutableStateOf<ExamType?>(null)
    var pendingImport by mutableStateOf<PendingImport?>(null)

    private var rawExamRows by mutableStateOf<List<ExamSectionStatRow>>(emptyList())
    val exams: List<ExamStat> by derivedStateOf {
        rawExamRows.groupBy { it.examId }.values.map { rows ->
            val first = rows.first()
            ExamStat(first.examId, first.label, first.date, rows.mapNotNull { row ->
                row.sectionId?.let { id ->
                    SectionStat(names[id] ?: id, row.total, row.correct, row.wrong, row.blank)
                }
            }, ExamType.values().firstOrNull { it.code == first.type } ?: ExamType.TYT)
        }
    }
    /** Every logged, skipped and learned question. */
    var mistakes by mutableStateOf<List<LoggedRow>>(emptyList()); private set
    val loggedRows: List<LoggedRow> by derivedStateOf { mistakes.filter { it.review == Review.LOGGED } }
    var todoNotes by mutableStateOf<List<TodoNote>>(emptyList()); private set
    var solved by mutableStateOf<List<SolvedQuestion>>(emptyList()); private set
    var done by mutableStateOf<Set<String>>(emptySet()); private set
    var sessions by mutableStateOf<List<StudySession>>(emptyList()); private set
    var statsLoaded by mutableStateOf(false); private set
    var topicsLoaded by mutableStateOf(false); private set
    var loggedLoaded by mutableStateOf(false); private set
    var todoLoaded by mutableStateOf(false); private set
    var updateCheck by mutableStateOf<UpdateCheckResult?>(null); private set
    private var pendingUpdateFile: File? = null
    var pendingApkReady by mutableStateOf(false); private set
    var backupStatus by mutableStateOf<String?>(null); private set

    // A study session survives closing the app: studyActive = a session exists, studyStart > 0 = running (0 = paused), studyBase = seconds already banked
    var studyActive by mutableStateOf(prefs.getBoolean("studyActive", false)); private set
    var studyStart by mutableStateOf(prefs.getLong("studyStart", 0L)); private set
    var studyBase by mutableStateOf(prefs.getLong("studyBase", 0L)); private set
    var studyLesson by mutableStateOf(prefs.getString("studyLesson", "") ?: ""); private set
    var pickLesson by mutableStateOf(false)

    /** Exam progress is restored from prefs, so rotation or process death mid-exam loses nothing. */
    val exam = ExamState(InputMode.valueOf(prefs.getString("mode", "SWIPE")!!), tytSlots.size).also { s ->
        val saved = prefs.getString("examState", null)
        decodeExamState(saved, s)
        val expected = slotsFor(s.examType).size
        if (s.answers.size != expected) {
            s.resize(expected)
            decodeExamState(saved, s)
        }
        s.persist = { m -> prefs.edit { putString("mode", m.name); putString("examState", encodeExamState(s)) } }
    }

    val slots: List<Slot> by derivedStateOf { slotsFor(exam.examType) }

    private val open: ExamStat? get() = exams.firstOrNull { it.id == openExamId }.takeIf { tab == Tab.STATS }
    private val topic: Section? get() = topicSections.firstOrNull { it.id == openTopicKey }.takeIf { tab == Tab.TOPICS }
    val inLogged: Boolean get() = tab == Tab.STATS && showLogged
    val title: String get() = if (inLogged) "Logged questions" else open?.label ?: topic?.name ?: tab.title
    val canGoBack: Boolean get() = open != null || topic != null || inLogged

    init {
        viewModelScope.launch {
            snapshotFlow {
                listOf<Any?>(
                    exam.answers.toList(), exam.reviews.toMap(), exam.photos.toMap(),
                    exam.reasons.toMap(), exam.topicIds.toMap(), exam.reviewed.toList(), exam.confirmed,
                    exam.name, exam.mode, exam.examType
                )
            }.collect { prefs.edit { putString("examState", encodeExamState(exam)) } }
        }
        // Reactive Room Flows keep every tab in sync without manual reload counters or artificial delays.
        viewModelScope.launch {
            dao.observeExamSectionStats().collect { rawExamRows = it; statsLoaded = true }
        }
        viewModelScope.launch {
            dao.observeMistakes().collect { mistakes = it; loggedLoaded = true }
        }
        viewModelScope.launch {
            dao.observeDoneTopics().collect { done = it.toSet(); topicsLoaded = true }
        }
        viewModelScope.launch {
            dao.observeTodoNotes().collect { todoNotes = it; todoLoaded = true }
        }
        viewModelScope.launch {
            dao.observeSessions().collect { sessions = it }
        }
        viewModelScope.launch {
            dao.observeSolvedQuestions().collect { solved = it }
        }
    }

    fun selectTab(t: Tab) { tab = t; showLogged = false; if (t != Tab.TOPICS) openTopicKey = null }
    fun openLogged() { showLogged = true }
    fun openExam(e: ExamStat) { openExamId = e.id }
    fun openTopic(id: String?) { openTopicKey = id }

    fun back() {
        when {
            inLogged -> showLogged = false
            open != null -> openExamId = null
            topic != null -> openTopicKey = null
            else -> tab = Tab.STATS
        }
    }

    fun changeExamType(type: ExamType) {
        if (exam.examType == type) return
        if (exam.answers.any { it != null }) pendingExamType = type else switchExamType(type)
    }

    fun confirmExamType() {
        pendingExamType?.let { switchExamType(it) }
        pendingExamType = null
    }

    private fun switchExamType(type: ExamType) {
        val oldPhotos = exam.photos.values.toList()
        exam.examType = type
        exam.resize(slotsFor(type).size)
        if (oldPhotos.isNotEmpty()) {
            viewModelScope.launch { oldPhotos.forEach { QuestionPhotos.delete(getApplication(), it) } }
        }
    }

    fun saveExam(name: String, type: ExamType, rows: List<Pair<Slot, QuestionResult>>) {
        viewModelScope.launch {
            val id = dao.insertExam(Exam(type = type.code, date = System.currentTimeMillis(), label = name))
            dao.insertResults(rows.map { it.second.copy(examId = id) })
            exam.reset()
            exam.resize(slotsFor(exam.examType).size)
            tab = Tab.STATS
        }
    }

    /** Moves the exam to another day but keeps its time, so exams on the same day stay in order. */
    fun updateExam(e: ExamStat, label: String, day: LocalDate) {
        val date = Instant.ofEpochMilli(e.date).atZone(ZoneId.systemDefault()).with(day).toInstant().toEpochMilli()
        viewModelScope.launch { dao.updateExam(e.id, label, date) }
    }

    fun deleteExam(e: ExamStat) {
        viewModelScope.launch {
            val photos = dao.photoPathsForExam(e.id)
            db.withTransaction { dao.deleteResults(e.id); dao.deleteExam(e.id) }
            photos.forEach { QuestionPhotos.delete(getApplication(), it) }
            toDelete = null; openExamId = null
        }
    }

    fun unlog(r: LoggedRow) {
        viewModelScope.launch {
            dao.unlog(r.id)
            QuestionPhotos.delete(getApplication(), r.photoPath)
        }
    }

    fun setReview(r: LoggedRow, review: Review) {
        viewModelScope.launch { dao.setReview(r.id, review) }
    }

    fun setLoggedPhoto(r: LoggedRow, path: String?) {
        viewModelScope.launch {
            dao.setQuestionPhoto(r.id, path)
            if (r.photoPath != null && r.photoPath != path) QuestionPhotos.delete(getApplication(), r.photoPath)
        }
    }

    fun setLoggedMeta(r: LoggedRow, topicId: String?, reason: String?) {
        viewModelScope.launch {
            dao.setQuestionMeta(r.id, topicId, reason)
        }
    }

    fun setTopic(key: String, v: Boolean) {
        viewModelScope.launch { dao.setTopic(TopicProgress(key, v)) }
    }

    fun saveSolved(day: Long, lesson: String, count: Int) {
        viewModelScope.launch {
            dao.setSolvedQuestion(SolvedQuestion(day, lesson, count))
        }
    }

    fun saveNote(note: TodoNote) {
        viewModelScope.launch {
            if (note.id == 0L) dao.insertTodoNote(note) else dao.updateTodoNote(note)
        }
    }

    fun toggleNote(note: TodoNote, checked: Boolean) {
        viewModelScope.launch { dao.setTodoNoteDone(note.id, checked) }
    }

    fun deleteNote(note: TodoNote) {
        viewModelScope.launch { dao.deleteTodoNote(note) }
    }

    private suspend fun buildBackup() = BackupPayload(
        exams = dao.allExams(),
        results = dao.allResults(),
        topics = dao.allTopicProgress(),
        sessions = dao.sessions(),
        notes = dao.todoNotes(),
        solved = dao.solvedQuestions(),
        settings = BackupSettings(
            hue, bgHue, bgTint, glassOpacity, dark, lang.name, cur, clock24, exam.mode.name,
            dailyQuestionGoal, dailyStudyMinutesGoal, yksDateEpochDay
        )
    )

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            backupStatus = try {
                val payload = buildBackup()
                val photos = payload.results.mapNotNull { r -> r.photoPath?.let(::File) }.filter { it.isFile }.distinctBy { it.name }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        BackupManager.write(out, payload, photos)
                    } ?: throw IOException("Could not open output stream")
                }
                "Backup saved."
            } catch (e: Exception) {
                "Couldn't save backup."
            }
        }
    }

    fun importBackup(uri: Uri) {
        backupStatus = null
        viewModelScope.launch {
            try {
                pendingImport = PendingImport(uri, readBackup(uri))
            } catch (e: Exception) {
                backupStatus = "Couldn't read backup file."
            }
        }
    }

    fun confirmImport() {
        val import = pendingImport ?: return
        pendingImport = null
        viewModelScope.launch {
            backupStatus = try {
                restore(import)
                "Backup restored."
            } catch (e: Exception) {
                "Couldn't read backup file."
            }
        }
    }

    private suspend fun readBackup(uri: Uri, onPhoto: (String, InputStream) -> Unit = { _, _ -> }): BackupPayload =
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { BackupManager.read(it, onPhoto) }
                ?: throw IOException("Could not open input stream")
        }

    private suspend fun restore(import: PendingImport) {
        val payload = import.payload
        val photoDir = QuestionPhotos.dir(getApplication())
        // Paths in a backup belong to the phone that made it; only the file names carry over.
        fun local(path: String) = File(photoDir, File(path).name)
        val wanted = payload.results.mapNotNull { r -> r.photoPath?.let { local(it).name } }.toSet()
        val replaced = dao.allResults().mapNotNull { it.photoPath }
        val added = mutableListOf<File>()
        val results = try {
            readBackup(import.uri) { name, content ->
                val file = File(photoDir, name)
                if (name in wanted && !file.exists()) {
                    added += file
                    file.outputStream().use { content.copyTo(it) }
                }
            }
            payload.results.map { r ->
                r.copy(photoPath = r.photoPath?.let(::local)?.takeIf { it.isFile }?.absolutePath)
            }.also { results ->
                db.withTransaction {
                    dao.clearResults()
                    dao.clearExams()
                    dao.clearTopicProgress()
                    dao.clearSessions()
                    dao.clearTodoNotes()
                    dao.clearSolvedQuestions()
                    dao.insertExams(payload.exams)
                    dao.insertResults(results)
                    dao.insertTopicProgress(payload.topics)
                    dao.insertSessions(payload.sessions)
                    dao.insertTodoNotes(payload.notes)
                    dao.insertSolvedQuestions(payload.solved)
                }
            }
        } catch (e: Exception) {
            // Cancelled may mean already committed; a stray file is harmless, a missing photo is not.
            if (e !is CancellationException) added.forEach { it.delete() }
            throw e
        }
        payload.settings?.let(::applySettings)
        (replaced - results.mapNotNull { it.photoPath }.toSet()).forEach { QuestionPhotos.delete(getApplication(), it) }
    }

    private fun applySettings(s: BackupSettings) {
        updateHue(s.hue); updateBgHue(s.bgHue); updateBgTint(s.bgTint); updateGlassOpacity(s.glassOpacity)
        updateDark(s.dark)
        updateClock24(s.clock24)
        updateDailyQuestionGoal(s.dailyQuestionGoal)
        updateDailyStudyMinutesGoal(s.dailyStudyMinutesGoal)
        updateYksDate(s.yksDateEpochDay)
        Lang.values().firstOrNull { it.name == s.lang }?.let(::updateLang)
        InputMode.values().firstOrNull { it.name == s.mode }?.let(::changeMode)
        if (s.cur == "maarif" || s.cur == "classic") updateCur(s.cur)
    }

    fun clearBackupStatus() { backupStatus = null }

    private fun saveStudy() = prefs.edit {
        putBoolean("studyActive", studyActive)
        putLong("studyStart", studyStart)
        putLong("studyBase", studyBase)
        putString("studyLesson", studyLesson)
    }

    // Each stretch between pauses is saved as its own session row, so pauses never count as study time.
    private fun commitStretch() {
        val start = studyStart; val end = System.currentTimeMillis()
        if (start > 0 && end - start >= 2000) {
            studyBase += (end - start) / 1000
            val lesson = studyLesson
            viewModelScope.launch { dao.insertSession(StudySession(startMs = start, endMs = end, lesson = lesson)) }
        }
    }

    fun startStudy(lesson: String) {
        studyLesson = lesson; studyActive = true; studyBase = 0L; studyStart = System.currentTimeMillis(); saveStudy()
    }
    fun pauseStudy() { commitStretch(); studyStart = 0L; saveStudy() }
    fun resumeStudy() { studyStart = System.currentTimeMillis(); saveStudy() }
    fun stopStudy() { commitStretch(); studyActive = false; studyStart = 0L; studyBase = 0L; saveStudy() }

    fun updateHue(v: Float) { hue = v; prefs.edit { putFloat("hue", v) } }
    fun updateBgHue(v: Float) { bgHue = v; prefs.edit { putFloat("bgHue", v) } }
    fun updateBgTint(v: Float) { bgTint = v.coerceIn(0f, 1f); prefs.edit { putFloat("bgTint", bgTint) } }
    fun updateGlassOpacity(v: Float) { glassOpacity = v.coerceIn(0f, 1f); prefs.edit { putFloat("glassOpacity", glassOpacity) } }
    fun applyColorPreset(preset: com.example.yks.ui.ColorPreset) {
        hue = preset.accentHue
        bgHue = preset.bgHue
        bgTint = preset.bgTint
        prefs.edit {
            putFloat("hue", hue)
            putFloat("bgHue", bgHue)
            putFloat("bgTint", bgTint)
        }
    }
    fun resetColors() {
        hue = 211f; bgHue = 224f; bgTint = 0.48f; glassOpacity = 0.55f
        prefs.edit {
            putFloat("hue", hue)
            putFloat("bgHue", bgHue)
            putFloat("bgTint", bgTint)
            putFloat("glassOpacity", glassOpacity)
        }
    }
    fun updateDark(v: Boolean) { dark = v; prefs.edit { putBoolean("dark", v) } }
    fun updateLang(v: Lang) { lang = v; prefs.edit { putString("lang", v.name) } }
    fun updateCur(v: String) { cur = v; openTopicKey = null; prefs.edit { putString("cur", v) } }
    fun updateClock24(v: Boolean) { clock24 = v; prefs.edit { putBoolean("clock24", v) } }
    fun updateDailyQuestionGoal(v: Int) {
        val clamped = v.coerceIn(10, 1000)
        dailyQuestionGoal = clamped
        prefs.edit { putInt("dailyQuestionGoal", clamped) }
    }
    fun updateDailyStudyMinutesGoal(v: Int) {
        val clamped = v.coerceIn(15, 720)
        dailyStudyMinutesGoal = clamped
        prefs.edit { putInt("dailyStudyMinutesGoal", clamped) }
    }
    fun updateYksDate(epochDay: Long) {
        yksDateEpochDay = epochDay
        prefs.edit { putLong("yksDateEpochDay", epochDay) }
    }
    fun changeMode(m: InputMode) = exam.changeMode(m)

    fun checkForUpdates() {
        updateCheck = UpdateCheckResult.Checking
        viewModelScope.launch {
            updateCheck = try {
                @Suppress("DEPRECATION")
                val currentVersion = getApplication<Application>().packageManager
                    .getPackageInfo(getApplication<Application>().packageName, 0).versionName
                if (currentVersion == null) UpdateCheckResult.InvalidVersion
                else evaluateUpdate(currentVersion, fetchLatestRelease())
            } catch (e: IOException) {
                UpdateCheckResult.Failed(e.message)
            } catch (e: JSONException) {
                UpdateCheckResult.Failed("Invalid release response")
            }
        }
    }

    /** Downloads the APK from a GitHub release asset with progress and installs it directly. */
    fun installUpdate(apkUrl: String) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val file = File(app.cacheDir, "yks-tracker-update.apk")
            updateCheck = UpdateCheckResult.Downloading(0)
            updateCheck = try {
                withContext(Dispatchers.IO) {
                    downloadApk(apkUrl, file) { percent ->
                        updateCheck = UpdateCheckResult.Downloading(percent)
                    }
                }
                pendingUpdateFile = file
                pendingApkReady = true
                withContext(Dispatchers.Main.immediate) {
                    val launched = requestInstall(app, file)
                    if (launched) {
                        pendingUpdateFile = null
                        pendingApkReady = false
                    }
                }
                null
            } catch (e: Exception) {
                UpdateCheckResult.Failed(e.message)
            }
        }
    }

    fun resumePendingInstall() {
        val file = pendingUpdateFile?.takeIf { it.exists() } ?: run {
            pendingApkReady = false
            return
        }
        val launched = requestInstall(getApplication(), file)
        if (launched) {
            pendingUpdateFile = null
            pendingApkReady = false
        }
    }

    private fun downloadApk(apkUrl: String, file: File, onProgress: (Int?) -> Unit) {
        val connection = URL(apkUrl).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = REQUEST_TIMEOUT_MS
        connection.readTimeout = REQUEST_TIMEOUT_MS
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong
            var downloaded = 0L
            var lastPercent = -1
            file.outputStream().use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                onProgress(pct)
                            }
                        } else if (lastPercent == -1) {
                            lastPercent = 0
                            onProgress(null)
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun requestInstall(app: Application, file: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !app.packageManager.canRequestPackageInstalls()
        ) {
            // Remember the downloaded APK so the user doesn't have to download it again after enabling the toggle.
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }.also { app.startActivity(it) }
            return false
        }
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }.also { app.startActivity(it) }
        return true
    }
}

private const val REQUEST_TIMEOUT_MS = 8_000
