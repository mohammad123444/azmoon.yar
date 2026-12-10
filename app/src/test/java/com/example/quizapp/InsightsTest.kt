package com.example.quizapp

import org.junit.Test
private fun ex(id: String, d: String, vararg s: Pair<String, Double>) = GExam(id, d, "", 20.0, mapOf(*s))

// نسخهٔ JUnit از tools/jvm-tests/_ins_tmp.kt
class InsightsTest {
    @Test
    fun allChecks() {
        Chk.reset()
    val st = listOf("a","b","c","d","e","f","g","h").map { GStudent(it, "دانش‌آموز $it") }
    // a: 18,16,13 (افت پیاپی)   b: 15,15,15   c: 12,9,7 (افت و زیر ۱۰)  d: 19,19,20   e:8,8,8 f:14,13,15 g:10,11,12 h:16,17,17
    val m1 = ex("e1","1405/08/01","a" to 18.0,"b" to 15.0,"c" to 12.0,"d" to 19.0,"e" to 8.0,"f" to 14.0,"g" to 10.0,"h" to 16.0)
    val m2 = ex("e2","1405/08/15","a" to 16.0,"b" to 15.0,"c" to 9.0,"d" to 19.0,"e" to 8.0,"f" to 13.0,"g" to 11.0,"h" to 17.0)
    val m3 = ex("e3","1405/09/01","a" to 13.0,"b" to 15.0,"c" to 7.0,"d" to 20.0,"e" to 8.0,"f" to 15.0,"g" to 12.0,"h" to 17.0)
    val math = GSubject("m","ریاضی", listOf(m3, m1, m2)) // ترتیب نامرتب عمداً
    val cls = GClass("c1","1405","مدرسه","هشتم","ب", GradeData(st, listOf(math)))
    val r = Insights.report(cls, null, null)!!
    println(r.verdict); println(r.scopeText)
    check("scored 8", r.scored == 8)
    check("top3 = d,h,f? by avg", r.top.map { it.studentId }.toSet().size == 3 && r.top.first().studentId == "d")
    check("bottom3 includes e,c", r.bottom.map { it.studentId }.containsAll(listOf("e","c")))
    check("bottom 3", r.bottom.size == 3 && r.top.size == 3 && r.mid.size == 2)
    check("bottom last is c or e", r.ranked.last().studentId in setOf("c","e"))
    check("hist sum", r.histogram.sum() == 8)
    val rm = Insights.report(cls, "m", "e3")!!
    check("exam scope avg", rm.average == GradeStore.round2((13+15+7+20+8+15+12+17)/8.0))
    check("trend a = -3", rm.ranked.first { it.studentId == "a" }.trend == -3.0)
    check("trend d = +1", rm.ranked.first { it.studentId == "d" }.trend == 1.0)
    check("bars sorted by date", Insights.report(cls,"m",null)!!.bars.map { it.count } == listOf(8,8,8) && Insights.report(cls,"m",null)!!.bars[0].value == GradeStore.round2((18+15+12+19+8+14+10+16)/8.0))
    val risks = Insights.atRisk(cls)
    println(risks.joinToString { it.name + ":" + it.chain + ":" + it.headline })
    check("risk: a and c only", risks.map { it.studentId }.toSet() == setOf("a","c"))
    check("c is severe, first", risks.first().studentId == "c" && risks.first().severe)
    check("a streak not failing", risks.first { it.studentId=="a" }.let { it.streak && !it.failing && it.drop == 5.0 })
    check("chain a", risks.first { it.studentId=="a" }.chain == "۱۸ ← ۱۶ ← ۱۳")
    // کلاس کوچک
    val small = GClass("c2","","","","", GradeData(st.take(3), listOf(GSubject("m","ریاضی", listOf(ex("e1","1405/01/01","a" to 10.0,"b" to 15.0,"c" to 20.0))))))
    val rs = Insights.report(small, null, null)!!
    check("small: 1 top 1 mid 1 bottom", rs.top.size==1 && rs.mid.size==1 && rs.bottom.size==1 && rs.top[0].studentId=="c")
    val one = GClass("c3","","","","", GradeData(st.take(1), listOf(GSubject("m","ریاضی", listOf(ex("e1","1405/01/01","a" to 10.0))))))
    val ro = Insights.report(one, null, null)!!
    check("one student: top only", ro.top.size==1 && ro.bottom.isEmpty())
    check("empty scope null", Insights.report(cls, "m", "zzz")!!.scored == 8) // نامعتبر ← همهٔ آزمون‌ها
    check("no scores -> null", Insights.report(GClass("x","","","","",GradeData(st, emptyList())), null, null) == null)
    // فصل‌ها + صبح‌نامه + تقویتی
    // سازندهٔ نتیجه با امضای فعلیِ StudentResult (اثرانگشت، آزمون، نام دانش‌آموز، مدت، زمان پایان، نمرهٔ گزارش‌شده)
    fun sres(book: String, chap: String, who: String, at: Long, order: List<Int>, chosen: List<Int>) =
        StudentResult("fp", book, chap, "آزمون", who, order, chosen, 0, at, 0, 0)
    fun res(book: String, chap: String, sid: String, exId: String, at: Long, chosen: List<Int>) =
        StoredResult(sres(book, chap, sid, at, listOf(0,1,2), chosen), at, reg = GradeStore.GradeRef("c1","m",exId,sid,sid,0.0,at))
    val now = 10_000_000_000L
    val rr = listOf(
        res("ریاضی","فصل ۴","e","e1",now-1000,listOf(0,0,0)), res("ریاضی","فصل ۴","c","e2",now-2000,listOf(0,0,0)),
        res("ریاضی","فصل ۴","a","e2",now-3000,listOf(0,0,0)),
        res("ریاضی","فصل ۵","d","e3",now-4000,listOf(0,0,0)), res("ریاضی","فصل ۵","h","e3",now-5000,listOf(0,0,0)), res("ریاضی","فصل ۵","b","e3",now-6000,listOf(0,0,0)),
        StoredResult(sres("ریاضی","فصل ۴","old", now - 99L*24*3600*1000, listOf(0), listOf(0)), now - 99L*24*3600*1000)
    )
    val cs = Insights.chapterStats(rr, listOf(cls))
    println(cs.joinToString { it.label + "=" + it.average + "/" + it.count })
    check("chapter 4 avg = (8+9+16)/3 = 11", cs.first().chapter == "فصل ۴" && cs.first().average == 11.0 && cs.first().count == 3)
    check("weak only ch4", cs.filter { Insights.isWeak(it) }.map { it.chapter } == listOf("فصل ۴"))
    val b = Insights.brief(listOf(cls), rr, now)
    check("brief pending 1", b.pending == 1)
    check("brief week 6", b.newThisWeek == 6)
    check("brief weak 1", b.weakChapters.size == 1 && b.weakChapters[0].className.contains("هشتم"))
    check("brief risk 2, severe 1", b.riskStudents == 2 && b.severeStudents == 1)
    // آزمون تقویتی فردی
    val exam = Exam("آزمون ۱", listOf(
        Question("س۱", "", options = listOf("x","y"), correct = 0), Question("س۲", "", options = listOf("x","y"), correct = 1),
        Question("س۳", "", options = listOf("x","y"), correct = 0)), chapter = "فصل ۴")
    val sr = listOf(StoredResult(StudentResult(SessionLogic.fingerprint(exam), "ریاضی", "فصل ۴", "آزمون ۱", "c", listOf(0,1,2), listOf(0,0,-1), 0, 5L, 0, 0), 5L, reg = GradeStore.GradeRef("c1","m","e1","c","c",9.0,5L)))
    val picks = Insights.wrongQuestionsFor("c", sr, { "ریاضی" to exam })
    check("wrong = س۲ و س۳", picks.map { it.question.q } == listOf("س۲","س۳"))
    val rem = Insights.individualRemedial("علی", picks, 1L)!!
    check("remedial title/book/chapter", rem.second.title == "تقویتی فردی: علی" && rem.first == "ریاضی" && rem.second.chapter == "فصل ۴" && rem.second.questions.all { it.id.isEmpty() && it.addedAt == 1L })
    check("no wrong -> null", Insights.individualRemedial("x", emptyList(), 1L) == null)

    // ---- کارنامه ----
    val cardRes = listOf(res("ریاضی","فصل ۴","c","e2",now-1000,listOf(0,0,0)), res("ریاضی","فصل ۵","h","e3",now-1000,listOf(0,0,0)))
    val kc = ReportCards.card(cls, "c", cardRes, showRank = true, teacherNote = "یادداشت معلم")!!
    println(kc.message)
    check("card overall = avg(12,9,7)", kc.overall == GradeStore.round2((12+9+7)/3.0))
    check("card rank last-ish", kc.rank == 7 && kc.classSize == 8)
    check("card points 3 ordered", kc.points.size == 3 && kc.points.map { it.score } == listOf(12.0, 9.0, 7.0))
    check("card weakness has math", kc.weaknesses.contains("ریاضی") && kc.weaknesses.any { it.contains("فصل ۴") })
    check("card trend unknown (<4 exams)", kc.trend == ReportCards.TrendKind.UNKNOWN)
    check("card note appended", kc.message.endsWith("یادداشت معلم"))
    check("no rank when hidden", ReportCards.card(cls, "c", cardRes, false, "")!!.rank == null)
    val kd = ReportCards.card(cls, "d", emptyList(), true, "")!!
    check("d strong math, rank 1", kd.strengths == listOf("ریاضی") && kd.rank == 1 && kd.weaknesses.isEmpty())
    check("unknown student null", ReportCards.card(cls, "zz", emptyList(), true, "") == null)
    check("trend up", ReportCards.trendOf(listOf(10.0,10.0,10.0,14.0,14.0,14.0)) == ReportCards.TrendKind.UP)
    check("trend down", ReportCards.trendOf(listOf(16.0,16.0,16.0,12.0,12.0,12.0)) == ReportCards.TrendKind.DOWN)
    check("trend steady", ReportCards.trendOf(listOf(15.0,15.0,15.0,15.5,15.0,15.0)) == ReportCards.TrendKind.STEADY)
        Chk.assertNone()
    }
}
