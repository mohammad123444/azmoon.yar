package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import org.json.JSONArray
import org.json.JSONObject

// داده‌های معلم: StudentNames، تبدیل نمرهٔ قدیمی به مبنای ۲۰، رفت‌وبرگشت JSON و ادغام پشتیبان دفتر نمرات.
// با stubs/DocDbMem.kt به‌جای DocDb.kt کامپایل شود (مثل T26 و T27).

private fun ledger(vararg subjects: GSubject, students: List<GStudent> = emptyList(), marks: List<GMark> = emptyList()) =
    GradeData(students, subjects.toList(), marks)

// نسخهٔ JUnit از tools/jvm-tests/T28.kt
@RunWith(RobolectricTestRunner::class)
class GradebookTest {
    @Test
    fun allChecks() {
        Chk.reset()
    // ۱) StudentNames.cleanLine
    check("row number fa", StudentNames.cleanLine("۱- علی رضایی") == "علی رضایی")
    check("row number paren", StudentNames.cleanLine("3) كاظم") == "کاظم")
    check("row number dot", StudentNames.cleanLine("12. زهرا") == "زهرا")
    check("bullet", StudentNames.cleanLine("• مریم") == "مریم")
    check("tab columns", StudentNames.cleanLine("۴\tسارا\tمحمدی") == "سارا محمدی")
    check("arabic yeh kaf", StudentNames.cleanLine("علي كريمي") == "علی کریمی")
    check("invisible marks", StudentNames.cleanLine("\u200fنرگس\u200e \u202bحسینی") == "نرگس حسینی")
    check("extra spaces", StudentNames.cleanLine("  بابک    نوری  ") == "بابک نوری")
    check("no digits stripped inside name", StudentNames.cleanLine("امیر ۲") == "امیر ۲")
    check("limit 60", StudentNames.cleanLine("ا".repeat(100)).length == 60)
    check("blank line", StudentNames.cleanLine("  \t ") == "")

    // ۲) StudentNames.parse: تکراری‌ها
    val existing = listOf(GStudent("s1", "علی رضایی"))
    val r = StudentNames.parse("۱- علي رضایی\n\n۲- سارا\nسارا\n   \nمهدی", existing)
    check("rows count (blank skipped)", r.rows.size == 4)
    check("dup of existing (arabic yeh)", r.rows[0].duplicate)
    check("fresh names", r.fresh == listOf("سارا", "مهدی"))
    check("dup inside list", r.rows[2].duplicate && !r.rows[1].duplicate)
    check("duplicates count", r.duplicates == 2)
    check("empty text", StudentNames.parse("", existing).rows.isEmpty())

    // ۳) خواندن دادهٔ قدیمی (بدون ver): نمره از سقف آزمون ← مبنای ۲۰
    val legacy = JSONObject(
        """{"students":[{"i":"a","n":" علی "},{"i":"b","n":""},{"n":"بدون شناسه"}],
            "subjects":[{"i":"m","n":"ریاضی","e":[
               {"i":"e1","d":"1405/09/01","t":"","m":5,"s":{"a":4}},
               {"i":"e2","d":"1405/09/02","t":"","m":0,"s":{"a":10,"x":"bad"}}]},
              {"i":"z","n":"  "}],
            "marks":[{"i":"k1","s":"a","j":"m","p":false,"d":"1405/09/03","n":"دیر آمد"},
                     {"i":"k2","s":"","j":"m"}]}"""
    )
    val ld = GradeStore.fromJson(legacy)
    check("blank-name student skipped", ld.students.size == 2)
    check("name trimmed", ld.students.any { it.name == "علی" })
    check("missing id generated", ld.students.any { it.name == "بدون شناسه" && it.id.isNotBlank() })
    check("blank-name subject skipped", ld.subjects.size == 1)
    val e1 = ld.subjects[0].exams[0]
    val e2 = ld.subjects[0].exams[1]
    check("legacy 4 of 5 -> 16", e1.scores["a"] == 16.0)
    check("legacy max kept", e1.max == 5.0)
    check("max<=0 becomes 20", e2.max == 20.0)
    check("legacy 10 of 20 stays 10", e2.scores["a"] == 10.0)
    check("non-numeric score skipped", !e2.scores.containsKey("x"))
    check("mark kept", ld.marks.size == 1 && !ld.marks[0].positive && ld.marks[0].note == "دیر آمد")

    // ۴) نسخهٔ ۲: نمره دوباره تبدیل نمی‌شود (جلوی تبدیل دوباره)
    val v2 = JSONObject("""{"ver":2,"students":[{"i":"a","n":"علی"}],"subjects":[{"i":"m","n":"ریاضی","e":[{"i":"e1","d":"","t":"","m":5,"s":{"a":16}}]}]}""")
    check("v2 score not converted again", GradeStore.fromJson(v2).subjects[0].exams[0].scores["a"] == 16.0)

    // ۵) رفت‌وبرگشت toJson/fromJson
    val data = ledger(
        GSubject("m", "ریاضی", listOf(GExam("e1", "1405/09/01", "میان‌ترم", 20.0, mapOf("a" to 18.5, "b" to 12.0)))),
        students = listOf(GStudent("b", "پوریا"), GStudent("a", "آرش")),
        marks = listOf(GMark("k", "a", "m", true, "1405/09/05", "فعال"))
    )
    val back = GradeStore.fromJson(GradeStore.toJson(data))
    check("roundtrip students sorted fa", back.students.map { it.name } == listOf("آرش", "پوریا"))
    check("roundtrip scores", back.subjects[0].exams[0].scores == mapOf("a" to 18.5, "b" to 12.0))
    check("roundtrip marks", back.marks == data.marks)

    // ۶) ذخیره، پشتیبان و بازیابی روی ساختار جدید (کلاس‌ها)
    val src = newCtx("t28a")
    GradeStore.save(src, data)
    check("load after save", GradeStore.load(src).subjects[0].exams[0].scores["a"] == 18.5)
    val cls2 = GradeStore.addClass(src, "1405", "مدرسه", "هفتم", "الف", ledger(GSubject("s2", "علوم", emptyList()), students = listOf(GStudent("c", "سارا"))))
    val raw = GradeStore.exportRaw(src)
    check("export has both classes", JSONObject(raw).getJSONArray("classes").length() == 2)

    val dst = newCtx("t28b")
    GradeStore.importRaw(dst, raw)
    check("import: classes present", GradeStore.classes(dst).size >= 2)
    check("import: second class data", GradeStore.classes(dst).any { it.id == cls2 && it.data.students.single().name == "سارا" })
    GradeStore.importRaw(dst, raw)
    val once = GradeStore.classes(dst)
    check("import twice does not duplicate classes", once.size == GradeStore.classes(dst).size && once.map { it.id }.toSet().size == once.size)
    check("import twice does not duplicate students", once.flatMap { it.data.students }.map { it.id }.let { it.size == it.toSet().size })
    check("import twice does not duplicate marks", once.flatMap { it.data.marks }.map { it.id }.let { it.size == it.toSet().size })

    // ۷) وارد کردن پشتیبانِ قدیمی (بدون classes) ادغام می‌شود و چیزی پاک نمی‌کند
    val dst2 = newCtx("t28c")
    GradeStore.save(dst2, ledger(GSubject("m", "ریاضی", listOf(GExam("e1", "1405/09/01", "", 20.0, mapOf("a" to 15.0)))), students = listOf(GStudent("a", "آرش"))))
    val oldRaw = GradeStore.toJson(ledger(
        GSubject("m", "ریاضی", listOf(GExam("e1", "x", "x", 20.0, mapOf("a" to 1.0)), GExam("e2", "1405/09/10", "", 20.0, mapOf("a" to 19.0)))),
        students = listOf(GStudent("a", "آرش دیگر"), GStudent("n", "نیما"))
    )).toString()
    GradeStore.importRaw(dst2, oldRaw)
    val m = GradeStore.load(dst2)
    check("old import: existing score kept", m.subjects[0].exams.first { it.id == "e1" }.scores["a"] == 15.0)
    check("old import: new exam added", m.subjects[0].exams.any { it.id == "e2" })
    check("old import: existing student name kept", m.students.first { it.id == "a" }.name == "آرش")
    check("old import: new student added sorted", m.students.map { it.name } == listOf("آرش", "نیما"))

    // ۸) ورودی خراب چیزی را خراب نمی‌کند
    val before = GradeStore.exportRaw(dst2)
    GradeStore.importRaw(dst2, "###")
    GradeStore.importRaw(dst2, "{}")
    GradeStore.importRaw(dst2, """{"classes":[]}""")
    GradeStore.importRaw(dst2, """{"classes":[{"x":1}]}""")
    check("garbage import leaves data unchanged", GradeStore.exportRaw(dst2) == before)

    // ۹) دادهٔ قدیمیِ SharedPreferences (پیش از انتقال به دیتابیس) هنوز خوانده می‌شود
    val old = newCtx("t28d")
    old.getSharedPreferences("gradebook", 0).edit().putString("data", legacy.toString()).apply()
    val oc = GradeStore.classes(old)
    check("legacy prefs readable as default class", oc.size == 1 && oc[0].data.subjects[0].exams[0].scores["a"] == 16.0)
    check("legacy default title", oc[0].title() == "دفتر نمرات من")

    // ۱۰) محاسبه‌ها
    check("toBase20", GradeStore.toBase20(4.0, 5.0) == 16.0)
    check("fromBase20", GradeStore.fromBase20(16.0, 5.0) == 4.0)
    check("max 0 treated as 20", GradeStore.toBase20(10.0, 0.0) == 10.0)

        Chk.assertNone()
    }
}
