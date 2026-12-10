package com.example.quizapp

import android.content.Context
import org.json.JSONArray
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
            TeacherAnalysisExchange.fromJsonArray(JSONArray(raw), sanitize = false)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, list: List<TeacherAnalysis>) {
        prefs(context).edit().putString(KEY, TeacherAnalysisExchange.toJsonArray(list).toString()).apply()
    }

    /**
     * تغییر نام کتاب در کتابخانه: تحلیل‌های همان کتاب (با شناسهٔ کتاب؛ تحلیل‌های بدون شناسه با عنوان قبلی) عنوان تازه را می‌گیرند،
     * وگرنه «شبیه‌سازی آزمون معلم» که با عنوان پیدایشان می‌کند دیگر آن‌ها را نمی‌دید.
     */
    fun renameBook(context: Context, bookId: String, oldTitle: String, newTitle: String) {
        if (oldTitle == newTitle) return
        val all = loadAll(context)
        val next = all.map { if (it.bookId == bookId || (it.bookId.isBlank() && it.bookTitle == oldTitle)) it.copy(bookTitle = newTitle) else it }
        if (next != all) saveAll(context, next)
    }

    // ---- پشتیبان (BackupSections) ----

    /** همهٔ تحلیل‌ها (حتی بدون مشخصات) به‌صورت آرایهٔ JSON برای فایل پشتیبان. فایل‌های نمونه (PDF) در پشتیبان نمی‌روند. */
    fun exportRaw(context: Context): String = TeacherAnalysisExchange.toJsonArray(loadAll(context)).toString()

    /** ادغام در پشتیبان‌گیری: چیزی از تحلیل‌های فعلی پاک یا عوض نمی‌شود (فقط تحلیل تازه یا جای خالی پر می‌شود) */
    fun importRaw(context: Context, raw: String) {
        val incoming = TeacherAnalysisExchange.fromJsonArray(JSONArray(raw), sanitize = true)
        val r = TeacherAnalysisExchange.merge(loadAll(context), incoming)
        if (r.added > 0 || r.filled > 0) saveAll(context, r.list)
    }

    // ---- خروجی/ورودی متنی ----

    /** متن خروجی تحلیل‌های آماده (همه یا فقط یک کتاب) */
    fun exportText(context: Context, bookTitle: String? = null): String =
        TeacherAnalysisExchange.exportText(loadAll(context).filter { bookTitle == null || it.bookTitle == bookTitle })

    /** پیش‌نمایش ادغام بدون ذخیره: bookIdOf = شناسهٔ کتابِ هم‌نام در کتابخانهٔ این گوشی */
    fun previewImport(context: Context, items: List<TeacherAnalysis>, bookIdOf: (String) -> String?): TeacherAnalysisExchange.MergeResult =
        TeacherAnalysisExchange.merge(loadAll(context), items, bookIdOf)

    fun commitImport(context: Context, r: TeacherAnalysisExchange.MergeResult) {
        if (r.added > 0 || r.filled > 0) saveAll(context, r.list)
    }

    fun get(context: Context, id: String): TeacherAnalysis? = loadAll(context).firstOrNull { it.id == id }

    /** تحلیل تازه (هنوز بدون مشخصات) می‌سازد و برمی‌گرداند */
    fun create(context: Context, bookId: String, bookTitle: String, year: String, note: String = ""): TeacherAnalysis {
        val a = TeacherAnalysis(
            id = "a" + System.currentTimeMillis() + "-" + java.util.UUID.randomUUID().toString().take(6), bookId = bookId, bookTitle = bookTitle,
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
