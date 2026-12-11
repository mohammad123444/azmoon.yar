package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** کتابخانهٔ شخصی: کتاب‌های PDF که خودتان اضافه یا از اینترنت دانلود کرده‌اید و روی گوشی می‌مانند. */

/** کتابی که روی گوشی ذخیره شده و تا وقتی خودِ کاربر حذف نکند می‌ماند */
/** پایهٔ کتاب (مثلاً «هفتم»، «دانشگاه» یا «سایر») */
data class LibSaved(val id: String, val title: String, val rev: Int, val year: String = "", val src: String = "")

object LibraryStore {
    const val OWN_PREFIX = "my_"
    private const val PREFS = "library"
    private const val KEY_SAVED = "saved"
    private const val MAX_BYTES = 400L * 1024 * 1024

    /** پوشهٔ دائمی کتاب‌ها (در حافظهٔ داخلی برنامه؛ با «پاک کردن آزمون‌های بی‌استفاده» پاک نمی‌شود) */
    fun dir(context: Context): File = File(context.filesDir, "library").apply { mkdirs() }

    fun fileName(id: String): String = "$id.pdf"

    fun file(context: Context, id: String): File = File(dir(context), fileName(id))

    /** فقط حرف انگلیسی، عدد، خط تیره و زیرخط (برای امنیت نام فایل) */
    fun validId(id: String): Boolean = id.isNotEmpty() && id.length <= 60 && id.all { it.isLetterOrDigit() && it.code < 128 || it == '-' || it == '_' }

    // ---------- فهرست کتاب‌های ذخیره‌شده ----------

    fun saved(context: Context): List<LibSaved> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SAVED, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull {
                val o = arr.getJSONObject(it)
                val id = o.getString("id")
                if (validId(id) && file(context, id).exists()) LibSaved(id, o.optString("title", id), o.optInt("rev", 0), o.optString("year", ""), o.optString("src", "")) else null
            }.sortedWith { a, b -> PersianSort.compare(a.title, b.title) } // کتاب‌های کتابخانه به ترتیب الفبای فارسی
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeSaved(context: Context, list: List<LibSaved>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("title", it.title).put("rev", it.rev).put("year", it.year).put("src", it.src)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SAVED, arr.toString()).apply()
    }

    fun delete(context: Context, id: String) {
        file(context, id).delete()
        writeSaved(context, saved(context).filter { it.id != id })
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("page_$id").apply()
    }

    // ---------- حذف قابل برگشت ----------

    private const val TRASH_KEEP_MS = 10L * 60 * 1000

    private fun trashFile(context: Context, id: String): File = File(dir(context), "$id.trash")

    /** فایل‌های سطل را که از مهلت برگردان گذشته‌اند پاک می‌کند */
    fun purgeTrash(context: Context) {
        val now = System.currentTimeMillis()
        dir(context).listFiles { f -> f.name.endsWith(".trash") }?.forEach { if (now - it.lastModified() > TRASH_KEEP_MS) it.delete() }
    }

    /** کتاب را از فهرست برمی‌دارد ولی فایلش را فقط به «سطل» می‌برد تا بشود برگرداند؛ null = کتاب پیدا نشد */
    fun softDelete(context: Context, id: String): LibSaved? {
        purgeTrash(context)
        val item = saved(context).firstOrNull { it.id == id } ?: return null
        val t = trashFile(context, id)
        t.delete()
        if (!file(context, id).renameTo(t)) { delete(context, id); return item }
        t.setLastModified(System.currentTimeMillis())
        writeSaved(context, saved(context).filter { it.id != id })
        return item
    }

    /** کتابِ حذف‌شده را با softDelete برمی‌گرداند؛ false = مهلت گذشته و فایل دیگر نیست */
    fun restoreDeleted(context: Context, item: LibSaved): Boolean {
        val t = trashFile(context, item.id)
        if (!t.exists() || !validId(item.id)) return false
        if (!t.renameTo(file(context, item.id))) return false
        if (saved(context).none { it.id == item.id }) writeSaved(context, saved(context) + item)
        return true
    }

    /** تغییر نام (و پایهٔ) کتاب ذخیره‌شده */
    fun rename(context: Context, id: String, title: String, year: String) {
        val old = saved(context).firstOrNull { it.id == id }?.title
        writeSaved(context, saved(context).map { if (it.id == id) it.copy(title = title, year = year) else it })
        if (old != null && old != title) {
            // چیزهایی که با عنوان کتاب پیدا می‌شوند همراه آن می‌روند: تحلیل‌های معلم و انتخاب‌های هر کتاب در پنجرهٔ ارسال
            TeacherAnalysisStore.renameBook(context, id, old, title)
            val sp = context.getSharedPreferences("library", Context.MODE_PRIVATE)
            val from = TeacherAnalysisStore.bookKey(old)
            val to = TeacherAnalysisStore.bookKey(title)
            val e = sp.edit()
            for (k in listOf("p_skip", "p_skip_v2", "p_skip_custom", "sim_sel", "sim_sel_v2")) {
                val v = sp.getString("$k@$from", null) ?: continue
                if (sp.getString("$k@$to", null) == null) e.putString("$k@$to", v)
                e.remove("$k@$from")
            }
            e.apply()
        }
    }

    /**
     * افزودن کتاب PDF از حافظهٔ گوشی (کتاب شخصی). مسدودکننده؛ روی Dispatchers.IO صدا زده شود.
     * ابتدا در فایل نیمه‌کاره کپی می‌شود و فقط اگر PDF سالم بود ذخیره می‌شود.
     */
    fun addOwn(context: Context, uri: android.net.Uri, title: String, year: String): LibSaved {
        val id = OWN_PREFIX + System.currentTimeMillis()
        val dest = file(context, id)
        val tmp = File(dest.parentFile, "$id.part")
        try {
            var total = 0L
            val ins = context.contentResolver.openInputStream(uri) ?: throw IOException("فایل باز نشد")
            ins.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var first = true
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (first) {
                            first = false
                            val ok = n >= 4 && buf[0] == 0x25.toByte() && buf[1] == 0x50.toByte() &&
                                buf[2] == 0x44.toByte() && buf[3] == 0x46.toByte()
                            if (!ok) throw IOException("این فایل PDF نیست")
                        }
                        total += n
                        if (total > MAX_BYTES) throw IOException("حجم فایل زیاد است")
                        out.write(buf, 0, n)
                    }
                }
            }
            if (total <= 0L) throw IOException("فایل خالی بود")
            if (PdfPages.pageCount(tmp) <= 0) throw IOException("فایل PDF خراب است")
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            val item = LibSaved(id, title, 0, year)
            writeSaved(context, saved(context) + item)
            return item
        } catch (e: Throwable) {
            tmp.delete()
            throw e
        }
    }

    // ---------- آخرین صفحهٔ دیده‌شده ----------

    fun lastPage(context: Context, id: String): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("page_$id", 0)

    fun saveLastPage(context: Context, id: String, page: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("page_$id", page).apply()
    }

    /**
     * دانلود کتاب از اینترنت (نتیجهٔ جستجو) و ذخیرهٔ دائمی. مسدودکننده؛ روی Dispatchers.IO صدا زده شود.
     * ابتدا در فایل نیمه‌کاره نوشته می‌شود تا دانلود ناقص جای نسخهٔ سالم را نگیرد.
     */
    fun addDownloaded(
        context: Context,
        url: String,
        title: String,
        year: String,
        onProgress: (done: Long, total: Long) -> Unit,
        check: () -> Unit
    ): LibSaved {
        val id = OWN_PREFIX + System.currentTimeMillis()
        val dest = file(context, id)
        val tmp = File(dest.parentFile, "$id.part")
        try {
            PdfFiles.downloadPdf(url, tmp, onProgress = onProgress, check = check)
            if (tmp.length() > MAX_BYTES) throw IOException("حجم فایل زیاد است")
            if (PdfPages.pageCount(tmp) <= 0) throw IOException("فایل PDF خراب است")
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            val item = LibSaved(id, title, 0, year, url)
            writeSaved(context, saved(context) + item)
            return item
        } catch (e: Throwable) {
            tmp.delete()
            throw e
        }
    }
}

/**
 * سال تحصیلی کتاب‌ها. اگر در library.json برای کتاب فیلد "year" نوشته شده باشد همان استفاده می‌شود
 * (مثلاً "هفتم")؛ وگرنه نامِ پایه از عنوان و توضیح کتاب پیدا می‌شود. اگر پیدا نشد: «سایر».
 */
object LibraryYears {
    const val OTHER = "سایر"

    /** ترتیب نمایش پایه‌ها */
    val ORDER = listOf(
        "اول", "دوم", "سوم", "چهارم", "پنجم", "ششم",
        "هفتم", "هشتم", "نهم", "دهم", "یازدهم", "دوازدهم", "دانشگاه"
    )

    private fun normalize(t: String): String =
        t.replace('ي', 'ی').replace('ك', 'ک').replace("\u200c", " ")

    /** نام پایه را از یک متن (نام کتاب) پیدا می‌کند؛ هر واژه باید دقیقاً نام پایه باشد */
    fun guess(text: String): String? {
        val tokens = normalize(text).split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        return ORDER.firstOrNull { it in tokens }
    }

    fun of(explicit: String, title: String, desc: String): String {
        val e = normalize(explicit).trim()
        if (e.isNotEmpty()) return ORDER.firstOrNull { it == e } ?: e
        return guess(title) ?: guess(desc) ?: OTHER
    }

    /** شمارهٔ پایه (۱ تا ۱۲)؛ برای پایه‌های ناشناخته null */
    fun number(year: String): Int? = ORDER.indexOf(year).takeIf { it in 0..11 }?.plus(1)

    /** دوره‌های تحصیلی برای دسته‌بندی صفحهٔ انتخاب پایه */
    const val LEVEL_PRIMARY = "دورهٔ ابتدایی"
    const val LEVEL_MIDDLE = "متوسطهٔ اول"
    const val LEVEL_HIGH = "متوسطهٔ دوم"
    const val LEVEL_UNI = "دانشگاه"

    fun level(year: String): String = if (year == "دانشگاه") LEVEL_UNI else when (number(year)) {
        in 1..6 -> LEVEL_PRIMARY
        in 7..9 -> LEVEL_MIDDLE
        in 10..12 -> LEVEL_HIGH
        else -> OTHER
    }

    /** همهٔ پایه‌ها برای انتخاب: ۱ تا ۱۲ و دانشگاه همیشه هستند؛ پایه‌های ناشناخته و «سایر» فقط اگر کتابی دارند */
    fun all(present: Collection<String>): List<String> {
        val extra = present.toSet().filter { it !in ORDER && it != OTHER }.sorted()
        return ORDER + extra + (if (OTHER in present) listOf(OTHER) else emptyList())
    }

    /** پایه‌های موجود به ترتیب (پایه‌های ناشناخته بعد از آن‌ها و «سایر» آخر) */
    fun sorted(years: Collection<String>): List<String> {
        val set = years.toSet()
        val known = ORDER.filter { it in set }
        val unknown = set.filter { it !in ORDER && it != OTHER }.sorted()
        return known + unknown + (if (OTHER in set) listOf(OTHER) else emptyList())
    }
}
