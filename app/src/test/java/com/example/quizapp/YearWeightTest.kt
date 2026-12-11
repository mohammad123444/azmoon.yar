package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// وزن سال‌ها در ترکیب چند تحلیل: میانگین ساده، تازه‌ترها بیشتر، فقط آخرین سال
// کامپایل با: TeacherAnalysisStore.kt TeacherAnalysisExchange.kt TeacherSpec.kt SpecCompare.kt + Checks.kt + stubs

private fun ya(id: String, year: String, tests: Int, created: Long = 1000L) =
    TeacherAnalysis(id, "b", "فارسی هفتم", year, "", "مشخصات آزمون معلم\nتستی: $tests", "", created)

@RunWith(RobolectricTestRunner::class)
class YearWeightTest {
    @Test
    fun allChecks() {
        Chk.reset()
        val t = SpecType.TEST

        check("year digits fa", TeacherAnalysisStore.yearOf(ya("a", "۱۴۰۳", 1)) == 1403)
        check("year range takes max", TeacherAnalysisStore.yearOf(ya("a", "1402-1403", 1)) == 1403)
        check("year blank null", TeacherAnalysisStore.yearOf(ya("a", "", 1)) == null)
        check("year text null", TeacherAnalysisStore.yearOf(ya("a", "قدیم", 1)) == null)

        val a3 = ya("a3", "1403", 20)
        val a2 = ya("a2", "1402", 10)
        val a1 = ya("a1", "1401", 10)
        val three = listOf(a1, a3, a2)  // ترتیبِ ورودی مهم نیست

        check("average = 13", TeacherAnalysisStore.mergedBy(three, YearMode.AVERAGE)!!.counts[t] == 13)
        check("recent weights newer more", TeacherAnalysisStore.mergedBy(three, YearMode.RECENT)!!.counts[t] == 15)
        check("last year only", TeacherAnalysisStore.mergedBy(three, YearMode.LAST)!!.counts[t] == 20)

        val two = listOf(a3, a2)
        check("recent two years = 16", TeacherAnalysisStore.mergedBy(two, YearMode.RECENT)!!.counts[t] == 16)
        check("average two years = 15", TeacherAnalysisStore.mergedBy(two, YearMode.AVERAGE)!!.counts[t] == 15)

        // بدون سال کم‌وزن است
        val noYear = listOf(ya("n", "", 10), a3)
        check("no-year low weight = 17", TeacherAnalysisStore.mergedBy(noYear, YearMode.RECENT)!!.counts[t] == 17)
        check("last picks dated year", TeacherAnalysisStore.mergedBy(noYear, YearMode.LAST)!!.counts[t] == 20)

        // هیچ سالی نیست: LAST فقط جدیدترین ثبت‌شده را برمی‌دارد
        val none = listOf(ya("x", "", 8, 1000L), ya("y", "", 30, 2000L))
        check("last with no years = newest created", TeacherAnalysisStore.mergedBy(none, YearMode.LAST)!!.counts[t] == 30)

        // دو تحلیل هم‌سال هم‌وزن‌اند و LAST هر دو را می‌گیرد
        val same = listOf(ya("p", "1403", 10), ya("q", "1403", 20), a2)
        check("same year both kept in LAST", TeacherAnalysisStore.mergedBy(same, YearMode.LAST)!!.counts[t] == 15)

        // وزن برابر همان میانگین قدیمی است
        val specs = three.mapNotNull { TeacherAnalysisStore.specOf(it) }
        check("equal weights = old average", TeacherSpec.merge(specs)!!.counts[t] == TeacherSpec.merge(specs, listOf(1.0, 1.0, 1.0))!!.counts[t])
        check("bad weights ignored", TeacherSpec.merge(specs, listOf(1.0))!!.counts[t] == 13)

        check("empty = null", TeacherAnalysisStore.mergedBy(emptyList(), YearMode.RECENT) == null)
        check("mode of unknown = RECENT", YearMode.of("x") == YearMode.RECENT && YearMode.of("LAST") == YearMode.LAST && YearMode.of(null) == YearMode.RECENT)

        Chk.assertNone()
    }
}
