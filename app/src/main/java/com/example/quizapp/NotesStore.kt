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
 * روی گوشی و جدا از آزمون‌ها نگه داشته می‌شود؛ کلید = شناسهٔ کتاب (BookIds) + نام فصل.
 * نسخه‌های قبلی فقط یک خلاصه برای هر فصل داشتند؛ آن خلاصه خودکار به‌عنوان اولین مرور درس خوانده می‌شود.
 */
object NotesStore {
    private const val PREFS = "chapter_notes"

    private fun key(scope: String, chapter: String) = scope + "\u0001" + chapter
    private fun listKey(scope: String, chapter: String) = scope + "\u0002" + chapter

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // scope = کلیدِ کتاب: «\u0005شناسه» یا (برای کتابِ بی‌شناسه) خودِ نام؛ BookIds.scope
    private fun reviewsIn(sp: android.content.SharedPreferences, scope: String, chapter: String): List<Review> {
        val raw = sp.getString(listKey(scope, chapter), null)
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
        val legacy = (sp.getString(key(scope, chapter), "") ?: "").trim()
        return if (legacy.isEmpty()) emptyList() else listOf(Review("", legacy))
    }

    private fun saveIn(e: android.content.SharedPreferences.Editor, scope: String, chapter: String, list: List<Review>) {
        val clean = list.filter { it.text.isNotBlank() }
        e.remove(key(scope, chapter)) // خلاصهٔ قدیمی دیگر لازم نیست؛ در فهرست تازه آمده است
        if (clean.isEmpty()) {
            e.remove(listKey(scope, chapter))
        } else {
            val arr = JSONArray()
            clean.forEach { arr.put(JSONObject().put("n", it.title.trim()).put("t", it.text.trim())) }
            e.putString(listKey(scope, chapter), arr.toString())
        }
    }

    /** مرور درس‌های یک فصل (فهرست خالی اگر چیزی ذخیره نشده باشد) */
    fun reviews(context: Context, book: String, chapter: String): List<Review> =
        reviewsIn(prefs(context), BookIds.scope(context, book), chapter)

    /** کل فهرست مرور درس‌های فصل را جایگزین می‌کند (فهرست خالی = پاک کردن همه) */
    fun saveReviews(context: Context, book: String, chapter: String, list: List<Review>) {
        val e = prefs(context).edit()
        saveIn(e, BookIds.scope(context, book), chapter, list)
        e.apply()
    }

    /**
     * تغییر نام فصل: مرور درس‌های فصل به نام تازه می‌روند (اگر فصلی با آن نام از قبل مرور داشت، پشت آن‌ها اضافه می‌شوند).
     * خلاصهٔ تک‌متنیِ نسخه‌های قبل هم همراه می‌رود.
     */
    fun renameChapter(context: Context, book: String, oldChapter: String, newChapter: String) {
        if (oldChapter == newChapter) return
        val sp = prefs(context)
        val s = BookIds.scope(context, book)
        val moved = reviewsIn(sp, s, oldChapter)
        if (moved.isEmpty()) return
        val e = sp.edit()
        saveIn(e, s, newChapter, reviewsIn(sp, s, newChapter) + moved)
        saveIn(e, s, oldChapter, emptyList())
        e.apply()
    }

    /** همهٔ فصل‌هایی که زیر این کلیدِ کتاب چیزی دارند (حتی «بدون فصل») */
    private fun chaptersOf(sp: android.content.SharedPreferences, scope: String): Set<String> {
        val chapters = LinkedHashSet<String>()
        for (k in sp.all.keys) {
            for (sep in listOf("\u0001", "\u0002")) {
                if (k.startsWith(scope + sep)) chapters.add(k.substring(scope.length + 1))
            }
        }
        return chapters
    }

    /**
     * تغییر نام کتاب. کتابِ دارای شناسه نیازی به جابه‌جایی ندارد (شناسه همان می‌ماند). فقط کتابِ بی‌شناسه
     * (نام‌کلیدیِ قدیمی) مرور درس‌هایش را با نام تازه نگه می‌دارد.
     */
    fun renameBook(context: Context, oldBook: String, newBook: String) {
        if (oldBook == newBook) return
        if (BookIds.idOf(context, oldBook) != null) return
        val sp = prefs(context)
        val to = BookIds.scope(context, newBook)
        val e = sp.edit()
        for (c in chaptersOf(sp, oldBook)) {
            val moved = reviewsIn(sp, oldBook, c)
            if (moved.isEmpty()) continue
            saveIn(e, to, c, reviewsIn(sp, to, c) + moved)
            saveIn(e, oldBook, c, emptyList())
        }
        e.apply()
    }

    /**
     * یک‌بار بعد از آمدن شناسه‌ها: مرور درس‌های نام‌کلیدی (نام ← شناسه) به کلیدِ شناسه‌دار می‌روند.
     * اگر زیر شناسه هم چیزی بود، مرورهای قدیمی پشت آن‌ها اضافه می‌شوند و چیزی پاک نمی‌شود.
     */
    fun adoptIds(context: Context, idByName: Map<String, String>) {
        val sp = prefs(context)
        val e = sp.edit()
        for ((name, id) in idByName) {
            val to = BookIds.SCOPE + id
            for (c in chaptersOf(sp, name)) {
                val moved = reviewsIn(sp, name, c)
                if (moved.isEmpty()) continue
                saveIn(e, to, c, reviewsIn(sp, to, c) + moved)
                saveIn(e, name, c, emptyList())
            }
        }
        e.apply()
    }

    /** با حذف کتاب: مرور درس‌های همهٔ فصل‌هایش پاک می‌شود */
    fun purgeBook(context: Context, book: String) {
        val sp = prefs(context)
        val s = BookIds.scope(context, book)
        val e = sp.edit()
        for (c in chaptersOf(sp, s)) saveIn(e, s, c, emptyList())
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
            o.keys().forEach { k ->
                // بخشِ کتاب (پیش از جداکنندهٔ \u0001 / \u0002) به کتابِ فعلی ترجمه می‌شود: شناسهٔ پشتیبان یا نامِ قدیمی
                val i = k.indexOfFirst { it == '\u0001' || it == '\u0002' }
                val nk = if (i < 0) k else BookIds.resolveIncoming(context, k.substring(0, i)) + k.substring(i)
                e.putString(nk, o.optString(k))
            }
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
