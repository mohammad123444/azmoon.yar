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

/** یک «مثبت» یا «منفی» برای یک دانش‌آموز در یک درس (هر زمان که معلم بخواهد؛ تاریخ شمسی با رقم لاتین) */
data class GMark(
    val id: String, val studentId: String, val subjectId: String,
    val positive: Boolean, val date: String, val note: String = ""
)

data class GradeData(
    val students: List<GStudent>,
    val subjects: List<GSubject>,
    val marks: List<GMark> = emptyList()
)

/** یک کلاس: سال تحصیلی، مدرسه، پایه و شعبه (همه اختیاری) و دفتر نمرات خودش */
data class GClass(
    val id: String, val year: String, val school: String, val grade: String, val branch: String,
    val data: GradeData
) {
    /** نامِ کوتاه: پایه و شعبه؛ اگر خالی بود «دفتر نمرات من» */
    fun title(): String {
        val parts = listOfNotNull(
            grade.takeIf { it.isNotBlank() },
            branch.takeIf { it.isNotBlank() }?.let { "شعبهٔ $it" }
        )
        return if (parts.isEmpty()) "دفتر نمرات من" else parts.joinToString(" · ")
    }
}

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
        val mk = JSONArray()
        d.marks.forEach {
            mk.put(JSONObject().put("i", it.id).put("s", it.studentId).put("j", it.subjectId).put("p", it.positive).put("d", it.date).put("n", it.note))
        }
        return JSONObject().put("ver", 2).put("students", st).put("subjects", su).put("marks", mk)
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
        val marks = ArrayList<GMark>()
        val ma = o.optJSONArray("marks")
        if (ma != null) for (i in 0 until ma.length()) {
            val x = ma.optJSONObject(i) ?: continue
            val sid = x.optString("s")
            val jid = x.optString("j")
            if (sid.isBlank() || jid.isBlank()) continue
            marks.add(GMark(x.optString("i").ifBlank { newId() }, sid, jid, x.optBoolean("p", true), x.optString("d"), x.optString("n")))
        }
        return GradeData(sortedStudents(students), subjects, marks)
    }

    /** دانش‌آموزان همیشه به ترتیب حروف الفبای فارسی */
    fun sortedStudents(list: List<GStudent>): List<GStudent> = list.sortedWith { a, b -> PersianSort.compare(a.name, b.name) }

    fun sorted(d: GradeData): GradeData = d.copy(students = sortedStudents(d.students))

    // ---------- کلاس‌ها (سال، مدرسه، پایه و شعبه؛ همه اختیاری) ----------
    // هر کلاس یک دفتر جدا (دانش‌آموزان و دروس خودش) دارد. load/save همیشه روی «کلاس فعال» کار می‌کنند
    // تا بقیهٔ برنامه (ثبت نمره از نتایج، جدول درس، پشتیبان) بدون تغییر درست بماند.

    private const val CLASSES = "classes"
    private const val ACTIVE = "active"
    private const val RETURNING = "returning"
    private const val DEFAULT_ID = "default"
    private val CLASSES_COLL = DocDb.Coll("classes", PREFS, CLASSES) { it.optString("i") }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun classToJson(c: GClass): JSONObject =
        JSONObject().put("i", c.id).put("y", c.year).put("s", c.school).put("g", c.grade).put("b", c.branch).put("d", toJson(c.data))

    private fun classFromJson(o: JSONObject): GClass? {
        val d = o.optJSONObject("d") ?: return null
        return GClass(
            o.optString("i").ifBlank { newId() }, o.optString("y"), o.optString("s"),
            o.optString("g"), o.optString("b"), fromJson(d)
        )
    }

    private val classesCache = RawCache<List<GClass>>()

    /** همهٔ کلاس‌ها؛ دفتر قدیمیِ بدون کلاس، یک کلاس بدون دسته‌بندی می‌شود */
    fun classes(context: Context): List<GClass> {
        val p = prefs(context)
        val raw = DocDb.read(context, CLASSES_COLL)
        if (raw != null) {
            try {
                val out = classesCache.get(raw) { r ->
                    val arr = JSONArray(r)
                    val l = ArrayList<GClass>()
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { classFromJson(it) }?.let { l.add(it) }
                    l
                }
                if (out.isNotEmpty()) return out
            } catch (e: Exception) { /* به دادهٔ قدیمی برمی‌گردیم */ }
        }
        val old = p.getString(KEY, null)
        val data = try { if (old == null) GradeData(emptyList(), emptyList()) else fromJson(JSONObject(old)) }
        catch (e: Exception) { GradeData(emptyList(), emptyList()) }
        return listOf(GClass(DEFAULT_ID, "", "", "", "", data))
    }

    private fun writeClasses(context: Context, list: List<GClass>) {
        val arr = JSONArray()
        list.forEach { arr.put(classToJson(it.copy(data = sorted(it.data)))) }
        DocDb.write(context, CLASSES_COLL, arr.toString())
    }

    fun activeId(context: Context): String {
        val list = classes(context)
        val a = prefs(context).getString(ACTIVE, null)
        return list.firstOrNull { it.id == a }?.id ?: list.first().id
    }

    fun setActive(context: Context, id: String) {
        prefs(context).edit().putString(ACTIVE, id).apply()
    }

    /** وقتی از صفحهٔ یک درس به دفتر برمی‌گردیم، همان کلاس باز بماند */
    fun setReturning(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(RETURNING, value).apply()
    }

    fun takeReturning(context: Context): Boolean {
        val v = prefs(context).getBoolean(RETURNING, false)
        if (v) setReturning(context, false)
        return v
    }

    fun addClass(context: Context, year: String, school: String, grade: String, branch: String, data: GradeData = GradeData(emptyList(), emptyList())): String {
        val list = classes(context)
        val c = GClass(newId(), year.trim(), school.trim(), grade.trim(), branch.trim(), data)
        writeClasses(context, list + c)
        return c.id
    }

    fun updateClassInfo(context: Context, id: String, year: String, school: String, grade: String, branch: String) {
        writeClasses(context, classes(context).map {
            if (it.id == id) it.copy(year = year.trim(), school = school.trim(), grade = grade.trim(), branch = branch.trim()) else it
        })
    }

    fun deleteClass(context: Context, id: String) {
        val left = classes(context).filter { it.id != id }
        writeClasses(context, if (left.isEmpty()) listOf(GClass(DEFAULT_ID, "", "", "", "", GradeData(emptyList(), emptyList()))) else left)
    }

    fun load(context: Context): GradeData {
        val id = activeId(context)
        return sorted(classes(context).first { it.id == id }.data)
    }

    fun save(context: Context, d: GradeData) {
        val id = activeId(context)
        writeClasses(context, classes(context).map { if (it.id == id) it.copy(data = sorted(d)) else it })
    }

    // ---------- پشتیبان ----------

    fun exportRaw(context: Context): String {
        val arr = JSONArray()
        classes(context).forEach { arr.put(classToJson(it)) }
        return JSONObject().put("ver", 3).put("classes", arr).toString()
    }

    private fun mergeData(cur: GradeData, incoming: GradeData): GradeData {
        val students = sortedStudents(cur.students + incoming.students.filter { n -> cur.students.none { it.id == n.id } })
        val subjects = ArrayList<GSubject>(cur.subjects)
        incoming.subjects.forEach { ns ->
            val idx = subjects.indexOfFirst { it.id == ns.id }
            if (idx < 0) subjects.add(ns)
            else {
                val old = subjects[idx]
                subjects[idx] = old.copy(exams = old.exams + ns.exams.filter { ne -> old.exams.none { it.id == ne.id } })
            }
        }
        val marks = cur.marks + incoming.marks.filter { m -> cur.marks.none { it.id == m.id } }
        return GradeData(students, subjects, marks)
    }

    /** دفتر نمرات پشتیبان با دفتر فعلی ادغام می‌شود (هر چیز که شناسه‌اش نیست اضافه می‌شود؛ چیزی پاک نمی‌شود) */
    fun importRaw(context: Context, raw: String) {
        val o = try { JSONObject(raw) } catch (e: Exception) { return }
        val ca = o.optJSONArray("classes")
        if (ca != null) {
            val incoming = ArrayList<GClass>()
            for (i in 0 until ca.length()) ca.optJSONObject(i)?.let { classFromJson(it) }?.let { incoming.add(it) }
            if (incoming.isEmpty()) return
            val list = ArrayList<GClass>(classes(context))
            incoming.forEach { n ->
                val idx = list.indexOfFirst { it.id == n.id }
                if (idx < 0) {
                    // کلاس پیش‌فرضِ خالی با کلاس پیش‌فرضِ پشتیبان یکی حساب می‌شود؛ بقیه اضافه می‌شوند
                    list.add(n)
                } else {
                    val old = list[idx]
                    list[idx] = old.copy(
                        year = old.year.ifBlank { n.year }, school = old.school.ifBlank { n.school },
                        grade = old.grade.ifBlank { n.grade }, branch = old.branch.ifBlank { n.branch },
                        data = mergeData(old.data, n.data)
                    )
                }
            }
            writeClasses(context, list)
            return
        }
        val incoming = try { fromJson(o) } catch (e: Exception) { return }
        if (incoming.students.isEmpty() && incoming.subjects.isEmpty()) return
        save(context, mergeData(load(context), incoming))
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

    // ---------- مثبت و منفی ----------

    /** تعداد مثبت و منفی یک دانش‌آموز (subjectId خالی = همهٔ درس‌ها) */
    fun markCounts(d: GradeData, studentId: String, subjectId: String? = null): Pair<Int, Int> {
        val l = d.marks.filter { it.studentId == studentId && (subjectId == null || it.subjectId == subjectId) }
        return l.count { it.positive } to l.count { !it.positive }
    }

    // ---------- ثبت نمره از «ورود آزمون‌های پاسخ داده شده» ----------

    /**
     * جایی که یک نتیجه در دفتر ثبت شده: کلاس، درس، آزمونِ دفتر و دانش‌آموز. نتیجه این را نگه می‌دارد
     * تا دانست «ثبت شده» است، نمرهٔ دوم در ستون دیگری نیفتد و بعداً بشود تغییر یا حذفِ آن را در دفتر فهمید.
     */
    data class GradeRef(
        val classId: String, val subjectId: String, val examId: String,
        val studentId: String, val studentName: String, val score20: Double, val at: Long
    )

    private fun key(n: String): String = ExamSearch.normalize(n).trim().replace(Regex("\\s+"), " ")

    /** همان نامِ نرمال‌شده (برای مقایسهٔ نام‌ها در بیرون از این شیء) */
    fun nameKey(n: String): String = key(n)

    /**
     * یک نمره را در دفتر ثبت می‌کند (کلاس classId).
     * دانش‌آموز: studentId، وگرنه هم‌نامی در دفتر، وگرنه دانش‌آموزِ تازه.
     * درس: subjectId، وگرنه درسِ تازه با نام newSubjectName.
     * آزمونِ دفتر: examId، وگرنه آزمونِ تازه با تاریخ و عنوان. نمرهٔ قبلیِ همان دانش‌آموز در همان آزمون جایگزین می‌شود.
     * خروجی null یعنی ثبت نشد (مثلاً نام درس خالی است).
     */
    fun registerOne(
        context: Context, classId: String, studentId: String?, studentName: String,
        subjectId: String?, newSubjectName: String,
        examId: String?, date: String, title: String, score20: Double
    ): GradeRef? {
        if (studentName.isBlank() && studentId == null) return null
        val list = classes(context)
        val cIdx = list.indexOfFirst { it.id == classId }
        if (cIdx < 0) return null
        val cur = list[cIdx].data
        val students = ArrayList<GStudent>(cur.students)
        val sid = studentId?.takeIf { id -> students.any { it.id == id } }
            ?: students.firstOrNull { key(it.name) == key(studentName) }?.id
            ?: run {
                val ns = GStudent(newId(), studentName.trim())
                students.add(ns)
                ns.id
            }
        val subjects = ArrayList<GSubject>(cur.subjects)
        var sIdx = subjects.indexOfFirst { it.id == subjectId }
        if (sIdx < 0) {
            val nm = newSubjectName.trim()
            if (nm.isEmpty()) return null
            sIdx = subjects.indexOfFirst { key(it.name) == key(nm) }
            if (sIdx < 0) { subjects.add(GSubject(newId(), nm, emptyList())); sIdx = subjects.lastIndex }
        }
        val subj = subjects[sIdx]
        var exams = subj.exams
        var eIdx = exams.indexOfFirst { it.id == examId }
        if (eIdx < 0) {
            val d = GradeFmt.normalizeDate(date) ?: GradeFmt.today()
            exams = exams + GExam(newId(), d, title.trim(), 20.0, emptyMap())
            eIdx = exams.lastIndex
        }
        val ex = exams[eIdx]
        val v = round2(score20.coerceIn(0.0, 20.0))
        val newExams = exams.mapIndexed { i, e -> if (i == eIdx) ex.copy(scores = ex.scores + (sid to v)) else e }
        subjects[sIdx] = subj.copy(exams = newExams)
        val student = students.first { it.id == sid }
        writeClasses(context, list.mapIndexed { i, c -> if (i == cIdx) c.copy(data = c.data.copy(students = students, subjects = subjects)) else c })
        return GradeRef(classId, subj.id, ex.id, sid, student.name, v, System.currentTimeMillis())
    }

    /** نمرهٔ ثبت‌شده را از دفتر برمی‌دارد (برای وقتی که نتیجه به جای دیگری منتقل می‌شود). آزمونِ خالی‌شده می‌ماند. */
    fun unregister(context: Context, ref: GradeRef) {
        val list = classes(context)
        val cIdx = list.indexOfFirst { it.id == ref.classId }
        if (cIdx < 0) return
        val d = list[cIdx].data
        val subjects = d.subjects.map { s ->
            if (s.id != ref.subjectId) s
            else s.copy(exams = s.exams.map { e -> if (e.id == ref.examId) e.copy(scores = e.scores - ref.studentId) else e })
        }
        writeClasses(context, list.mapIndexed { i, c -> if (i == cIdx) c.copy(data = c.data.copy(subjects = subjects)) else c })
    }

    /** نمرهٔ فعلیِ این ثبت در دفتر؛ null = دیگر در دفتر نیست (آزمون، درس یا دانش‌آموز حذف شده) */
    fun currentScore(context: Context, ref: GradeRef): Double? {
        val c = classes(context).firstOrNull { it.id == ref.classId } ?: return null
        val e = c.data.subjects.firstOrNull { it.id == ref.subjectId }?.exams?.firstOrNull { it.id == ref.examId } ?: return null
        return e.scores[ref.studentId]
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
