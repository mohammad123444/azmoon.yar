package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** یک خط از خلاصهٔ نکته‌ها: عنوان یا نکته */
data class NoteLine(val heading: Boolean, val text: String)

/** یک مرور درس: عنوان (مثلاً «مرور کل فصل») و متن خلاصهٔ نکته‌ها */
data class Review(val title: String, val text: String)

/**
 * مرور درس‌های هر فصل (یک یا چند مورد؛ هر کدام عنوان و متنِ خلاصهٔ نکته‌ها دارد).
 * روی گوشی و جدا از آزمون‌ها نگه داشته می‌شود؛ کلید = نام کتاب + نام فصل.
 * نسخه‌های قبلی فقط یک خلاصه برای هر فصل داشتند؛ آن خلاصه خودکار به‌عنوان اولین مرور درس خوانده می‌شود.
 */
object NotesStore {
    private const val PREFS = "chapter_notes"

    private fun key(book: String, chapter: String) = book + "\u0001" + chapter
    private fun listKey(book: String, chapter: String) = book + "\u0002" + chapter

    /** مرور درس‌های یک فصل (فهرست خالی اگر چیزی ذخیره نشده باشد) */
    fun reviews(context: Context, book: String, chapter: String): List<Review> {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(listKey(book, chapter), null)
        if (raw != null) {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val text = o.optString("t").trim()
                    if (text.isEmpty()) null else Review(o.optString("n").trim(), text)
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
        // خلاصهٔ تک‌متنیِ نسخه‌های قبل
        val legacy = (sp.getString(key(book, chapter), "") ?: "").trim()
        return if (legacy.isEmpty()) emptyList() else listOf(Review("", legacy))
    }

    /** کل فهرست مرور درس‌های فصل را جایگزین می‌کند (فهرست خالی = پاک کردن همه) */
    fun saveReviews(context: Context, book: String, chapter: String, list: List<Review>) {
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        val clean = list.filter { it.text.isNotBlank() }
        e.remove(key(book, chapter)) // خلاصهٔ قدیمی دیگر لازم نیست؛ در فهرست تازه آمده است
        if (clean.isEmpty()) {
            e.remove(listKey(book, chapter))
        } else {
            val arr = JSONArray()
            clean.forEach { arr.put(JSONObject().put("n", it.title.trim()).put("t", it.text.trim())) }
            e.putString(listKey(book, chapter), arr.toString())
        }
        e.apply()
    }

    fun hasReviews(context: Context, book: String, chapter: String): Boolean =
        reviews(context, book, chapter).isNotEmpty()

    /** فصل‌هایی از کتاب که آزمون یا مرور درس دارند (برای نمایش به دانش‌آموز) */
    fun visibleChapters(context: Context, book: Book): List<String> =
        book.allChapters.filter { book.examsIn(it).isNotEmpty() || hasReviews(context, book.name, it) }

    /** همهٔ مرور درس‌ها برای فایل پشتیبان (JSON) */
    fun exportAll(context: Context): String {
        val o = JSONObject()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) -> if (v is String) o.put(k, v) }
        return o.toString()
    }

    /** مرور درس‌های فایل پشتیبان را به مرور درس‌های فعلی اضافه می‌کند (هم‌کلید: از پشتیبان) */
    fun importAll(context: Context, raw: String) {
        try {
            val o = JSONObject(raw)
            val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            o.keys().forEach { k -> e.putString(k, o.optString(k)) }
            e.apply()
        } catch (ex: Exception) { }
    }

    /** یک مرور درس تازه به آخر فهرست فصل اضافه می‌شود */
    fun addReview(context: Context, book: String, chapter: String, title: String, text: String) {
        if (text.isBlank()) return
        saveReviews(context, book, chapter, reviews(context, book, chapter) + Review(title.trim(), text.trim()))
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
