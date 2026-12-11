package com.example.quizapp

import org.json.JSONArray
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// فیلد «معلم» در تحلیل‌ها: رفت‌وبرگشت JSON، سازگاری با داده‌های قدیمی، ادغام، نام‌های پیشنهادی
// کامپایل با: TeacherAnalysisStore.kt TeacherAnalysisExchange.kt TeacherSpec.kt SpecCompare.kt + Checks.kt + stubs

private val RAWT = "مشخصات آزمون معلم\nتستی: 10"
private fun ta(id: String, year: String, teacher: String, raw: String = RAWT) =
    TeacherAnalysis(id, "b", "فارسی هفتم", year, "", raw, "", 1000L, teacher)

@RunWith(RobolectricTestRunner::class)
class TeacherFieldTest {
    @Test
    fun allChecks() {
        Chk.reset()

        // رفت‌وبرگشت
        val arr = TeacherAnalysisExchange.toJsonArray(listOf(ta("a1", "1403", "خانم الف")))
        check("teacher round trip", TeacherAnalysisExchange.fromJsonArray(arr, sanitize = false).single().teacher == "خانم الف")
        check("teacher round trip sanitized", TeacherAnalysisExchange.fromJsonArray(arr, sanitize = true).single().teacher == "خانم الف")

        // داده‌ی قدیمی بدون کلید teacher
        val old = JSONArray("""[{"id":"a1","bookId":"b","bookTitle":"فارسی هفتم","year":"1402","note":"ن","raw":"x","parts":"","createdAt":5}]""")
        check("old json has blank teacher", TeacherAnalysisExchange.fromJsonArray(old, sanitize = false).single().let { it.teacher == "" && it.note == "ن" })

        // سقف طول
        val long = TeacherAnalysisExchange.toJsonArray(listOf(ta("a1", "1403", "م".repeat(500))))
        check("teacher capped", TeacherAnalysisExchange.fromJsonArray(long, sanitize = true).single().teacher.length == TeacherAnalysisExchange.MAX_FIELD)

        // ادغام: جای خالی پر می‌شود، مقدار موجود عوض نمی‌شود
        val fill = TeacherAnalysisExchange.merge(listOf(ta("a1", "1403", "")), listOf(ta("a1", "1403", "آقای ب")))
        check("merge fills blank teacher", fill.filled == 1 && fill.list.single().teacher == "آقای ب")
        val keep = TeacherAnalysisExchange.merge(listOf(ta("a1", "1403", "خانم الف")), listOf(ta("a1", "1403", "آقای ب")))
        check("merge keeps existing teacher", keep.list.single().teacher == "خانم الف")

        // نام‌های پیشنهادی: بدون تکرار، پرتکرارتر اول، خالی‌ها حذف
        val known = TeacherAnalysisStore.knownTeachers(
            listOf(ta("1", "1401", "الف"), ta("2", "1402", "ب"), ta("3", "1403", "ب"), ta("4", "1404", " "), ta("5", "1405", ""))
        )
        check("known teachers ordered", known == listOf("ب", "الف"))

        Chk.assertNone()
    }
}
