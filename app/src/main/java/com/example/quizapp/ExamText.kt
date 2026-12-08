package com.example.quizapp

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * آزمون دریافتی. sealed=true یعنی «بدون پاسخ»: پاسخ و تحلیل در فایل نیست و فقط در صفحهٔ جدای «امتحان بدون پاسخ» باز می‌شود؛
 * fingerprint = اثر انگشتِ آزمونِ کاملِ معلم، تا نتیجه با همان آزمون (و پاسخ‌هایش) در دستگاه معلم تطبیق داده شود.
 */
/** roster: فهرست نام دانش‌آموزان کلاس (فقط «بدون پاسخ»)؛ اگر باشد دانش‌آموز نامش را از آن انتخاب می‌کند */
data class SharedExam(val book: String, val exam: Exam, val sealed: Boolean = false, val fingerprint: String = "", val roster: List<String> = emptyList(), val rosterIds: List<String> = emptyList(), val info: ExamCodec.SendInfo = ExamCodec.SendInfo())

/**
 * ارسال آزمون به‌صورت «لینک» و دریافت آن.
 * کل آزمون (سوال‌ها، پاسخ‌ها و تاریخ بارگذاری) فشرده و داخل لینک گذاشته می‌شود؛
 * پس بدون سرور و بدون اینترنت کار می‌کند. لینک: azmoon://exam?d=...
 */
object ExamText {
    private const val LINK_PREFIX = "azmoon://exam?d="
    private val linkRegex = Regex("azmoon://exam\\?d=([A-Za-z0-9_\\-]+)")

    // قالب متنی قدیمی (برای سازگاری با آزمون‌هایی که قبلاً ارسال شده‌اند)
    private const val BOOK_PREFIX = "کتاب:"
    private const val TITLE_PREFIX = "آزمون:"
    private const val Q_MARK = "[سوالات]"
    private const val A_MARK = "[پاسخنامه]"

    /** شماره‌گذاری فقط برای مواردِ پرشده (برای کادر اختیاریِ پاسخ تحلیلی) */
    fun numberedSparse(items: List<String>): String =
        items.mapIndexedNotNull { i, s -> if (s.isBlank()) null else "${i + 1}. $s" }.joinToString("\n")

    /** شماره‌گذاری: «1. متن» در هر خط */
    fun numbered(items: List<String>): String =
        items.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")

    // ---------- لینک ----------

    fun toShareLink(bookName: String, exam: Exam): String {
        val json = ExamCodec.toWire(bookName, exam, ExamCodec.WIRE_JSON, withApp = false).toString()

        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(json.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            out.write(buf, 0, n)
        }
        deflater.end()

        val encoded = Base64.encodeToString(
            out.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        return LINK_PREFIX + encoded
    }

    /** پیامی که برای دانش‌آموز فرستاده می‌شود: توضیح کوتاه + لینک */
    fun toShareText(bookName: String, exam: Exam): String =
        "📚 کتاب: $bookName\n" +
            "📝 آزمون: ${exam.title} (${exam.questions.size} سوال)\n" +
            (if (exam.timeLimitMin > 0) "⏱ زمان: ${exam.timeLimitMin} دقیقه\n" else "") + "\n" +
            "برای دریافت آزمون، این پیام را کپی کنید و در برنامهٔ آزمون‌یار، بخش «آزمون‌ساز» وارد کنید " +
            "(یا اگر روی لینک زیر ضربه زد، مستقیم باز می‌شود):\n\n" +
            toShareLink(bookName, exam) + "\n"

    /** ساختن آزمون از JSON ارسال‌شده (لینک یا فایل)؛ اگر سوالی نداشته باشد null */
    private fun sharedFromObject(obj: JSONObject): SharedExam? =
        ExamCodec.fromWire(obj, allowSealed = true) { null }?.let {
            SharedExam(it.book, it.exam, it.sealed, it.fingerprint, it.roster, it.rosterIds, it.info)
        }

    fun fromLink(text: String): SharedExam? {
        val encoded = linkRegex.find(text)?.groupValues?.get(1) ?: return null
        return try {
            val compressed = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP)
            val inflater = Inflater()
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
                out.write(buf, 0, n)
            }
            inflater.end()

            val obj = JSONObject(out.toString("UTF-8"))
            sharedFromObject(obj)
        } catch (e: Exception) {
            null
        }
    }

    // ---------- فایل آزمون (روش اصلی ارسال؛ بدون محدودیت حجم) ----------

    /** لینک فقط برای آزمون‌های کوتاه کاربرد دارد؛ پیام‌رسان‌ها لینک خیلی بلند را خراب می‌کنند */
    const val MAX_SHARE_LINK_LENGTH = 1800

    /** محتوای فایل آزمون (JSON ساده، UTF-8). sealed=true: بدون پاسخ (تستی، تشریحی یا ترکیبی) */
    fun toShareFileJson(bookName: String, exam: Exam, sealed: Boolean = false, roster: List<String> = emptyList(), rosterIds: List<String> = emptyList(), info: ExamCodec.SendInfo? = null): String =
        ExamCodec.toWire(bookName, exam, ExamCodec.WIRE_JSON, sealed, roster, rosterIds, info = info).toString()

    fun fromFileJson(text: String): SharedExam? {
        val trimmed = text.trim().removePrefix("\uFEFF")
        if (!trimmed.startsWith("{")) return null
        return try {
            val obj = JSONObject(trimmed)
            sharedFromObject(obj)
        } catch (e: Exception) {
            null
        }
    }

    // ---------- قالب متنی قدیمی ----------

    private fun fromLegacyText(text: String): SharedExam? {
        val qIdx = text.indexOf(Q_MARK)
        val aIdx = text.indexOf(A_MARK)
        if (qIdx < 0 || aIdx < 0 || aIdx < qIdx) return null

        val headerLines = text.substring(0, qIdx).lines()
        val book = headerLines.firstOrNull { it.contains(BOOK_PREFIX) }
            ?.substringAfter(BOOK_PREFIX)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "کتاب دریافتی"
        val title = headerLines.firstOrNull { it.contains(TITLE_PREFIX) }
            ?.substringAfter(TITLE_PREFIX)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "آزمون دریافتی"

        val result = QuestionParser.pair(
            QuestionParser.parseItems(text.substring(qIdx + Q_MARK.length, aIdx)),
            QuestionParser.parseItems(text.substring(aIdx + A_MARK.length))
        )
        if (result.error != null || result.pairs.isEmpty()) return null

        val now = System.currentTimeMillis()
        return SharedExam(book, Exam(title, result.pairs.map { (q, a) -> Question(q, a, now) }))
    }

    /** اگر متن معتبر نباشد null برمی‌گرداند */
    fun fromShareText(text: String): SharedExam? =
        fromFileJson(text) ?: fromLink(text) ?: fromLegacyText(text)
}
