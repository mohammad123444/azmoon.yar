package com.example.quizapp

import org.junit.Test

// اعتبارسنجی خروجی هوش مصنوعی (AiValidate.kt): شمارهٔ صفحهٔ منبع، قالب خراب برچسب‌ها و منبع
class AiValidateTest {
    @Test
    fun pageRefs() {
        Chk.reset()
        check("single", PageRefs.parse("صفحهٔ 14") == PageRef(14, 14))
        check("persian digits", PageRefs.parse("صفحهٔ ۱۴") == PageRef(14, 14))
        check("arabic digits", PageRefs.parse("صفحه ١٤") == PageRef(14, 14))
        check("two pages with و", PageRefs.parse("صفحهٔ 14 و 15") == PageRef(14, 15))
        check("range dash", PageRefs.parse("صفحهٔ 14-16") == PageRef(14, 16))
        check("range تا", PageRefs.parse("صفحه ۱۴ تا ۱۶") == PageRef(14, 16))
        check("list with persian comma", PageRefs.parse("صفحات 3، 5 و 9") == PageRef(3, 9))
        check("short ص", PageRefs.parse("ص ۲۰") == PageRef(20, 20))
        check("ص with colon", PageRefs.parse("ص: 20") == PageRef(20, 20))
        check("latin p.", PageRefs.parse("p. 12") == PageRef(12, 12))
        check("latin page", PageRefs.parse("Page 7") == PageRef(7, 7))
        check("bare number", PageRefs.parse("14") == PageRef(14, 14))
        check("bare numbers", PageRefs.parse("۱۴ و ۱۵") == PageRef(14, 15))
        check("quotes and brackets", PageRefs.parse("«صفحهٔ 14»") == PageRef(14, 14))
        check("chapter number is not a page", PageRefs.parse("فصل 2 صفحهٔ 14") == PageRef(14, 14))
        check("chapter only has no page", PageRefs.parse("فصل 2") == null)
        check("words without number", PageRefs.parse("صفحهٔ اول") == null)
        check("step 3 is not a page", PageRefs.parse("step 3") == null)
        check("blank", PageRefs.parse("  ") == null)
        Chk.assertNone()
    }

    @Test
    fun sourceIssues() {
        Chk.reset()
        val sent = 10..30
        check("ok", SourceCheck.issue("صفحهٔ 14", sent) == null)
        check("ok range edges", SourceCheck.issue("صفحهٔ 10 و 30", sent) == null)
        check("blank is fine", SourceCheck.issue("", sent) == null)
        check("no page", SourceCheck.issue("فصل 2", sent) == SourceIssue.NO_PAGE)
        check("zero", SourceCheck.issue("صفحهٔ 0", sent) == SourceIssue.INVALID)
        check("below range (offset forgotten)", SourceCheck.issue("صفحهٔ 3", sent) == SourceIssue.OUT_OF_RANGE)
        check("above range", SourceCheck.issue("صفحهٔ 31", sent) == SourceIssue.OUT_OF_RANGE)
        check("range partly outside", SourceCheck.issue("صفحهٔ 29-32", sent) == SourceIssue.OUT_OF_RANGE)
        check("reversed range is normalised", SourceCheck.issue("صفحهٔ 20-15", sent) == null)
        check("unknown range: only >= 1 checked", SourceCheck.issue("صفحهٔ 500", null) == null)
        check("unknown range: zero still invalid", SourceCheck.issue("صفحهٔ 0", null) == SourceIssue.INVALID)
        val m = SourceCheck.issues(mapOf(1 to "صفحهٔ 14", 2 to "فصل 2", 3 to "صفحهٔ 99"), sent)
        check("issues map", m == mapOf(2 to SourceIssue.NO_PAGE, 3 to SourceIssue.OUT_OF_RANGE))

        // یک چرخهٔ کامل: پاسخ‌های چسبانده‌شده ← splitSources ← سنجش
        val raw = "1. ب | منبع: صفحهٔ 14\n2. الف | منبع: صفحهٔ 3\n3. ج | منبع: [؟]\n4. د | منبع: فصل ۲"
        val (clean, src) = AiReply.splitSources(raw)
        check("pipeline sources", src.keys == setOf(1, 2, 4))
        check("pipeline issues", SourceCheck.issues(src, sent) == mapOf(2 to SourceIssue.OUT_OF_RANGE, 4 to SourceIssue.NO_PAGE))
        check("pipeline clean has no source", SourceCheck.looksUnparsed(clean).isEmpty())
        Chk.assertNone()
    }

    @Test
    fun unparsedSources() {
        Chk.reset()
        check("english Source: not parsed", SourceCheck.looksUnparsed("1. ب\n2. الف (Source: 14)").size == 1)
        check("english p.", SourceCheck.looksUnparsed("1. ب - p. 14").size == 1)
        check("منبع in the middle", SourceCheck.looksUnparsed("1. ب | منبع: صفحهٔ 14 | بخش: x").size in 0..1)
        check("plain answer is fine", SourceCheck.looksUnparsed("1. ب\n2. الف\n3. پاسخ دربارهٔ صفحهٔ کلید").isEmpty())
        check("math pipes are fine", SourceCheck.looksUnparsed("6. |x| = 3").isEmpty())
        Chk.assertNone()
    }

    @Test
    fun tagReport() {
        Chk.reset()
        val ok = "1. ب | منبع: صفحهٔ 14 | بخش: واژه‌آموزی | نسبت: عین کتاب\n2. الف | بخش: دستور | نسبت: موقعیت تازه\n3. ج | بخش: املا"
        val r1 = TagCheck.analyze(ok)
        check("ok status", r1.status == TagStatus.OK && r1.answers == 3 && r1.tagged == 3 && r1.leftoverLines.isEmpty())

        val none = "1. ب | منبع: صفحهٔ 14\n2. الف\n3. ج"
        check("untagged", TagCheck.analyze(none).status == TagStatus.UNTAGGED)

        val partial = "1. ب | بخش: دستور\n2. الف\n3. ج | نسبت: عین کتاب"
        val r3 = TagCheck.analyze(partial)
        check("partial", r3.status == TagStatus.PARTIAL && r3.tagged == 2 && r3.answers == 3)

        // مدل قالب را عوض کرده: خط‌تیره، علامت مساوی، انگلیسی
        val dash = "1. ب | بخش - دستور\n2. الف | بخش: املا"
        val r4 = TagCheck.analyze(dash)
        check("dash is broken format", r4.status == TagStatus.BROKEN_FORMAT && r4.leftoverLines == listOf(1))
        check("equals sign", TagCheck.analyze("1. ب | نسبت = عین کتاب").status == TagStatus.BROKEN_FORMAT)
        check("english", TagCheck.analyze("1. ب | Part: Grammar | Ratio: verbatim").status == TagStatus.BROKEN_FORMAT)
        check("fullwidth bar", TagCheck.analyze("1. ب ｜ بخش - دستور").status == TagStatus.BROKEN_FORMAT)

        // نباید اشتباه هشدار بدهد
        check("math abs value", TagCheck.analyze("1. |x| = 3\n2. |y| = 4").status == TagStatus.UNTAGGED)
        check("word starting with بخش", TagCheck.analyze("1. ب | بخشی از متن").status == TagStatus.UNTAGGED)
        check("uncertain tags dropped by design", TagCheck.analyze("1. ب | بخش: ؟ | نسبت: ؟").status == TagStatus.UNTAGGED)
        check("empty", TagCheck.analyze("").let { it.status == TagStatus.UNTAGGED && it.answers == 0 })
        check("persian digits count", TagCheck.analyze("۱. ب | بخش: دستور\n۲. الف | بخش: املا").let { it.answers == 2 && it.status == TagStatus.OK })
        Chk.assertNone()
    }
}
