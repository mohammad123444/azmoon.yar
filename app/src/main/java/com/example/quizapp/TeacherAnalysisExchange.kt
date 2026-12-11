package com.example.quizapp

import org.json.JSONArray
import org.json.JSONObject

/**
 * رد و بدل کردن «تحلیل آزمون‌های معلم»: هم برای پشتیبان (BackupSections) و هم برای خروجی/ورودی متنی بین گوشی‌ها و همکارها.
 * منطقِ خالص است (بدون Context) تا روی JVM تست شود. ورودی همیشه «نادرست‌باور» خوانده می‌شود: متن یا فایلِ پشتیبان ممکن است
 * از جای دیگر آمده باشد، پس شناسه‌ها پاک‌سازی و طول‌ها محدود می‌شود.
 */
object TeacherAnalysisExchange {
    const val HEADER = "AZMOONYAR-ANALYSES"
    const val VERSION = 1

    /** سقف تعداد تحلیل در یک متن یا پشتیبان، و سقف طول فیلدها */
    const val MAX_ITEMS = 300
    const val MAX_RAW = 60_000
    const val MAX_FIELD = 200

    fun toJsonArray(list: List<TeacherAnalysis>): JSONArray {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("bookId", it.bookId).put("bookTitle", it.bookTitle)
                    .put("year", it.year).put("note", it.note).put("raw", it.raw).put("parts", it.parts)
                    .put("createdAt", it.createdAt).put("teacher", it.teacher)
            )
        }
        return arr
    }

    /** شناسه‌ای که در مسیر فایل هم به کار می‌رود (teacher_samples/<id>) پس فقط حرف و عدد لاتین، «_» و «-» */
    private val ID_RE = Regex("^[A-Za-z0-9_-]{1,40}$")

    /**
     * sanitize = true برای ورودی بیرونی (متن، پشتیبان): شناسهٔ نامعتبر با شناسهٔ امن جایگزین می‌شود و طول فیلدها محدود می‌شود.
     * requireRaw = true: تحلیلِ بدون مشخصاتِ قابل‌خواندن نادیده گرفته می‌شود.
     * skipped: تعداد موردهای ردشده را (اگر خواسته شود) برمی‌گرداند.
     */
    fun fromJsonArray(arr: JSONArray, sanitize: Boolean, requireRaw: Boolean = false, skipped: IntArray? = null): List<TeacherAnalysis> {
        val out = ArrayList<TeacherAnalysis>()
        for (i in 0 until minOf(arr.length(), if (sanitize) MAX_ITEMS else Int.MAX_VALUE)) {
            val o = arr.optJSONObject(i)
            if (o == null) { skipped?.let { it[0]++ }; continue }
            var id = o.optString("id")
            val raw = o.optString("raw").let { if (sanitize) it.take(MAX_RAW) else it }
            if (requireRaw && (raw.isBlank() || TeacherSpec.parse(raw) == null)) { skipped?.let { it[0]++ }; continue }
            fun f(k: String) = o.optString(k).let { if (sanitize) it.take(MAX_FIELD) else it }
            val title = f("bookTitle")
            if (sanitize) {
                if (title.isBlank()) { skipped?.let { it[0]++ }; continue }
                if (!ID_RE.matches(id)) id = "i" + Math.abs((title + f("year") + raw).hashCode())
            } else if (id.isEmpty()) continue
            out.add(
                TeacherAnalysis(
                    id = id, bookId = f("bookId"), bookTitle = title, year = f("year"), note = f("note"),
                    raw = raw, parts = o.optString("parts").let { if (sanitize) it.take(MAX_RAW) else it },
                    createdAt = o.optLong("createdAt", 0L), teacher = f("teacher")
                )
            )
        }
        return out
    }

    /** متنِ خروجی: سطر نشانه، یک سطر خوانا برای آدم، و JSON فشرده. فقط تحلیل‌های آماده (با مشخصات) می‌آید. */
    fun exportText(list: List<TeacherAnalysis>): String {
        val ready = list.filter { it.raw.isNotBlank() && TeacherSpec.parse(it.raw) != null }
        val books = ready.map { it.bookTitle }.distinct()
        val sb = StringBuilder()
        sb.append(HEADER).append(" v").append(VERSION).append('\n')
        sb.append("تحلیل آزمون‌های معلم (آزمون‌یار): ").append(ready.size).append(" تحلیل از ").append(books.size).append(" کتاب")
        if (books.isNotEmpty()) sb.append(" — ").append(books.take(5).joinToString("، ")).append(if (books.size > 5) "، ..." else "")
        sb.append('\n')
        sb.append(JSONObject().put("v", VERSION).put("items", toJsonArray(ready)).toString())
        return sb.toString()
    }

    class Parsed(val items: List<TeacherAnalysis>, val skipped: Int)

    /** null = این متن خروجی تحلیل آزمون‌یار نیست (یا خراب است). متنِ پیرامونِ نشانه و JSON (مثل «فوروارد شده از ...») نادیده گرفته می‌شود. */
    fun parseText(text: String): Parsed? {
        val h = text.indexOf(HEADER)
        if (h < 0) return null
        val start = text.indexOf('{', h)
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try {
            val o = JSONObject(text.substring(start, end + 1))
            val arr = o.optJSONArray("items") ?: return null
            val skipped = intArrayOf(0)
            val items = fromJsonArray(arr, sanitize = true, requireRaw = true, skipped = skipped)
            Parsed(items, skipped[0] + maxOf(0, arr.length() - MAX_ITEMS))
        } catch (e: Exception) {
            null
        }
    }

    class MergeResult(val list: List<TeacherAnalysis>, val added: Int, val filled: Int, val same: Int)

    private fun sameRaw(a: String, b: String): Boolean =
        a.isNotBlank() && a.filter { !it.isWhitespace() } == b.filter { !it.isWhitespace() }

    /**
     * ادغامِ بی‌خطر: چیزی از موجود پاک یا جایگزین نمی‌شود.
     *  - شناسهٔ یکسان: فقط جاهای خالیِ موجود (مشخصات، اصلاح بخش‌ها، توضیح) پر می‌شود؛ وگرنه همان می‌ماند.
     *  - شناسهٔ تازه ولی همان کتاب + سال + همان مشخصات: تکراری است و اضافه نمی‌شود.
     *  - بقیه اضافه می‌شوند. bookIdOf: شناسهٔ کتابِ هم‌نام در کتابخانهٔ این گوشی (اگر بود).
     */
    fun merge(existing: List<TeacherAnalysis>, incoming: List<TeacherAnalysis>, bookIdOf: (String) -> String? = { null }): MergeResult {
        val list = ArrayList(existing)
        var added = 0
        var filled = 0
        var same = 0
        for (a in incoming) {
            val i = list.indexOfFirst { it.id == a.id }
            if (i >= 0) {
                val cur = list[i]
                val next = cur.copy(
                    raw = cur.raw.ifBlank { a.raw },
                    parts = if (cur.raw.isBlank() || sameRaw(cur.raw, a.raw)) cur.parts.ifBlank { a.parts } else cur.parts,
                    note = cur.note.ifBlank { a.note },
                    teacher = cur.teacher.ifBlank { a.teacher },
                    year = cur.year.ifBlank { a.year }
                )
                if (next != cur) { list[i] = next; filled++ } else same++
                continue
            }
            val dup = a.raw.isNotBlank() && list.any { it.bookTitle == a.bookTitle && it.year == a.year && sameRaw(it.raw, a.raw) }
            if (dup) { same++; continue }
            list.add(a.copy(bookId = bookIdOf(a.bookTitle) ?: a.bookId))
            added++
        }
        return MergeResult(list, added, filled, same)
    }
}
