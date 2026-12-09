package com.example.quizapp

// مقایسهٔ آزمونِ ساخته‌شده با تحلیل نمونهٔ معلم (SpecCompare)، جداکردن برچسب «| بخش: ... | نسبت: ...» از پاسخ‌ها (AiReply.splitTags)،
// رفت‌وبرگشت SpecExpect و قانون tagRule در پیام ساخت.
// کامپایل با: AiReply.kt QuestionParser.kt TeacherSpec.kt SpecCompare.kt ExamPrompts.kt (و وابستگی‌های آن‌ها) + Harness.kt

private fun parts(vararg p: Pair<String, Int>) = p.toList()

private val SAMPLE = parts("واژه‌آموزی" to 8, "پایان درس" to 6, "کلیدواژه" to 4, "دستور" to 2)

fun main(args: Array<String>) {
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

    println("T29: passes=$passes failures=$failures")
    if (failures > 0) System.exit(1)
}
