package com.example.quizapp

import java.util.IdentityHashMap

/**
 * تحلیل سوال‌های یک آزمون برای معلم (v96).
 * ورودی: نتیجه‌های دانش‌آموزان یک آزمون + خودِ آزمون. خروجی: آمار کلاس، توزیع نمره و آمار هر سوال
 * (درصد پاسخ درست، گزینه‌های انتخاب‌شده، ضریب تمایز و هشدار احتمال اشتباه بودن کلید).
 */
object ItemAnalysis {

    enum class Level { EASY, MEDIUM, HARD }

    class Row(
        /** شمارهٔ سوال در آزمون (از ۱) */
        val number: Int,
        val text: String,
        val isTest: Boolean,
        /** تعداد دانش‌آموزی که این سوال را داشته و نمره‌اش حساب شده */
        val counted: Int,
        /** درصد پاسخ درست (در سوال تشریحی: میانگین نمرهٔ گرفته از نمرهٔ سوال) */
        val percent: Int,
        val level: Level,
        /** تعداد انتخابِ هر گزینه (فقط سوال تستی) */
        val optionCounts: List<Int>,
        val blank: Int,
        val correctIndex: Int,
        /** پرانتخاب‌ترین گزینهٔ غلط؛ -۱ اگر کسی غلط نزده */
        val topWrong: Int,
        /** ضریب تمایز (۱- تا ۱)؛ null = دانش‌آموز کافی نیست */
        val discrimination: Double?,
        /** گزینهٔ غلط از گزینهٔ درست پرانتخاب‌تر است: کلید را وارسی کنید */
        val suspectKey: Boolean
    )

    class Report(
        val studentCount: Int,
        /** نتیجه‌هایی که به آزمون وصل نشدند (آزمون بعد از ارسال تغییر کرده یا حذف شده) */
        val skipped: Int,
        val average20: Double,
        val median20: Double,
        val max20: Double,
        val min20: Double,
        /** درصد قبولی (نمره ≥ ۱۰ از ۲۰) */
        val passPercent: Int,
        /** تعداد دانش‌آموز در بازه‌های ۰–۴، ۴–۸، ۸–۱۲، ۱۲–۱۶، ۱۶–۲۰ */
        val histogram: List<Int>,
        val rows: List<Row>
    )

    private class Acc(val q: Question) {
        val student = ArrayList<Int>()      // اندیس دانش‌آموز در فهرست نمره‌ها
        val fraction = ArrayList<Double>()  // سهم نمره‌ی این سوال برای آن دانش‌آموز (۰..۱)
        val optionCounts = IntArray(q.options.size)
        var blank = 0
    }

    fun level(percent: Int): Level = when {
        percent >= 80 -> Level.EASY
        percent >= 40 -> Level.MEDIUM
        else -> Level.HARD
    }

    fun levelText(l: Level): String = when (l) {
        Level.EASY -> "آسان"
        Level.MEDIUM -> "متوسط"
        Level.HARD -> "سخت"
    }

    /** null = آزمون یا نتیجه‌ای برای تحلیل نیست */
    fun analyze(results: List<StoredResult>, exam: Exam?): Report? {
        if (exam == null || exam.questions.isEmpty() || results.isEmpty()) return null
        val index = IdentityHashMap<Question, Int>()
        exam.questions.forEachIndexed { i, q -> index[q] = i }
        val accs = HashMap<Int, Acc>()
        val scores = ArrayList<Double>()
        var skipped = 0

        for (s in results) {
            val r = s.result
            val resolved = ResultLogic.resolve(r, exam)
            if (resolved == null) { skipped++; continue }
            val ev = ResultLogic.evaluate(r, exam, s.qScores)
            val who = scores.size
            scores.add(s.scoreOverride ?: ev.score20)
            for (i in r.order.indices) {
                val q = resolved[i] ?: continue
                val qi = index[q] ?: continue
                val acc = accs.getOrPut(qi) { Acc(q) }
                if (q.isTest) {
                    val c = r.chosen[i]
                    if (c in q.options.indices) acc.optionCounts[c]++ else acc.blank++
                    acc.student.add(who)
                    acc.fraction.add(if (c == q.correct) 1.0 else 0.0)
                } else {
                    // سوال تشریحی: فقط وقتی معلم نمره داده یا جواب خالی است حساب می‌شود
                    val given = s.qScores[i]
                    if (given != null) {
                        acc.student.add(who)
                        acc.fraction.add((given.coerceIn(0.0, q.weight)) / q.weight)
                    } else if (r.textAt(i).isBlank()) {
                        acc.blank++
                        acc.student.add(who)
                        acc.fraction.add(0.0)
                    }
                }
            }
        }
        if (scores.isEmpty()) return null

        // گروه بالا و پایین (۲۷٪) برای ضریب تمایز
        val n = scores.size
        val order = scores.indices.sortedByDescending { scores[it] }
        val k = Math.ceil(n * 0.27).toInt().coerceAtLeast(1)
        val upper = order.take(k).toHashSet()
        val lower = order.takeLast(k).toHashSet()

        val rows = exam.questions.indices.mapNotNull { qi ->
            val a = accs[qi] ?: return@mapNotNull null
            if (a.fraction.isEmpty()) return@mapNotNull null
            val pct = Math.round(a.fraction.average() * 100.0).toInt()
            val correctIdx = if (a.q.isTest) a.q.correct else -1
            var topWrong = -1
            var topWrongCount = 0
            a.optionCounts.forEachIndexed { oi, cnt ->
                if (oi != correctIdx && cnt > topWrongCount) { topWrong = oi; topWrongCount = cnt }
            }
            val correctCount = if (correctIdx >= 0) a.optionCounts[correctIdx] else 0
            var disc: Double? = null
            if (n >= 6 && k >= 2) {
                var up = 0.0; var upN = 0; var lo = 0.0; var loN = 0
                for (j in a.student.indices) {
                    val who = a.student[j]
                    if (who in upper) { up += a.fraction[j]; upN++ }
                    if (who in lower) { lo += a.fraction[j]; loN++ }
                }
                if (upN > 0 && loN > 0) disc = Math.round((up / upN - lo / loN) * 100.0) / 100.0
            }
            Row(
                number = qi + 1,
                text = a.q.q.trim(),
                isTest = a.q.isTest,
                counted = a.fraction.size,
                percent = pct,
                level = level(pct),
                optionCounts = a.optionCounts.toList(),
                blank = a.blank,
                correctIndex = correctIdx,
                topWrong = topWrong,
                discrimination = disc,
                suspectKey = a.q.isTest && a.fraction.size >= 4 && topWrongCount > correctCount
            )
        }

        val sorted = scores.sorted()
        val median = if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
        val hist = IntArray(5)
        for (v in scores) hist[(v / 4.0).toInt().coerceIn(0, 4)]++
        return Report(
            studentCount = n,
            skipped = skipped,
            average20 = Math.round(scores.average() * 100.0) / 100.0,
            median20 = Math.round(median * 100.0) / 100.0,
            max20 = sorted.last(),
            min20 = sorted.first(),
            passPercent = Math.round(scores.count { it >= 10.0 } * 100.0 / n).toInt(),
            histogram = hist.toList(),
            rows = rows
        )
    }

    /** برچسب ضریب تمایز: سوالی که قوی‌ها درست و ضعیف‌ها غلط جواب بدهند خوب است */
    fun discriminationText(d: Double): String = when {
        d >= 0.4 -> "تمایز عالی"
        d >= 0.2 -> "تمایز خوب"
        d >= 0.0 -> "تمایز ضعیف"
        else -> "تمایز منفی؛ سوال را بازبینی کنید"
    }

    /** سوالی که کمتر از این درصد کلاس درست زده باشد، «ضعف کلاس» حساب می‌شود */
    const val REMEDIAL_PERCENT = 50

    /** سوال‌ها از سخت به آسان (پایهٔ آزمون تقویتی) */
    fun hardestFirst(rep: Report): List<Row> = rep.rows.sortedWith(compareBy<Row>({ it.percent }, { it.number }))

    /** تعداد پیشنهادیِ سوال تقویتی: همهٔ ضعف‌ها، حداقل ۳ سوال (یا همهٔ سوال‌ها اگر کمتر است) */
    fun defaultRemedialCount(rep: Report): Int {
        val n = rep.rows.size
        if (n == 0) return 0
        val below = rep.rows.count { it.percent < REMEDIAL_PERCENT }
        return below.coerceAtLeast(minOf(3, n)).coerceAtMost(n)
    }

    /** آزمون تقویتی از سوال‌های انتخاب‌شده؛ به ترتیب شمارهٔ سوال در آزمون اصلی. شناسهٔ سوال‌ها هنگام ذخیره تازه ساخته می‌شود */
    fun remedialExam(exam: Exam, rows: List<Row>): Exam {
        val now = System.currentTimeMillis()
        val qs = rows.sortedBy { it.number }
            .mapNotNull { exam.questions.getOrNull(it.number - 1) }
            .map { it.copy(id = "", addedAt = now) }
        return Exam(title = "تقویتی: " + exam.title, questions = qs, chapter = exam.chapter)
    }

    /** متن خلاصه برای کپی و فرستادن (مثلاً در گروه معلم‌ها) */
    fun summaryText(title: String, rep: Report): String {
        val sb = StringBuilder()
        sb.append("تحلیل آزمون «").append(title).append("»\n")
        sb.append("دانش‌آموز: ").append(GradeFmt.fa(rep.studentCount.toString()))
            .append(" · میانگین: ").append(GradeFmt.fa(ResultLogic.scoreText(rep.average20)))
            .append(" از ۲۰ · قبولی: ").append(GradeFmt.fa(rep.passPercent.toString())).append("٪\n")
        val hard = rep.rows.sortedBy { it.percent }.take(3)
        if (hard.isNotEmpty()) {
            sb.append("سخت‌ترین سوال‌ها: ")
            sb.append(hard.joinToString("، ") { "سوال ${GradeFmt.fa(it.number.toString())} (${GradeFmt.fa(it.percent.toString())}٪)" })
        }
        return sb.toString()
    }
}
