package com.example.yks.data

/** What a study session was spent on. Stored as text: "TYT|Türkçe", "AYT|Fizik", "EXAM|TYT", "EXAM|AYT", "PARAGRAPH" ("EXAM" alone and "" = older sessions). */
val TYT_LESSONS = listOf("Türkçe", "Tarih", "Coğrafya", "Felsefe", "Din Kültürü", "Temel Matematik", "Fizik", "Kimya", "Biyoloji")
val AYT_LESSONS = listOf("Matematik", "Fizik", "Kimya", "Biyoloji")
/** Curriculum ids of the lessons above, in the same order. */
val TYT_SECTIONS = listOf("tr", "hist", "geo", "phil", "rel", "math", "phy", "chem", "bio")
val AYT_SECTIONS = listOf("amath", "aphy", "achem", "abio")
private val LESSON_SECTIONS = TYT_LESSONS.map { "TYT|$it" }.zip(TYT_SECTIONS).toMap() + AYT_LESSONS.map { "AYT|$it" }.zip(AYT_SECTIONS)
/** The curriculum id behind a lesson key such as "TYT|Türkçe", or null for paragraphs and exams. */
fun lessonSection(key: String): String? = LESSON_SECTIONS[key]

const val LESSON_EXAM = "EXAM"
const val LESSON_PARAGRAPH = "PARAGRAPH"

/** Lessons are always STORED under these Turkish names; this is only the English display text ("Sosyal Bilimler" = the old combined Social entry). */
val LESSON_EN = mapOf(
    "Türkçe" to "Turkish", "Tarih" to "History", "Coğrafya" to "Geography", "Felsefe" to "Philosophy", "Din Kültürü" to "Religion",
    "Sosyal Bilimler" to "Social Sciences", "Temel Matematik" to "Basic Math", "Fen Bilimleri" to "Science",
    "Matematik" to "Math", "Fizik" to "Physics", "Kimya" to "Chemistry", "Biyoloji" to "Biology"
)