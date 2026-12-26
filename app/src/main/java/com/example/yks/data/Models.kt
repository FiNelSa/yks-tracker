package com.example.yks.data
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class Outcome { CORRECT, WRONG, BLANK }
/** Only meaningful for WRONG/BLANK. LOGGED = still to review, LEARNED = reviewed and understood. */
enum class Review { NONE, LOGGED, SKIPPED, LEARNED }
/** Stored in Exam.type. Both TYT (120 questions) and AYT_SAY (80 questions) are supported. */
enum class ExamType(val code: String) { TYT("TYT"), AYT_SAY("AYT_SAY") }

/** Standardized mistake reasons stored in QuestionResult.reason. */
val MISTAKE_REASONS = listOf("Knowledge gap", "Careless error", "Time pressure", "Misread question")

/** Net = Correct - Wrong / 4 (YKS rule). */
fun net(correct: Int, wrong: Int): Double = correct - wrong / 4.0
/** Net a mistake costs you: a wrong loses the point plus the 0.25 penalty, a blank loses 1. */
fun lostNet(wrong: Int, blank: Int): Double = wrong * 1.25 + blank * 1.0

@Entity data class Exam(@PrimaryKey(autoGenerate = true) val id: Long = 0, val type: String, val date: Long, val label: String)

@Entity(indices = [Index("examId")])
data class QuestionResult(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val examId: Long, val sectionId: String, val number: Int,
    val outcome: Outcome, val review: Review = Review.NONE,
    val topicId: String? = null, val reason: String? = null,
    val photoPath: String? = null
)

/** To-do checklist state. topicId = "<sectionId>:<topic name>". Only checked topics are stored. */
@Entity data class TopicProgress(@PrimaryKey val topicId: String, val done: Boolean)

/** A locally saved note that can also be marked complete. */
@Entity data class TodoNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val header: String,
    val body: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** Questions solved on one day (LocalDate.toEpochDay()) for a lesson key (see StudyLessons.kt: "TYT|Türkçe", "AYT|Matematik", "PARAGRAPH"). */
@Entity(primaryKeys = ["day", "lesson"])
data class SolvedQuestion(val day: Long, val lesson: String, val count: Int)

/** One logged, skipped or learned question joined with its exam, for the Logged questions screen. */
data class LoggedRow(
    val id: Long, val label: String, val date: Long, val sectionId: String,
    val number: Int, val outcome: Outcome, val review: Review, val photoPath: String? = null,
    val topicId: String? = null, val reason: String? = null
)

/** Aggregated result counts for one exam and section. */
data class ExamSectionStatRow(
    val examId: Long, val type: String, val label: String, val date: Long, val sectionId: String?,
    val total: Int, val correct: Int, val wrong: Int, val blank: Int
)

/** One study session recorded by the Clock screen (epoch milliseconds). */
@Entity data class StudySession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val startMs: Long, val endMs: Long,
    val lesson: String = ""   // see StudyLessons.kt: "TYT|Türkçe", "AYT|Fizik", "EXAM", "PARAGRAPH", "" = older sessions
)

@Dao interface ExamDao {
    @Insert suspend fun insertExam(e: Exam): Long
    @Insert suspend fun insertResults(r: List<QuestionResult>)
    @Query("""
        SELECT e.id AS examId, e.type, e.label, e.date, q.sectionId,
            COUNT(q.id) AS total,
            SUM(CASE WHEN q.outcome = 'CORRECT' THEN 1 ELSE 0 END) AS correct,
            SUM(CASE WHEN q.outcome = 'WRONG' THEN 1 ELSE 0 END) AS wrong,
            SUM(CASE WHEN q.outcome = 'BLANK' THEN 1 ELSE 0 END) AS blank
        FROM Exam e LEFT JOIN QuestionResult q ON q.examId = e.id
        GROUP BY e.id, e.type, e.label, e.date, q.sectionId
        ORDER BY e.date DESC, q.sectionId
    """)
    suspend fun examSectionStats(): List<ExamSectionStatRow>
    @Query("""
        SELECT e.id AS examId, e.type, e.label, e.date, q.sectionId,
            COUNT(q.id) AS total,
            SUM(CASE WHEN q.outcome = 'CORRECT' THEN 1 ELSE 0 END) AS correct,
            SUM(CASE WHEN q.outcome = 'WRONG' THEN 1 ELSE 0 END) AS wrong,
            SUM(CASE WHEN q.outcome = 'BLANK' THEN 1 ELSE 0 END) AS blank
        FROM Exam e LEFT JOIN QuestionResult q ON q.examId = e.id
        GROUP BY e.id, e.type, e.label, e.date, q.sectionId
        ORDER BY e.date DESC, q.sectionId
    """)
    fun observeExamSectionStats(): Flow<List<ExamSectionStatRow>>
    @Query("SELECT type FROM Exam WHERE id = :id") suspend fun examType(id: Long): String?
    @Query("SELECT q.id AS id, e.label AS label, e.date AS date, q.sectionId AS sectionId, q.number AS number, q.outcome AS outcome, q.review AS review, q.photoPath AS photoPath, q.topicId AS topicId, q.reason AS reason FROM QuestionResult q JOIN Exam e ON e.id = q.examId WHERE q.review = 'LOGGED' ORDER BY e.date DESC, q.sectionId, q.number")
    suspend fun logged(): List<LoggedRow>
    @Query("SELECT q.id AS id, e.label AS label, e.date AS date, q.sectionId AS sectionId, q.number AS number, q.outcome AS outcome, q.review AS review, q.photoPath AS photoPath, q.topicId AS topicId, q.reason AS reason FROM QuestionResult q JOIN Exam e ON e.id = q.examId WHERE q.review != 'NONE' ORDER BY e.date DESC, q.sectionId, q.number")
    fun observeMistakes(): Flow<List<LoggedRow>>
    @Query("UPDATE QuestionResult SET review = :review WHERE id = :id") suspend fun setReview(id: Long, review: Review)
    @Query("UPDATE QuestionResult SET review = 'NONE', photoPath = NULL WHERE id = :id") suspend fun unlog(id: Long)
    @Query("UPDATE QuestionResult SET photoPath = :path WHERE id = :id") suspend fun setQuestionPhoto(id: Long, path: String?)
    @Query("UPDATE QuestionResult SET topicId = :topicId, reason = :reason WHERE id = :id") suspend fun setQuestionMeta(id: Long, topicId: String?, reason: String?)
    @Query("SELECT photoPath FROM QuestionResult WHERE examId = :id AND photoPath IS NOT NULL") suspend fun photoPathsForExam(id: Long): List<String>
    @Query("DELETE FROM QuestionResult WHERE examId=:id") suspend fun deleteResults(id: Long)
    @Query("UPDATE Exam SET label = :label, date = :date WHERE id = :id") suspend fun updateExam(id: Long, label: String, date: Long)
    @Query("DELETE FROM Exam WHERE id=:id") suspend fun deleteExam(id: Long)
    @Query("SELECT topicId FROM TopicProgress WHERE done = 1") suspend fun doneTopics(): List<String>
    @Query("SELECT topicId FROM TopicProgress WHERE done = 1") fun observeDoneTopics(): Flow<List<String>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setTopic(p: TopicProgress)
    @Query("SELECT * FROM TodoNote ORDER BY createdAt DESC, id DESC") suspend fun todoNotes(): List<TodoNote>
    @Query("SELECT * FROM TodoNote ORDER BY createdAt DESC, id DESC") fun observeTodoNotes(): Flow<List<TodoNote>>
    @Insert suspend fun insertTodoNote(note: TodoNote): Long
    @Update suspend fun updateTodoNote(note: TodoNote)
    @Query("UPDATE TodoNote SET done = :done WHERE id = :id") suspend fun setTodoNoteDone(id: Long, done: Boolean)
    @Delete suspend fun deleteTodoNote(note: TodoNote)
    @Insert suspend fun insertSession(s: StudySession)
    @Query("SELECT * FROM StudySession ORDER BY startMs") suspend fun sessions(): List<StudySession>
    @Query("SELECT * FROM StudySession ORDER BY startMs") fun observeSessions(): Flow<List<StudySession>>
    @Query("SELECT * FROM SolvedQuestion") suspend fun solvedQuestions(): List<SolvedQuestion>
    @Query("SELECT * FROM SolvedQuestion") fun observeSolvedQuestions(): Flow<List<SolvedQuestion>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setSolvedQuestion(s: SolvedQuestion)

    // Backup / restore helpers
    @Query("SELECT * FROM Exam ORDER BY id") suspend fun allExams(): List<Exam>
    @Query("SELECT * FROM QuestionResult ORDER BY id") suspend fun allResults(): List<QuestionResult>
    @Query("SELECT * FROM TopicProgress") suspend fun allTopicProgress(): List<TopicProgress>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertExams(exams: List<Exam>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTopicProgress(items: List<TopicProgress>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSessions(items: List<StudySession>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTodoNotes(items: List<TodoNote>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSolvedQuestions(items: List<SolvedQuestion>)
    @Query("DELETE FROM QuestionResult") suspend fun clearResults()
    @Query("DELETE FROM Exam") suspend fun clearExams()
    @Query("DELETE FROM TopicProgress") suspend fun clearTopicProgress()
    @Query("DELETE FROM StudySession") suspend fun clearSessions()
    @Query("DELETE FROM TodoNote") suspend fun clearTodoNotes()
    @Query("DELETE FROM SolvedQuestion") suspend fun clearSolvedQuestions()
}

@TypeConverters(Conv::class)
@Database(entities = [Exam::class, QuestionResult::class, TopicProgress::class, StudySession::class, TodoNote::class, SolvedQuestion::class], version = 7, exportSchema = true)
abstract class AppDb : RoomDatabase() { abstract fun dao(): ExamDao }

/** Keeps your saved exams when the topics table is added. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `TopicProgress` (`topicId` TEXT NOT NULL, `done` INTEGER NOT NULL, PRIMARY KEY(`topicId`))")
    }
}
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `StudySession` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL)")
    }
}
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `TodoNote` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `header` TEXT NOT NULL, `body` TEXT NOT NULL, `done` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
    }
}
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `StudySession` ADD COLUMN `lesson` TEXT NOT NULL DEFAULT ''")
    }
}
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `SolvedQuestion` (`day` INTEGER NOT NULL, `lesson` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`day`, `lesson`))")
    }
}
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `QuestionResult` ADD COLUMN `photoPath` TEXT")
    }
}
class Conv {
    @TypeConverter fun o(v: Outcome) = v.name; @TypeConverter fun o(s: String) = Outcome.valueOf(s)
    @TypeConverter fun r(v: Review) = v.name;  @TypeConverter fun r(s: String) = Review.valueOf(s)
}
