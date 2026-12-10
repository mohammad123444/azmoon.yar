package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// حذف فصل: مرور درس‌ها و «اشتباهات من»ِ همان فصل هم پاک می‌شوند و فصل‌های دیگر دست‌نخورده می‌مانند
@RunWith(RobolectricTestRunner::class)
class ChapterDeleteTest {
    private val q1 = Question(q = "سوال یک؟", a = "پاسخ")

    @Test
    fun deletingChapterClearsItsReviewsAndWrong() {
        Chk.reset()
        val c = newCtx("chapter-delete")
        val books = listOf(
            Book("کتاب۱", listOf(Exam("آزمون۱", listOf(q1), chapter = "فصل ۱"), Exam("آزمون۲", listOf(q1), chapter = "فصل ۲")), id = "A1")
        )
        ExamStore.save(c, books)
        NotesStore.saveReviews(c, "کتاب۱", "فصل ۱", listOf(Review("مرور", "نکتهٔ یک")))
        NotesStore.saveReviews(c, "کتاب۱", "فصل ۲", listOf(Review("مرور دو", "نکتهٔ دو")))
        WrongStore.record(c, "کتاب۱", "فصل ۱", listOf(q1), mapOf(0 to false))
        check("wrong recorded", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").size == 1)

        val after = ExamStore.deleteChapter(c, books, "کتاب۱", "فصل ۱")
        check("exams of chapter gone", after[0].exams.none { it.chapter == "فصل ۱" })
        check("other chapter exam kept", after[0].exams.any { it.chapter == "فصل ۲" })
        check("reviews cleared", NotesStore.reviews(c, "کتاب۱", "فصل ۱").isEmpty())
        check("wrong cleared", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").isEmpty())
        check("other chapter reviews kept", NotesStore.reviews(c, "کتاب۱", "فصل ۲").size == 1)

        // فصلِ تازه‌ای با همان نام، چیزی به ارث نمی‌برد
        check("same name fresh", NotesStore.reviews(c, "کتاب۱", "فصل ۱").isEmpty() && WrongStore.forChapter(c, "کتاب۱", "فصل ۱").isEmpty())
        Chk.assertNone()
    }
}
