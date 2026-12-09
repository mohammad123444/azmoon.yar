package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * یک «تحلیل آزمون معلم»: نمونه‌آزمون‌های یک معلم برای یک کتاب و یک سال.
 * raw: متنِ «مشخصات آزمون معلم» که هوش مصنوعی نوشته (خالی = هنوز تحلیل نشده).
 * parts: اصلاحِ دستیِ معلم روی «بخش‌های کتاب» (خالی = همان نتیجهٔ تحلیل).
 */
data class TeacherAnalysis(
    val id: String,
    val bookId: String,
    val bookTitle: String,
    val year: String,
    val note: String = "",
    val raw: String = "",
    val parts: String = "",
    val createdAt: Long = 0L
) {
    val analyzed: Boolean get() = raw.isNotBlank() && TeacherSpec.parse(raw) != null
    val yearLabel: String get() = year.ifBlank { "بدون سال" }
}

/**
 * ذخیرهٔ تحلیل‌های آزمون معلم؛ «تحلیل آزمون‌های معلم» آن‌ها را می‌سازد و «شبیه‌سازی آزمون معلم» فقط از همین‌جا می‌خواند.
 * پیوند بین دو بخش: نام کتاب (و سال).
 */
object TeacherAnalysisStore {
    private const val PREFS = "teacher_analysis"
    private const val KEY = "list"

    fun bookKey(title: String): String = title.hashCode().toString().replace("-", "m")

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadAll(context: Context): List<TeacherAnalysis> {
        val raw = prefs(context).getString(KEY, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id")
                if (id.isEmpty()) null else TeacherAnalysis(
                    id = id,
                    bookId = o.optString("bookId"),
                    bookTitle = o.optString("bookTitle"),
                    year = o.optString("year"),
                    note = o.optString("note"),
                    raw = o.optString("raw"),
                    parts = o.optString("parts"),
                    createdAt = o.optLong("createdAt")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, list: List<TeacherAnalysis>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("bookId", it.bookId).put("bookTitle", it.bookTitle)
                    .put("year", it.year).put("note", it.note).put("raw", it.raw).put("parts", it.parts)
                    .put("createdAt", it.createdAt)
            )
        }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
    }

    fun get(context: Context, id: String): TeacherAnalysis? = loadAll(context).firstOrNull { it.id == id }

    /** تحلیل تازه (هنوز بدون مشخصات) می‌سازد و برمی‌گرداند */
    fun create(context: Context, bookId: String, bookTitle: String, year: String, note: String = ""): TeacherAnalysis {
        val a = TeacherAnalysis(
            id = "a" + System.currentTimeMillis(), bookId = bookId, bookTitle = bookTitle,
            year = year.trim(), note = note.trim(), createdAt = System.currentTimeMillis()
        )
        saveAll(context, loadAll(context) + a)
        return a
    }

    fun update(context: Context, a: TeacherAnalysis) {
        saveAll(context, loadAll(context).map { if (it.id == a.id) a else it })
    }

    fun delete(context: Context, id: String) {
        saveAll(context, loadAll(context).filter { it.id != id })
        try { File(context.filesDir, "teacher_samples/$id").deleteRecursively() } catch (e: Exception) { }
    }

    /** تحلیل‌های یک کتاب (جدیدترین سال اول) */
    fun forBook(context: Context, title: String): List<TeacherAnalysis> =
        loadAll(context).filter { it.bookTitle == title }.sortedWith(compareByDescending<TeacherAnalysis> { it.year }.thenByDescending { it.createdAt })

    /** مشخصاتِ یک تحلیل (با اصلاحِ دستیِ بخش‌ها)؛ null = هنوز تحلیل نشده */
    fun specOf(a: TeacherAnalysis): TeacherSpec? {
        val sp = TeacherSpec.parse(a.raw) ?: return null
        if (a.parts.isBlank()) return sp
        val parts = TeacherSpec.parseParts(a.parts)
        return if (parts.isEmpty()) sp else sp.withParts(parts)
    }

    /** چند تحلیل (مثلاً چند سال) را یکی می‌کند: میانگین تعدادها و جمع نقشهٔ موضوع‌ها */
    fun merged(list: List<TeacherAnalysis>): TeacherSpec? = TeacherSpec.merge(list.mapNotNull { specOf(it) })

    /**
     * مشخصاتی که پیش از این مستقیم در پنجرهٔ شبیه‌سازی ثبت شده بود (به ازای هر کتاب) را یک بار به این فهرست می‌آورد
     * تا چیزی از دست نرود. titles: نام کتاب‌های کتابخانه.
     */
    fun migrateLegacy(context: Context, books: List<Pair<String, String>>) {
        val lib = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        val mine = prefs(context)
        var list = loadAll(context)
        var changed = false
        for ((bookId, title) in books) {
            val key = bookKey(title)
            val flag = "mig@$key"
            if (mine.getBoolean(flag, false)) continue
            val raw = lib.getString("sim_spec@$key", "").orEmpty()
            if (raw.isNotBlank() && TeacherSpec.parse(raw) != null) {
                // شناسه = کلید کتاب تا نمونه‌هایی که قبلاً برای همین کتاب ذخیره شده بود همین‌جا پیدا شوند
                list = list + TeacherAnalysis(
                    id = key, bookId = bookId, bookTitle = title, year = "", raw = raw,
                    parts = lib.getString("sim_parts@$key", "").orEmpty(), createdAt = System.currentTimeMillis()
                )
                changed = true
            }
            mine.edit().putBoolean(flag, true).apply()
        }
        if (changed) saveAll(context, list)
    }
}
