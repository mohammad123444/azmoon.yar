package com.example.quizapp

import org.json.JSONArray
import org.json.JSONObject

/** برچسبی که هوش مصنوعی کنار پاسخ هر سوالِ ساخته‌شده می‌نویسد: «| بخش: واژه‌آموزی | نسبت: عین کتاب» */
data class QuestionTag(val part: String = "", val relation: String = "")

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
class SpecExpect(val parts: List<Pair<String, Int>>, val relations: List<Pair<String, Int>>) {
    fun isEmpty(): Boolean = parts.isEmpty() && relations.isEmpty()

    fun toJson(): String {
        fun arr(l: List<Pair<String, Int>>) = JSONArray().also { a -> l.forEach { a.put(JSONArray().put(it.first).put(it.second)) } }
        return JSONObject().put("parts", arr(parts)).put("rels", arr(relations)).toString()
    }

    companion object {
        fun fromSpec(spec: TeacherSpec?): SpecExpect? {
            if (spec == null) return null
            val e = SpecExpect(spec.effectiveParts(), spec.relationCounts())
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
                SpecExpect(list("parts"), list("rels")).takeIf { !it.isEmpty() }
            } catch (e: Exception) {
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

    /** نام را برای مقایسه یکدست می‌کند: ارقام و حروف عربی، نیم‌فاصله، فاصله، نشانه‌ها و «ـ» */
    fun key(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when {
                ch in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                ch in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                ch == 'ي' || ch == 'ى' -> sb.append('ی')
                ch == 'ك' -> sb.append('ک')
                ch == 'ة' -> sb.append('ه')
                ch == 'ـ' || ch == '\u200c' || ch == '\u200f' || ch == '\u200e' || ch == ' ' -> {}
                ch in "«»\"'()[]{}.,،:؛;!؟?-–—_*" -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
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

    /** خلاصهٔ یک سطر برای نمایش؛ مثلاً «واژه‌آموزی: خواسته ≈ ۵، موجود ۲» (ارقام لاتین؛ نمایش با persianDigits) */
    fun rowText(r: SpecRow): String {
        val e = Math.round(r.expected).toInt()
        return if (r.name == OTHER) "${r.name}: ${r.actual}" else "${r.name}: خواسته ≈ $e، موجود ${r.actual}"
    }
}
