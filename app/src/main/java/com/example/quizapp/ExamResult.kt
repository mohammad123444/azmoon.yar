package com.example.quizapp

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * نتیجهٔ یک دانش‌آموز در آزمون تستی. همین مقدار به‌صورت «کد نتیجه» برای معلم فرستاده می‌شود.
 * order: شمارهٔ سوال‌ها (در آزمونِ معلم) به ترتیبی که پرسیده شدند؛ chosen: گزینهٔ انتخابی هر سوال (از صفر، یا ۱- یعنی بی‌پاسخ).
 * معلم نمره را از روی همین پاسخ‌ها و آزمونِ خودش دوباره حساب می‌کند.
 */
data class StudentResult(
    val fingerprint: String,
    val bookName: String,
    val chapter: String,
    val examTitle: String,
    val studentName: String,
    val order: List<Int>,
    val chosen: List<Int>,
    val durationSec: Int,
    val finishedAt: Long,
    val reportedCorrect: Int,
    val reportedTotal: Int,
    val timeLimitMin: Int = 0,
    /** پاسخ متنیِ سوال‌های تشریحی (هم‌ترتیب با order)؛ برای آزمون تستی خالی است */
    val texts: List<String> = emptyList(),
    /** شناسهٔ ثابت آزمون و شناسه + اثر انگشتِ هر سوال (هم‌ترتیب با order): نتیجه حتی بعد از ویرایش آزمون به آن وصل می‌ماند */
    val examId: String = "",
    val qids: List<String> = emptyList(),
    val qhashes: List<String> = emptyList(),
    /** شناسهٔ دانش‌آموز در دفتر معلم (فقط وقتی نام را از فهرستِ فایل انتخاب کرده)؛ خالی = نام تایپ‌شده */
    val studentId: String = ""
) {
    fun textAt(i: Int): String = texts.getOrNull(i).orEmpty()

    /** هر نتیجه یک شناسه دارد تا دو بار وارد کردنِ یک کد، نتیجهٔ تکراری نسازد */
    val id: String get() = fingerprint + "|" + studentName.trim() + "|" + finishedAt
}

/**
 * نتیجهٔ حساب‌شده. earned/max: مجموع نمرهٔ گرفته‌شده و نمرهٔ کل (بر اساس نمرهٔ هر سوال؛ اگر تعیین نشده باشد هر سوال ۱).
 * ungraded: تعداد سوال‌های تشریحیِ پاسخ‌داده‌شده که معلم هنوز نمره نداده است.
 */
class Evaluation(
    val correct: Int,
    val total: Int,
    val fromExam: Boolean,
    val earned: Double = correct.toDouble(),
    val max: Double = total.toDouble(),
    val ungraded: Int = 0,
    /** سوال‌هایی که بعد از ارسال تغییر کرده‌اند و در نمره حساب نشدند */
    val changed: Int = 0
) {
    val percent: Int get() = if (max <= 0.0) 0 else Math.round(earned * 100.0 / max).toInt()
    val score20: Double get() = if (max <= 0.0) 0.0 else Math.round(earned * 20.0 / max * 100.0) / 100.0
}

object ResultLogic {
    /**
     * سوالِ هر پاسخ در آزمونِ فعلیِ معلم؛ null = آزمون به این نتیجه وصل نمی‌شود.
     * ۱) اثر انگشتِ کل آزمون برابر است: همان آزمونِ ارسال‌شده.
     * ۲) شناسهٔ آزمون برابر است: هر سوال با شناسه پیدا می‌شود و فقط اگر متن و گزینه‌هایش همان بوده باشد حساب می‌شود
     *    (اصلاحِ پاسخ‌نامه، نمره یا تحلیل بعد از ارسال، نتیجه را خراب نمی‌کند). عنصرِ null یعنی آن سوال تغییر کرده یا حذف شده.
     */
    fun resolve(r: StudentResult, exam: Exam?): List<Question?>? {
        if (exam == null || r.order.size != r.chosen.size || r.order.isEmpty()) return null
        if (SessionLogic.fingerprint(exam) == r.fingerprint &&
            r.order.all { it in exam.questions.indices } && r.order.toSet().size == r.order.size
        ) {
            return r.order.map { exam.questions[it] }
        }
        if (r.examId.isNotBlank() && exam.id == r.examId &&
            r.qids.size == r.order.size && r.qhashes.size == r.order.size
        ) {
            val byId = HashMap<String, Question>()
            for (q in exam.questions) if (q.id.isNotBlank() && !byId.containsKey(q.id)) byId[q.id] = q
            return r.qids.indices.map { i -> byId[r.qids[i]]?.takeIf { it.contentHash() == r.qhashes[i] } }
        }
        return null
    }

    /** اگر آزمونِ معلم موجود و به نتیجه وصل باشد، از روی پاسخ‌ها حساب می‌شود؛ وگرنه عددِ اعلام‌شدهٔ دانش‌آموز */
    fun evaluate(r: StudentResult, exam: Exam?, qScores: Map<Int, Double> = emptyMap()): Evaluation {
        val resolved = resolve(r, exam)
        if (resolved != null) {
            var c = 0
            var earned = 0.0
            var max = 0.0
            var ungraded = 0
            var changed = 0
            for (i in r.order.indices) {
                val q = resolved[i]
                if (q == null) { changed++; continue }
                val w = q.weight
                max += w
                if (q.isTest) {
                    if (r.chosen[i] == q.correct) { c++; earned += w }
                } else {
                    // سوال تشریحی: نمره را معلم می‌دهد (بدون پاسخ = صفر)
                    val given = qScores[i]
                    if (given != null) {
                        val v = given.coerceIn(0.0, w)
                        earned += v
                        if (v >= w) c++
                    } else if (r.textAt(i).isNotBlank()) {
                        ungraded++
                    }
                }
            }
            return Evaluation(c, r.order.size - changed, true, earned, max, ungraded, changed)
        }
        val total = r.reportedTotal.coerceAtLeast(0)
        return Evaluation(r.reportedCorrect.coerceIn(0, total), total, false)
    }

    /** مدت زمان «۱۲:۳۰» */
    fun durationText(sec: Int): String {
        val s = sec.coerceAtLeast(0)
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
    }

    fun scoreText(v: Double): String =
        if (v == Math.floor(v)) v.toInt().toString() else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')

    /** نمرهٔ واردشده توسط معلم؛ ارقام فارسی و «٫» پذیرفته می‌شود. فقط ۰ تا ۱۰۰ */
    fun parseScore(text: String): Double? {
        val t = ExamSearch.normalize(text).replace('٫', '.').replace(',', '.')
        val v = t.toDoubleOrNull() ?: return null
        return if (v.isNaN() || v < 0.0 || v > 100.0) null else v
    }
}

object ResultCodec {
    private const val PREFIX = "azmoon://result?d="
    private val regex = Regex("azmoon://result\\?d=([A-Za-z0-9_\\-]+)")

    fun toJson(r: StudentResult): JSONObject = JSONObject()
        .put("v", 1)
        .put("fp", r.fingerprint)
        .put("b", r.bookName)
        .put("c", r.chapter)
        .put("t", r.examTitle)
        .put("n", r.studentName)
        .apply { if (r.studentId.isNotBlank()) put("sid", r.studentId) }
        .put("o", JSONArray(r.order))
        .put("a", JSONArray(r.chosen))
        .put("du", r.durationSec)
        .put("fa", r.finishedAt)
        .put("rc", r.reportedCorrect)
        .put("rt", r.reportedTotal)
        .put("tl", r.timeLimitMin)
        .apply { if (r.texts.any { it.isNotBlank() }) put("x", JSONArray(r.texts)) }
        .apply {
            if (r.examId.isNotBlank() && r.qids.size == r.order.size && r.qhashes.size == r.order.size) {
                put("ei", r.examId).put("qi", JSONArray(r.qids)).put("qh", JSONArray(r.qhashes))
            }
        }

    /** null اگر داده ناقص یا ناسازگار باشد */
    fun fromJson(o: JSONObject): StudentResult? = try {
        val oa = o.getJSONArray("o")
        val aa = o.getJSONArray("a")
        val order = ArrayList<Int>()
        val chosen = ArrayList<Int>()
        for (i in 0 until oa.length()) order.add(oa.getInt(i))
        for (i in 0 until aa.length()) chosen.add(aa.getInt(i))
        val texts = ArrayList<String>()
        o.optJSONArray("x")?.let { xa -> for (i in 0 until xa.length()) texts.add(xa.optString(i, "").take(5000)) }
        val qids = ArrayList<String>()
        val qhs = ArrayList<String>()
        o.optJSONArray("qi")?.let { qa -> for (i in 0 until qa.length()) qids.add(qa.optString(i, "")) }
        o.optJSONArray("qh")?.let { qa -> for (i in 0 until qa.length()) qhs.add(qa.optString(i, "")) }
        if (order.size != chosen.size || order.size > 2000) null
        else StudentResult(
            fingerprint = o.getString("fp"),
            bookName = o.optString("b", ""),
            chapter = o.optString("c", ""),
            examTitle = o.optString("t", ""),
            studentName = o.getString("n").trim().take(60),
            order = order,
            chosen = chosen,
            durationSec = o.optLong("du", 0L).toInt().coerceAtLeast(0),
            finishedAt = o.optLong("fa", 0L),
            reportedCorrect = o.optLong("rc", 0L).toInt(),
            reportedTotal = o.optLong("rt", 0L).toInt(),
            timeLimitMin = o.optLong("tl", 0L).toInt(),
            texts = if (texts.size == order.size) texts else emptyList(),
            examId = o.optString("ei", ""),
            qids = if (qids.size == order.size) qids else emptyList(),
            qhashes = if (qhs.size == order.size) qhs else emptyList(),
            studentId = o.optString("sid", "").take(64)
        )
    } catch (e: Exception) {
        null
    }

    fun toCode(r: StudentResult): String {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(toJson(r).toString().toByteArray(Charsets.UTF_8))
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            out.write(buf, 0, n)
        }
        deflater.end()
        return PREFIX + Base64.encodeToString(out.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    /** پیامی که دانش‌آموز برای معلم می‌فرستد */
    fun toShareText(r: StudentResult): String =
        "📨 نتیجهٔ آزمون «${r.examTitle}»\n" +
            "👤 ${r.studentName}\n" +
            "✅ ${r.reportedCorrect} از ${r.reportedTotal} • ⏱ ${ResultLogic.durationText(r.durationSec)}\n\n" +
            "معلم: این پیام را کپی کنید و در آزمون‌یار، «معلم ← 📥 ورود آزمون‌های پاسخ داده شده» وارد کنید (یا خودِ لینک را باز کنید).\n\n" +
            toCode(r) + "\n"

    /** پیامی که دانش‌آموزِ «امتحان بدون پاسخ» برای معلم می‌فرستد (نمره را معلم از روی پاسخ‌ها حساب می‌کند) */
    fun toSealedShareText(r: StudentResult, answered: Int): String =
        "📨 پاسخ‌های آزمون «${r.examTitle}»\n" +
            "👤 ${r.studentName}\n" +
            "📝 $answered از ${r.order.size} سوال پاسخ داده شد • ⏱ ${ResultLogic.durationText(r.durationSec)}\n\n" +
            "معلم: این پیام را کپی کنید و در آزمون‌یار، «معلم ← 📥 ورود آزمون‌های پاسخ داده شده» وارد کنید (یا خودِ لینک را باز کنید).\n\n" +
            toCode(r) + "\n"

    fun fromText(text: String): StudentResult? {
        val encoded = regex.find(text)?.groupValues?.get(1) ?: return null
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
                if (out.size() > 1_000_000) break
            }
            inflater.end()
            fromJson(JSONObject(out.toString("UTF-8")))
        } catch (e: Exception) {
            null
        }
    }
}
