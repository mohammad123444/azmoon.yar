package com.example.quizapp

import org.junit.Assert.assertTrue
import org.junit.Test

// مقایسهٔ آزمونِ ساخته‌شده با تحلیل نمونهٔ معلم (SpecCompare)، جداکردن برچسب «| بخش: ... | نسبت: ...» از پاسخ‌ها (AiReply.splitTags)،
// رفت‌وبرگشت SpecExpect و قانون tagRule در پیام ساخت.
// نسخهٔ JUnit از tools/jvm-tests/T29.kt

private fun parts(vararg p: Pair<String, Int>) = p.toList()

private val SAMPLE = parts("واژه‌آموزی" to 8, "پایان درس" to 6, "کلیدواژه" to 4, "دستور" to 2)

class SpecCompareTest {
    private val failed = ArrayList<String>()
    private fun check(name: String, ok: Boolean) { if (!ok) failed.add(name) }

    @Test
    fun allChecks() {

    // ۱) key و match
    check("key zwnj/space", SpecCompare.key("واژه‌آموزی") == SpecCompare.key("واژه آموزی"))
    check("key arabic yeh/kaf", SpecCompare.key("كلیدواژه") == SpecCompare.key("کلیدواژه") && SpecCompare.key("دستوري") == SpecCompare.key("دستوری"))
    check("key digits and quotes", SpecCompare.key("«بخش ۲»") == "بخش2")
    val names = SAMPLE.map { it.first }
    check("match exact", SpecCompare.match("پایان درس", names) == "پایان درس")
    check("match contains", SpecCompare.match("سوال‌های پایان درس", names) == "پایان درس")
    check("match spacing", SpecCompare.match("واژه آموزی", names) == "واژه‌آموزی")
    check("match unknown", SpecCompare.match("املا", names) == null)
    check("match blank", SpecCompare.match("  ", names) == null)
    check("match too short is not fuzzy", SpecCompare.match("در", names) == null)

    // ۲) compare: توزیع هم‌شکل نمونه
    val same = List(8) { "واژه‌آموزی" } + List(6) { "پایان درس" } + List(4) { "کلیدواژه" } + List(2) { "دستور" }
    val r1 = SpecCompare.compare(SAMPLE, same, 20)!!
    check("same: no warn", !r1.warn && r1.distance < 0.001 && r1.tagged == 20)
    check("same: no flagged rows", r1.flaggedRows.isEmpty())

    // ۳) تناسبی: آزمون ۱۰ سوالی با همان نسبت‌ها هشدار نمی‌دهد
    val half = List(4) { "واژه‌آموزی" } + List(3) { "پایان درس" } + List(2) { "کلیدواژه" } + List(1) { "دستور" }
    val r2 = SpecCompare.compare(SAMPLE, half, 10)!!
    check("proportional: no warn", !r2.warn && r2.distance < 0.001)

    // ۴) فاصلهٔ زیاد: هشدار و سطرهای ناهماهنگ
    val bad = List(3) { "واژه‌آموزی" } + List(12) { "پایان درس" } + List(2) { "کلیدواژه" } + List(3) { "املا" }
    val r3 = SpecCompare.compare(SAMPLE, bad, 20)!!
    check("bad: warn", r3.warn && r3.distance >= SpecCompare.WARN_DISTANCE)
    check("bad: distance 0.45", Math.abs(r3.distance - 0.45) < 0.001)
    check("bad: other row", r3.rows.any { it.name == SpecCompare.OTHER && it.actual == 3 && it.flagged })
    check("bad: missing part flagged", r3.rows.first { it.name == "دستور" }.let { it.actual == 0 && Math.abs(it.expected - 2.0) < 0.001 && it.flagged })
    check("bad: overfull flagged", r3.rows.first { it.name == "پایان درس" }.flagged)

    // ۵) فاصلهٔ کم: دو سوال جابه‌جا هشدار نیست
    val near = List(7) { "واژه‌آموزی" } + List(7) { "پایان درس" } + List(4) { "کلیدواژه" } + List(2) { "دستور" }
    val r4 = SpecCompare.compare(SAMPLE, near, 20)!!
    check("near: no warn", !r4.warn && r4.distance < SpecCompare.WARN_DISTANCE)

    // ۶) داده کافی نیست
    check("too few tagged -> null", SpecCompare.compare(SAMPLE, listOf("واژه‌آموزی", "دستور", "", ""), 4) == null)
    check("blank tags are ignored", SpecCompare.compare(SAMPLE, List(10) { "" }, 10) == null)
    check("empty expected -> null", SpecCompare.compare(emptyList(), same, 20) == null)
    check("expected zero counts -> null", SpecCompare.compare(parts("الف" to 0), same, 20) == null)

    // ۷) سوال بی‌برچسب از مقایسه کنار می‌ماند و total جداست
    val mixed = same.take(10) + List(10) { "" }
    val r5 = SpecCompare.compare(SAMPLE, mixed, 20)!!
    check("untagged excluded", r5.tagged == 10 && r5.total == 20)

    // ۸) نسبت به کتاب: برچسب آزاد با relationOf نگاشت می‌شود
    val rels = parts(TeacherSpec.REL_VERBATIM to 10, TeacherSpec.REL_NEW_SITUATION to 6, TeacherSpec.REL_NEW_DATA to 4)
    val relTags = List(10) { "عین کتاب" } + List(6) { "موقعیت تازه" } + List(4) { "عدد یا داده تازه" }
    val rr1 = SpecCompare.compareRelations(rels, relTags, 20)!!
    check("rel: same -> no warn", !rr1.warn && rr1.tagged == 20)
    val relFree = List(10) { "مستقیم از کتاب" } + List(6) { "کاربرد در موقعیت جدید" } + List(4) { "تغییر عدد" }
    val rr2 = SpecCompare.compareRelations(rels, relFree, 20)!!
    check("rel: free wording mapped", !rr2.warn && rr2.rows.none { it.name == SpecCompare.OTHER })
    val relBad = List(2) { "عین کتاب" } + List(14) { "موقعیت تازه" } + List(4) { "عدد یا داده تازه" }
    val rr3 = SpecCompare.compareRelations(rels, relBad, 20)!!
    check("rel: far from sample -> warn", rr3.warn && rr3.rows.first { it.name == TeacherSpec.REL_VERBATIM }.flagged)

    // ۹) rowText
    check("rowText normal", SpecCompare.rowText(SpecRow("دستور", 2.0, 0, true)) == "دستور: خواسته ≈ 2، موجود 0")
    check("rowText other", SpecCompare.rowText(SpecRow(SpecCompare.OTHER, 0.0, 3, true)) == "${SpecCompare.OTHER}: 3")

    // ۱۰) SpecExpect: رفت‌وبرگشت JSON
    val ex = SpecExpect(SAMPLE, rels)
    val back = SpecExpect.fromJson(ex.toJson())!!
    check("expect roundtrip parts", back.parts == SAMPLE)
    check("expect roundtrip rels", back.relations == rels)
    check("expect bad json", SpecExpect.fromJson("{oops") == null && SpecExpect.fromJson("") == null)
    check("expect empty json", SpecExpect.fromJson("{\"parts\":[],\"rels\":[]}") == null)
    check("expect only parts", SpecExpect.fromJson(SpecExpect(SAMPLE, emptyList()).toJson())!!.relations.isEmpty())

    // ۱۱) AiReply.splitTags: برچسب از متن پاسخ جدا می‌شود
    val answers = """
        1. ب | منبع: صفحهٔ 14 | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. الف | بخش: پایان درس | نسبت: موقعیت تازه | منبع: صفحهٔ 20
        ۳. درست | بخش: «کلیدواژه»
        4. پاسخ کوتاه
        ادامهٔ پاسخ چهار
        | بخش: دستور | نسبت: عین کتاب
        5. ج | نسبت: عدد یا داده تازه
        6. |x| = 3
        7. د | بخش: ؟ | نسبت: ؟
    """.trimIndent()
    val (clean, tags) = AiReply.splitTags(answers)
    check("tags q1", tags[1] == QuestionTag("واژه‌آموزی", "عین کتاب"))
    check("tags q2 (tags before source)", tags[2] == QuestionTag("پایان درس", "موقعیت تازه"))
    check("tags q3 (persian digit, quotes)", tags[3] == QuestionTag("کلیدواژه", ""))
    check("tags q4 (own line)", tags[4] == QuestionTag("دستور", "عین کتاب"))
    check("tags q5 (relation only)", tags[5] == QuestionTag("", "عدد یا داده تازه"))
    check("uncertain tags dropped", tags[7] == null)
    check("no tags for math pipes", tags[6] == null)
    check("clean keeps answers", clean.contains("1. ب | منبع: صفحهٔ 14") && clean.contains("2. الف | منبع: صفحهٔ 20"))
    check("clean has no tag text", !clean.contains("بخش:") && !clean.contains("نسبت:"))
    check("clean keeps math abs value", clean.contains("6. |x| = 3"))
    check("clean keeps continuation line", clean.contains("ادامهٔ پاسخ چهار"))

    // ۱۲) splitTags و splitSources با هم: منبع بعد از برچسب‌ها هم پیدا می‌شود
    val (clean2, src) = AiReply.splitSources(clean)
    check("source after tag strip q1", src[1] == "صفحهٔ 14")
    check("source after tag strip q2", src[2] == "صفحهٔ 20")
    check("answers clean of source", !clean2.contains("منبع"))

    // ۱۳) بدون برچسب: متن دست‌نخورده
    val plain = "1. ب | منبع: صفحهٔ 3\n2. الف"
    val (cp, tp) = AiReply.splitTags(plain)
    check("plain unchanged", cp == plain && tp.isEmpty())

    // ۱۴) tagRule در پیام ساخت
    val spec = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10 | بارم هر سوال: 0.5
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۵ | بخش: پایان درس | نسبت: موقعیت تازه
        """.trimIndent()
    )!!
    val rule = ExamPrompts.tagRule(spec)
    // TeacherSpec.parse نیم‌فاصله را به فاصله تبدیل می‌کند؛ مقایسه با key() هر دو شکل را یکی می‌گیرد
    check("tagRule names parts", rule.contains("«واژه آموزی»") && rule.contains("«پایان درس»"))
    check("tagRule names relations", rule.contains("«${TeacherSpec.REL_VERBATIM}»") && rule.contains("«${TeacherSpec.REL_MIXED}»"))
    check("tagRule has example line", rule.contains("منبع: صفحهٔ 14 | بخش: واژه آموزی | نسبت: ${TeacherSpec.REL_VERBATIM}"))
    check("tagRule honest", rule.contains("راستگو"))
    val bare = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10")!!
    check("tagRule empty without distribution", ExamPrompts.tagRule(bare) == "")
    check("SpecExpect.fromSpec null without distribution", SpecExpect.fromSpec(bare) == null)
    val fe = SpecExpect.fromSpec(spec)!!
    check("SpecExpect.fromSpec parts+rels", fe.parts.size == 2 && fe.relations.size == 2)

    // ۱۵) TeacherSpec.without: «بخش‌هایی که سوال نشود» از توزیع نمونه بیرون می‌رود
    val spec2 = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۵ | بخش: بیشتر بدانیم | نسبت: موقعیت تازه
        3. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۶ | بخش: بیشتر بدانیم | نسبت: عین کتاب
        4. تستی | فصل ۲ درس ۲ | صفحهٔ ۲۰ | بخش: پایان درس | نسبت: عین کتاب
        """.trimIndent()
    )!!
    val w = spec2.without(listOf("بیشتر بدانیم"))
    check("without drops topics", w.topics.size == 2 && w.topics.none { it.part.contains("بیشتر") })
    check("without drops part", w.effectiveParts().none { it.first.contains("بیشتر") } && w.effectiveParts().size == 2)
    check("without drops relation counts", w.relationCounts().sumOf { it.second } == 2)
    check("without keeps original", spec2.topics.size == 4)
    check("without empty skip same object", spec2.without(emptyList()) === spec2)
    check("without no match same object", spec2.without(listOf("املا")) === spec2)
    check("without zwnj/space tolerant", spec2.without(listOf("بیشتر\u200c بدانیم")).topics.size == 2)
    check("without edited parts", spec2.withParts(listOf("واژه آموزی" to 3, "بیشتر بدانیم" to 2)).without(listOf("بیشتر بدانیم")).effectiveParts() == listOf("واژه آموزی" to 3))
    check("tagRule skips skipped part", !ExamPrompts.tagRule(w).contains("بیشتر بدانیم"))
    val p = ExamPrompts.build(10, 0, true, false, false, skip = listOf("بیشتر بدانیم"), spec = spec2)
    check("prompt has ban rule", p.contains("موارد ممنوع") && p.contains("«بیشتر بدانیم»"))
    check("prompt distribution excludes skipped", p.contains("یادآوری: بخش‌های ممنوع"))
    check("prompt without skip has no reminder", !ExamPrompts.build(10, 0, true, false, false, spec = spec2).contains("یادآوری: بخش‌های ممنوع"))

    // ۱۶) TeacherSpec.inPages: نقشهٔ موضوع‌ها به بازهٔ صفحه‌های فرستاده‌شده محدود می‌شود
    check("pageSpans single", TeacherSpec.pageSpans("صفحهٔ ۱۴") == listOf(14..14))
    check("pageSpans list", TeacherSpec.pageSpans("صفحهٔ 14 و 15") == listOf(14..14, 15..15))
    check("pageSpans range dash", TeacherSpec.pageSpans("ص ۱۴-۱۶") == listOf(14..16))
    check("pageSpans range word", TeacherSpec.pageSpans("صفحه‌های 14 تا 16") == listOf(14..16))
    check("pageSpans ignores lesson number before word", TeacherSpec.pageSpans("درس 2 صفحهٔ 30") == listOf(30..30))
    check("pageSpans ignores parenthesis", TeacherSpec.pageSpans("صفحهٔ 30 (درس 2)") == listOf(30..30))
    check("pageSpans unknown", TeacherSpec.pageSpans("[؟]") == null && TeacherSpec.pageSpans("") == null)
    val spec3 = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۱ درس ۱ | صفحهٔ ۵ | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. تستی | فصل ۱ درس ۱ | صفحهٔ ۴۰ | بخش: واژه‌آموزی | نسبت: عین کتاب
        3. تستی | فصل ۲ درس ۲ | صفحهٔ ۴۵ | بخش: پایان درس | نسبت: موقعیت تازه
        4. تستی | فصل ۳ درس ۳ | صفحهٔ ۷۰ | بخش: بیشتر بدانیم | نسبت: عین کتاب
        5. تستی | فصل ۳ درس ۳ | [؟] | بخش: کلیدواژه | نسبت: عین کتاب
        """.trimIndent()
    )!!
    val r = spec3.inPages(1, 50)
    check("inPages drops outside rows", r.topics.size == 4 && r.outsideTopics == 1 && r.pageRange == 1..50)
    check("inPages keeps unknown page", r.topics.any { it.part.contains("کلیدواژه") })
    check("inPages recomputes parts", r.effectiveParts().none { it.first.contains("بیشتر") } && r.effectiveParts().size == 3)
    check("inPages recomputes relations", r.relationCounts().sumOf { it.second } == 4)
    check("inPages narrower", spec3.inPages(40, 45).topics.size == 3 && spec3.inPages(40, 45).outsideTopics == 2)
    check("inPages whole book same object", spec3.inPages(1, 100) === spec3)
    check("inPages bad range same object", spec3.inPages(0, 10) === spec3 && spec3.inPages(50, 10) === spec3)
    check("inPages keeps original", spec3.topics.size == 5 && spec3.pageRange == null)
    val none = spec3.inPages(200, 300)
    check("inPages nothing in range", none.topics.size == 1 && none.outsideTopics == 4)
    val ed = spec3.withParts(listOf("واژه آموزی" to 4, "پایان درس" to 2, "بیشتر بدانیم" to 2, "املا" to 3)).inPages(1, 50)
    check("inPages edited parts scaled", ed.effectiveParts().toMap().let { it["واژه آموزی"] == 4 && it["پایان درس"] == 2 && it["املا"] == 3 && !it.containsKey("بیشتر بدانیم") })
    val ed2 = spec3.withParts(listOf("واژه آموزی" to 4)).inPages(30, 100)
    check("inPages edited parts proportional", ed2.effectiveParts() == listOf("واژه آموزی" to 2))
    check("inPages survives withParts and without", r.withParts(null).pageRange == 1..50 && r.without(listOf("کلیدواژه")).outsideTopics == 1)
    val pp = ExamPrompts.build(10, 0, true, false, false, spec = r)
    check("prompt has page-range reminder", pp.contains("صفحه‌های 1 تا 50") && pp.contains("1 سوالِ نمونه از صفحه‌های بیرون"))
    check("prompt without range has no reminder", !ExamPrompts.build(10, 0, true, false, false, spec = spec3).contains("صفحه‌های بیرون این بازه"))
    val none2 = spec3.withParts(null).let { sp -> TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10\nنقشهٔ موضوع‌ها:\n1. تستی | فصل ۱ | صفحهٔ ۵ | بخش: واژه‌آموزی | نسبت: عین کتاب")!!.inPages(20, 30) }
    check("nothing in range leaves no topics", none2.topics.isEmpty() && none2.outsideTopics == 1)
    check("prompt nothing in range now says style only", ExamPrompts.build(10, 0, true, false, false, spec = none2).let { it.contains("فقط «طرز فکر و شیوهٔ طراحیِ» معلم") && !it.contains("هیچ سوالِ نمونه‌ای از این صفحه‌ها نبود") })
    check("prompt unknown page kept says share", ExamPrompts.build(10, 0, true, false, false, spec = none).contains("سهمشان را بین بخش‌های همین صفحه‌ها"))
    check("tagRule follows range", !ExamPrompts.tagRule(r).contains("بیشتر بدانیم") && ExamPrompts.tagRule(spec3).contains("بیشتر بدانیم"))
    check("SpecExpect follows range", SpecExpect.fromSpec(r)!!.parts.size == 3 && SpecExpect.fromSpec(spec3)!!.parts.size == 4)

    // ۱۷) نمونه‌های سبک معلم: خواندن، ادغام چندسال، پیام ساخت و پیام تحلیل
    val styled = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        جای‌خالی: 5
        ترتیب: جای‌خالی، تستی
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. جای‌خالی | فصل ۲ درس ۱ | صفحهٔ ۱۵ | بخش: پایان درس | نسبت: موقعیت تازه
        نمونه‌های سبک:
        تستی | کدام گزینه دربارهٔ می‌شود درست نیست؟ الف) یک / ب) دو / ج) سه / د) چهار
        2. تستی | کدام‌یک از موارد زیر نادرست است؟ الف) آ / ب) ب / ج) پ / د) ت
        جای‌خالی | جاهای خالی را کامل کنید: ........... مرکز سلول است.
        تستی | سومین سوال نمونه برای تست سقف سه‌تایی؟ الف) ۱ / ب) ۲ / ج) ۳ / د) ۴
        تستی | چهارمین سوال نمونه که باید کنار گذاشته شود؟ الف) ۱ / ب) ۲ / ج) ۳ / د) ۴
        تشریحی | کوتاه
        سختی: متوسط
        """.trimIndent()
    )!!
    check("style parsed per type cap", styled.styleSamples.count { it.type == SpecType.TEST } == 3 && styled.styleSamples.count { it.type == SpecType.BLANK } == 1)
    check("style short text ignored", styled.styleSamples.none { it.type == SpecType.ESSAY })
    check("style keeps zwnj and numbering stripped", styled.styleSamples.first().text.startsWith("کدام گزینه دربارهٔ می\u200cشود") && styled.styleSamples[1].text.startsWith("کدام\u200cیک"))
    check("style keeps options", styled.styleSamples.first().text.contains("الف) یک / ب) دو / ج) سه / د) چهار"))
    check("style does not become topics", styled.topics.size == 2)
    check("style ends at key line", styled.difficulty == "متوسط")
    check("style summary line", styled.summaryLines().any { it.startsWith("نمونهٔ سبک معلم:") && it.contains("تستی 3") })
    check("old spec has no style", spec3.styleSamples.isEmpty() && spec3.summaryLines().none { it.contains("نمونهٔ سبک") })
    check("style survives inPages/withParts/without", styled.inPages(1, 14).styleSamples.size == 4 && styled.withParts(null).styleSamples.size == 4 && styled.without(listOf("پایان درس")).styleSamples.size == 4)
    val sp1 = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10\nنمونه‌های سبک:\nتستی | سوال سال اول شماره یک؟ الف) ۱ / ب) ۲\nتستی | سوال سال اول شماره دو؟ الف) ۱ / ب) ۲\nتستی | سوال سال اول شماره سه؟ الف) ۱ / ب) ۲")!!
    val sp2 = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 12\nنمونه‌های سبک:\nتستی | سوال سال دوم شماره یک؟ الف) ۱ / ب) ۲\nتستی | سوال سال دوم شماره دو؟ الف) ۱ / ب) ۲")!!
    val mg = TeacherSpec.merge(listOf(sp1, sp2))!!
    check("merge interleaves years and caps", mg.styleSamples.size == 3 && mg.styleSamples[0].text.contains("سال اول") && mg.styleSamples[1].text.contains("سال دوم") && mg.styleSamples[2].text.contains("سال اول"))
    val bp = ExamPrompts.build(10, 0, true, false, false, spec = styled)
    check("prompt has style block", bp.contains("نمونه‌های سبکِ معلم") && bp.contains("1) کدام گزینه دربارهٔ می\u200cشود") && bp.contains("فقط سبک را بگیر"))
    check("prompt style only for active types", !ExamPrompts.build(10, 0, true, false, false, spec = styled).contains("........... مرکز سلول"))
    check("prompt style includes blank when active", ExamPrompts.build(10, 0, true, false, false, blank = 5, spec = styled).contains("........... مرکز سلول"))
    check("prompt without style has no block", !ExamPrompts.build(10, 0, true, false, false, spec = spec3).contains("نمونه‌های سبکِ معلم"))
    val ap = ExamPrompts.analyzeSample(10, 3)
    check("analysis asks style samples", ap.contains("نمونه‌های سبک:") && ap.contains("نوع | متن سوال") && ap.contains("حداکثر 3"))
    check("analysis example parses", TeacherSpec.parse(ap.substringAfter("```\n").substringBefore("```"))?.styleSamples?.size == 2)

    // ۱۸) توصیف سبک نوشتن هر نوع («سبک تستی: ...»)
    val noted = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        جای‌خالی: 5
        درست‌نادرست: 4
        ترتیب: جای‌خالی، تستی
        سبک تستی: صورت سوال بیشتر «کدام گزینه ... ؟»، حدود 20 درصد منفی؛ گزینه‌ها هم‌طول | بدون «همهٔ موارد»
        سبک جای‌خالی: یک جای خالی روی اصطلاح اصلیِ جملهٔ کتاب
        سبک تشریحی: کوتاه
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
        سبک درست‌نادرست: جملهٔ نادرست با عوض کردن یک واژه ساخته می‌شود؛ نیمی درست نیمی نادرست
        نمونه‌های سبک:
        تستی | کدام گزینه دربارهٔ می‌شود درست نیست؟ الف) یک / ب) دو / ج) سه / د) چهار
        سبک جای‌خالی: این سطر نباید نمونه حساب شود | تستی
        """.trimIndent()
    )!!
    check("notes parsed per type", noted.styleNotes[SpecType.TEST]!!.startsWith("صورت سوال بیشتر") && noted.styleNotes[SpecType.BLANK] != null && noted.styleNotes[SpecType.TF]!!.startsWith("جملهٔ نادرست"))
    check("notes keep zwnj", noted.styleNotes[SpecType.TEST]!!.contains("هم\u200cطول") && noted.styleNotes[SpecType.TF]!!.contains("می\u200cشود"))
    check("notes keep pipe in text", noted.styleNotes[SpecType.TEST]!!.contains("| بدون"))
    check("notes short ignored", !noted.styleNotes.containsKey(SpecType.ESSAY))
    check("notes after topics not topics", noted.topics.size == 1)
    check("notes line not a sample", noted.styleSamples.size == 1)
    check("notes later blank line overrides", noted.styleNotes[SpecType.BLANK]!!.contains("این سطر نباید"))
    check("notes summary line", noted.summaryLines().any { it.startsWith("سبک نوشتن:") && it.contains("تستی") && it.contains("جای‌خالی") })
    check("old spec has no notes", spec3.styleNotes.isEmpty() && spec3.summaryLines().none { it.startsWith("سبک نوشتن") })
    check("notes survive derive", noted.inPages(1, 20).styleNotes.size == noted.styleNotes.size && noted.without(listOf("املا")).styleNotes.size == noted.styleNotes.size && noted.withParts(null).styleNotes.size == noted.styleNotes.size)
    val n1 = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10\nسبک تستی: همیشه منفی نیست و گزینه‌ها بلند")!!
    val n2 = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 12\nسبک تستی: گزینه‌ها کوتاه و دو کلمه‌ای")!!
    val n3 = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 12\nسبک تستی: همیشه منفی نیست و گزینه‌ها بلند")!!
    check("merge notes distinct two", TeacherSpec.merge(listOf(n1, n2))!!.styleNotes[SpecType.TEST]!!.contains(" / "))
    check("merge notes dedupe same", !TeacherSpec.merge(listOf(n1, n3))!!.styleNotes[SpecType.TEST]!!.contains(" / "))
    val np = ExamPrompts.build(10, 0, true, false, false, blank = 5, spec = noted)
    check("prompt has style notes for active types", np.contains("سبک نوشتنِ معلم برای هر نوع") && np.contains("جای‌خالی: این سطر نباید") && np.contains("تستی: صورت سوال بیشتر"))
    check("prompt notes skip inactive types", !np.contains("جملهٔ نادرست با عوض کردن"))
    check("prompt without notes has no block", !ExamPrompts.build(10, 0, true, false, false, spec = spec3).contains("سبک نوشتنِ معلم برای هر نوع"))
    val ap2 = ExamPrompts.analyzeSample(10, 3)
    check("analysis asks style notes", ap2.contains("سبک نوشتن هر نوع") && ap2.contains("سبک تستی:") && ap2.contains("سبک جای‌خالی:"))
    check("analysis example parses notes", TeacherSpec.parse(ap2.substringAfter("```\n").substringBefore("```"))?.styleNotes?.size == 2)

    // ۱۹) آمار تستی‌ها (سوال منفی و «همهٔ موارد/هیچ‌کدام») و سنجش سبک تستیِ آزمونِ ساخته‌شده
    val num = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        سوال منفی تستی: 20 درصد
        همهٔ موارد یا هیچ‌کدام: 10 درصد
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۱ اعداد منفی | صفحهٔ ۵ | بخش: متن درس | نسبت: عین کتاب
        2. تستی | فصل ۱ | صفحهٔ ۶ | بخش: متن درس | نسبت: عین کتاب
        سوال منفی تستی: 30 درصد
        """.trimIndent()
    )!!
    check("pct parsed (last wins)", num.negativePct == 30 && num.allNonePct == 10 && num.counts[SpecType.TEST] == 10)
    check("pct line not a count", num.counts.size == 1)
    check("math topic row with negative word still a topic", num.topics.size == 2)
    check("pct in summary", num.summaryLines().any { it.contains("منفی 30٪") && it.contains("همهٔ موارد/هیچ‌کدام 10٪") })
    check("old spec has no pct", spec3.negativePct == null && spec3.allNonePct == null)
    check("pct survives derive", num.inPages(1, 5).negativePct == 30 && num.withParts(null).allNonePct == 10 && num.without(listOf("املا")).negativePct == 30)
    val pa = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10\nسوال منفی تستی: 20 درصد")!!
    val pb = TeacherSpec.parse("مشخصات آزمون معلم\nتستی: 10\nسوال منفی تستی: 40 درصد\nهمهٔ موارد یا هیچ‌کدام: 10 درصد")!!
    val pm = TeacherSpec.merge(listOf(pa, pb))!!
    check("merge pct averages", pm.negativePct == 30 && pm.allNonePct == 10)
    val exp19 = SpecExpect.fromSpec(pb)!!
    check("SpecExpect pct only", exp19.parts.isEmpty() && exp19.negPct == 40 && exp19.allNonePct == 10)
    val rt = SpecExpect.fromJson(exp19.toJson())!!
    check("SpecExpect pct json roundtrip", rt.negPct == 40 && rt.allNonePct == 10)
    check("SpecExpect old json no pct", SpecExpect.fromJson("{\"parts\":[[\"الف\",2]],\"rels\":[]}")!!.negPct == null)
    check("isNegativeStem", SpecCompare.isNegativeStem("کدام گزینه نادرست است؟") && SpecCompare.isNegativeStem("همهٔ موارد به‌جز ... درست‌اند") && SpecCompare.isNegativeStem("کدام مورد جزو ... نیست؟") && !SpecCompare.isNegativeStem("کدام گزینه درست است؟"))
    check("hasAllNone", SpecCompare.hasAllNone(listOf("الف", "همهٔ موارد")) && SpecCompare.hasAllNone(listOf("هیچ‌کدام", "x")) && !SpecCompare.hasAllNone(listOf("الف", "ب")))
    fun q(stem: String, c: Int, vararg o: String) = Triple(stem, o.toList(), c)
    val pos = (1..8).map { q("کدام گزینه درست است؟", 0, "x", "yy", "zz", "ww") }
    check("styleStats needs 5 tests", SpecCompare.styleStats(pos.take(4)) == null && SpecCompare.styleStats(pos.take(5)) != null)
    val st = SpecCompare.styleStats(
        (1..5).map { q("کدام گزینه نادرست است؟", 1, "ab", "cd", "ef", "همهٔ موارد") } + (1..5).map { q("کدام درست است؟", 2, "abcd", "cd", "abcdefgh", "xy") }
    )!!
    check("styleStats counts", st.tests == 10 && st.negative == 5 && st.allNone == 5 && st.longestCorrect == 5)
    val f1 = SpecCompare.styleFindings(st, SpecExpect(emptyList(), emptyList(), 50, 50))
    check("styleFindings ok when close", f1.size == 2 && f1.none { it.warn })
    val f2 = SpecCompare.styleFindings(st, SpecExpect(emptyList(), emptyList(), 10, 50))
    check("styleFindings warns on negative gap", f2.first().warn && f2.first().text.contains("نمونه ≈ 10٪") && f2.first().text.contains("موجود 50٪") && !f2[1].warn)
    val longAll = SpecCompare.styleStats((1..8).map { q("کدام درست است؟", 0, "abcdefgh", "cd", "ef", "xy") })!!
    val f3 = SpecCompare.styleFindings(longAll, null)
    check("styleFindings warns when correct always longest", f3.size == 1 && f3[0].warn && f3[0].text.contains("بلندترین"))
    check("styleFindings quiet without data", SpecCompare.styleFindings(null, exp19).isEmpty() && SpecCompare.styleFindings(SpecCompare.styleStats(pos), null).isEmpty())
    check("styleFindings small gap tolerated", SpecCompare.styleFindings(SpecCompare.styleStats((1..5).map { q("کدام نادرست است؟", 1, "ab", "cd", "ef", "gh") } + (1..5).map { q("کدام درست است؟", 1, "ab", "cd", "ef", "gh") }), SpecExpect(emptyList(), emptyList(), 30, null)).none { it.warn })
    val bp2 = ExamPrompts.build(10, 0, true, false, false, spec = num)
    check("prompt has test stats", bp2.contains("آمار سبکِ تستی‌های نمونه") && bp2.contains("حدود 30 درصدِ تستی‌ها") && bp2.contains("بلندترین گزینه نکن"))
    check("prompt stats skipped without tests", !ExamPrompts.build(0, 0, true, false, false, blank = 5, spec = num.let { TeacherSpec.parse("مشخصات آزمون معلم\nجای‌خالی: 5\nسوال منفی تستی: 20 درصد")!! }).contains("آمار سبکِ تستی‌های نمونه"))
    check("prompt without pct has no stats", !ExamPrompts.build(10, 0, true, false, false, spec = spec3).contains("آمار سبکِ تستی‌های نمونه"))
    val ap3 = ExamPrompts.analyzeSample(10, 3)
    check("analysis asks pct lines", ap3.contains("سوال منفی تستی") && ap3.contains("همهٔ موارد یا هیچ‌کدام"))
    check("analysis example parses pct", TeacherSpec.parse(ap3.substringAfter("```\n").substringBefore("```")).let { it?.negativePct == 20 && it.allNonePct == 0 })

    // ۲۰) نمونه از فصل‌های دیگر: فقط شیوه می‌ماند (toStyleOnly / forRange / inPages بدون سطرِ باقی‌مانده)
    val ch12 = TeacherSpec.parse(
        """
        مشخصات آزمون معلم
        تستی: 10
        جای‌خالی: 5
        نقشهٔ موضوع‌ها:
        1. تستی | فصل ۱ درس ۱ | صفحهٔ ۱۰ | بخش: واژه‌آموزی | نسبت: عین کتاب
        2. تستی | فصل ۱ درس ۲ | صفحهٔ ۲۰ | بخش: پایان درس | نسبت: موقعیت تازه
        3. جای‌خالی | فصل ۲ درس ۳ | صفحهٔ ۳۰ | بخش: واژه‌آموزی | نسبت: عین کتاب
        4. تستی | فصل ۲ درس ۳ | صفحهٔ ۴۰ | بخش: پایان درس | نسبت: عدد یا داده تازه
        سوال منفی تستی: 20 درصد
        نمونه‌های سبک:
        تستی | کدام گزینه درست است؟ الف) ۱ / ب) ۲ / ج) ۳ / د) ۴
        """.trimIndent()
    )!!
    check("sampleCoverage", ch12.sampleCoverage() == 10..40 && spec3.sampleCoverage() == 5..70)
    val far = ch12.inPages(100, 150)
    check("inPages nothing left is styleOnly", far.styleOnly && far.topics.isEmpty() && far.outsideTopics == 4 && far.pageRange == 100..150)
    check("styleOnly keeps parts", far.effectiveParts().associate { SpecCompare.key(it.first) to it.second }.let { it[SpecCompare.key("واژه‌آموزی")] == 2 && it[SpecCompare.key("پایان درس")] == 2 })
    check("styleOnly keeps relations", far.relationCounts().sumOf { it.second } == 4 && far.relationCounts().any { it.first == TeacherSpec.REL_NEW_DATA })
    check("styleOnly keeps style and pct", far.styleSamples.size == 1 && far.negativePct == 20 && far.counts == ch12.counts)
    check("styleOnly no topic map line", far.summaryLines().none { it.startsWith("نقشهٔ موضوع‌ها") } && far.summaryLines().any { it.startsWith("بخش‌های کتاب") })
    check("styleOnly survives without and withParts(null)", far.without(listOf("پایان درس")).effectiveParts().none { it.first == "پایان درس" } && far.withParts(null).effectiveParts().size == 2 && far.without(listOf("پایان درس")).relationCounts().size == far.relationCounts().size)
    check("styleOnly keeps edited parts", ch12.withParts(listOf("واژه‌آموزی" to 5, "املا" to 1)).inPages(100, 150).effectiveParts() == listOf("واژه‌آموزی" to 5, "املا" to 1))
    check("toStyleOnly idempotent", far.toStyleOnly(1, 5) === far && far.inPages(1, 5) === far)
    check("SpecExpect from styleOnly", SpecExpect.fromSpec(far)!!.let { it.parts.size == 2 && it.relations.sumOf { r -> r.second } == 4 })
    // forRange: خودکار بر پایهٔ پوشش نمونه
    check("forRange auto whole book is styleOnly", ch12.forRange(1, 150).styleOnly)
    check("forRange auto same chapters keeps map", ch12.forRange(1, 45).let { !it.styleOnly && it.topics.size == 4 })
    check("forRange auto narrower range uses inPages", ch12.forRange(15, 35).let { !it.styleOnly && it.topics.size == 2 && it.outsideTopics == 2 })
    check("forRange auto far range styleOnly", ch12.forRange(100, 150).styleOnly)
    check("forRange override true", ch12.forRange(1, 45, true).styleOnly)
    check("forRange override false keeps whole-book map", ch12.forRange(1, 150, false) === ch12)
    check("forRange bad range same object", ch12.forRange(0, 10) === ch12 && ch12.forRange(50, 10) === ch12)
    // پیام ساخت
    val fp = ExamPrompts.build(10, 0, true, false, false, blank = 5, spec = ch12.forRange(100, 150))
    check("prompt styleOnly reminder", fp.contains("یادآوری مهم") && fp.contains("صفحه‌های 100 تا 150") && fp.contains("از فصل‌ها یا صفحه‌های دیگرِ کتاب") && fp.contains("خودت از مطلبِ همین فایل انتخاب کن"))
    check("prompt styleOnly has no topic distribution", !fp.contains("توزیع موضوعیِ نمونه") && !fp.contains("طبق «نقشهٔ موضوع‌ها» باشد"))
    check("prompt styleOnly keeps parts and relations", fp.contains("بخش‌های کتابِ نمونه") && fp.contains("نسبت سوال‌های نمونه با کتاب"))
    check("prompt styleOnly tag rule keeps part names", SpecCompare.key(ExamPrompts.tagRule(ch12.forRange(100, 150))).contains(SpecCompare.key("واژه‌آموزی")))
    check("prompt same chapters has topic distribution", ExamPrompts.build(10, 0, true, false, false, spec = ch12.forRange(1, 45)).contains("توزیع موضوعیِ نمونه"))
        assertTrue("بررسی‌های ناموفق: $failed", failed.isEmpty())
    }
}
