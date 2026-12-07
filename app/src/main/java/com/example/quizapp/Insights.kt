package com.example.quizapp

/**
 * هوشمندیِ دفتر نمرات برای معلم (v101): صبح‌نامه، دانش‌آموز در خطر و گزارش تفکیکی کلاس.
 * همه‌چیز از دادهٔ موجود حساب می‌شود (دفتر نمرات + نتیجه‌های ثبت‌شده)؛ هیچ ذخیرهٔ تازه‌ای ندارد و بدون رابط کاربری است.
 * نمره‌ها همه روی مبنای ۲۰ هستند (قاعدهٔ GradeStore).
 */
object Insights {

    /** نمرهٔ قبولی (از ۲۰) */
    const val PASS = 10.0

    /** فصلی که میانگین نتیجه‌های ثبت‌شده‌اش کمتر از این باشد «ضعف کلاس» حساب می‌شود */
    const val WEAK_CHAPTER_AVG = 12.0

    /** حداقل تعداد نتیجه برای اینکه دربارهٔ یک فصل حکم بدهیم */
    const val MIN_CHAPTER_RESULTS = 3

    /** افتِ پیاپی وقتی حساب می‌شود که مجموع افت حداقل این‌قدر باشد (نمرهٔ ۱۵ ← ۱۴٫۹ ← ۱۴٫۸ افت نیست) */
    const val DROP_MIN_POINTS = 2.0

    private const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

    // ======================================================================================
    // نام‌ها و وضعیت کلی
    // ======================================================================================

    /** «هشتم · شعبهٔ ب · مدرسهٔ …» */
    fun classLabel(c: GClass): String =
        c.title() + c.school.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

    enum class Level(val text: String) {
        EXCELLENT("عالی"), GOOD("خوب"), FAIR("متوسط"), WEAK("ضعیف"), CRITICAL("نیازمند توجه فوری")
    }

    fun levelOf(avg: Double): Level = when {
        avg >= 17.0 -> Level.EXCELLENT
        avg >= 14.0 -> Level.GOOD
        avg >= 12.0 -> Level.FAIR
        avg >= PASS -> Level.WEAK
        else -> Level.CRITICAL
    }

    /** جملهٔ خلاصه برای کسی که کلاس را نمی‌شناسد */
    fun verdict(avg: Double, passPercent: Int, count: Int): String {
        val lv = levelOf(avg)
        val head = "وضعیت کلاس «${lv.text}» است: میانگین ${fa(ResultLogic.scoreText(avg))} از ۲۰ و " +
            "${fa(passPercent.toString())}٪ از ${fa(count.toString())} دانش‌آموز قبول‌اند."
        val tail = when {
            passPercent < 60 -> " بخش بزرگی از کلاس زیر نمرهٔ قبولی است؛ مرور و تقویت عمومی لازم است."
            lv == Level.EXCELLENT -> " کلاس نیاز به اقدام ویژه ندارد."
            else -> ""
        }
        return head + tail
    }

    private fun fa(s: String) = GradeFmt.fa(s)
    private fun r2(v: Double) = GradeStore.round2(v)

    // ======================================================================================
    // گزارش تفکیکی کلاس
    // ======================================================================================

    enum class Band { TOP, MID, BOTTOM }

    /** یک دانش‌آموز در جدول رتبه‌ها. trend: تغییر نسبت به آزمونِ قبلی؛ null = دادهٔ کافی نیست */
    class Ranked(
        val studentId: String, val name: String, val score: Double,
        val rank: Int, val band: Band, val trend: Double?
    )

    /** یک ستون نمودار روند؛ value از ۲۰ */
    class Bar(val label: String, val value: Double, val count: Int)

    class Report(
        val classLabel: String,
        val year: String,
        val subjectName: String?,
        val examLabel: String?,
        val enrolled: Int,
        val scored: Int,
        val average: Double,
        val median: Double,
        val max: Double,
        val min: Double,
        val passPercent: Int,
        val histogram: List<Int>,
        val ranked: List<Ranked>,
        val barsTitle: String,
        val bars: List<Bar>,
        val level: Level,
        val verdict: String
    ) {
        val top: List<Ranked> get() = ranked.filter { it.band == Band.TOP }
        val mid: List<Ranked> get() = ranked.filter { it.band == Band.MID }
        val bottom: List<Ranked> get() = ranked.filter { it.band == Band.BOTTOM }

        /** «درس: ریاضی · همهٔ آزمون‌ها» */
        val scopeText: String
            get() = (subjectName?.let { "درس $it" } ?: "همهٔ درس‌ها") +
                " · " + (examLabel ?: if (subjectName != null) "همهٔ آزمون‌ها" else "میانگین کل")
    }

    /** نمره‌های یک دانش‌آموز در یک درس به ترتیب تاریخ؛ آزمون‌های هم‌تاریخ به ترتیب ثبت */
    fun series(subject: GSubject, studentId: String): List<Pair<GExam, Double>> =
        subject.exams.withIndex()
            .sortedWith(compareBy({ it.value.date }, { it.index }))
            .mapNotNull { (_, e) -> e.scores[studentId]?.let { e to it } }

    /** نمرهٔ هر دانش‌آموز در محدودهٔ انتخاب‌شده */
    fun scopeScores(cls: GClass, subjectId: String?, examId: String?): Map<String, Double> {
        val d = cls.data
        val out = LinkedHashMap<String, Double>()
        val subject = d.subjects.firstOrNull { it.id == subjectId }
        val exam = subject?.exams?.firstOrNull { it.id == examId }
        for (st in d.students) {
            val v: Double? = when {
                exam != null -> exam.scores[st.id]
                subject != null -> GradeStore.average(subject, st.id)
                else -> GradeStore.overall(d, st.id)
            }
            if (v != null) out[st.id] = v
        }
        return out
    }

    private fun trendOf(subject: GSubject?, exam: GExam?, studentId: String): Double? {
        if (subject == null) return null
        val s = series(subject, studentId)
        if (exam != null) {
            val i = s.indexOfFirst { it.first.id == exam.id }
            return if (i >= 1) r2(s[i].second - s[i - 1].second) else null
        }
        return if (s.size >= 2) r2(s[s.size - 1].second - s[s.size - 2].second) else null
    }

    /** null = در این محدوده هیچ نمره‌ای نیست */
    fun report(cls: GClass, subjectId: String?, examId: String?): Report? {
        val d = cls.data
        val subject = d.subjects.firstOrNull { it.id == subjectId }
        val exam = subject?.exams?.firstOrNull { it.id == examId }
        val scores = scopeScores(cls, subject?.id, exam?.id)
        if (scores.isEmpty()) return null
        val n = scores.size
        val nameOf = d.students.associate { it.id to it.name }

        // مرتب‌سازی: نمرهٔ بالاتر اول؛ نمرهٔ برابر به ترتیب الفبا
        val order = scores.entries.sortedWith(
            Comparator<Map.Entry<String, Double>> { a, b -> b.value.compareTo(a.value) }
                .thenComparator { a, b -> PersianSort.compare(nameOf[a.key].orEmpty(), nameOf[b.key].orEmpty()) }
        )
        val k = minOf(3, maxOf(1, n / 2))          // ۳ نفر اول و ۳ نفر آخر؛ در کلاس کوچک کمتر تا کسی هم سبز و هم قرمز نشود
        val bottomN = minOf(k, n - k)
        val ranked = order.mapIndexed { i, e ->
            val rank = 1 + order.count { it.value > e.value + 1e-9 }
            val band = when {
                i < k -> Band.TOP
                i >= n - bottomN -> Band.BOTTOM
                else -> Band.MID
            }
            Ranked(e.key, nameOf[e.key].orEmpty(), r2(e.value), rank, band, trendOf(subject, exam, e.key))
        }

        val sorted = scores.values.sorted()
        val avg = r2(sorted.average())
        val median = r2(if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0)
        val pass = Math.round(sorted.count { it >= PASS } * 100.0 / n).toInt()
        val hist = IntArray(5)
        for (v in sorted) hist[(v / 4.0).toInt().coerceIn(0, 4)]++

        val ids = d.students.map { it.id }.toHashSet()
        val barsTitle: String
        val bars: List<Bar>
        if (subject != null) {
            barsTitle = "روند میانگین آزمون‌ها"
            bars = subject.exams.withIndex().sortedWith(compareBy({ it.value.date }, { it.index })).mapNotNull { (_, e) ->
                val v = e.scores.filterKeys { it in ids }.values
                if (v.isEmpty()) null
                else Bar(GradeFmt.showDate(e.date).substringAfter('/') + if (e.title.isNotBlank()) "\n" + e.title else "", r2(v.average()), v.size)
            }
        } else {
            barsTitle = "میانگین هر درس"
            bars = d.subjects.mapNotNull { s ->
                val v = d.students.mapNotNull { GradeStore.average(s, it.id) }
                if (v.isEmpty()) null else Bar(s.name, r2(v.average()), v.size)
            }
        }

        val lv = levelOf(avg)
        return Report(
            classLabel = classLabel(cls), year = cls.year,
            subjectName = subject?.name,
            examLabel = exam?.let { GradeFmt.showDate(it.date) + if (it.title.isNotBlank()) " · " + it.title else "" },
            enrolled = d.students.size, scored = n,
            average = avg, median = median, max = sorted.last(), min = sorted.first(),
            passPercent = pass, histogram = hist.toList(), ranked = ranked,
            barsTitle = barsTitle, bars = bars, level = lv, verdict = verdict(avg, pass, n)
        )
    }

    // ======================================================================================
    // دانش‌آموز در خطر
    // ======================================================================================

    /**
     * دانش‌آموزی که در یک درس افت کرده. scores: آخرین نمره‌ها به ترتیب تاریخ (حداکثر ۴ تا).
     * streak: سه آزمونِ آخر پیاپی پایین آمده؛ failing: نمرهٔ آخر زیر ۱۰ و نسبت به قبلی افت کرده.
     */
    class Risk(
        val classId: String, val classLabel: String,
        val studentId: String, val name: String,
        val subjectId: String, val subjectName: String,
        val scores: List<Double>, val streak: Boolean, val failing: Boolean, val drop: Double,
        /** تعداد «منفی»های ثبت‌شدهٔ همین دانش‌آموز در همین درس (از دفتر نمرات) */
        val negatives: Int = 0
    ) {
        val latest: Double get() = scores.last()
        /** «۱۷ ← ۱۵ ← ۱۲»: از قدیم به جدید */
        val chain: String get() = scores.joinToString(" ← ") { fa(ResultLogic.scoreText(it)) }
        val severe: Boolean get() = streak && failing
        val headline: String
            get() = when {
                streak && failing -> "سه آزمون پیاپی افت کرده و نمرهٔ آخر زیر ۱۰ است"
                streak -> "در سه آزمون پیاپی نمره‌اش پایین آمده"
                else -> "نمرهٔ آخر زیر ۱۰ و نسبت به آزمون قبل افت کرده"
            } + (if (negatives > 0) " · ${fa(negatives.toString())} منفی در این درس" else "")
    }

    /** همهٔ دانش‌آموزان در خطرِ یک کلاس (subjectId خالی = همهٔ درس‌ها)؛ شدیدترین اول */
    fun atRisk(cls: GClass, subjectId: String? = null): List<Risk> {
        val out = ArrayList<Risk>()
        for (subj in cls.data.subjects) {
            if (subjectId != null && subj.id != subjectId) continue
            for (st in cls.data.students) {
                val s = series(subj, st.id).map { it.second }
                if (s.size < 2) continue
                val last = s.last()
                val prev = s[s.size - 2]
                var streak = false
                if (s.size >= 3) {
                    val a = s[s.size - 3]
                    streak = a > prev && prev > last && (a - last) >= DROP_MIN_POINTS
                }
                val failing = last < PASS && last <= prev - 1.0
                if (!streak && !failing) continue
                val window = s.takeLast(if (streak) 3 else 2)
                out.add(
                    Risk(cls.id, classLabel(cls), st.id, st.name, subj.id, subj.name,
                        s.takeLast(4), streak, failing, r2(window.first() - last),
                        GradeStore.markCounts(cls.data, st.id, subj.id).second)
                )
            }
        }
        return out.sortedWith(
            compareByDescending<Risk> { it.severe }.thenByDescending { it.streak }.thenByDescending { it.drop }
                .thenComparator { a, b -> PersianSort.compare(a.name, b.name) }
        )
    }

    // ======================================================================================
    // ضعف فصل‌ها (از نتیجه‌های ثبت‌شده در دفتر)
    // ======================================================================================

    class ChapterStat(val classId: String, val book: String, val chapter: String, val average: Double, val count: Int) {
        val label: String get() = listOf(book, chapter).filter { it.isNotBlank() }.joinToString(" · ")
    }

    /**
     * میانگین نمرهٔ دانش‌آموزان در هر فصل، از نتیجه‌هایی که معلم در دفتر ثبت کرده.
     * نمره همان نمرهٔ «فعلیِ» دفتر است (اگر معلم بعداً عوضش کرده باشد). ضعیف‌ترین فصل اول.
     */
    fun chapterStats(
        results: List<StoredResult>, classes: List<GClass>,
        classId: String? = null, subjectId: String? = null, examId: String? = null
    ): List<ChapterStat> {
        val byId = classes.associateBy { it.id }
        class Key(val c: String, val b: String, val ch: String) {
            override fun equals(other: Any?) = other is Key && other.c == c && other.b == b && other.ch == ch
            override fun hashCode() = (c + "|" + b + "|" + ch).hashCode()
        }
        val acc = LinkedHashMap<Key, MutableList<Double>>()
        for (s in results) {
            val ref = s.reg ?: continue
            if (classId != null && ref.classId != classId) continue
            if (subjectId != null && ref.subjectId != subjectId) continue
            if (examId != null && ref.examId != examId) continue
            val book = s.result.bookName.trim()
            val chapter = s.result.chapter.trim()
            if (book.isEmpty() && chapter.isEmpty()) continue
            val cls = byId[ref.classId] ?: continue
            val score = cls.data.subjects.firstOrNull { it.id == ref.subjectId }
                ?.exams?.firstOrNull { it.id == ref.examId }?.scores?.get(ref.studentId) ?: continue
            acc.getOrPut(Key(ref.classId, book, chapter)) { ArrayList() }.add(score)
        }
        return acc.map { (k, v) -> ChapterStat(k.c, k.b, k.ch, r2(v.average()), v.size) }.sortedBy { it.average }
    }

    fun isWeak(c: ChapterStat): Boolean = c.count >= MIN_CHAPTER_RESULTS && c.average < WEAK_CHAPTER_AVG

    // ======================================================================================
    // صبح‌نامه
    // ======================================================================================

    class WeakChapter(val className: String, val stat: ChapterStat)

    class Brief(
        val pending: Int,
        val newThisWeek: Int,
        val weakChapters: List<WeakChapter>,
        val riskStudents: Int,
        val severeStudents: Int,
        val topRisks: List<Risk>
    ) {
        val isEmpty: Boolean get() = pending == 0 && newThisWeek == 0 && weakChapters.isEmpty() && riskStudents == 0
    }

    fun brief(classes: List<GClass>, results: List<StoredResult>, now: Long): Brief {
        val pending = results.count { it.reg == null }
        val week = results.count { now - it.receivedAt in 0..WEEK_MS }
        val names = classes.associate { it.id to classLabel(it) }
        val weak = chapterStats(results, classes).filter { isWeak(it) }
            .map { WeakChapter(names[it.classId].orEmpty(), it) }
        val risks = classes.flatMap { atRisk(it) }
        val distinct = risks.map { it.classId + "|" + it.studentId }.distinct().size
        val severe = risks.filter { it.severe }.map { it.classId + "|" + it.studentId }.distinct().size
        return Brief(pending, week, weak, distinct, severe, risks.take(3))
    }

    // ======================================================================================
    // آزمون تقویتی فردی
    // ======================================================================================

    class WrongPick(val bookName: String, val chapter: String, val question: Question)

    /**
     * سوال‌هایی که این دانش‌آموز در نتیجه‌های ثبت‌شدهٔ اخیرش غلط یا بی‌پاسخ زده (تشریحی: کمتر از نصف نمره).
     * examOf: آزمونِ هر نتیجه و نام کتابش؛ null = آزمون روی این گوشی نیست. تازه‌ترین نتیجه اول، سوال تکراری یک‌بار.
     */
    fun wrongQuestionsFor(
        studentId: String, results: List<StoredResult>,
        examOf: (StoredResult) -> Pair<String, Exam>?, limit: Int = 10, lastResults: Int = 6
    ): List<WrongPick> {
        val mine = results.filter { it.reg?.studentId == studentId }.sortedByDescending { it.receivedAt }.take(lastResults)
        val seen = HashSet<String>()
        val out = ArrayList<WrongPick>()
        for (s in mine) {
            val (book, exam) = examOf(s) ?: continue
            val resolved = ResultLogic.resolve(s.result, exam) ?: continue
            for (i in s.result.order.indices) {
                val q = resolved[i] ?: continue
                val wrong = if (q.isTest) s.result.chosen[i] != q.correct
                else (s.qScores[i]?.let { it < q.weight * 0.5 } ?: false)
                if (wrong && seen.add(q.contentHash())) {
                    out.add(WrongPick(book, exam.chapter, q))
                    if (out.size >= limit) return out
                }
            }
        }
        return out
    }

    /** آزمون تقویتیِ یک نفره از سوال‌های غلطش؛ جفتِ (نام کتاب، آزمون). شناسهٔ سوال‌ها هنگام ذخیره ساخته می‌شود */
    fun individualRemedial(studentName: String, picks: List<WrongPick>, now: Long): Pair<String, Exam>? {
        if (picks.isEmpty()) return null
        val book = picks.first().bookName.ifBlank { "آزمون‌های تقویتی" }
        val chapter = picks.map { it.chapter }.distinct().singleOrNull().orEmpty()
        val qs = picks.map { it.question.copy(id = "", addedAt = now) }
        return book to Exam(title = "تقویتی فردی: " + studentName.trim(), questions = qs, chapter = chapter)
    }
}
