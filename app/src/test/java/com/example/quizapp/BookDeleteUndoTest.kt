package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// حذف کتاب و «برگردان»: مرور درس‌ها و «اشتباهات من» هم برمی‌گردند
@RunWith(RobolectricTestRunner::class)
class BookDeleteUndoTest {
    private val q1 = Question(q = "سوال یک؟", a = "پاسخ")

    @Test
    fun undoRestoresReviewsAndWrong() {
        Chk.reset()
        val c = newCtx("book-delete-undo")
        val books = listOf(
            Book("کتاب۱", listOf(Exam("آزمون۱", listOf(q1), chapter = "فصل ۱")), id = "A1"),
            Book("کتاب۲", listOf(Exam("آزمون۲", listOf(q1), chapter = "فصل ۱")), id = "B2")
        )
        ExamStore.save(c, books)
        NotesStore.saveReviews(c, "کتاب۱", "فصل ۱", listOf(Review("مرور", "نکتهٔ یک")))
        NotesStore.saveReviews(c, "کتاب۲", "فصل ۱", listOf(Review("مرور دو", "نکتهٔ دو")))
        WrongStore.record(c, "کتاب۱", "فصل ۱", listOf(q1), mapOf(0 to false))

        val extras = ExamStore.snapshotExtras(c)
        val after = ExamStore.deleteBook(c, books, "کتاب۱")
        ExamStore.save(c, after)
        check("book gone", after.none { it.name == "کتاب۱" })
        check("reviews purged", NotesStore.reviews(c, "کتاب۱", "فصل ۱").isEmpty())
        check("wrong purged", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").isEmpty())

        // برگردان: کتاب‌ها دوباره ذخیره می‌شوند و بعد مرور و اشتباهات برمی‌گردند
        ExamStore.save(c, books)
        ExamStore.restoreExtras(c, extras)
        check("reviews back", NotesStore.reviews(c, "کتاب۱", "فصل ۱").size == 1)
        check("wrong back", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").size == 1)
        check("other book untouched", NotesStore.reviews(c, "کتاب۲", "فصل ۱").size == 1)
        Chk.assertNone()
    }
}
