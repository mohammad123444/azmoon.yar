package com.example.quizapp

import android.content.Context

/** یک خط از خلاصهٔ نکته‌ها: عنوان یا نکته */
data class NoteLine(val heading: Boolean, val text: String)

/**
 * خلاصهٔ نکته‌های هر فصل (متنی که از پیام «خلاصهٔ نکته‌ها» گرفته و چسبانده می‌شود).
 * روی گوشی و جدا از آزمون‌ها نگه داشته می‌شود؛ کلید = نام کتاب + نام فصل.
 */
object NotesStore {
    private const val PREFS = "chapter_notes"

    private fun key(book: String, chapter: String) = book + "\u0001" + chapter

    fun get(context: Context, book: String, chapter: String): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(book, chapter), "") ?: ""

    fun set(context: Context, book: String, chapter: String, text: String) {
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        val t = text.trim()
        if (t.isEmpty()) e.remove(key(book, chapter)) else e.putString(key(book, chapter), t)
        e.apply()
    }

    private val NUMBERING = Regex("^\\s*(?:[0-9۰-۹]+\\s*[.)\\-–:]|[-*•▪●])\\s*")

    /** متن چسبانده‌شده را به عنوان («# عنوان») و نکته (خط شماره‌دار یا ساده) تبدیل می‌کند */
    fun parse(text: String): List<NoteLine> {
        val out = ArrayList<NoteLine>()
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("```")) continue
            if (line.startsWith("#")) {
                val h = line.trimStart('#', ' ').trim()
                if (h.isNotEmpty()) out.add(NoteLine(true, h))
            } else {
                val t = line.replace(NUMBERING, "").replace("**", "").trim()
                if (t.isNotEmpty()) out.add(NoteLine(false, t))
            }
        }
        return out
    }
}
