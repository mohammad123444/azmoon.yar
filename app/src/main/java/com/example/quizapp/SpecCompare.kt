package com.example.quizapp

import org.json.JSONArray
import org.json.JSONObject

/** برچسبی که هوش مصنوعی کنار پاسخ هر سوالِ ساخته‌شده می‌نویسد: «| بخش: واژه‌آموزی | نسبت: عین کتاب» */
data class QuestionTag(val part: String = "", val relation: String = "") {
    val isEmpty: Boolean get() = part.isBlank() && relation.isBlank()
}

/** یک سطر مقایسه: خواسته‌شده (از تحلیل نمونه، تناسبی) و موجود (در آزمون ساخته‌شده) */
data class SpecRow(val name: String, val expected: Double, val actual: Int, val flagged: Boolean)

/** نتیجهٔ مقایسهٔ یک توزیع (بخش‌های کتاب یا نسبت به کتاب) */
data class SpecDistResult(
    /** سوال‌هایی که برچسب داشتند و در مقایسه آمدند */
    val tagged: Int,
    /** کل سوال‌های آزمون */
    val total: Int,
    val rows: List<SpecRow>,
    /** سهمی از سوال‌ها که باید جابه‌جا شود تا توزیع به نمونه برسد (۰ تا ۱) */
    val distance: Double,
    val warn: Boolean
) {
    val flaggedRows: List<SpecRow> get() = rows.filter { it.flagged }
}

/** خواسته‌شدهٔ ذخیره‌شده هنگام ارسال: توزیع بخش‌ها و نسبت‌ها در تحلیل نمونه */
class SpecExpect(
    val parts: List<Pair<String, Int>>, val relations: List<Pair<String, Int>>,
    /** سهم (درصد) تستی‌های منفی و تستی‌های دارای «همهٔ موارد/هیچ‌کدام» در نمونه؛ null = گفته نشده */
    val negPct: Int? = null, val allNonePct: Int? = null
) {
    fun isEmpty(): Boolean = parts.isEmpty() && relations.isEmpty() && negPct == null && allNonePct == null

    fun toJson(): String {
        fun arr(l: List<Pair<String, Int>>) = JSONArray().also { a -> l.forEach { a.put(JSONArray().put(it.first).put(it.second)) } }
        val o = JSONObject().put("parts", arr(parts)).put("rels", arr(relations))
        negPct?.let { o.put("neg", it) }
        allNonePct?.let { o.put("allnone", it) }
        return o.toString()
    }

    companion object {
        fun fromSpec(spec: TeacherSpec?): SpecExpect? {
            if (spec == null) return null
            val e = SpecExpect(spec.effectiveParts(), spec.relationCounts(), spec.negativePct, spec.allNonePct)
            return if (e.isEmpty()) null else e
        }

        fun fromJson(raw: String): SpecExpect? {
            if (raw.isBlank()) return null
            return try {
                val o = JSONObject(raw)
                fun list(key: String): List<Pair<String, Int>> {
                    val a = o.optJSONArray(key) ?: return emptyList()
                    val out = ArrayList<Pair<String, Int>>()
                    for (i in 0 until a.length()) {
                        val p = a.optJSONArray(i) ?: continue
                        val n = p.optString(0)
                        val c = p.optInt(1)
                        if (n.isNotBlank() && c > 0) out.add(n to c)
                    }
                    return out
                }
                SpecExpect(
                    list("parts"), list("rels"),
                    if (o.has("neg")) o.optInt("neg") else null, if (o.has("allnone")) o.optInt("allnone") else null
                ).takeIf { !it.isEmpty() }
            } catch (e: Exception) {
                null
            }
        }
    }
}

/**
 * «خواسته‌شده»ای که همراه آزمونِ ساخته‌شده ذخیره می‌شود (تا ۴۸ ساعتِ تنظیمات محدود نباشد و در پشتیبان بیاید):
 * توزیع بخش‌ها و نسبت‌ها و سبک تستی‌ها در تحلیل نمونه، و تعدادِ خواسته‌شدهٔ هر نوع سوال [تستی، جای‌خالی، درست/نادرست، تشریحی].
 * برچسب هر سوال (بخش و نسبت) روی خودِ سوال ذخیره می‌شود (Question.tag). فقط برای معلم است و برای دانش‌آموز فرستاده نمی‌شود.
 */
class SimRecord(
    val expect: SpecExpect?,
    /** تعدادِ خواسته‌شده: [تستی، جای‌خالی، درست/نادرست، تشریحی]؛ null = گفته نشده */
    val counts: List<Int>?,
    /** زمان ارسال به هوش مصنوعی (میلی‌ثانیه) */
    val at: Long = 0L
) {
    fun isEmpty(): Boolean = (expect == null || expect.isEmpty()) && counts == null

    fun toJson(): JSONObject {
        val o = JSONObject()
        expect?.takeIf { !it.isEmpty() }?.let { o.put("e", JSONObject(it.toJson())) }
        counts?.let { o.put("n", JSONArray(it)) }
        if (at > 0L) o.put("at", at)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject?): SimRecord? {
            if (o == null) return null
            return try {
                val e = o.optJSONObject("e")?.let { SpecExpect.fromJson(it.toString()) }
                val n = o.optJSONArray("n")?.let { a -> (0 until a.length()).map { a.optInt(it) } }?.takeIf { it.size == 4 }
                SimRecord(e, n, o.optLong("at", 0L)).takeIf { !it.isEmpty() }
            } catch (ex: Exception) {
                null
            }
        }
    }
}

object SpecCompare {
    /** هشدار وقتی بیش از این سهم از سوال‌ها باید جابه‌جا شود (۰.۲۵ = یک‌چهارم) */
    const val WARN_DISTANCE = 0.25

    /** کمتر از این تعداد سوالِ برچسب‌دار، مقایسه معنایی ندارد */
    const val MIN_TAGGED = 4

    /** سطرِ «خارج از نمونه»: برچسبی که با هیچ بخشِ نمونه نمی‌خواند */
    const val OTHER = "خارج از بخش‌های نمونه"

    /** نام را برای مقایسه یکدست می‌کند: ارقام و حروف عربی، اعراب، نیم‌فاصله، فاصله، نشانه‌ها و «ـ» */
    fun key(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when {
                ch in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                ch in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                ch == 'ي' || ch == 'ى' -> sb.append('ی')
                ch == 'ك' -> sb.append('ک')
                ch == 'ة' -> sb.append('ه')
                ch in '\u064B'..'\u065F' -> {} // اعراب و همزهٔ بالا (مثل «همهٔ»)
                ch == 'ـ' || ch == '\u200c' || ch == '\u200f' || ch == '\u200e' || ch == ' ' -> {}
                ch in "«»\"'()[]{}.,،:؛;!؟?-–—_*" -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }


    /** تعدادِ هر نوع سوال در آزمون: [تستی، جای‌خالی، درست/نادرست، تشریحی] (همان شمارشِ ویرایشگر) */
    fun kindCounts(questions: List<Question>): List<Int> {
        val test = questions.count { it.isTest }
        val tf = questions.count { !it.isTest && (it.a.trim() == "درست" || it.a.trim() == "نادرست") }
        val blank = questions.count {
            !it.isTest && !(it.a.trim() == "درست" || it.a.trim() == "نادرست") &&
                (it.q.contains("...") || it.q.contains("…") || it.q.contains("___"))
        }
        return listOf(test, blank, tf, questions.size - test - blank - tf)
    }

    /** مقایسهٔ آزمونِ ذخیره‌شده با خواستهٔ ذخیره‌شدهٔ همراهش؛ null = آزمون خواسته‌ای ندارد */
    class SavedReport(
        val countDiffs: List<String>,
        val part: SpecDistResult?,
        val relation: SpecDistResult?,
        val style: List<StyleFinding>
    ) {
        val hasWarn: Boolean get() = countDiffs.isNotEmpty() || part?.warn == true || relation?.warn == true || style.any { it.warn }
        val hasAny: Boolean get() = countDiffs.isNotEmpty() || part != null || relation != null || style.isNotEmpty()
    }

    fun savedReport(exam: Exam): SavedReport? {
        val sim = exam.sim ?: return null
        if (exam.isFileExam || exam.questions.isEmpty()) return null
        val names = listOf("تستی", "جای‌خالی", "درست/نادرست", "تشریحی")
        val actual = kindCounts(exam.questions)
        val diffs = sim.counts?.let { ex -> names.indices.filter { ex[it] != actual[it] }.map { "${names[it]}: خواسته‌شده ${ex[it]}، موجود ${actual[it]}" } }.orEmpty()
        val ex = sim.expect
        val total = exam.questions.size
        val part = ex?.let { compare(it.parts, exam.questions.map { q -> q.tag.part }, total) }
        val rel = ex?.let { compareRelations(it.relations, exam.questions.map { q -> q.tag.relation }, total) }
        val style = styleFindings(
            styleStats(exam.questions.filter { it.isTest }.map { Triple(it.q, it.options, it.correct) }), ex
        )
        return SavedReport(diffs, part, rel, style)
    }

    /** نامِ برچسب را به یکی از نام‌های نمونه نگاشت می‌کند؛ ناشناخته = null */
    fun match(tag: String, names: List<String>): String? {
        val k = key(tag)
        if (k.isEmpty()) return null
        names.firstOrNull { key(it) == k }?.let { return it }
        // «سوال‌های پایان درس» با «پایان درس» یکی حساب شود؛ فقط وقتی نامِ کوتاه‌تر دست‌کم سه حرف است
        val cands = names.filter {
            val n = key(it)
            n.length >= 3 && k.length >= 3 && (n.contains(k) || k.contains(n))
        }
        return if (cands.size == 1) cands[0] else null
    }

    /**
     * expected: توزیع نمونه (نام ← تعداد در نمونه)؛ tags: نام یا برچسب هر سوال (خالی = بدون برچسب)؛ total: کل سوال‌های آزمون.
     * خواسته‌شده به تناسب تعداد سوال‌های برچسب‌دار حساب می‌شود (نمونهٔ ۲۰ سوالی و آزمون ۱۵ سوالی هم قابل مقایسه است).
     * null = داده کافی نیست (توزیع نمونه خالی، یا برچسب‌دار کمتر از MIN_TAGGED).
     */
    fun compare(expected: List<Pair<String, Int>>, tags: List<String>, total: Int, canonical: ((String) -> String?)? = null): SpecDistResult? {
        val exp = expected.filter { it.second > 0 }
        if (exp.isEmpty()) return null
        val names = exp.map { it.first }
        val mapped = tags.filter { it.isNotBlank() }.map { t ->
            canonical?.invoke(t)?.let { c -> names.firstOrNull { key(it) == key(c) } } ?: match(t, names) ?: OTHER
        }
        val n = mapped.size
        if (n < MIN_TAGGED) return null
        val sumExp = exp.sumOf { it.second }.toDouble()
        val rows = ArrayList<SpecRow>()
        var dist = 0.0
        for ((name, c) in exp) {
            val e = c / sumExp * n
            val a = mapped.count { it == name }
            dist += Math.abs(a - e)
            rows.add(SpecRow(name, e, a, Math.abs(a - e) >= 2.0 || (a == 0 && e >= 1.5)))
        }
        val other = mapped.count { it == OTHER }
        if (other > 0) {
            dist += other
            rows.add(SpecRow(OTHER, 0.0, other, other >= 2))
        }
        val d = dist / 2.0 / n
        return SpecDistResult(n, total, rows, d, d >= WARN_DISTANCE)
    }

    /** نسبت به کتاب: برچسب آزاد هوش مصنوعی با TeacherSpec.relationOf به یکی از چهار برچسب ثابت نگاشت می‌شود */
    fun compareRelations(expected: List<Pair<String, Int>>, tags: List<String>, total: Int): SpecDistResult? =
        compare(expected, tags, total) { TeacherSpec.relationOf(it).ifBlank { null } }

    /** آمار سبکِ تستی‌های آزمونِ ساخته‌شده؛ فقط از متنِ خودِ سوال‌ها حساب می‌شود (بدون برچسبِ هوش مصنوعی) */
    class StyleStats(val tests: Int, val negative: Int, val allNone: Int, val longestCorrect: Int)

    /** یک یافتهٔ سبک برای نمایش؛ warn = با نمونه فرق دارد */
    class StyleFinding(val text: String, val warn: Boolean)

    /** کمتر از این تعداد تستی، درصدها معنایی ندارد */
    const val MIN_STYLE_TESTS = 5

    /** اختلاف از این تعداد درصد (و دست‌کم دو سوال) هشدار می‌دهد */
    const val STYLE_WARN_POINTS = 25

    /** اگر گزینهٔ درست در بیش از این سهم از تستی‌ها بلندترین گزینه باشد، هشدار می‌دهد (حدِ طبیعی حدود یک‌چهارم است) */
    const val LONGEST_WARN = 0.6

    private val NEG_WORDS = listOf("نادرست", "غلط", "نیست", "نمیباشد", "بهجز", "بجز")
    private val ALL_NONE_WORDS = listOf("همهموارد", "همهگزینه", "همهیآنها", "همهیموارد", "هیچکدام", "هیچیک")

    /** صورت سوال «منفی» است؟ (کدام نادرست است، ... نیست، به‌جز ...) */
    fun isNegativeStem(stem: String): Boolean {
        val k = key(stem)
        return NEG_WORDS.any { k.contains(it) }
    }

    /** یکی از گزینه‌ها «همهٔ موارد» یا «هیچ‌کدام» است؟ */
    fun hasAllNone(options: List<String>): Boolean =
        options.any { o -> key(o).let { k -> ALL_NONE_WORDS.any { k.contains(it) } } }

    /** items: برای هر سوال تستی (صورت سوال، گزینه‌ها، شمارهٔ گزینهٔ درست)؛ null = تستیِ کافی نیست */
    fun styleStats(items: List<Triple<String, List<String>, Int>>): StyleStats? {
        val t = items.filter { it.second.size >= 2 && it.third in it.second.indices }
        if (t.size < MIN_STYLE_TESTS) return null
        return StyleStats(
            t.size,
            t.count { isNegativeStem(it.first) },
            t.count { hasAllNone(it.second) },
            t.count { (_, opts, c) ->
                val len = opts.map { it.trim().length }
                len[c] > 0 && len.indices.all { it == c || len[it] < len[c] }
            }
        )
    }

    /**
     * سبک تستی‌ها: سهم سوال‌های منفی و گزینهٔ «همهٔ موارد/هیچ‌کدام» با نمونه (اگر تحلیل گفته باشد)، و اینکه گزینهٔ درست
     * بیش‌ازحد بلندترین گزینه نباشد (نشانهٔ لو رفتن پاسخ). خالی = داده کافی نیست.
     */
    fun styleFindings(stats: StyleStats?, expect: SpecExpect?): List<StyleFinding> {
        if (stats == null || stats.tests < MIN_STYLE_TESTS) return emptyList()
        val out = ArrayList<StyleFinding>()
        fun cmp(name: String, expectedPct: Int?, actual: Int) {
            if (expectedPct == null) return
            val a = Math.round(actual * 100.0 / stats.tests).toInt()
            val warn = Math.abs(a - expectedPct) >= STYLE_WARN_POINTS && Math.abs(actual - expectedPct * stats.tests / 100.0) >= 2.0
            out.add(StyleFinding("$name: نمونه ≈ $expectedPct٪، موجود $a٪ ($actual از ${stats.tests} تستی)", warn))
        }
        cmp("سوال منفی", expect?.negPct, stats.negative)
        cmp("گزینهٔ «همهٔ موارد/هیچ‌کدام»", expect?.allNonePct, stats.allNone)
        if (stats.longestCorrect.toDouble() / stats.tests > LONGEST_WARN) {
            val a = Math.round(stats.longestCorrect * 100.0 / stats.tests).toInt()
            out.add(StyleFinding("گزینهٔ درست در $a٪ تستی‌ها بلندترین گزینه است (معمولاً حدود یک‌چهارم)؛ پاسخ لو می‌رود", true))
        }
        return out
    }

    /** خلاصهٔ یک سطر برای نمایش؛ مثلاً «واژه‌آموزی: خواسته ≈ ۵، موجود ۲» (ارقام لاتین؛ نمایش با persianDigits) */
    fun rowText(r: SpecRow): String {
        val e = Math.round(r.expected).toInt()
        return if (r.name == OTHER) "${r.name}: ${r.actual}" else "${r.name}: خواسته ≈ $e، موجود ${r.actual}"
    }
}
