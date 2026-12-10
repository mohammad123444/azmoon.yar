package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * سوال‌هایی که دانش‌آموز غلط جواب داده («اشتباهات من»)؛ فقط روی همین گوشی، جدا از آزمون‌ها.
 * هر سوال با کتاب + فصل + متن سوال شناخته می‌شود؛ «کتاب» شناسهٔ کتاب است (BookIds)، نه نامش، پس با تغییر نام می‌ماند. وقتی بعداً درست جواب داده شود از فهرست برمی‌افتد.
 * خود سوال (با گزینه‌ها و پاسخ) نگه داشته می‌شود تا حتی اگر آزمون اصلی تغییر کند، آزمونِ اشتباهات ساخته شود.
 */
object WrongStore {
    private const val PREFS = "wrong_questions"
    private const val KEY = "list"
    private val COLL = DocDb.Coll("wrong", PREFS, KEY) { it.optString("b") + "\u0001" + it.optString("c") + "\u0001" + it.optString("q").trim() }

    private class Item(val book: String, val chapter: String, val q: Question)

    private fun id(book: String, chapter: String, q: Question) = book + "\u0001" + chapter + "\u0001" + q.q.trim()

    private fun load(context: Context): MutableList<Item> =
        parse(DocDb.read(context, COLL))

    private fun parse(raw: String?): MutableList<Item> {
        if (raw == null) return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<Item>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val opts = o.optJSONArray("o")
                val options = if (opts == null) emptyList() else (0 until opts.length()).map { opts.optString(it) }
                out.add(
                    Item(
                        o.optString("b"), o.optString("c"),
                        Question(
                            q = o.optString("q"), a = o.optString("a"), addedAt = o.optLong("t"),
                            analysis = o.optString("n"), options = options, correct = o.optInt("k", -1)
                        )
                    )
                )
            }
            out
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun save(context: Context, list: List<Item>) {
        val arr = JSONArray()
        list.forEach {
            val o = JSONObject()
                .put("b", it.book).put("c", it.chapter).put("q", it.q.q).put("a", it.q.a)
                .put("t", it.q.addedAt).put("n", it.q.analysis).put("k", it.q.correct)
            val opts = JSONArray()
            it.q.options.forEach { op -> opts.put(op) }
            o.put("o", opts)
            arr.put(o)
        }
        DocDb.write(context, COLL, arr.toString())
    }

    /**
     * نتیجهٔ یک آزمون را ثبت می‌کند: marks[i] برای questions[i]؛ false یعنی غلط (به فهرست اضافه می‌شود)،
     * true یعنی درست (از فهرست برمی‌افتد) و بدون نشانه (null) دست نمی‌خورد.
     */
    fun record(context: Context, book: String, chapter: String, questions: List<Question>, marks: Map<Int, Boolean>) {
        if (book.isBlank() || questions.isEmpty()) return
        val bk = BookIds.scope(context, book)
        val list = load(context)
        var changed = false
        for (i in questions.indices) {
            val q = questions[i]
            if (q.q.isBlank()) continue
            val key = id(bk, chapter, q)
            val idx = list.indexOfFirst { id(it.book, it.chapter, it.q) == key }
            when (marks[i]) {
                false -> {
                    if (idx >= 0) list[idx] = Item(bk, chapter, q) else list.add(Item(bk, chapter, q))
                    changed = true
                }
                true -> if (idx >= 0) { list.removeAt(idx); changed = true }
                null -> Unit
            }
        }
        if (changed) save(context, list)
    }

    /** فهرست اشتباهات برای فایل پشتیبان */
    fun exportRaw(context: Context): String =
        DocDb.read(context, COLL) ?: "[]"

    /** اشتباهاتِ فایل پشتیبان با فهرست فعلی ادغام می‌شود (سوال تکراری یک بار می‌ماند) */
    fun importRaw(context: Context, raw: String) {
        val incoming = parse(raw)
        if (incoming.isEmpty()) return
        val list = load(context)
        incoming.forEach { inc ->
            // بخشِ کتاب به کتابِ فعلی ترجمه می‌شود (شناسهٔ پشتیبان یا نامِ قدیمی)
            val n = Item(BookIds.resolveIncoming(context, inc.book), inc.chapter, inc.q)
            val key = id(n.book, n.chapter, n.q)
            val idx = list.indexOfFirst { id(it.book, it.chapter, it.q) == key }
            if (idx >= 0) list[idx] = n else list.add(n)
        }
        save(context, list)
    }

    /** سوال‌های اشتباهِ یک فصل (فصل خالی = آزمون‌های بدون فصل) */
    fun forChapter(context: Context, book: String, chapter: String): List<Question> =
        BookIds.scope(context, book).let { bk -> load(context).filter { it.book == bk && it.chapter == chapter }.map { it.q } }

    /**
     * تغییر نام کتاب. کتابِ دارای شناسه نیازی به جابه‌جایی ندارد؛ فقط کتابِ بی‌شناسه (نام‌کلیدیِ قدیمی)
     * «اشتباهات من»ش با نام تازه ادامه پیدا می‌کند (تکراری‌های هم‌کلید یکی می‌شوند).
     */
    fun renameBook(context: Context, oldBook: String, newBook: String) {
        if (oldBook == newBook) return
        if (BookIds.idOf(context, oldBook) != null) return
        val to = BookIds.scope(context, newBook)
        val list = load(context)
        if (list.none { it.book == oldBook }) return
        save(context, list.map { if (it.book == oldBook) Item(to, it.chapter, it.q) else it }.distinctBy { id(it.book, it.chapter, it.q) })
    }

    /** یک‌بار بعد از آمدن شناسه‌ها: ردیف‌های نام‌کلیدی (نام ← شناسه) به شناسهٔ همان کتاب می‌روند */
    fun adoptIds(context: Context, idByName: Map<String, String>) {
        val list = load(context)
        if (list.none { it.book in idByName }) return
        save(context, list.map { val id = idByName[it.book]; if (id == null) it else Item(BookIds.SCOPE + id, it.chapter, it.q) }
            .distinctBy { id(it.book, it.chapter, it.q) })
    }

    /** با حذف کتاب: «اشتباهات من»ِ همهٔ فصل‌هایش پاک می‌شود */
    fun purgeBook(context: Context, book: String) {
        val bk = BookIds.scope(context, book)
        val list = load(context)
        if (list.none { it.book == bk }) return
        save(context, list.filterNot { it.book == bk })
    }

    /** تغییر نام فصل: «اشتباهات من» آن فصل با نام تازه ادامه پیدا می‌کند */
    fun renameChapter(context: Context, book: String, oldChapter: String, newChapter: String) {
        if (oldChapter == newChapter) return
        val list = load(context)
        val bk = BookIds.scope(context, book)
        if (list.none { it.book == bk && it.chapter == oldChapter }) return
        save(context, list.map { if (it.book == bk && it.chapter == oldChapter) Item(it.book, newChapter, it.q) else it }.distinctBy { id(it.book, it.chapter, it.q) })
    }

    fun clearChapter(context: Context, book: String, chapter: String) {
        val bk = BookIds.scope(context, book)
        save(context, load(context).filterNot { it.book == bk && it.chapter == chapter })
    }
}
