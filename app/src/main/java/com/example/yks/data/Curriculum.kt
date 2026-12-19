package com.example.yks.data
import android.content.Context
import org.json.JSONObject

/** id = stable key for the to-do ticks (English name based, so it survives a language switch). name = what is shown. */
data class Topic(val id: String, val name: String)
data class Section(val id: String, val name: String, val questions: Int, val topics: List<Topic>)

object Curriculum {
    // Parsed once and reused: reading/parsing the asset on every theme/language change stalled the main thread.
    private val roots = HashMap<String, JSONObject>()
    private val sectionsCache = HashMap<String, List<Section>>()

    /** exam = "TYT" | "AYT_SAY", curriculum = "maarif" | "classic" (before Maarif), lang = "en" | "tr". */
    fun sections(ctx: Context, exam: String, curriculum: String, lang: String): List<Section> = synchronized(sectionsCache) {
        val key = "$curriculum|$exam|$lang"
        sectionsCache.getOrPut(key) {
            val root = roots.getOrPut(curriculum) {
                ctx.assets.open("curriculum.json").bufferedReader().use { JSONObject(it.readText()) }
            }
            val arr = root.getJSONObject("curricula").getJSONObject(curriculum).getJSONArray(exam)
            (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i); val id = s.getString("id"); val t = s.getJSONArray("topics")
                Section(id, s.getJSONObject("name").getString(lang), s.getInt("questions"), (0 until t.length()).map { j ->
                    val p = t.getJSONArray(j)   // [english, turkish]
                    Topic(if (curriculum == "maarif") "$id:${p.getString(0)}" else "$curriculum:$id:${p.getString(0)}",
                        p.getString(if (lang == "tr") 1 else 0))
                })
            }
        }
    }
}
