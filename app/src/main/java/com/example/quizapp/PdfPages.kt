package com.example.quizapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Html
import android.util.Base64
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.storage.StorageManager
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Calendar
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * صفحه‌های PDF: شمارش، پیش‌نمایش (فایل محلی یا بخشی از فایل روی اینترنت)، جدا کردن صفحه‌ها و ابردادهٔ پیش‌نمایش.
 * (جستجو در WebSearch و دانلود در PdfFiles است.)
 */
object PdfPages {
    fun pageCount(pdf: File): Int {
        val pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
        return try {
            val r = PdfRenderer(pfd)
            try { r.pageCount } finally { r.close() }
        } finally {
            pfd.close()
        }
    }

    private fun renderPage(r: PdfRenderer, index: Int, targetWidth: Int): Bitmap {
        val page = r.openPage(index)
        try {
            val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
            val w = targetWidth
            val h = (page.height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        } finally {
            page.close()
        }
    }

    /** پیش‌نمایش یک صفحه (شماره از ۱) */
    fun preview(pdf: File, pageNumber: Int, width: Int): Bitmap? = try {
        val pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val r = PdfRenderer(pfd)
            try { renderPage(r, pageNumber - 1, width) } finally { r.close() }
        } finally {
            pfd.close()
        }
    } catch (e: Throwable) {
        null
    }

    /**
     * صفحه‌های from..to (شماره از ۱) را به‌صورت عکس داخل حافظهٔ برنامه ذخیره می‌کند
     * و نام فایل‌ها را به ترتیب برمی‌گرداند. در صورت خطا فایل‌های نیمه‌کاره پاک می‌شوند.
     */
    fun extractPages(context: Context, pdf: File, from: Int, to: Int): List<String> {
        val names = mutableListOf<String>()
        try {
            val pfd = ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                val r = PdfRenderer(pfd)
                try {
                    for (p in from..to) {
                        val bmp = renderPage(r, p - 1, 1500)
                        val name = ExamFiles.newName("jpg")
                        try {
                            ExamFiles.file(context, name).outputStream().use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                            }
                        } finally {
                            bmp.recycle()
                        }
                        names.add(name)
                    }
                } finally {
                    r.close()
                }
            } finally {
                pfd.close()
            }
        } catch (e: Throwable) {
            names.forEach { ExamFiles.file(context, it).delete() }
            throw e
        }
        return names
    }

    // ------------------------------------------------------------------
    // پیش‌نمایش ۵ صفحهٔ اول بدون دانلود کل فایل
    // ------------------------------------------------------------------

    /** حداکثر تعداد صفحه‌ای که در پیش‌نمایش نشان داده می‌شود؛ برای دیدن بقیه باید فایل کامل دانلود شود */
    const val PREVIEW_PAGES = 5

    /** فایلِ بازشده برای پیش‌نمایش؛ صفحه‌ها فقط وقتی لازم شوند از اینترنت خوانده می‌شوند */
    class PdfPreview internal constructor(
        private val pfd: ParcelFileDescriptor,
        private val renderer: PdfRenderer,
        private val thread: HandlerThread?,
        val pageCount: Int
    ) {
        private var closed = false

        @Synchronized
        fun render(page: Int, width: Int): Bitmap? {
            if (closed || page < 1 || page > pageCount) return null
            return try { renderPage(renderer, page - 1, width) } catch (e: Throwable) { null }
        }

        @Synchronized
        fun close() {
            if (closed) return
            closed = true
            try { renderer.close() } catch (e: Throwable) { }
            try { pfd.close() } catch (e: Throwable) { }
            thread?.quitSafely()
        }
    }

    /** سرور می‌گوید تکه‌تکه دادن (Range) را پشتیبانی می‌کند؟ اگر بله، حجم و مشخصات فایل برمی‌گردد */
    internal fun openRemote(url: String): RemoteFileReader? {
        val c = WebSearch.connect(url, mapOf("Range" to "bytes=0-0"))
        try {
            if (c.responseCode != 206) return null
            val total = c.getHeaderField("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull() ?: return null
            if (total <= 4L) return null
            val first = c.inputStream.use { it.read() }
            if (first != 0x25) return null
            return RemoteFileReader(c.url.toString(), total, c.lastModified)
        } finally {
            c.disconnect()
        }
    }

    private fun localPreview(f: File): PdfPreview? = try {
        val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val r = PdfRenderer(pfd)
            PdfPreview(pfd, r, null, r.pageCount)
        } catch (e: Throwable) {
            pfd.close()
            null
        }
    } catch (e: Throwable) {
        null
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    private fun remotePreview(context: Context, rf: RemoteFileReader): PdfPreview? {
        val ht = HandlerThread("pdf-proxy").also { it.start() }
        return try {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            val pfd = sm.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, RemoteCallback(rf), Handler(ht.looper))
            try {
                val r = PdfRenderer(pfd)
                PdfPreview(pfd, r, ht, r.pageCount)
            } catch (e: Throwable) {
                pfd.close()
                throw e
            }
        } catch (e: Throwable) {
            ht.quitSafely()
            null
        }
    }

    /**
     * فایل را برای پیش‌نمایش باز می‌کند. اگر سرور اجازه بدهد فقط تکه‌های لازم (برای ۵ صفحهٔ اول) خوانده می‌شود؛
     * وگرنه فایل در cache دانلود می‌شود. در هر دو حالت فقط PREVIEW_PAGES صفحهٔ اول نشان داده می‌شود.
     * null یعنی فایل باز نشد.
     */
    fun openPreview(context: Context, url: String, cache: File, check: () -> Unit = {}): PdfPreview? {
        if (cache.exists() && cache.length() > 0L) localPreview(cache)?.let { return it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                check()
                val rf = openRemote(url)
                if (rf != null) remotePreview(context, rf)?.let { return it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // به روش دانلود می‌رویم
            }
        }
        return try {
            check()
            PdfFiles.downloadPdf(url, cache, check = check)
            localPreview(cache)
        } catch (e: CancellationException) {
            cache.delete()
            throw e
        } catch (e: Exception) {
            cache.delete()
            null
        }
    }

    /** مشخصات فایل: اگر سرور Range بدهد بدون دانلود کامل (حتی برای فایل‌های بزرگ)، وگرنه با دانلود تا ۱۰ مگابایت */
    fun fetchMeta(context: Context, url: String, cache: File, check: () -> Unit = {}): PdfMeta {
        check()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val rf = try { openRemote(url) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (rf != null) {
                check()
                // شمردن برگه‌ها با PdfRenderer روی فایل راه‌دور گاهی در بخش بومی اندروید خراب می‌شود و برنامه را می‌بندد؛
                // پس برای فایل‌های راه‌دور فقط حجم و تاریخ گرفته می‌شود.
                val pages = 0
                val created = try { remoteCreationMillis(rf) } catch (e: Exception) { 0L }
                return PdfMeta(
                    lastModified = rf.lastModified, createdMillis = created, sizeBytes = rf.total,
                    pages = pages, loaded = true, exists = true
                )
            }
        }
        return PdfFiles.fetchMetaFull(url, cache, check)
    }

    private fun remoteCreationMillis(rf: RemoteFileReader): Long {
        val chunk = minOf(rf.total, 64L * 1024).toInt()
        val head = rf.readBytes(0L, chunk)
        val tail = rf.readBytes(rf.total - chunk, chunk)
        val text = String(head, Charsets.ISO_8859_1) + "\n" + String(tail, Charsets.ISO_8859_1)
        val m = Regex("""/CreationDate\s*\(\s*D:(\d{4})(\d{2})(\d{2})""").find(text)
            ?: Regex("""/ModDate\s*\(\s*D:(\d{4})(\d{2})(\d{2})""").find(text)
            ?: return 0L
        val y = m.groupValues[1].toInt()
        val mo = m.groupValues[2].toInt()
        val d = m.groupValues[3].toInt()
        if (y !in 1995..2100 || mo !in 1..12 || d !in 1..31) return 0L
        return Calendar.getInstance().apply { clear(); set(y, mo - 1, d) }.timeInMillis
    }
}

/** خواندن تکه‌ای (Range) از یک PDF روی اینترنت؛ تکه‌های خوانده‌شده در حافظه نگه داشته می‌شوند */
internal class RemoteFileReader(val finalUrl: String, val total: Long, val lastModified: Long) {
    private val blockSize = 256 * 1024
    private val cache = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean = this.size > 40
    }

    @Synchronized
    private fun block(i: Long): ByteArray {
        cache[i]?.let { return it }
        val start = i * blockSize
        val end = minOf(start + blockSize, total) - 1
        var last: Exception? = null
        for (attempt in 0 until 2) {
            try {
                val c = WebSearch.connect(finalUrl, mapOf("Range" to "bytes=$start-$end"))
                try {
                    if (c.responseCode != 206) throw IOException("range")
                    val bytes = c.inputStream.use { it.readBytes() }
                    cache[i] = bytes
                    return bytes
                } finally {
                    c.disconnect()
                }
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("range")
    }

    /** از offset تا size بایت می‌خواند و در dst می‌ریزد؛ تعداد خوانده‌شده برمی‌گردد (۰ یعنی پایان فایل) */
    fun read(offset: Long, size: Int, dst: ByteArray): Int {
        var done = 0
        var pos = offset
        while (done < size && pos < total) {
            val bi = pos / blockSize
            val b = block(bi)
            val bo = (pos - bi * blockSize).toInt()
            val n = minOf(b.size - bo, size - done)
            if (n <= 0) break
            System.arraycopy(b, bo, dst, done, n)
            done += n
            pos += n
        }
        return done
    }

    fun readBytes(offset: Long, len: Int): ByteArray {
        val out = ByteArray(len)
        val n = read(offset, len, out)
        return if (n == len) out else out.copyOf(n)
    }
}

/** پلی میان PdfRenderer و اینترنت: هر وقت PdfRenderer بخشی از فایل را خواست، همان بخش را می‌گیرد */
@androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
private class RemoteCallback(private val rf: RemoteFileReader) : android.os.ProxyFileDescriptorCallback() {
    @Throws(android.system.ErrnoException::class)
    override fun onGetSize(): Long = rf.total

    @Throws(android.system.ErrnoException::class)
    override fun onRead(offset: Long, size: Int, data: ByteArray): Int =
        try {
            rf.read(offset, size, data)
        } catch (e: Exception) {
            throw android.system.ErrnoException("onRead", android.system.OsConstants.EIO)
        }

    override fun onRelease() {}
}


/**
 * لینکی که برای دیگران فرستاده می‌شود: فاصله و حرف فارسی داخل آدرس به شکل %XX نوشته می‌شود
 * (در غیر این صورت پیام‌رسان‌ها لینک را وسط می‌شکنند و باز نمی‌شود)، و http به https ارتقا می‌یابد.
 */
fun shareableLink(url: String): String {
    var u = url.trim().substringBefore('#')
    if (u.startsWith("http://")) u = "https://" + u.removePrefix("http://")
    val sb = StringBuilder()
    for (ch in u) {
        if (ch.code in 0x21..0x7E && ch != '"' && ch != '<' && ch != '>' && ch != '\\' && ch != '^' && ch != '`' && ch != '{' && ch != '}' && ch != '|') {
            sb.append(ch)
        } else {
            for (b in ch.toString().toByteArray(Charsets.UTF_8)) sb.append("%%%02X".format(b.toInt() and 0xFF))
        }
    }
    return sb.toString()
}

/** آیا لینک الان هم فایل PDF می‌دهد؟ (برای هشدار پیش از ارسال لینک). مسدودکننده؛ روی Dispatchers.IO صدا زده شود. */
fun linkStillWorks(url: String): Boolean = try {
    val c = WebSearch.connect(url, mapOf("Range" to "bytes=0-7"), 10000, 12000)
    try {
        val ok = c.responseCode == 200 || c.responseCode == 206
        ok && c.inputStream.use { ins ->
            val b = ByteArray(4)
            ins.read(b) == 4 && b[0] == 0x25.toByte() && b[1] == 0x50.toByte() && b[2] == 0x44.toByte() && b[3] == 0x46.toByte()
        }
    } finally {
        c.disconnect()
    }
} catch (e: Throwable) {
    false
}
