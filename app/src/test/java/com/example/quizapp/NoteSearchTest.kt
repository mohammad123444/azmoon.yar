package com.example.quizapp

import org.junit.Test

// جستجو در مرور درس‌ها و «اشتباهات من»
class NoteSearchTest {
    private val entries = listOf(
        NoteEntry("ریاضی", "فصل ۱", NoteKind.REVIEW, "مجموعه‌ها", "اجتماع و اشتراک\nقانون دمورگان مهم است"),
        NoteEntry("ریاضی", "فصل ۲", NoteKind.WRONG, "مشتق x^2 چیست؟", "2x\nقاعدهٔ توان"),
        NoteEntry("فیزیک", "", NoteKind.REVIEW, "سرعت", "سرعت متوسط = جابه‌جایی تقسیم بر زمان"),
    )

    @Test
    fun searchesTitleTextAndPlace() {
        Chk.reset()
        // کلمه در متن (نه عنوان) + املای عربی/فارسی یکسان دیده شود
        val a = NoteSearch.search(entries, "دمورگان")
        check("finds in text", a.size == 1 && a[0].kind == NoteKind.REVIEW && a[0].chapter == "فصل ۱")
        check("snippet is the matching line", a[0].snippet.contains("دمورگان"))
        // همهٔ کلمه‌ها باید باشند
        check("all words needed", NoteSearch.search(entries, "مشتق سرعت").isEmpty())
        // نام کتاب و فصل
        check("book name", NoteSearch.search(entries, "ریاضی").size == 2)
        check("wrong kind", NoteSearch.search(entries, "مشتق").first().kind == NoteKind.WRONG)
        // عنوان امتیاز بیشتری از متن دارد
        val b = NoteSearch.search(entries, "سرعت")
        check("title first", b.isNotEmpty() && b[0].bookName == "فیزیک" && b[0].chapter == "")
        // جستجوی خالی
        check("blank query", NoteSearch.search(entries, "  ").isEmpty())
        Chk.assertNone()
    }
}
