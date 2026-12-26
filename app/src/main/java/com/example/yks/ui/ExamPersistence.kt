package com.example.yks.ui

import com.example.yks.data.ExamType
import com.example.yks.data.Outcome
import com.example.yks.data.Review
import org.json.JSONArray
import org.json.JSONObject

/** Serializes the in-progress exam so it survives the activity being recreated or killed. */
internal fun encodeExamState(st: ExamState): String = JSONObject().apply {
    put("answers", JSONArray(st.answers.map { it?.name ?: JSONObject.NULL }))
    put("reviews", JSONObject().apply { st.reviews.forEach { (i, r) -> put(i.toString(), r.name) } })
    put("photos", JSONObject().apply { st.photos.forEach { (i, p) -> put(i.toString(), p) } })
    put("reasons", JSONObject().apply { st.reasons.forEach { (i, r) -> put(i.toString(), r) } })
    put("topicIds", JSONObject().apply { st.topicIds.forEach { (i, t) -> put(i.toString(), t) } })
    put("reviewed", JSONArray(st.reviewed))
    put("confirmed", st.confirmed)
    put("name", st.name)
    put("mode", st.mode.name)
    put("examType", st.examType.name)
}.toString()

/** Restores [encoded] into [st], ignoring corrupt or unknown values so a bad blob never blocks launch. */
internal fun decodeExamState(encoded: String?, st: ExamState) {
    if (encoded.isNullOrBlank()) return
    try {
        val o = JSONObject(encoded)
        val answers = o.optJSONArray("answers") ?: JSONArray()
        for (i in st.answers.indices) {
            val v = answers.opt(i) as? String
            st.answers[i] = v?.let { runCatching { Outcome.valueOf(it) }.getOrNull() }
        }
        st.reviews.clear()
        o.optJSONObject("reviews")?.let { r ->
            for (k in r.keys()) {
                val i = k.toIntOrNull() ?: continue
                val v = runCatching { Review.valueOf(r.getString(k)) }.getOrNull() ?: continue
                if (i in st.answers.indices) st.reviews[i] = v
            }
        }
        st.photos.clear()
        o.optJSONObject("photos")?.let { p ->
            for (k in p.keys()) {
                val i = k.toIntOrNull() ?: continue
                val path = p.optString(k, "")
                if (i in st.answers.indices && path.isNotBlank()) st.photos[i] = path
            }
        }
        st.reasons.clear()
        o.optJSONObject("reasons")?.let { r ->
            for (k in r.keys()) {
                val i = k.toIntOrNull() ?: continue
                val reason = r.optString(k, "")
                if (i in st.answers.indices && reason.isNotBlank()) st.reasons[i] = reason
            }
        }
        st.topicIds.clear()
        o.optJSONObject("topicIds")?.let { t ->
            for (k in t.keys()) {
                val i = k.toIntOrNull() ?: continue
                val topicId = t.optString(k, "")
                if (i in st.answers.indices && topicId.isNotBlank()) st.topicIds[i] = topicId
            }
        }
        // Older versions stored no order; questions were always reviewed from first to last.
        val order = o.optJSONArray("reviewed")?.let { r -> (0 until r.length()).map { r.optInt(it, -1) } } ?: st.reviews.keys.sorted()
        st.reviewed.clear()
        st.reviewed += order.filter { it in st.reviews }
        st.confirmed = o.optBoolean("confirmed", false)
        st.name = o.optString("name", "")
        runCatching { InputMode.valueOf(o.optString("mode", st.mode.name)) }.getOrNull()?.let { st.mode = it }
        runCatching { ExamType.valueOf(o.optString("examType", st.examType.name)) }.getOrNull()?.let { st.examType = it }
    } catch (_: Exception) {
        // keep whatever the state already held
    }
}
