package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * کتابخانهٔ کتاب‌های PDF.
 * آدرس فهرست کتاب‌ها (library.json) را یک بار اینجا بنویسید (راهنما: LIBRARY-SETUP.md).
 * تا وقتی خالی باشد، تب «کتابخانه» پیام راه‌اندازی نشان می‌دهد.
 */
object LibraryConfig {
    /** مثال: https://raw.githubusercontent.com/USER/REPO/main/library.json */
    const val CATALOG_URL: String = "https://raw.githubusercontent.com/mohammad123444/books_azmoon_yar/main/library.json"
}

/** یک کتاب در فهرست. rev را وقتی فایل را عوض کردید یکی زیاد کنید تا کاربرها «نسخهٔ جدید» ببینند. */
data class LibBook(
    val id: String,
    val title: String,
    val desc: String,
    val url: String,
    val size: Long,
    val rev: Int,
    /** سال تحصیلی (پایه)؛ اگر در library.json نباشد از روی نام کتاب حدس زده می‌شود */
    val year: String = ""
)

/** کتابی که روی گوشی ذخیره شده و تا وقتی خودِ کاربر حذف نکند می‌ماند */
/** year: برای کتاب‌هایی که خود کاربر اضافه کرده؛ برای کتاب‌های فهرست خالی است */
data class LibSaved(val id: String, val title: String, val rev: Int, val year: String = "") {
    /** کتابی که کاربر خودش اضافه کرده */
    val isOwn: Boolean get() = id.startsWith(LibraryStore.OWN_PREFIX)
}

object LibraryStore {
    const val OWN_PREFIX = "my_"
    private const val PREFS = "library"
    private const val KEY_SAVED = "saved"
    private const val KEY_CATALOG = "catalog"
    private const val MAX_BYTES = 400L * 1024 * 1024
    private const val UA = "Mozilla/5.0 (Linux; Android 13) AzmoonYar"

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
                if (validId(id) && file(context, id).exists()) LibSaved(id, o.optString("title", id), o.optInt("rev", 0), o.optString("year", "")) else null
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeSaved(context: Context, list: List<LibSaved>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("title", it.title).put("rev", it.rev).put("year", it.year)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SAVED, arr.toString()).apply()
    }

    fun delete(context: Context, id: String) {
        file(context, id).delete()
        writeSaved(context, saved(context).filter { it.id != id })
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("page_$id").apply()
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
            if (WebSearch.pageCount(tmp) <= 0) throw IOException("فایل PDF خراب است")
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

    // ---------- فهرست اینترنتی ----------

    fun parseCatalog(text: String): List<LibBook> {
        val arr = JSONObject(text).getJSONArray("books")
        val seen = HashSet<String>()
        val out = mutableListOf<LibBook>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val url = o.optString("url")
            val title = o.optString("title").trim()
            if (!validId(id) || title.isEmpty() || !url.startsWith("https://") || !seen.add(id)) continue
            out.add(LibBook(id, title, o.optString("desc").trim(), url, o.optLong("size", 0L), o.optInt("rev", 0),
                LibraryYears.of(o.optString("year").trim(), title, o.optString("desc"))))
        }
        return out
    }

    /** آخرین فهرستِ دریافت‌شده (برای نمایش بدون اینترنت) */
    fun cachedCatalog(context: Context): List<LibBook> = try {
        val t = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CATALOG, null)
        if (t == null) emptyList() else parseCatalog(t)
    } catch (e: Exception) {
        emptyList()
    }

    /** مسدودکننده؛ روی Dispatchers.IO صدا زده شود. در خطا استثنا می‌دهد. */
    fun fetchCatalog(context: Context): List<LibBook> {
        val url = LibraryConfig.CATALOG_URL
        if (url.isBlank()) return emptyList()
        val c = open(url)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val text = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            val list = parseCatalog(text)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CATALOG, text).apply()
            return list
        } finally {
            c.disconnect()
        }
    }

    private fun open(startUrl: String): HttpURLConnection {
        var current = startUrl
        for (i in 0 until 6) {
            if (current.startsWith("http://")) current = "https://" + current.removePrefix("http://")
            val c = URL(current).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("User-Agent", UA)
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc == null) throw IOException("redirect")
                current = URL(URL(current), loc).toString()
                continue
            }
            return c
        }
        throw IOException("too many redirects")
    }

    /**
     * دانلود کتاب و ذخیرهٔ دائمی. مسدودکننده؛ روی Dispatchers.IO صدا زده شود.
     * ابتدا در فایل نیمه‌کاره نوشته می‌شود تا دانلود ناقص جای نسخهٔ سالم را نگیرد.
     */
    fun download(
        context: Context,
        book: LibBook,
        onProgress: (done: Long, total: Long) -> Unit,
        check: () -> Unit
    ) {
        val dest = file(context, book.id)
        val tmp = File(dest.parentFile, book.id + ".part")
        val c = open(book.url)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val len = c.contentLengthLong.let { if (it > 0) it else book.size }
            if (len > MAX_BYTES) throw IOException("حجم فایل زیاد است")
            var total = 0L
            c.inputStream.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var first = true
                    while (true) {
                        check()
                        val n = ins.read(buf)
                        if (n < 0) break
                        if (first) {
                            first = false
                            val ok = n >= 4 && buf[0] == 0x25.toByte() && buf[1] == 0x50.toByte() &&
                                buf[2] == 0x44.toByte() && buf[3] == 0x46.toByte()
                            if (!ok) throw IOException("این لینک فایل PDF نیست")
                        }
                        total += n
                        if (total > MAX_BYTES) throw IOException("حجم فایل زیاد است")
                        out.write(buf, 0, n)
                        onProgress(total, len)
                    }
                }
            }
            if (total <= 0L) throw IOException("فایل خالی بود")
            // PDF باید واقعاً باز شود
            if (WebSearch.pageCount(tmp) <= 0) throw IOException("فایل PDF خراب است")
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            writeSaved(
                context,
                saved(context).filter { it.id != book.id } + LibSaved(book.id, book.title, book.rev)
            )
        } catch (e: Throwable) {
            tmp.delete()
            throw e
        } finally {
            c.disconnect()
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
