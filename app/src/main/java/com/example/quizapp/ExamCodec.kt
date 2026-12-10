package com.example.quizapp

import org.json.JSONArray
import org.json.JSONObject

/**
 * تنها جایی که آزمون به JSON تبدیل می‌شود و از JSON خوانده می‌شود.
 *
 * دو «گویش» دارد:
 *  ۱) ذخیرهٔ داخلی (کتاب‌ها و آزمون‌های ارسال‌شده): ExamStore.examToJson / examFromJson فقط از توابع سطح سوالِ همین‌جا استفاده می‌کنند
 *     (تاریخ سوال با کلید «t»).
 *  ۲) «ارسال» (wire): فایل JSON، لینک و zip؛ همه از toWire / fromWire می‌گذرند (تاریخ سوال با کلید «d»).
 *     شمارهٔ نسخهٔ قالب با کلید «v» نوشته می‌شود: ۱ = JSON و لینک، ۲ = zip.
 *
 * فیلد تازه فقط یک‌جا اضافه می‌شود: اینجا. خواندن همیشه نسبت به فیلدهای ناشناخته و فیلدهای کم‌شده بردبار است.
 */
object ExamCodec {
    const val WIRE_JSON = 1
    const val WIRE_ZIP = 2
    private const val APP = "azmoonsaz"

    // ---------- سطح سوال (مشترک) ----------

    fun putTestFields(o: JSONObject, q: Question) {
        if (q.points > 0.0) o.put("p", q.points)
        if (q.id.isNotBlank()) o.put("id", q.id)
        if (q.isTest) {
            o.put("o", JSONArray(q.options))
            o.put("k", q.correct)
        }
    }

    fun readOptions(o: JSONObject): Pair<List<String>, Int> {
        val arr = o.optJSONArray("o") ?: return Pair(emptyList(), -1)
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        val k = try { o.getInt("k") } catch (e: Exception) { -1 }
        return if (list.size >= 2 && k in list.indices) Pair(list, k) else Pair(emptyList(), -1)
    }

    /** نمرهٔ سوال (۰ یعنی تعیین نشده) */
    fun readPoints(o: JSONObject): Double {
        val v = o.optDouble("p", 0.0)
        return if (v.isNaN() || v < 0.0 || v > 100.0) 0.0 else v
    }

    fun readStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        return list
    }

    /** برچسب «بخش / نسبت» (کلید «tg»: [بخش، نسبت])؛ نبودن یعنی بدون برچسب */
    fun readTag(o: JSONObject): QuestionTag {
        val a = o.optJSONArray("tg") ?: return QuestionTag()
        return QuestionTag(a.optString(0), a.optString(1))
    }

    /** سوال ← JSON؛ dateKey کلید تاریخ افزودن («t» ذخیره، «d» ارسال) */
    fun readQuestion(o: JSONObject, dateKey: String, now: Long): Question {
        val d = o.optLong(dateKey, 0L)
        val (opts, k) = readOptions(o)
        return Question(o.getString("q"), o.getString("a"), if (d > 0L) d else now, o.optString("x", ""), opts, k, readPoints(o), o.optString("id", ""), o.optString("src", ""), readTag(o))
    }

    // ---------- ارسال (wire) ----------

    /** سوالِ «بدون پاسخ»: گزینه‌ها هست ولی نه پاسخ، نه گزینهٔ درست و نه تحلیل (k فقط برای خواندنِ فایل است) */
    private fun sealedQuestionJson(q: Question): JSONObject =
        JSONObject().put("q", q.q).put("a", "").put("d", q.addedAt).apply {
            if (q.points > 0.0) put("p", q.points)
            if (q.id.isNotBlank()) put("id", q.id)
            // سوال تشریحی گزینه ندارد؛ دانش‌آموز پاسخ را تایپ می‌کند
            if (q.isTest) put("o", JSONArray(q.options)).put("k", 0)
        }

    private fun wireQuestionJson(q: Question): JSONObject {
        val o = JSONObject().put("q", q.q).put("a", q.a).put("d", q.addedAt)
        if (q.analysis.isNotBlank()) o.put("x", q.analysis)
        putTestFields(o, q)
        return o
    }

    /**
     * آزمون ← JSON ارسال.
     * version: WIRE_JSON یا WIRE_ZIP؛ withFiles: نام فایل‌های سوال و پاسخ (zip)؛ withApp: نشانهٔ برنامه (لینک ندارد)
     */
    fun toWire(
        bookName: String, exam: Exam, version: Int,
        sealed: Boolean = false, roster: List<String> = emptyList(), rosterIds: List<String> = emptyList(),
        withFiles: Boolean = false, withApp: Boolean = true,
        info: SendInfo? = null
    ): JSONObject {
        val qArr = JSONArray()
        for (q in exam.questions) qArr.put(if (sealed) sealedQuestionJson(q) else wireQuestionJson(q))
        return JSONObject().apply {
            if (withApp) put("app", APP)
            put("v", version)
            put("b", bookName)
            put("t", exam.title)
            put("c", exam.chapter)
            put("q", qArr)
            if (withFiles) {
                put("qf", JSONArray(exam.questionFiles))
                put("af", JSONArray(exam.answerFiles))
            }
            if (exam.timeLimitMin > 0) put("tl", exam.timeLimitMin)
            if (exam.id.isNotBlank()) put("eid", exam.id)
            if (info != null && !info.isEmpty) put("inf", info.toJson())
            if (sealed) put("sealed", 1).put("fp", SessionLogic.fingerprint(exam))
            if (sealed && roster.isNotEmpty()) {
                val ids = if (rosterIds.size == roster.size) rosterIds else List(roster.size) { "" }
                val pairs = roster.zip(ids).sortedWith { a, b -> PersianSort.compare(a.first, b.first) }.take(400)
                put("ro", JSONArray(pairs.map { it.first }))
                if (pairs.all { it.second.isNotBlank() }) put("ri", JSONArray(pairs.map { it.second }))
            }
        }
    }

    /** مشخصاتی که معلم هنگام ارسال فایل آزمون می‌نویسد و دانش‌آموز بالای آزمون می‌بیند */
    data class SendInfo(
        val school: String = "", val grade: String = "", val teacher: String = "",
        val date: String = "", val time: String = "", val note: String = ""
    ) {
        val isEmpty: Boolean get() = school.isBlank() && grade.isBlank() && teacher.isBlank() && date.isBlank() && time.isBlank() && note.isBlank()
        fun toJson(): JSONObject = JSONObject().put("sc", school).put("gr", grade).put("tc", teacher)
            .put("dt", date).put("tm", time).put("nt", note)

        companion object {
            fun fromJson(o: JSONObject?): SendInfo = if (o == null) SendInfo() else SendInfo(
                o.optString("sc", "").take(60), o.optString("gr", "").take(60), o.optString("tc", "").take(60),
                o.optString("dt", "").take(20), o.optString("tm", "").take(14), o.optString("nt", "").take(300)
            )
        }
    }

    /** نتیجهٔ خواندن یک آزمونِ ارسال‌شده */
    class Wire(
        val version: Int, val book: String, val exam: Exam,
        val sealed: Boolean, val fingerprint: String,
        val roster: List<String>, val rosterIds: List<String>,
        val info: SendInfo = SendInfo()
    )

    /**
     * JSON ارسال ← آزمون؛ null اگر نه سوالی دارد و نه فایلی.
     * mapFile: نام فایلِ داخل بسته را به مسیر واقعی می‌برد (null = پذیرفته نشود). فایل JSON و لینک هیچ فایلی ندارند و
     * نباید به فایل‌های برنامه اشاره کنند، پس { null } می‌دهند.
     * allowSealed: فقط فایل JSON «بدون پاسخ» می‌تواند باشد، نه zip.
     */
    fun fromWire(obj: JSONObject, allowSealed: Boolean, mapFile: (String) -> String?): Wire? {
        val qArr = obj.optJSONArray("q") ?: JSONArray()
        val now = System.currentTimeMillis()
        val questions = mutableListOf<Question>()
        for (i in 0 until qArr.length()) questions.add(readQuestion(qArr.getJSONObject(i), "d", now))
        val qf = readStrings(obj.optJSONArray("qf")).mapNotNull(mapFile)
        val af = readStrings(obj.optJSONArray("af")).mapNotNull(mapFile)
        if (questions.isEmpty() && qf.isEmpty()) return null
        val book = obj.optString("b", "").trim().ifEmpty { "کتاب دریافتی" }
        val title = obj.optString("t", "").trim().ifEmpty { "آزمون دریافتی" }
        val limit = obj.optLong("tl", 0L).toInt().coerceIn(0, 600)
        val sealed = allowSealed && obj.optInt("sealed", 0) == 1
        // فهرست دانش‌آموزان: نام‌ها («ro») و شناسه‌های هم‌ترتیبشان («ri»؛ فایل‌های قدیمی ندارند)؛ همیشه به ترتیب الفبای فارسی
        val pairs: List<Pair<String, String>> = if (sealed) {
            val ra = obj.optJSONArray("ro")
            val ia = obj.optJSONArray("ri")
            val hasIds = ra != null && ia != null && ia.length() == ra.length()
            val tmp = ArrayList<Pair<String, String>>()
            if (ra != null) for (i in 0 until minOf(ra.length(), 400)) {
                val nm = ra.optString(i, "").trim().take(60)
                if (nm.isNotEmpty()) tmp.add(nm to (if (hasIds) ia!!.optString(i, "").take(64) else ""))
            }
            tmp.sortedWith { a, b -> PersianSort.compare(a.first, b.first) }
        } else emptyList()
        return Wire(
            version = obj.optInt("v", 1), book = book,
            exam = Exam(title, questions, qf, af, obj.optString("c", "").trim(), limit, obj.optString("eid", "")),
            sealed = sealed, fingerprint = if (sealed) obj.optString("fp", "") else "",
            roster = pairs.map { it.first }, rosterIds = pairs.map { it.second },
            info = SendInfo.fromJson(obj.optJSONObject("inf"))
        )
    }
}
