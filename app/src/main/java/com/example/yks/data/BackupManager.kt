package com.example.yks.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupPayload(
    val version: Int = BACKUP_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val exams: List<Exam>,
    val results: List<QuestionResult>,
    val topics: List<TopicProgress>,
    val sessions: List<StudySession>,
    val notes: List<TodoNote>,
    val solved: List<SolvedQuestion>,
    val settings: BackupSettings? = null
)

/** Preferences worth carrying to a new phone. Null in version 1 backups. */
data class BackupSettings(
    val hue: Float, val bgHue: Float, val bgTint: Float, val glassOpacity: Float,
    val dark: Boolean, val lang: String, val cur: String, val clock24: Boolean, val mode: String,
    val dailyQuestionGoal: Int, val dailyStudyMinutesGoal: Int, val yksDateEpochDay: Long
)

const val BACKUP_VERSION = 2
private const val DATA_ENTRY = "backup.json"
private const val PHOTO_DIR = "photos/"

object BackupManager {
    /** A backup is a zip holding backup.json and every question photo under photos/. */
    fun write(out: OutputStream, payload: BackupPayload, photos: List<File>) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_ENTRY))
            zip.write(encode(payload).toByteArray())
            photos.forEach { photo ->
                zip.putNextEntry(ZipEntry(PHOTO_DIR + photo.name))
                photo.inputStream().use { it.copyTo(zip) }
            }
        }
    }

    /** Reads a zip backup or a plain JSON one (app v0.7). [onPhoto] gets each photo's file name and content. */
    fun read(input: InputStream, onPhoto: (String, InputStream) -> Unit = { _, _ -> }): BackupPayload {
        val stream = input.buffered()
        stream.mark(2)
        val isZip = stream.read() == 'P'.code && stream.read() == 'K'.code
        stream.reset()
        if (!isZip) return decode(stream.readBytes().decodeToString())

        var payload: BackupPayload? = null
        val zip = ZipInputStream(stream)
        while (true) {
            val name = zip.nextEntry?.name ?: break
            if (name == DATA_ENTRY) payload = decode(zip.readBytes().decodeToString())
            else if (name.startsWith(PHOTO_DIR)) onPhoto(name.removePrefix(PHOTO_DIR), zip)
        }
        return requireNotNull(payload) { "Not a YKS Tracker backup" }
    }

    fun encode(payload: BackupPayload): String = JSONObject().apply {
        put("version", payload.version)
        put("exportedAt", payload.exportedAt)
        put("exams", JSONArray().apply {
            payload.exams.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("type", e.type)
                    put("date", e.date)
                    put("label", e.label)
                })
            }
        })
        put("results", JSONArray().apply {
            payload.results.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("examId", r.examId)
                    put("sectionId", r.sectionId)
                    put("number", r.number)
                    put("outcome", r.outcome.name)
                    put("review", r.review.name)
                    put("topicId", r.topicId ?: JSONObject.NULL)
                    put("reason", r.reason ?: JSONObject.NULL)
                    put("photoPath", r.photoPath ?: JSONObject.NULL)
                })
            }
        })
        put("topics", JSONArray().apply {
            payload.topics.forEach { t ->
                put(JSONObject().apply {
                    put("topicId", t.topicId)
                    put("done", t.done)
                })
            }
        })
        put("sessions", JSONArray().apply {
            payload.sessions.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("startMs", s.startMs)
                    put("endMs", s.endMs)
                    put("lesson", s.lesson)
                })
            }
        })
        put("notes", JSONArray().apply {
            payload.notes.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("header", n.header)
                    put("body", n.body)
                    put("done", n.done)
                    put("createdAt", n.createdAt)
                })
            }
        })
        put("solved", JSONArray().apply {
            payload.solved.forEach { s ->
                put(JSONObject().apply {
                    put("day", s.day)
                    put("lesson", s.lesson)
                    put("count", s.count)
                })
            }
        })
        payload.settings?.let { s ->
            put("settings", JSONObject().apply {
                put("hue", s.hue.toDouble())
                put("bgHue", s.bgHue.toDouble())
                put("bgTint", s.bgTint.toDouble())
                put("glassOpacity", s.glassOpacity.toDouble())
                put("dark", s.dark)
                put("lang", s.lang)
                put("cur", s.cur)
                put("clock24", s.clock24)
                put("mode", s.mode)
                put("dailyQuestionGoal", s.dailyQuestionGoal)
                put("dailyStudyMinutesGoal", s.dailyStudyMinutesGoal)
                put("yksDateEpochDay", s.yksDateEpochDay)
            })
        }
    }.toString()

    fun decode(json: String): BackupPayload {
        val root = JSONObject(json)
        val version = root.optInt("version", 0)
        require(version in 1..BACKUP_VERSION) { "Unsupported backup version: $version" }

        val exams = root.optJSONArray("exams").objects { o ->
            Exam(
                id = o.getLong("id"),
                type = o.getString("type"),
                date = o.getLong("date"),
                label = o.getString("label")
            )
        }
        val results = root.optJSONArray("results").objects { o ->
            QuestionResult(
                id = o.getLong("id"),
                examId = o.getLong("examId"),
                sectionId = o.getString("sectionId"),
                number = o.getInt("number"),
                outcome = Outcome.valueOf(o.getString("outcome")),
                review = Review.valueOf(o.optString("review", Review.NONE.name)),
                topicId = o.optNullableString("topicId"),
                reason = o.optNullableString("reason"),
                photoPath = o.optNullableString("photoPath")
            )
        }
        val topics = root.optJSONArray("topics").objects { o ->
            TopicProgress(
                topicId = o.getString("topicId"),
                done = o.optBoolean("done", false)
            )
        }
        val sessions = root.optJSONArray("sessions").objects { o ->
            StudySession(
                id = o.getLong("id"),
                startMs = o.getLong("startMs"),
                endMs = o.getLong("endMs"),
                lesson = o.optString("lesson", "")
            )
        }
        val notes = root.optJSONArray("notes").objects { o ->
            TodoNote(
                id = o.getLong("id"),
                header = o.optString("header", ""),
                body = o.optString("body", ""),
                done = o.optBoolean("done", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val solved = root.optJSONArray("solved").objects { o ->
            SolvedQuestion(
                day = o.getLong("day"),
                lesson = o.getString("lesson"),
                count = o.getInt("count")
            )
        }
        val settings = root.optJSONObject("settings")?.let { o ->
            BackupSettings(
                hue = o.getDouble("hue").toFloat(),
                bgHue = o.getDouble("bgHue").toFloat(),
                bgTint = o.getDouble("bgTint").toFloat(),
                glassOpacity = o.getDouble("glassOpacity").toFloat(),
                dark = o.getBoolean("dark"),
                lang = o.getString("lang"),
                cur = o.getString("cur"),
                clock24 = o.getBoolean("clock24"),
                mode = o.getString("mode"),
                dailyQuestionGoal = o.getInt("dailyQuestionGoal"),
                dailyStudyMinutesGoal = o.getInt("dailyStudyMinutesGoal"),
                yksDateEpochDay = o.getLong("yksDateEpochDay")
            )
        }
        return BackupPayload(
            version = version,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            exams = exams,
            results = results,
            topics = topics,
            sessions = sessions,
            notes = notes,
            solved = solved,
            settings = settings
        )
    }

    private inline fun <T> JSONArray?.objects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).map { transform(getJSONObject(it)) }
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
}
