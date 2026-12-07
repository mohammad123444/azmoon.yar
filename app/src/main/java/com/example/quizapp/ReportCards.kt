package com.example.quizapp

/**
 * کارنامهٔ پیشرفت تحصیلی (v102): داده و متنِ کارنامهٔ یک دانش‌آموز از روی دفتر نمرات.
 * بدون رابط کاربری؛ PDF آن در ReportCardPrint.kt ساخته می‌شود. نمره‌ها همه روی مبنای ۲۰ هستند.
 */
object ReportCards {

    /** درسی از کارنامه. classAvg: میانگین همان درس در کل کلاس؛ trend: تغییر آخرین آزمون نسبت به قبلی */
    class SubjectLine(val name: String, val avg: Double, val classAvg: Double?, val exams: Int, val trend: Double?)

    /** یک نقطهٔ نمودار پیشرفت: تاریخ آزمون، نمرهٔ دانش‌آموز و میانگین کلاس در همان آزمون */
    class Point(val label: String, val score: Double, val classAvg: Double?)

    enum class TrendKind(val text: String) { UP("رو به رشد"), STEADY("پایدار"), DOWN("رو به کاهش"), UNKNOWN("") }

    class Card(
        val studentName: String,
        val classLabel: String,
        val year: String,
        val overall: Double,
        val classOverall: Double?,
        /** رتبه در کلاس؛ null اگر معلم نخواسته نمایش داده شود */
        val rank: Int?,
        val classSize: Int,
        val level: Insights.Level,
        val lines: List<SubjectLine>,
        val points: List<Point>,
        val trend: TrendKind,
        val strengths: List<String>,
        val weaknesses: List<String>,
        val message: String,
        /** مثبت و منفی‌های ثبت‌شدهٔ این دانش‌آموز (همهٔ درس‌ها) */
        val pos: Int = 0,
        val neg: Int = 0
    )

    private fun fa(s: String) = GradeFmt.fa(s)
    private fun sc(v: Double) = fa(ResultLogic.scoreText(v))
    private fun r2(v: Double) = GradeStore.round2(v)

    fun levelWord(avg: Double): String = when {
        avg >= 17.0 -> "عالی"
        avg >= 14.0 -> "خوب"
        avg >= 12.0 -> "قابل قبول"
        avg >= Insights.PASS -> "نیازمند تلاش بیشتر"
        else -> "نیازمند توجه ویژه"
    }

    /** روند کلی: میانگین ۳ آزمونِ آخر در برابر ۳ آزمونِ پیش از آن (حداقل ۴ آزمون لازم است) */
    fun trendOf(scores: List<Double>): TrendKind {
        if (scores.size < 4) return TrendKind.UNKNOWN
        val recent = scores.takeLast(3).average()
        val before = scores.dropLast(3).takeLast(3).average()
        val d = recent - before
        return when {
            d >= 1.0 -> TrendKind.UP
            d <= -1.0 -> TrendKind.DOWN
            else -> TrendKind.STEADY
        }
    }

    private fun joinFa(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString("، ") + " و " + items.last()
    }

    /** پیام مؤدبانه و خودکار برای والدین؛ معلم می‌تواند یادداشت خودش را به آخرش اضافه کند */
    fun parentMessage(
        name: String, overall: Double, trend: TrendKind,
        strengths: List<String>, weaknesses: List<String>, teacherNote: String
    ): String {
        val sb = StringBuilder()
        sb.append("والدین گرامی، ").append(name).append(" در این دوره با میانگین ")
            .append(sc(overall)).append(" از ۲۰ در وضعیت «").append(levelWord(overall)).append("» قرار دارد.")
        if (strengths.isNotEmpty()) sb.append(" نقطهٔ قوت او: ").append(joinFa(strengths)).append(".")
        when (trend) {
            TrendKind.UP -> sb.append(" روند نمره‌های اخیرش رو به رشد است و جا دارد او را تشویق کنید.")
            TrendKind.DOWN -> sb.append(" نمره‌های اخیرش نسبت به قبل کمی کاهش یافته؛ با گفتگوی دوستانه علت را پیدا کنیم.")
            TrendKind.STEADY -> sb.append(" روند نمره‌هایش پایدار بوده است.")
            TrendKind.UNKNOWN -> {}
        }
        if (weaknesses.isNotEmpty()) {
            sb.append(" برای پیشرفت بیشتر، مرور و تمرین در ").append(joinFa(weaknesses)).append(" پیشنهاد می‌شود.")
        } else if (overall >= 17.0) {
            sb.append(" ادامهٔ همین مسیر را از او می‌خواهیم.")
        }
        sb.append(" همکاری شما در پیگیری درس‌ها، بهترین کمک به اوست.")
        if (teacherNote.isNotBlank()) sb.append("\n").append(teacherNote.trim())
        return sb.toString()
    }

    /**
     * کارنامهٔ یک دانش‌آموز؛ null اگر هیچ نمره‌ای ندارد.
     * results: نتیجه‌های ثبت‌شده برای پیدا کردن فصل‌های قوت و ضعفِ خودِ او (اختیاری).
     */
    fun card(
        cls: GClass, studentId: String, results: List<StoredResult>, showRank: Boolean, teacherNote: String
    ): Card? {
        val d = cls.data
        val st = d.students.firstOrNull { it.id == studentId } ?: return null
        val overall = GradeStore.overall(d, studentId) ?: return null

        val lines = ArrayList<SubjectLine>()
        for (s in d.subjects) {
            val avg = GradeStore.average(s, studentId) ?: continue
            val others = d.students.mapNotNull { GradeStore.average(s, it.id) }
            val ser = Insights.series(s, studentId).map { it.second }
            lines.add(
                SubjectLine(
                    s.name, avg, if (others.isEmpty()) null else r2(others.average()), ser.size,
                    if (ser.size >= 2) r2(ser[ser.size - 1] - ser[ser.size - 2]) else null
                )
            )
        }

        // نمودار: همهٔ آزمون‌های او در همهٔ درس‌ها، به ترتیب تاریخ
        val all = d.subjects.flatMap { s -> s.exams.filter { it.scores.containsKey(studentId) } }
            .withIndex().sortedWith(compareBy({ it.value.date }, { it.index })).map { it.value }
        val ids = d.students.map { it.id }.toHashSet()
        val points = all.takeLast(12).map { e ->
            val cv = e.scores.filterKeys { it in ids }.values
            Point(GradeFmt.showDate(e.date).substringAfter('/'), e.scores[studentId]!!, if (cv.isEmpty()) null else r2(cv.average()))
        }
        val trend = trendOf(all.map { it.scores[studentId]!! })

        // رتبه در کلاس بر اساس میانگین کل
        val everyone = d.students.mapNotNull { GradeStore.overall(d, it.id) }
        val rank = 1 + everyone.count { it > overall + 1e-9 }
        val classOverall = if (everyone.isEmpty()) null else r2(everyone.average())

        // قوت و ضعف: درس‌ها
        val strongSubjects = lines.sortedByDescending { it.avg }.filter { it.avg >= 14.0 }.take(2)
        val weakSubjects = lines.sortedBy { it.avg }.filter { it.avg < 14.0 && it !in strongSubjects }.take(2)
        val strengths = ArrayList<String>(strongSubjects.map { it.name })
        val weaknesses = ArrayList<String>(weakSubjects.map { it.name })

        // قوت و ضعف: فصل‌ها (از نتیجه‌های ثبت‌شده)
        val chapterScores = LinkedHashMap<String, MutableList<Double>>()
        for (r in results) {
            val ref = r.reg ?: continue
            if (ref.classId != cls.id || ref.studentId != studentId) continue
            val ch = r.result.chapter.trim()
            if (ch.isEmpty()) continue
            val label = listOf(r.result.bookName.trim(), ch).filter { it.isNotEmpty() }.joinToString(" · ")
            val score = d.subjects.firstOrNull { it.id == ref.subjectId }
                ?.exams?.firstOrNull { it.id == ref.examId }?.scores?.get(studentId) ?: continue
            chapterScores.getOrPut(label) { ArrayList() }.add(score)
        }
        val chapterAvg = chapterScores.map { (k, v) -> k to v.average() }
        chapterAvg.filter { it.second >= 17.0 }.sortedByDescending { it.second }.take(1).forEach { strengths.add(it.first) }
        chapterAvg.filter { it.second < Insights.WEAK_CHAPTER_AVG }.sortedBy { it.second }.take(2).forEach { weaknesses.add(it.first) }

        val markPair = GradeStore.markCounts(d, studentId)
        return Card(
            studentName = st.name,
            classLabel = Insights.classLabel(cls), year = cls.year,
            overall = overall, classOverall = classOverall,
            rank = if (showRank) rank else null, classSize = everyone.size,
            level = Insights.levelOf(overall),
            lines = lines, points = points, trend = trend,
            strengths = strengths, weaknesses = weaknesses,
            message = parentMessage(st.name, overall, trend, strengths, weaknesses, teacherNote),
            pos = markPair.first, neg = markPair.second
        )
    }
}
