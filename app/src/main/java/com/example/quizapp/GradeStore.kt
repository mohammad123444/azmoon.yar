package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

/** دانش‌آموز دفتر نمرات */
data class GStudent(val id: String, val name: String)

/** یک آزمونِ یک درس: تاریخ شمسی (۱۴۰۵/۰۹/۱۳ با رقم لاتین برای مرتب‌سازی)، عنوان اختیاری، سقف نمره و نمرهٔ هر دانش‌آموز */
data class GExam(
    val id: String,
    val date: String,
    val title: String,
    val max: Double,
    val scores: Map<String, Double>
)

data class GSubject(val id: String, val name: String, val exams: List<GExam>)

data class GradeData(val students: List<GStudent>, val subjects: List<GSubject>)

/**
 * دفتر نمرات معلم: دانش‌آموزان، دروس و نمرهٔ هر آزمون (برای هر درس هر تعداد آزمون).
 * فقط روی همین گوشی نگه داشته می‌شود و در فایل پشتیبان هم می‌آید.
 */
object GradeStore {
    private const val PREFS = "gradebook"
    private const val KEY = "data"
    private val rnd = Random()

    fun newId(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + java.lang.Integer.toString(rnd.nextInt(46656), 36)

    // ---------- ذخیره و خواندن ----------

    fun toJson(d: GradeData): JSONObject {
        val st = JSONArray()
        d.students.forEach { st.put(JSONObject().put("i", it.id).put("n", it.name)) }
        val su = JSONArray()
        d.subjects.forEach { s ->
            val ex = JSONArray()
            s.exams.forEach { e ->
                val sc = JSONObject()
                e.scores.forEach { (k, v) -> sc.put(k, v) }
                ex.put(JSONObject().put("i", e.id).put("d", e.date).put("t", e.title).put("m", e.max).put("s", sc))
            }
            su.put(JSONObject().put("i", s.id).put("n", s.name).put("e", ex))
        }
        return JSONObject().put("ver", 2).put("students", st).put("subjects", su)
    }

    fun fromJson(o: JSONObject): GradeData {
        // نسخهٔ ۲ به بعد: همهٔ نمره‌ها از ۲۰ ذخیره می‌شوند؛ دادهٔ قدیمی (بدون ver) نمره از سقفِ خودِ آزمون بود و اینجا به مبنای ۲۰ برده می‌شود
        val ver = o.optInt("ver", 1)
        val students = ArrayList<GStudent>()
        val sa = o.optJSONArray("students")
        if (sa != null) for (i in 0 until sa.length()) {
            val x = sa.optJSONObject(i) ?: continue
            val name = x.optString("n").trim()
            if (name.isNotEmpty()) students.add(GStudent(x.optString("i").ifBlank { newId() }, name))
        }
        val subjects = ArrayList<GSubject>()
        val ua = o.optJSONArray("subjects")
        if (ua != null) for (i in 0 until ua.length()) {
            val x = ua.optJSONObject(i) ?: continue
            val name = x.optString("n").trim()
            if (name.isEmpty()) continue
            val exams = ArrayList<GExam>()
            val ea = x.optJSONArray("e")
            if (ea != null) for (j in 0 until ea.length()) {
                val e = ea.optJSONObject(j) ?: continue
                val scores = HashMap<String, Double>()
                val mx = e.optDouble("m", 20.0).let { if (it > 0.0) it else 20.0 }
                val so = e.optJSONObject("s")
                if (so != null) {
                    val keys = so.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = so.optDouble(k, Double.NaN)
                        if (!v.isNaN()) scores[k] = if (ver >= 2) v else toBase20(v, mx)
                    }
                }
                exams.add(
                    GExam(
                        e.optString("i").ifBlank { newId() }, e.optString("d"), e.optString("t"),
                        mx, scores
                    )
                )
            }
            subjects.add(GSubject(x.optString("i").ifBlank { newId() }, name, exams))
        }
        return GradeData(students, subjects)
    }

    fun load(context: Context): GradeData {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return GradeData(emptyList(), emptyList())
        return try { fromJson(JSONObject(raw)) } catch (e: Exception) { GradeData(emptyList(), emptyList()) }
    }

    fun save(context: Context, d: GradeData) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, toJson(d).toString()).apply()
    }

    // ---------- پشتیبان ----------

    fun exportRaw(context: Context): String = toJson(load(context)).toString()

    /** دفتر نمرات پشتیبان با دفتر فعلی ادغام می‌شود (هر چیز که شناسه‌اش نیست اضافه می‌شود؛ چیزی پاک نمی‌شود) */
    fun importRaw(context: Context, raw: String) {
        val incoming = try { fromJson(JSONObject(raw)) } catch (e: Exception) { return }
        if (incoming.students.isEmpty() && incoming.subjects.isEmpty()) return
        val cur = load(context)
        val students = cur.students + incoming.students.filter { n -> cur.students.none { it.id == n.id } }
        val subjects = ArrayList<GSubject>(cur.subjects)
        incoming.subjects.forEach { ns ->
            val idx = subjects.indexOfFirst { it.id == ns.id }
            if (idx < 0) subjects.add(ns)
            else {
                val old = subjects[idx]
                subjects[idx] = old.copy(exams = old.exams + ns.exams.filter { ne -> old.exams.none { it.id == ne.id } })
            }
        }
        save(context, GradeData(students, subjects))
    }

    // ---------- محاسبه ----------
    // قاعده: نمرهٔ همهٔ آزمون‌ها در دفتر روی مبنای ۲۰ نگه داشته می‌شود (آزمونِ ۵ نمره‌ای: ۴ از ۵ ← ۱۶ از ۲۰)؛
    // «سقف» هر آزمون فقط برای نوشتن و خواندنِ نمرهٔ اصلی است. بنابراین جمع و میانگین همه عادلانه‌اند.

    /** نمرهٔ خام از سقف آزمون ← مبنای ۲۰ */
    fun toBase20(raw: Double, max: Double): Double = round2(raw / (if (max > 0.0) max else 20.0) * 20.0)

    /** نمرهٔ مبنای ۲۰ ← نمرهٔ خام از سقف آزمون (برای نمایش در پنجرهٔ ویرایش) */
    fun fromBase20(score20: Double, max: Double): Double = round2(score20 * (if (max > 0.0) max else 20.0) / 20.0)

    /** جمع نمره‌های یک دانش‌آموز در یک درس (مبنای ۲۰)؛ null اگر هیچ نمره‌ای ندارد */
    fun total(subject: GSubject, studentId: String): Double? {
        val v = subject.exams.mapNotNull { it.scores[studentId] }
        return if (v.isEmpty()) null else round2(v.sum())
    }

    /** میانگین یک دانش‌آموز در یک درس (مبنای ۲۰)؛ null اگر هیچ نمره‌ای ندارد */
    fun average(subject: GSubject, studentId: String): Double? {
        val v = subject.exams.mapNotNull { it.scores[studentId] }
        return if (v.isEmpty()) null else round2(v.average())
    }

    /** میانگین همهٔ درس‌های یک دانش‌آموز (میانگینِ میانگین‌ها) */
    fun overall(data: GradeData, studentId: String): Double? {
        val v = data.subjects.mapNotNull { average(it, studentId) }
        return if (v.isEmpty()) null else round2(v.average())
    }

    /** میانگین کلاس در یک آزمون (مبنای ۲۰) */
    fun examAverage(e: GExam): Double? = if (e.scores.isEmpty()) null else round2(e.scores.values.average())

    fun high(e: GExam): Double? = e.scores.values.maxOrNull()
    fun low(e: GExam): Double? = e.scores.values.minOrNull()

    fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0

    // ---------- ثبت نمره از «نتایج آزمون» ----------

    /** یک نمره برای ثبت: اگر studentId خالی باشد دانش‌آموز با همین نام پیدا یا ساخته می‌شود. score20 از ۲۰ است. */
    data class RegEntry(val studentId: String?, val name: String, val score20: Double)

    private fun key(n: String): String = ExamSearch.normalize(n).trim().replace(Regex("\\s+"), " ")

    /**
     * نمره‌ها را در دفتر ثبت می‌کند. درس: subjectId یا (اگر خالی بود) درسِ تازه با نام newSubjectName.
     * آزمون: examId یا (اگر خالی بود) آزمونِ تازه با تاریخ و عنوان (سقف ۲۰). نمرهٔ قبلیِ همان دانش‌آموز در همان آزمون جایگزین می‌شود.
     * خروجی: تعداد نمره‌های ثبت‌شده؛ ۰ یعنی نشد.
     */
    fun register(
        context: Context, subjectId: String?, newSubjectName: String,
        examId: String?, date: String, title: String, entries: List<RegEntry>
    ): Int {
        if (entries.isEmpty()) return 0
        val cur = load(context)
        val students = ArrayList<GStudent>(cur.students)
        val ids = ArrayList<Pair<String, Double>>()
        for (en in entries) {
            val id = en.studentId?.takeIf { sid -> students.any { it.id == sid } }
                ?: students.firstOrNull { key(it.name) == key(en.name) }?.id
                ?: run {
                    val ns = GStudent(newId(), en.name.trim())
                    students.add(ns)
                    ns.id
                }
            ids.add(id to en.score20.coerceIn(0.0, 20.0))
        }
        val subjects = ArrayList<GSubject>(cur.subjects)
        var sIdx = subjects.indexOfFirst { it.id == subjectId }
        if (sIdx < 0) {
            val nm = newSubjectName.trim()
            if (nm.isEmpty()) return 0
            sIdx = subjects.indexOfFirst { key(it.name) == key(nm) }
            if (sIdx < 0) { subjects.add(GSubject(newId(), nm, emptyList())); sIdx = subjects.lastIndex }
        }
        var subj = subjects[sIdx]
        var eIdx = subj.exams.indexOfFirst { it.id == examId }
        var exams = subj.exams
        if (eIdx < 0) {
            val d = GradeFmt.normalizeDate(date) ?: GradeFmt.today()
            exams = exams + GExam(newId(), d, title.trim(), 20.0, emptyMap())
            eIdx = exams.lastIndex
        }
        val ex = exams[eIdx]
        val sc = HashMap<String, Double>(ex.scores)
        ids.forEach { (sid, v) -> sc[sid] = round2(v) }
        val newExams = exams.mapIndexed { i, e -> if (i == eIdx) ex.copy(scores = sc) else e }
        subj = subj.copy(exams = newExams)
        subjects[sIdx] = subj
        save(context, GradeData(students, subjects))
        return ids.size
    }
}

/** نمایش و خواندنِ نمره و تاریخ در دفتر نمرات */
object GradeFmt {
    fun fa(s: String): String = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    fun score(v: Double?): String = if (v == null) "—" else fa(ResultLogic.scoreText(v))

    /** نمره‌ای که معلم نوشته (رقم فارسی و «٫» هم درست است)؛ فقط ۰ تا سقف آزمون */
    fun parseScore(text: String, max: Double): Double? {
        val t = ExamSearch.normalize(text).replace('٫', '.').replace(',', '.').replace('/', '.').trim()
        val v = t.toDoubleOrNull() ?: return null
        return if (v.isNaN() || v < 0.0 || v > max) null else v
    }

    fun today(): String = normalizeDate(PersianDate.format(System.currentTimeMillis())) ?: ""

    /** «۱۴۰۵/۹/۱۳» ← «1405/09/13»؛ نامعتبر = null */
    fun normalizeDate(text: String): String? {
        val t = ExamSearch.normalize(text).trim()
        val m = Regex("^(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})$").find(t) ?: return null
        val y = m.groupValues[1].toInt()
        val mo = m.groupValues[2].toInt()
        val d = m.groupValues[3].toInt()
        if (y !in 1300..1700 || mo !in 1..12 || d !in 1..31) return null
        return String.format(java.util.Locale.US, "%04d/%02d/%02d", y, mo, d)
    }

    fun showDate(d: String): String = fa(d)
}
