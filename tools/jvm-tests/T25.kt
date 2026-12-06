package com.example.quizapp

// آزمون «آزمون ارسال‌شده» (SentExam): رکورد هر ارسال، اتصال نتیجه‌ها، پشتیبان و سازگاری ExamStore پس از جداکردن examToJson/examFromJson

fun mcq3(n: Int, withIds: Boolean) = (1..n).map {
    Question("سوال $it", "گزینه ${it % 4 + 1}", 5L, "", listOf("گزینه 1", "گزینه 2", "گزینه 3", "گزینه 4"), it % 4, 2.0, if (withIds) "q$it" else "")
}

fun res(exam: Exam, name: String, at: Long, withId: Boolean) = StudentResult(
    fingerprint = SessionLogic.fingerprint(exam), bookName = "کتاب", chapter = exam.chapter, examTitle = exam.title,
    studentName = name, order = exam.questions.indices.toList(), chosen = exam.questions.map { it.correct },
    durationSec = 60, finishedAt = at, reportedCorrect = exam.questions.size, reportedTotal = exam.questions.size,
    examId = if (withId) exam.id else ""
)

fun main(args: Array<String>) {
    val c = TestCtx(tmpDir("t25"))
    val a = Exam("آزمون الف", mcq3(3, true), chapter = "فصل ۱", id = "ea")
    val b = Exam("آزمون ب", mcq3(2, true), chapter = "فصل ۲", id = "eb")

    // ExamStore: رفت‌وبرگشت پشتیبان بعد از بازآرایی
    val books = listOf(Book("کتاب", listOf(a, b), listOf("فصل ۱", "فصل ۲")))
    val back = ExamStore.fromBackupJson(ExamStore.toBackupJson(books))
    check("backup roundtrip", back != null && back[0].exams.size == 2 && back[0].exams[0].questions[0].points == 2.0 &&
        back[0].exams[0].id == "ea" && back[0].exams[1].questions[1].id == "q2")

    // ساخت رکورد ترکیبی: شناسهٔ تکراری عوض می‌شود، شناسهٔ رکورد = شناسهٔ آزمون
    val merged = a.copy(id = "", title = "ترکیبی", questions = a.questions + a.questions)
    val s1 = SentLogic.create("کتاب", merged, true, listOf("آزمون الف", "آزمون الف"), "c1", "پایه ۹", 1000L)
    check("sent id=exam id", s1.id.isNotBlank() && s1.exam.id == s1.id)
    check("sent unique qids", s1.exam.questions.map { it.id }.toSet().size == 6)
    check("sent merged", s1.isMerged && s1.sealed)
    check("sent keeps points", s1.exam.questions.all { it.points == 2.0 })

    // ذخیره و خواندن
    SentStore.add(c, s1)
    val s2 = SentLogic.create("کتاب", a, false, listOf("آزمون الف"), "c2", "پایه ۸", 2000L)
    SentStore.add(c, s2)
    val all = SentStore.loadAll(c)
    check("store order newest first", all.size == 2 && all[0].id == s2.id)
    val got = SentStore.get(c, s1.id)
    check("store roundtrip", got != null && got.exam.questions.size == 6 && got.exam.questions[3].points == 2.0 &&
        got.classId == "c1" && got.sources.size == 2 && got.sealed && got.exam.id == s1.id)
    check("store roundtrip same hash", got != null && SessionLogic.fingerprint(got.exam) == SessionLogic.fingerprint(s1.exam))

    // اتصال نتیجه‌ها
    val r1 = StoredResult(res(s1.exam, "علی", 1500L, true), 0L)
    val r2 = StoredResult(res(s2.exam, "رضا", 2500L, true), 0L)
    val rNo = StoredResult(res(s2.exam, "مینا", 2600L, false), 0L)   // برنامهٔ قدیمیِ دانش‌آموز: بدون شناسه
    val list = SentStore.loadAll(c)
    check("owner by id", SentLogic.owner(r1.result, list)?.id == s1.id && SentLogic.owner(r2.result, list)?.id == s2.id)
    check("owner legacy by fingerprint", SentLogic.owner(rNo.result, list)?.id == s2.id)
    check("resultsFor", SentLogic.resultsFor(s2, listOf(r1, r2, rNo), list).map { it.result.studentName }.toSet() == setOf("رضا", "مینا"))
    check("counts", SentLogic.counts(listOf(r1, r2, rNo), list).let { it[s1.id] == 1 && it[s2.id] == 2 })

    // دو ارسال از یک آزمون: نتیجهٔ بدون شناسه به آخرین ارسالِ قبل از پایان می‌رود
    val s3 = SentLogic.create("کتاب", a, false, listOf("آزمون الف"), "c2", "پایه ۸", 3000L)
    SentStore.add(c, s3)
    val list3 = SentStore.loadAll(c)
    val early = res(s2.exam, "نیما", 2800L, false)
    val late = res(s2.exam, "سارا", 3500L, false)
    check("legacy picks latest before finish", SentLogic.owner(early, list3)?.id == s2.id && SentLogic.owner(late, list3)?.id == s3.id)

    // ResultStore.forExam: نتیجهٔ متعلق به ارسال در آزمونِ کتاب دیده نمی‌شود
    val inBook = ResultStore.forExam(listOf(r1, r2, rNo), "کتاب", a, list)
    check("forExam excludes sent", inBook.isEmpty())
    val legacy = StoredResult(res(a, "قدیمی", 100L, true), 0L)   // ارسالِ نسخهٔ ۷۰: شناسهٔ آزمونِ کتاب
    check("forExam keeps legacy", ResultStore.forExam(listOf(legacy), "کتاب", a, list).size == 1)

    // ارزیابی روی نسخهٔ ثابت: نمره از ۲ حساب می‌شود و ویرایشِ کتاب اثری ندارد
    val ev = ResultLogic.evaluate(r1.result, s1.exam)
    check("evaluate on snapshot", ev.fromExam && ev.max == 12.0 && ev.earned == 12.0 && ev.changed == 0)

    // پشتیبان: ادغام بدون تکرار
    val raw = SentStore.exportRaw(c)
    val c2 = TestCtx(tmpDir("t25b"))
    SentStore.importRaw(c2, raw)
    SentStore.importRaw(c2, raw)
    check("import merge no dup", SentStore.loadAll(c2).size == 3)

    // حذف
    ResultStore.add(c, r1.result)
    ResultStore.add(c, r2.result)
    ResultStore.removeAll(c, setOf(r1.result.id))
    SentStore.remove(c, s1.id)
    check("remove", SentStore.get(c, s1.id) == null && SentStore.loadAll(c).size == 2 && ResultStore.loadAll(c).size == 1)

    println("T25 passes=$passes failures=$failures")
    if (failures > 0) System.exit(1)
}
