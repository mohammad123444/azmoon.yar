package com.example.quizapp

import org.junit.Test

// لینک‌های میان گزارش کلاس ↔ کارنامه و تحلیل آزمون ↔ بررسی نتیجه: «بازگشت» باید به همان صفحه‌ای برگردد که از آن آمده‌ایم
class NavLinksTest {
    private val env = NavEnv(hasChapters = { false }, onlyChapter = { null }, onlineParent = { Screen.Home })
    private fun parent(s: Screen) = NavRules.parentOf(s, env)

    @Test
    fun backGoesToWhereWeCameFrom() {
        Chk.reset()
        // کارنامه از گزارش کلاس → برگشت به همان گزارش (همان کلاس)؛ از هاب → هاب
        check("rcards from report", parent(Screen.ReportCards("c1", fromReport = true)) == Screen.ClassReport("c1"))
        check("rcards from hub", parent(Screen.ReportCards("")) == Screen.TeacherHub)
        // بررسی نتیجه از تحلیل → برگشت به همان تحلیل؛ از فهرست → فهرست
        check("review from analysis", parent(Screen.ResultReview("r1", fromAnalysis = "g1")) == Screen.ItemAnalysis("g1"))
        check("review from list", parent(Screen.ResultReview("r1")) == Screen.ResultsList)
        // تحلیل از بررسی نتیجه → برگشت به همان نتیجه؛ از لیست تحلیل‌ها → لیست
        check("analysis from review", parent(Screen.ItemAnalysis("g1", fromResult = "r1")) == Screen.ResultReview("r1"))
        check("analysis from list", parent(Screen.ItemAnalysis("g1")) == Screen.AnalysisList)
        // از گزارش کلاس: نتیجه و صفحهٔ درس هم به همان گزارش برمی‌گردند
        check("review from class report", parent(Screen.ResultReview("r1", fromClassReport = "c1")) == Screen.ClassReport("c1"))
        check("grades from class report", parent(Screen.Grades("s1", fromReport = "c1")) == Screen.ClassReport("c1"))
        check("grades from gradebook", parent(Screen.Grades("s1")) == Screen.Gradebook)
        // اولویت: اگر از تحلیل آمده باشیم، به تحلیل
        check("analysis wins", parent(Screen.ResultReview("r1", fromAnalysis = "g1", fromClassReport = "c1")) == Screen.ItemAnalysis("g1"))
        Chk.assertNone()
    }
}
