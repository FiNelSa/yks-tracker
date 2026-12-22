package com.example.yks.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val version: Int = BACKUP_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val exams: List<Exam>,
    val results: List<QuestionResult>,
    val topics: List<TopicProgress>,
    val sessions: List<StudySession>,
    val notes: List<TodoNote>,
    val solved: List<SolvedQuestion>
)

const val BACKUP_VERSION = 1

object BackupManager {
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
        return BackupPayload(
            version = version,
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            exams = exams,
            results = results,
            topics = topics,
            sessions = sessions,
            notes = notes,
            solved = solved
        )
    }

    private inline fun <T> JSONArray?.objects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).map { transform(getJSONObject(it)) }
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
}
