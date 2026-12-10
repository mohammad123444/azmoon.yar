package com.example.quizapp

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// اتصال مرور درس‌ها و «اشتباهات من» به «شناسهٔ کتاب» (BookIds) به‌جای نام: مهاجرت، تغییر نام، حذف و پشتیبان
@RunWith(RobolectricTestRunner::class)
class BookIdsTest {
    private val q1 = Question(q = "سوال یک؟", a = "پاسخ")
    private fun book(name: String, id: String) = Book(name, emptyList(), id = id)
    private fun wrongBooks(c: android.content.Context): List<String> =
        JSONArray(WrongStore.exportRaw(c)).let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("b") } }
    private fun noteKeys(c: android.content.Context): Set<String> =
        JSONObject(NotesStore.exportAll(c)).keys().asSequence().toSet()

    @Test
    fun legacyNameKeyedDataMovesToIdOnce() {
        Chk.reset()
        val c = newCtx("ids-migrate")
        // دادهٔ قدیمی: دفتر شناسه هنوز نیست، پس با نام ذخیره می‌شود
        NotesStore.saveReviews(c, "کتاب۱", "فصل ۱", listOf(Review("مرور", "نکتهٔ یک")))
        WrongStore.record(c, "کتاب۱", "فصل ۱", listOf(q1), mapOf(0 to false))
        check("legacy notes readable", NotesStore.reviews(c, "کتاب۱", "فصل ۱").size == 1)
        check("legacy wrong readable", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").size == 1)
        check("legacy key is plain name", noteKeys(c).any { it.startsWith("کتاب۱") })

        ExamStore.save(c, listOf(book("کتاب۱", "A1"), book("کتاب۲", "A2")))

        check("registry", BookIds.idOf(c, "کتاب۱") == "A1" && BookIds.idOf(c, "کتاب۲") == "A2")
        check("notes still readable", NotesStore.reviews(c, "کتاب۱", "فصل ۱").map { it.text } == listOf("نکتهٔ یک"))
        check("wrong still readable", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").map { it.q } == listOf("سوال یک؟"))
        val keys = noteKeys(c)
        check("notes re-keyed to id", keys.isNotEmpty() && keys.all { it.startsWith(BookIds.SCOPE + "A1") })
        check("wrong re-keyed to id", wrongBooks(c) == listOf(BookIds.SCOPE + "A1"))
        check("other book untouched", NotesStore.reviews(c, "کتاب۲", "فصل ۱").isEmpty())

        // ذخیرهٔ دوباره چیزی را عوض یا تکراری نمی‌کند
        ExamStore.save(c, listOf(book("کتاب۱", "A1"), book("کتاب۲", "A2")))
        check("idempotent notes", NotesStore.reviews(c, "کتاب۱", "فصل ۱").size == 1)
        check("idempotent wrong", WrongStore.forChapter(c, "کتاب۱", "فصل ۱").size == 1)
        Chk.assertNone()
    }

    @Test
    fun renameKeepsDataWithoutMovingIt() {
        Chk.reset()
        val c = newCtx("ids-rename")
        val books = listOf(book("کتاب۱", "A1"))
        ExamStore.save(c, books)
        NotesStore.saveReviews(c, "کتاب۱", "فصل ۱", listOf(Review("", "نکته")))
        WrongStore.record(c, "کتاب۱", "فصل ۱", listOf(q1), mapOf(0 to false))
        val before = noteKeys(c)
        val wrongBefore = WrongStore.exportRaw(c)

        val renamed = ExamStore.renameBook(c, books, "کتاب۱", "نام تازه")
        // پیش از ذخیره هم باید پیدا شود (دفتر همان لحظه عوض شد)
        check("found right after rename", NotesStore.reviews(c, "نام تازه", "فصل ۱").size == 1)
        ExamStore.save(c, renamed)
        check("id kept", renamed.single().id == "A1" && BookIds.idOf(c, "نام تازه") == "A1")
        check("old name gone", BookIds.idOf(c, "کتاب۱") == null && NotesStore.reviews(c, "کتاب۱", "فصل ۱").isEmpty())
        check("notes under new name", NotesStore.reviews(c, "نام تازه", "فصل ۱").map { it.text } == listOf("نکته"))
        check("wrong under new name", WrongStore.forChapter(c, "نام تازه", "فصل ۱").size == 1)
        check("storage keys not moved", noteKeys(c) == before)
        check("wrong rows not rewritten", WrongStore.exportRaw(c) == wrongBefore)

        // تغییر نام فصل داخل همان کتاب
        ExamStore.renameChapter(c, renamed, "نام تازه", "فصل ۱", "فصل ۲")
        check("chapter rename notes", NotesStore.reviews(c, "نام تازه", "فصل ۲").size == 1 && NotesStore.reviews(c, "نام تازه", "فصل ۱").isEmpty())
        check("chapter rename wrong", WrongStore.forChapter(c, "نام تازه", "فصل ۲").size == 1 && WrongStore.forChapter(c, "نام تازه", "فصل ۱").isEmpty())
        Chk.assertNone()
    }

    @Test
    fun deletedBookDataIsNotInheritedByNewBookWithSameName() {
        Chk.reset()
        val c = newCtx("ids-delete")
        val books = listOf(book("کتاب", "A1"), book("دیگر", "A2"))
        ExamStore.save(c, books)
        NotesStore.saveReviews(c, "کتاب", "فصل ۱", listOf(Review("", "نکته")))
        NotesStore.saveReviews(c, "دیگر", "فصل ۱", listOf(Review("", "نکتهٔ دیگر")))
        WrongStore.record(c, "کتاب", "فصل ۱", listOf(q1), mapOf(0 to false))

        val after = ExamStore.deleteBook(c, books, "کتاب")
        ExamStore.save(c, after)
        check("deleted book data purged", noteKeys(c).none { it.startsWith(BookIds.SCOPE + "A1") })
        check("other book kept", NotesStore.reviews(c, "دیگر", "فصل ۱").size == 1)

        ExamStore.save(c, after + book("کتاب", "B9"))
        check("new same-name book has no notes", NotesStore.reviews(c, "کتاب", "فصل ۱").isEmpty())
        check("new same-name book has no wrong", WrongStore.forChapter(c, "کتاب", "فصل ۱").isEmpty())
        Chk.assertNone()
    }

    @Test
    fun orphanNameKeyedDataIsNeverAdoptedByANewBook() {
        Chk.reset()
        val c = newCtx("ids-orphan")
        ExamStore.save(c, listOf(book("الف", "A1"))) // مهاجرتِ یک‌باره همین‌جا انجام و بسته می‌شود
        // بازماندهٔ نام‌کلیدی از کتابی که قبلاً حذف شده بود
        c.getSharedPreferences("chapter_notes", 0).edit()
            .putString("ب\u0002فصل ۱", JSONArray().put(JSONObject().put("n", "").put("t", "یتیم")).toString()).apply()
        ExamStore.save(c, listOf(book("الف", "A1"), book("ب", "B1")))
        check("orphan not adopted", NotesStore.reviews(c, "ب", "فصل ۱").isEmpty())
        Chk.assertNone()
    }

    @Test
    fun backupBetweenDevicesFollowsBookNameNotId() {
        Chk.reset()
        val a = newCtx("ids-dev-a")
        ExamStore.save(a, listOf(book("کتاب", "A1")))
        NotesStore.saveReviews(a, "کتاب", "فصل ۱", listOf(Review("مرور", "نکته")))
        WrongStore.record(a, "کتاب", "فصل ۱", listOf(q1), mapOf(0 to false))
        val notesRaw = NotesStore.exportAll(a)
        val wrongRaw = WrongStore.exportRaw(a)

        // دستگاه دیگر: همان کتاب با شناسهٔ دیگر (ادغام بر اساس نام)
        val b = newCtx("ids-dev-b")
        ExamStore.save(b, listOf(book("کتاب", "B7")))
        BookIds.incomingNames = mapOf("A1" to "کتاب")
        try {
            NotesStore.importAll(b, notesRaw)
            WrongStore.importRaw(b, wrongRaw)
        } finally {
            BookIds.incomingNames = emptyMap()
        }
        check("notes follow name", NotesStore.reviews(b, "کتاب", "فصل ۱").map { it.text } == listOf("نکته"))
        check("wrong follow name", WrongStore.forChapter(b, "کتاب", "فصل ۱").size == 1)
        check("stored under B7", noteKeys(b).all { it.startsWith(BookIds.SCOPE + "B7") })

        // همان دستگاه (شناسه یکی است)
        BookIds.incomingNames = mapOf("A1" to "کتاب")
        try { NotesStore.importAll(a, notesRaw) } finally { BookIds.incomingNames = emptyMap() }
        check("same device import is stable", NotesStore.reviews(a, "کتاب", "فصل ۱").size == 1)
        Chk.assertNone()
    }

    @Test
    fun oldBackupWithNameKeysAttachesToCurrentBook() {
        Chk.reset()
        val c = newCtx("ids-oldbackup")
        ExamStore.save(c, listOf(book("کتاب", "C1")))
        val review = JSONArray().put(JSONObject().put("n", "x").put("t", "متن")).toString()
        NotesStore.importAll(c, JSONObject().put("کتاب\u0002فصل ۱", review).toString())
        val wrong = JSONArray().put(
            JSONObject().put("b", "کتاب").put("c", "فصل ۱").put("q", "سوال قدیمی؟").put("a", "پ").put("t", 0).put("n", "").put("k", -1).put("o", JSONArray())
        ).toString()
        WrongStore.importRaw(c, wrong)
        check("old notes readable", NotesStore.reviews(c, "کتاب", "فصل ۱").map { it.text } == listOf("متن"))
        check("old wrong readable", WrongStore.forChapter(c, "کتاب", "فصل ۱").map { it.q } == listOf("سوال قدیمی؟"))
        check("stored under id", noteKeys(c).all { it.startsWith(BookIds.SCOPE + "C1") })
        // نامِ ناشناخته مثل قبل با خودِ نام می‌ماند
        NotesStore.importAll(c, JSONObject().put("ناشناس\u0002فصل", review).toString())
        check("unknown name kept as is", noteKeys(c).contains("ناشناس\u0002فصل"))
        Chk.assertNone()
    }

    @Test
    fun bookIdsSurviveSaveLoadAndLegacyJsonGetsOne() {
        Chk.reset()
        val c = newCtx("ids-roundtrip")
        ExamStore.save(c, listOf(book("الف", "A1"), book("ب", "B1")))
        check("ids persisted", ExamStore.load(c).map { it.id } == listOf("A1", "B1"))
        check("backup json carries ids", ExamStore.fromBackupJson(ExamStore.toBackupJson(ExamStore.load(c)))!!.map { it.id } == listOf("A1", "B1"))
        val legacy = ExamStore.fromBackupJson("""[{"name":"قدیمی","exams":[],"chapters":[]}]""")!!
        check("legacy book gets an id", legacy.single().id.isNotBlank())

        // ادغام: کتابِ تازه شناسهٔ پشتیبان را نگه می‌دارد؛ کتابِ هم‌نام شناسهٔ فعلی را
        val merged = ExamStore.merge(listOf(book("الف", "A1")), listOf(book("الف", "Z1"), book("نو", "N1")))
        check("merge keeps current id", merged.first { it.name == "الف" }.id == "A1")
        check("merge keeps incoming id for new book", merged.first { it.name == "نو" }.id == "N1")
        val clash = ExamStore.merge(listOf(book("الف", "A1")), listOf(book("نو", "A1")))
        check("merge avoids id clash", clash.first { it.name == "نو" }.id != "A1")
        Chk.assertNone()
    }
}
