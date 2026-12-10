package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// رد و بدل و پشتیبان «تحلیل آزمون‌های معلم»: متن خروجی/ورودی، ادغام بی‌خطر، پاک‌سازی ورودیِ نادرست‌باور، رفت‌وبرگشت پشتیبان
// کامپایل با: TeacherAnalysisExchange.kt TeacherAnalysisStore.kt TeacherSpec.kt SpecCompare.kt + Harness.kt + stubs

private val RAW1 = """
    مشخصات آزمون معلم
    تستی: 10 | بارم هر سوال: 0.5
    جای‌خالی: 5
    ترتیب: جای‌خالی، تستی
    نقشهٔ موضوع‌ها:
    1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
    نمونه‌های سبک:
    تستی | کدام گزینه دربارهٔ می‌شود درست نیست؟ الف) یک / ب) دو / ج) سه / د) چهار
""".trimIndent()
private val RAW2 = "مشخصات آزمون معلم\nتستی: 12\nجای‌خالی: 8"

private fun an(id: String, title: String, year: String, raw: String, parts: String = "", note: String = "") =
    TeacherAnalysis(id, "b-$title", title, year, note, raw, parts, 1000L)

// نسخهٔ JUnit از tools/jvm-tests/T30.kt
@RunWith(RobolectricTestRunner::class)
class TeacherAnalysisTest {
    @Test
    fun allChecks() {
        Chk.reset()
    // ۱) متن خروجی و خواندنش
    val a1 = an("a1", "فارسی هفتم", "1403", RAW1, "واژه آموزی: 3", "خانم الف")
    val a2 = an("a2", "ریاضی هفتم", "1402", RAW2)
    val a3 = an("a3", "فارسی هفتم", "1402", "")  // هنوز تحلیل نشده
    val txt = TeacherAnalysisExchange.exportText(listOf(a1, a2, a3))
    check("text has header", txt.startsWith("AZMOONYAR-ANALYSES v1\n"))
    check("text only ready analyses", txt.contains("2 تحلیل از 2 کتاب") && !txt.contains("\"a3\""))
    val p = TeacherAnalysisExchange.parseText(txt)!!
    check("text roundtrip count", p.items.size == 2 && p.skipped == 0)
    check("text roundtrip fields", p.items[0] == a1 && p.items[1] == a2)
    check("text roundtrip keeps zwnj", p.items[0].raw.contains("جای‌خالی") && p.items[0].raw.contains("می‌شود"))
    check("text roundtrip spec parses", TeacherSpec.parse(p.items[0].raw)?.styleSamples?.size == 1)
    val wrapped = "فوروارد شده از علی\n\n$txt\n\nمرسی"
    check("text tolerates surrounding text", TeacherAnalysisExchange.parseText(wrapped)?.items?.size == 2)
    check("not ours = null", TeacherAnalysisExchange.parseText("سلام") == null && TeacherAnalysisExchange.parseText("{\"items\":[]}") == null)
    check("truncated copy = null", TeacherAnalysisExchange.parseText(txt.substring(0, txt.length / 2)) == null)
    check("empty export has no items", TeacherAnalysisExchange.parseText(TeacherAnalysisExchange.exportText(listOf(a3)))?.items?.isEmpty() == true)

    // ۲) ورودی نادرست‌باور: شناسهٔ مسیر، طول، بدون مشخصات
    val evil = TeacherAnalysisExchange.exportText(listOf(a1)).replace("\"id\":\"a1\"", "\"id\":\"../../files\"")
    val ev = TeacherAnalysisExchange.parseText(evil)!!.items.single()
    check("path-like id replaced", ev.id != "../../files" && Regex("^[A-Za-z0-9_-]{1,40}$").matches(ev.id))
    val evSlash = TeacherAnalysisExchange.exportText(listOf(a1)).replace("\"id\":\"a1\"", "\"id\":\"a/b\"")
    check("slash id replaced", !TeacherAnalysisExchange.parseText(evSlash)!!.items.single().id.contains("/"))
    check("safe id is stable", TeacherAnalysisExchange.parseText(evil)!!.items.single().id == ev.id)
    val longTitle = TeacherAnalysisExchange.exportText(listOf(a1)).replace("فارسی هفتم", "ک".repeat(500))
    check("long fields capped", TeacherAnalysisExchange.parseText(longTitle)!!.items.single().bookTitle.length == TeacherAnalysisExchange.MAX_FIELD)
    val noSpec = TeacherAnalysisExchange.HEADER + " v1\n" + org.json.JSONObject().put("v", 1)
        .put("items", TeacherAnalysisExchange.toJsonArray(listOf(a1.copy(raw = "سلام")))).toString()
    val ns = TeacherAnalysisExchange.parseText(noSpec)!!
    check("unreadable spec skipped", ns.items.isEmpty() && ns.skipped == 1)
    val blankTitle = TeacherAnalysisExchange.exportText(listOf(a1.copy(bookTitle = "")))
    check("blank title skipped", TeacherAnalysisExchange.parseText(blankTitle)!!.let { it.items.isEmpty() && it.skipped == 1 })

    // ۳) ادغام بی‌خطر
    val have = listOf(a1.copy(raw = RAW1, parts = "", note = ""), a3)
    val m1 = TeacherAnalysisExchange.merge(have, listOf(a1, a2)) { t -> if (t == "ریاضی هفتم") "LOCAL-ID" else null }
    check("merge adds new, fills blanks", m1.added == 1 && m1.filled == 1 && m1.same == 0)
    check("merge remaps bookId", m1.list.first { it.id == "a2" }.bookId == "LOCAL-ID")
    check("merge fills parts and note of same raw", m1.list.first { it.id == "a1" }.parts == "واژه آموزی: 3" && m1.list.first { it.id == "a1" }.note == "خانم الف")
    val m2 = TeacherAnalysisExchange.merge(m1.list, listOf(a1, a2))
    check("merge idempotent", m2.added == 0 && m2.filled == 0 && m2.same == 2 && m2.list.size == m1.list.size)
    val mine = a1.copy(raw = RAW2, parts = "X: 1", note = "من")
    val m3 = TeacherAnalysisExchange.merge(listOf(mine), listOf(a1))
    check("merge never overwrites local", m3.list.single() == mine && m3.same == 1)
    val m4 = TeacherAnalysisExchange.merge(listOf(a3), listOf(a1.copy(id = "a9", year = "1402", bookTitle = "فارسی هفتم", raw = RAW1)))
    check("merge fills blank raw by id", TeacherAnalysisExchange.merge(listOf(a3), listOf(a3.copy(raw = RAW1))).let { it.filled == 1 && it.list.single().raw == RAW1 })
    check("merge adds different id", m4.added == 1 && m4.list.size == 2)
    val dup = TeacherAnalysisExchange.merge(listOf(a1), listOf(a1.copy(id = "zzz", raw = RAW1.replace("\n", "\n\n"))))
    check("merge skips duplicate content under new id", dup.added == 0 && dup.same == 1 && dup.list.size == 1)
    val sameBookOtherYear = TeacherAnalysisExchange.merge(listOf(a1), listOf(a1.copy(id = "zzz", year = "1401")))
    check("merge keeps other year", sameBookOtherYear.added == 1)

    // ۴) ذخیره‌گاه: پشتیبان (exportRaw/importRaw) و ورودی متنی
    val src = newCtx("t30a")
    val dst = newCtx("t30b")
    val lib = TeacherAnalysisStore.create(src, "b-فارسی هفتم", "فارسی هفتم", "1403", "خانم الف")
    TeacherAnalysisStore.update(src, lib.copy(raw = RAW1, parts = "واژه آموزی: 3"))
    val pend = TeacherAnalysisStore.create(src, "b-ریاضی", "ریاضی هفتم", "1402")
    check("store has two", TeacherAnalysisStore.loadAll(src).size == 2)
    val raw = TeacherAnalysisStore.exportRaw(src)
    check("empty store exports empty array", TeacherAnalysisStore.exportRaw(dst) == "[]")
    TeacherAnalysisStore.importRaw(dst, raw)
    val got = TeacherAnalysisStore.loadAll(dst)
    check("backup restores both (even unanalyzed)", got.size == 2 && got.any { it.id == pend.id && it.raw.isBlank() })
    check("backup restores fields", got.first { it.id == lib.id }.let { it.raw == RAW1 && it.parts == "واژه آموزی: 3" && it.note == "خانم الف" && it.year == "1403" })
    check("restored spec usable", TeacherAnalysisStore.specOf(got.first { it.id == lib.id })?.effectiveParts() == listOf("واژه آموزی" to 3))
    TeacherAnalysisStore.importRaw(dst, raw)
    check("backup import idempotent", TeacherAnalysisStore.loadAll(dst).size == 2)
    TeacherAnalysisStore.update(dst, got.first { it.id == lib.id }.copy(parts = "املا: 9"))
    TeacherAnalysisStore.importRaw(dst, raw)
    check("backup never overwrites local edit", TeacherAnalysisStore.loadAll(dst).first { it.id == lib.id }.parts == "املا: 9")
    var threw = false
    try { TeacherAnalysisStore.importRaw(dst, "not json") } catch (e: Exception) { threw = true }
    check("bad raw throws (BackupSections isolates it)", threw && TeacherAnalysisStore.loadAll(dst).size == 2)
    val evilRaw = raw.replace("\"id\":\"${lib.id}\"", "\"id\":\"../x\"")
    val dst2 = newCtx("t30c")
    TeacherAnalysisStore.importRaw(dst2, evilRaw)
    check("backup import sanitizes ids", TeacherAnalysisStore.loadAll(dst2).none { it.id.contains("..") || it.id.contains("/") })

    val et = TeacherAnalysisStore.exportText(src)
    check("store text only analyzed", TeacherAnalysisExchange.parseText(et)!!.items.size == 1)
    check("store text by book", TeacherAnalysisStore.exportText(src, "ریاضی هفتم").let { TeacherAnalysisExchange.parseText(it)!!.items.isEmpty() })
    val dst3 = newCtx("t30d")
    val pr = TeacherAnalysisStore.previewImport(dst3, TeacherAnalysisExchange.parseText(et)!!.items) { t -> if (t == "فارسی هفتم") "LOC" else null }
    check("preview does not save", TeacherAnalysisStore.loadAll(dst3).isEmpty() && pr.added == 1)
    TeacherAnalysisStore.commitImport(dst3, pr)
    check("commit saves with local book id", TeacherAnalysisStore.loadAll(dst3).single().bookId == "LOC")
    val pr2 = TeacherAnalysisStore.previewImport(dst3, TeacherAnalysisExchange.parseText(et)!!.items) { null }
    TeacherAnalysisStore.commitImport(dst3, pr2)
    check("second import adds nothing", pr2.added == 0 && TeacherAnalysisStore.loadAll(dst3).size == 1)
    check("forBook finds imported", TeacherAnalysisStore.forBook(dst3, "فارسی هفتم").single().analyzed)

        Chk.assertNone()
    }
}
