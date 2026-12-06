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
 * دانلود PDF از اینترنت، نسخهٔ موقتِ کش‌شده و خواندنِ ابرداده (اندازه، تعداد برگه، تاریخ).
 * (جستجو در WebSearch و نمایش/برش صفحه‌ها در PdfPages است.)
 */
object PdfFiles {
    /** دریافت PDF در فایل dest؛ اگر فایل PDF نباشد خطا می‌دهد */
    fun downloadPdf(
        url: String,
        dest: File,
        cookie: String? = null,
        userAgent: String? = null,
        referer: String? = null,
        onProgress: ((done: Long, total: Long) -> Unit)? = null,
        check: () -> Unit = {}
    ) {
        val extra = HashMap<String, String>()
        if (!cookie.isNullOrBlank()) extra["Cookie"] = cookie
        if (!userAgent.isNullOrBlank()) extra["User-Agent"] = userAgent
        if (!referer.isNullOrBlank()) extra["Referer"] = referer
        val c = WebSearch.connect(url, extra)
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val len = c.contentLengthLong
            if (len > WebSearch.MAX_BYTES) throw IOException("حجم فایل زیاد است")
            dest.parentFile?.mkdirs()
            var total = 0L
            c.inputStream.use { ins ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var first = true
                    while (true) {
                        check()
                        val n = ins.read(buf)
                        if (n < 0) break
                        if (first) {
                            first = false
                            val isPdf = n >= 4 && buf[0] == 0x25.toByte() && buf[1] == 0x50.toByte() &&
                                buf[2] == 0x44.toByte() && buf[3] == 0x46.toByte()
                            if (!isPdf) throw IOException("این لینک فایل PDF نیست")
                        }
                        total += n
                        if (total > WebSearch.MAX_BYTES) throw IOException("حجم فایل زیاد است")
                        out.write(buf, 0, n)
                        onProgress?.invoke(total, len)
                    }
                }
            }
            if (total <= 0L) throw IOException("فایل خالی بود")
        } catch (e: Exception) {
            dest.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }

    // ------------------------------------------------------------------
    // مشخصات فایل‌ها در فهرست نتیجه: تاریخ، تعداد برگه، حجم
    // ------------------------------------------------------------------

    /** فایل‌هایی که از این حجم بزرگ‌ترند برای شمردن برگه‌ها دانلود نمی‌شوند (فقط حجمشان نشان داده می‌شود) */
    private const val META_MAX_BYTES = 10L * 1024 * 1024

    /** مسیر نسخهٔ موقتی که برای شمردن برگه‌ها گرفته می‌شود؛ بعداً «نمایش» و «دانلود» از همین استفاده می‌کنند */
    fun cacheFile(context: Context, url: String): File =
        File(context.cacheDir, "online/meta/" + Integer.toHexString(url.substringBefore('#').hashCode()) + ".pdf")

    fun clearCache(context: Context) {
        File(context.cacheDir, "online/meta").listFiles()?.forEach { it.delete() }
    }

    private fun isPdfHead(buf: ByteArray, n: Int): Boolean =
        n >= 4 && buf[0] == 0x25.toByte() && buf[1] == 0x50.toByte() &&
            buf[2] == 0x44.toByte() && buf[3] == 0x46.toByte()

    /**
     * تاریخ (از سرور)، حجم و تعداد برگه‌های یک PDF را درمی‌آورد. برای شمردن برگه‌ها فایل (تا ۱۰ مگابایت)
     * در cache ذخیره می‌شود. check بین خواندن‌ها صدا زده می‌شود تا بشود کار را لغو کرد.
     */
    internal fun fetchMetaFull(url: String, cache: File, check: () -> Unit = {}): PdfMeta {
        val c = WebSearch.connect(url)
        val part = File(cache.parentFile, cache.name + ".part")
        try {
            if (c.responseCode != 200) return PdfMeta(loaded = true)
            val lastMod = c.lastModified
            val len = c.contentLengthLong
            if (len > META_MAX_BYTES) return PdfMeta(lastModified = lastMod, sizeBytes = len, loaded = true, exists = true)
            cache.parentFile?.mkdirs()
            var total = 0L
            var tooBig = false
            var notPdf = false
            c.inputStream.use { ins ->
                part.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    var first = true
                    while (true) {
                        check()
                        val n = ins.read(buf)
                        if (n < 0) break
                        if (first) {
                            first = false
                            if (!isPdfHead(buf, n)) { notPdf = true; break }
                        }
                        total += n
                        if (total > META_MAX_BYTES) { tooBig = true; break }
                        out.write(buf, 0, n)
                    }
                }
            }
            if (notPdf || total <= 0L) {
                part.delete()
                return PdfMeta(lastModified = lastMod, sizeBytes = len, loaded = true)
            }
            if (tooBig) {
                part.delete()
                return PdfMeta(lastModified = lastMod, sizeBytes = META_MAX_BYTES + 1, loaded = true, exists = true)
            }
            cache.delete()
            if (!part.renameTo(cache)) {
                part.delete()
                return PdfMeta(lastModified = lastMod, sizeBytes = total, loaded = true, exists = true)
            }
            val pages = try { PdfPages.pageCount(cache) } catch (e: Throwable) { 0 }
            return PdfMeta(
                lastModified = lastMod,
                createdMillis = pdfCreationMillis(cache),
                sizeBytes = total,
                pages = pages,
                loaded = true,
                exists = true
            )
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            c.disconnect()
        }
    }

    /** تاریخ ساختِ فایل که داخل خود PDF نوشته شده (اگر پیدا نشد ۰) */
    private fun pdfCreationMillis(f: File): Long = try {
        val len = f.length()
        val chunk = minOf(len, 64L * 1024).toInt()
        val text = java.io.RandomAccessFile(f, "r").use { r ->
            val head = ByteArray(chunk)
            r.readFully(head)
            val tail = ByteArray(chunk)
            r.seek(len - chunk)
            r.readFully(tail)
            String(head, Charsets.ISO_8859_1) + "\n" + String(tail, Charsets.ISO_8859_1)
        }
        val m = Regex("""/CreationDate\s*\(\s*D:(\d{4})(\d{2})(\d{2})""").find(text)
            ?: Regex("""/ModDate\s*\(\s*D:(\d{4})(\d{2})(\d{2})""").find(text)
        if (m == null) {
            0L
        } else {
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            if (y !in 1995..2100 || mo !in 1..12 || d !in 1..31) 0L
            else Calendar.getInstance().apply { clear(); set(y, mo - 1, d) }.timeInMillis
        }
    } catch (e: Exception) {
        0L
    }
}
