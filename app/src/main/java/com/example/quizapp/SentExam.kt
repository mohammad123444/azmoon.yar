package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * «آزمون ارسال‌شده»: هر بار که معلم آزمونی را به‌صورت فایل می‌فرستد، یک رکورد جدا ساخته می‌شود.
 *
 * exam = نسخهٔ ثابتِ همان چیزی که فرستاده شد (سوال‌ها، پاسخ‌ها، نمرهٔ هر سوال، شناسه‌ها)؛ بعد از ارسال با ویرایشِ کتاب عوض نمی‌شود.
 * exam.id همان شناسهٔ رکورد است و داخل فایلِ ارسالی می‌رود؛ پس نتیجهٔ دانش‌آموز به همین ارسال وصل می‌شود
 * (حتی اگر همان آزمون چند بار یا به چند کلاس فرستاده شده باشد).
 * آزمونِ ترکیبی هم فقط یک رکورد ارسال است و لازم نیست وارد کتاب شود.
 */
data class SentExam(
    val id: String,
    val sentAt: Long,
    val bookName: String,
    /** بدون پاسخ (امتحان رسمی) یا با پاسخ (تمرین) */
    val sealed: Boolean,
    /** کلاسِ دفتر نمرات در لحظهٔ ارسال (ممکن است خالی باشد) */
    val classId: String,
    val classLabel: String,
    /** عنوان آزمون‌هایی که این ارسال از آن‌ها ساخته شده؛ بیش از یکی یعنی ترکیبی */
    val sources: List<String>,
    val exam: Exam
) {
    val title: String get() = exam.title
    val isMerged: Boolean get() = sources.size > 1
}

object SentLogic {
    /** نامِ خوانای کلاس برای نمایش کنار هر ارسال */
    fun classLabel(c: GClass): String =
        listOfNotNull(
            c.year.takeIf { it.isNotBlank() }?.let { GradeFmt.fa(it) },
            c.school.takeIf { it.isNotBlank() },
            c.title()
        ).joinToString(" · ")

    /** خلاصهٔ یک خط‌یِ ارسال: تاریخ، کلاس، با/بدون پاسخ و ترکیبی بودن */
    fun infoLine(s: SentExam): String = listOfNotNull(
        "📅 " + PersianDate.format(s.sentAt),
        s.classLabel.takeIf { it.isNotBlank() }?.let { "🏫 $it" },
        if (s.sealed) "🔒 بدون پاسخ" else "✅ با پاسخ",
        if (s.isMerged) "🔀 ترکیبی از ${GradeFmt.fa(s.sources.size.toString())} آزمون" else null
    ).joinToString(" • ")

    /**
     * رکوردِ تازه. exam نسخهٔ نهاییِ فرستاده‌شده است (نمرهٔ هر سوال را دارد).
     * سوالی که شناسه ندارد یا شناسه‌اش در آزمونِ ترکیبی تکراری است، شناسهٔ تازه می‌گیرد؛ بقیه همان شناسه را نگه می‌دارند.
     */
    fun create(
        bookName: String, exam: Exam, sealed: Boolean, sources: List<String>,
        classId: String, classLabel: String, now: Long
    ): SentExam {
        val sid = newEntityId()
        val stamped = ExamStore.stampIds(exam.copy(id = ""), null).copy(id = sid)
        return SentExam(sid, now, bookName, sealed, classId, classLabel, sources.ifEmpty { listOf(exam.title) }, stamped)
    }

    /**
     * ارسالی که این نتیجه به آن تعلق دارد؛ null = به هیچ ارسالی وصل نیست.
     * ۱) نتیجه شناسهٔ آزمون دارد: همان ارسال.
     * ۲) نتیجهٔ بدون شناسه (برنامهٔ قدیمیِ دانش‌آموز): ارسالی که اثر انگشت و نامش یکی است؛ اگر چند ارسال هست،
     *    آخرین ارسالی که قبل از پایان آزمونِ دانش‌آموز انجام شده.
     */
    fun owner(r: StudentResult, sent: List<SentExam>): SentExam? {
        if (r.examId.isNotBlank()) return sent.firstOrNull { it.id == r.examId }
        val same = sent.filter { it.title == r.examTitle && SessionLogic.fingerprint(it.exam) == r.fingerprint }
        if (same.isEmpty()) return null
        val before = if (r.finishedAt > 0L) same.filter { it.sentAt <= r.finishedAt } else same
        return (before.ifEmpty { same }).maxByOrNull { it.sentAt }
    }

    fun resultsFor(target: SentExam, all: List<StoredResult>, sent: List<SentExam>): List<StoredResult> =
        all.filter { owner(it.result, sent)?.id == target.id }

    fun ownedBySent(r: StudentResult, sent: List<SentExam>): Boolean = owner(r, sent) != null

    /** تعداد نتیجهٔ هر ارسال (یک‌بار پیمایش) */
    fun counts(all: List<StoredResult>, sent: List<SentExam>): Map<String, Int> {
        val m = HashMap<String, Int>()
        for (s in all) owner(s.result, sent)?.let { m[it.id] = (m[it.id] ?: 0) + 1 }
        return m
    }
}

/** ذخیرهٔ آفلاین آزمون‌های ارسال‌شده روی گوشی معلم */
object SentStore {
    private const val PREFS = "sent_exams"
    private const val KEY = "sent_v1"

    private fun toJson(s: SentExam): JSONObject = JSONObject()
        .put("id", s.id)
        .put("at", s.sentAt)
        .put("book", s.bookName)
        .put("sealed", s.sealed)
        .put("cid", s.classId)
        .put("cl", s.classLabel)
        .put("src", JSONArray(s.sources))
        .put("exam", ExamStore.examToJson(s.exam))

    private fun fromJson(o: JSONObject): SentExam? = try {
        val id = o.getString("id")
        val exam = ExamStore.examFromJson(o.getJSONObject("exam"), System.currentTimeMillis()).copy(id = id)
        val src = ArrayList<String>()
        o.optJSONArray("src")?.let { a -> for (i in 0 until a.length()) src.add(a.optString(i, "")) }
        SentExam(
            id = id,
            sentAt = o.optLong("at", 0L),
            bookName = o.optString("book", ""),
            sealed = o.optBoolean("sealed", false),
            classId = o.optString("cid", ""),
            classLabel = o.optString("cl", ""),
            sources = src.filter { it.isNotBlank() }.ifEmpty { listOf(exam.title) },
            exam = exam
        )
    } catch (e: Exception) {
        null
    }

    private fun parse(raw: String?): List<SentExam> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<SentExam>()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { fromJson(it) }?.let { list.add(it) }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun write(context: Context, list: List<SentExam>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    /** همهٔ ارسال‌ها؛ تازه‌ترین اول */
    fun loadAll(context: Context): List<SentExam> =
        parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
            .sortedByDescending { it.sentAt }

    fun get(context: Context, id: String): SentExam? = loadAll(context).firstOrNull { it.id == id }

    fun add(context: Context, s: SentExam) {
        write(context, loadAll(context).filter { it.id != s.id } + s)
    }

    /** رکورد ارسال حذف می‌شود؛ نتیجه‌های وصل‌شده به آن را جداگانه پاک کنید (ResultStore.removeAll) */
    fun remove(context: Context, id: String) {
        val all = loadAll(context)
        val left = all.filter { it.id != id }
        if (left.size != all.size) write(context, left)
    }

    // ---- پشتیبان ----

    fun exportRaw(context: Context): String {
        val arr = JSONArray()
        loadAll(context).forEach { arr.put(toJson(it)) }
        return arr.toString()
    }

    /** ادغام پشتیبان: هر رکوردی که شناسه‌اش نیست اضافه می‌شود؛ چیزی پاک یا عوض نمی‌شود */
    fun importRaw(context: Context, raw: String) {
        val incoming = parse(raw)
        if (incoming.isEmpty()) return
        val cur = loadAll(context)
        val add = incoming.filter { n -> cur.none { it.id == n.id } }
        if (add.isNotEmpty()) write(context, cur + add)
    }
}
