package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** نتیجهٔ دریافت‌شده از دانش‌آموز + نمره‌ای که معلم (در صورت نیاز) خودش وارد کرده است */
data class StoredResult(
    val result: StudentResult,
    val receivedAt: Long,
    /** نمرهٔ دستیِ معلم از ۲۰؛ اگر خالی باشد نمرهٔ خودکار نشان داده می‌شود */
    val scoreOverride: Double? = null,
    /** نمرهٔ هر سوال تشریحی که معلم داده: شمارهٔ سوال در پاسخ‌ها (نه در آزمون) ← نمره */
    val qScores: Map<Int, Double> = emptyMap(),
    /** جایی که معلم این نتیجه را در دفتر نمرات تأیید و ثبت کرده؛ null = هنوز در انتظار تأیید */
    val reg: GradeStore.GradeRef? = null
)

/** ذخیرهٔ آفلاین نتیجه‌ها روی گوشی معلم. هر نتیجه فقط یک رکورد دارد (بر اساس شناسه). */
object ResultStore {
    private const val PREFS = "exam_results"
    private const val KEY = "results_v1"
    private val COLL = DocDb.Coll("results", PREFS, KEY) { it.optString("fp") + "|" + it.optString("n").trim() + "|" + it.optLong("fa") }

    private fun fromJson(o: JSONObject): StoredResult? {
        val r = ResultCodec.fromJson(o) ?: return null
        val ov = if (o.has("ov")) o.optString("ov", "").toDoubleOrNull() else null
        val qs = HashMap<Int, Double>()
        o.optJSONObject("qs")?.let { qo ->
            qo.keys().forEach { key ->
                val idx = key.toIntOrNull()
                val v = qo.optDouble(key, Double.NaN)
                if (idx != null && !v.isNaN()) qs[idx] = v
            }
        }
        val ref = o.optJSONObject("reg")?.let { g ->
            GradeStore.GradeRef(
                g.optString("c"), g.optString("s"), g.optString("e"), g.optString("i"),
                g.optString("n"), g.optDouble("v", 0.0), g.optLong("t", 0L)
            )
        }
        return StoredResult(r, o.optLong("rt_at", 0L), ov, qs, ref)
    }

    private fun toJson(s: StoredResult): JSONObject {
        val o = ResultCodec.toJson(s.result).put("rt_at", s.receivedAt)
        if (s.scoreOverride != null) o.put("ov", s.scoreOverride.toString())
        if (s.qScores.isNotEmpty()) {
            val qo = JSONObject()
            s.qScores.forEach { (k, v) -> qo.put(k.toString(), v) }
            o.put("qs", qo)
        }
        s.reg?.let { g ->
            o.put("reg", JSONObject().put("c", g.classId).put("s", g.subjectId).put("e", g.examId)
                .put("i", g.studentId).put("n", g.studentName).put("v", g.score20).put("t", g.at))
        }
        return o
    }

    private val loadCache = RawCache<List<StoredResult>>()

    fun loadAll(context: Context): List<StoredResult> {
        val raw = DocDb.read(context, COLL) ?: return emptyList()
        return loadCache.get(raw) { parseAll(it!!) }
    }

    private fun parseAll(raw: String): List<StoredResult> {
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<StoredResult>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                fromJson(o)?.let { list.add(it) }
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeAll(context: Context, list: List<StoredResult>) {
        val arr = JSONArray()
        for (s in list) arr.put(toJson(s))
        DocDb.write(context, COLL, arr.toString())
    }

    /** نتیجه را ذخیره می‌کند. اگر همین نتیجه قبلاً بوده، تکراری نمی‌سازد و نمرهٔ دستیِ معلم را نگه می‌دارد. true = تازه بود */
    fun add(context: Context, r: StudentResult): Boolean {
        val all = loadAll(context)
        val existing = all.firstOrNull { it.result.id == r.id }
        val kept = all.filter { it.result.id != r.id }
        writeAll(context, kept + StoredResult(r, existing?.receivedAt ?: System.currentTimeMillis(), existing?.scoreOverride, existing?.qScores ?: emptyMap(), existing?.reg))
        return existing == null
    }

    fun setScore(context: Context, id: String, score: Double?) {
        writeAll(context, loadAll(context).map { if (it.result.id == id) it.copy(scoreOverride = score) else it })
    }

    /** نمرهٔ سوال‌های تشریحی را ذخیره می‌کند؛ نمرهٔ دستیِ کلِ قبلی کنار می‌رود تا نمرهٔ تازه محاسبه شود */
    fun setQScores(context: Context, id: String, scores: Map<Int, Double>) {
        writeAll(context, loadAll(context).map { if (it.result.id == id) it.copy(qScores = scores, scoreOverride = null) else it })
    }

    fun get(context: Context, id: String): StoredResult? = loadAll(context).firstOrNull { it.result.id == id }

    /** نتیجه تأیید و در دفتر ثبت شد (ref) یا تأییدش برداشته شد (null) */
    fun setReg(context: Context, id: String, ref: GradeStore.GradeRef?) {
        writeAll(context, loadAll(context).map { if (it.result.id == id) it.copy(reg = ref) else it })
    }

    /** نام دانش‌آموزِ ثبت‌شده در دفتر عوض شد؛ نتیجه‌هایی که به او تأیید شده‌اند همان نام تازه را نگه می‌دارند */
    fun renameStudentInRefs(context: Context, classId: String, studentId: String, newName: String) {
        val all = loadAll(context)
        if (all.none { it.reg?.classId == classId && it.reg.studentId == studentId && it.reg.studentName != newName }) return
        writeAll(context, all.map {
            val g = it.reg
            if (g != null && g.classId == classId && g.studentId == studentId) it.copy(reg = g.copy(studentName = newName)) else it
        })
    }

    /** نتیجهٔ حذف‌شده با همهٔ نمره‌ها و وضعیت ثبتش برمی‌گردد (برای «برگردان») */
    fun restore(context: Context, s: StoredResult) {
        val cur = loadAll(context)
        if (cur.none { it.result.id == s.result.id }) writeAll(context, cur + s)
    }

    fun remove(context: Context, id: String) {
        val all = loadAll(context)
        val left = all.filter { it.result.id != id }
        if (left.size != all.size) writeAll(context, left)
    }

    /** چند نتیجه را یک‌جا حذف می‌کند (مثلاً وقتی یک «آزمون ارسال‌شده» حذف می‌شود) */
    fun removeAll(context: Context, ids: Set<String>) {
        if (ids.isEmpty()) return
        val all = loadAll(context)
        val left = all.filter { it.result.id !in ids }
        if (left.size != all.size) writeAll(context, left)
    }

    // ---- پشتیبان ----

    fun exportRaw(context: Context): String {
        val arr = JSONArray()
        loadAll(context).forEach { arr.put(toJson(it)) }
        return arr.toString()
    }

    /** ادغام پشتیبان: نتیجه‌ای که شناسه‌اش نیست اضافه می‌شود؛ نتیجه‌ها و نمره‌های فعلی دست نمی‌خورد */
    fun importRaw(context: Context, raw: String) {
        val arr = try { JSONArray(raw) } catch (e: Exception) { return }
        val cur = loadAll(context)
        val add = ArrayList<StoredResult>()
        for (i in 0 until arr.length()) {
            val n = arr.optJSONObject(i)?.let { fromJson(it) } ?: continue
            if (cur.none { it.result.id == n.result.id } && add.none { it.result.id == n.result.id }) add.add(n)
        }
        if (add.isNotEmpty()) writeAll(context, cur + add)
    }

    /**
     * نتیجه‌های یک آزمونِ کتاب: هم‌شناسه (حتی بعد از ویرایش و تغییر نام)، یا هم‌نام و هم‌محتوا (حتی اگر به فصل دیگر منتقل شده)،
     * یا هم‌نام در همان کتاب و فصل (اگر بعد از ارسال ویرایش شده).
     * sent: «آزمون‌های ارسال‌شده»؛ نتیجه‌ای که به یکی از آن‌ها تعلق دارد با نسخهٔ همان ارسال سنجیده می‌شود، نه آزمونِ کتاب.
     */
    fun forExam(all: List<StoredResult>, bookName: String, exam: Exam, sent: List<SentExam> = emptyList()): List<StoredResult> {
        val fp = SessionLogic.fingerprint(exam)
        return all.filter {
            !SentLogic.ownedBySent(it.result, sent) && (
                (it.result.examId.isNotBlank() && it.result.examId == exam.id) ||
                    (it.result.fingerprint == fp && it.result.examTitle == exam.title) ||
                    (it.result.bookName == bookName && it.result.chapter == exam.chapter && it.result.examTitle == exam.title)
                )
        }
    }
}
