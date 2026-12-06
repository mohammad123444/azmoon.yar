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

    fun loadAll(context: Context): List<StoredResult> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<StoredResult>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val r = ResultCodec.fromJson(o) ?: continue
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
                list.add(StoredResult(r, o.optLong("rt_at", 0L), ov, qs, ref))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun writeAll(context: Context, list: List<StoredResult>) {
        val arr = JSONArray()
        for (s in list) {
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
            arr.put(o)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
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
