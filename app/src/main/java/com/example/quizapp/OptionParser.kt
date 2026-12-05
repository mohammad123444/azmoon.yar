package com.example.quizapp

/** سوالِ جداشده از گزینه‌هایش */
data class SplitQuestion(val stem: String, val options: List<String>)

/** نتیجهٔ ساخت یک سوال از متنِ سوال و متنِ پاسخ: تستی (اگر ۴ گزینه و پاسخ مشخص بود) یا تشریحی */
class BuiltQuestion(
    val stem: String,
    val options: List<String>,
    val correct: Int,
    val answer: String,
    /** سوال گزینه داشت ولی پاسخ به گزینه‌ای وصل نشد؛ به‌صورت تشریحی می‌ماند */
    val unresolved: Boolean
) {
    val isTest: Boolean get() = options.size >= 2 && correct in options.indices
}

/**
 * تشخیص سوال چهارگزینه‌ای از داخل متنِ چسبانده‌شده :
 *   الف) ... ب) ... ج) ... د) ...   یا   A) B) C) D)   یا   1) 2) 3) 4)
 * گزینه‌ها می‌توانند هر کدام در یک خط یا همه در یک خط باشند. سوالی که گزینه نداشته باشد «تشریحی» می‌ماند.
 */
object OptionParser {
    private val labels = listOf(
        listOf("الف", "ب", "ج", "د", "ه", "و"),
        listOf("A", "B", "C", "D", "E", "F"),
        listOf("1", "2", "3", "4", "5", "6"),
        listOf("الف", "ب", "پ", "ت", "ث", "ج")   // برچسب «الف ب پ ت» که در بعضی آزمون‌ها هست
    )

    private fun normalizeDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun marker(label: String, ignoreCase: Boolean): Regex {
        val opts = if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet()
        return Regex("(?<![\\p{L}\\p{Nd}])\\(?\\s*" + Regex.escape(label) + "\\s*[).:](?!\\d)", opts)
    }

    /** با یک سبک برچسب (حرف فارسی، حرف لاتین، عدد) دنبالهٔ گزینه‌ها را پیدا می‌کند؛ خروجی: (شروع علامت، پایان علامت) هر گزینه */
    private fun findSequence(text: String, style: Int): List<IntRange>? {
        val set = labels[style]
        val found = ArrayList<IntRange>()
        var from = 0
        for (i in set.indices) {
            val m = marker(set[i], style == 1).find(text, from) ?: break
            found.add(m.range)
            from = m.range.last + 1
        }
        return if (found.isEmpty()) null else found
    }

    /** متن سوال را به متن و گزینه‌ها می‌شکند؛ اگر ۴ گزینه (برای حرف‌ها تا ۵) نبود null برمی‌گرداند */
    fun split(originalText: String): SplitQuestion? {
        // فرمول‌ها (مثل P(A) یا \frac{A}{B}) نشانه‌گذاری می‌شوند تا «A)» داخل فرمول گزینه حساب نشود
        val masked = MathText.mask(originalText)
        val rawText = masked.text
        val r = splitMasked(rawText) ?: return null
        if (masked.parts.isEmpty()) return r
        return SplitQuestion(
            MathText.unmask(r.stem, masked.parts),
            r.options.map { MathText.unmask(it, masked.parts) }
        )
    }

    private fun splitMasked(rawText: String): SplitQuestion? {
        val text = normalizeDigits(rawText) // تبدیل رقم‌ها یک‌به‌یک است؛ جایگاه‌ها با متن اصلی یکی می‌ماند
        for (style in labels.indices) {
            val seq = findSequence(text, style) ?: continue
            val n = seq.size
            val okCount = if (style == 2) n == 4 else n in 4..5
            if (!okCount) continue
            val stem = rawText.substring(0, seq[0].first).trim()
            if (stem.isEmpty()) continue
            val opts = (0 until n).map { i ->
                val start = seq[i].last + 1
                val end = if (i + 1 < n) seq[i + 1].first else rawText.length
                rawText.substring(start, end).trim().replace(Regex("\\s*\\n\\s*"), " ")
            }
            if (opts.any { it.isEmpty() } || opts.toSet().size != opts.size) continue
            return SplitQuestion(stem, opts)
        }
        return null
    }

    private val answerLabel = Regex(
        "^\\s*(?:گزینه\\s*)?(?:\\(\\s*)?(الف|ب|ج|د|پ|ت|ث|ه|و|[A-Fa-f]|[1-6])\\s*(?:[).:\\-–]|$)"
    )

    private fun labelIndex(l: String): Int = when (l) {
        "الف" -> 0; "ب" -> 1; "ج" -> 2; "پ" -> 2; "د" -> 3; "ت" -> 3; "ه" -> 4; "ث" -> 4; "و" -> 5
        else -> if (l[0].isDigit()) l[0] - '1' else l.uppercase()[0] - 'A'
    }

    // علامت $ حذف می‌شود تا «-۳» با «$-۳$» (که برنامه برای محافظت از علامت می‌گذارد) یکی حساب شود
    private fun norm(s: String) = normalizeDigits(s).replace("$", "").replace(Regex("\\s+"), " ").trim().trimEnd('.', '،', ';')

    /** شمارهٔ گزینهٔ درست از روی متن پاسخ («ب»، «2»، «ج) تهران»، یا خودِ متن گزینه)؛ اگر نشد null */
    fun answerIndex(answer: String, options: List<String>): Int? {
        val a = normalizeDigits(answer).trim()
        if (a.isEmpty()) return null
        val m = answerLabel.find(a)
        if (m != null) {
            val idx = labelIndex(m.groupValues[1])
            if (idx in options.indices) return idx
        }
        val na = norm(answer)
        val exact = options.indices.filter { norm(options[it]) == na }
        if (exact.size == 1) return exact[0]
        // «ب) تهران» که حرف آن شناخته نشد: متن بعد از علامت را با گزینه‌ها مقایسه کن
        val tail = norm(answer.replace(Regex("^\\s*\\S{1,4}\\s*[).:]\\s*"), ""))
        val byTail = options.indices.filter { tail.isNotEmpty() && norm(options[it]) == tail }
        if (byTail.size == 1) return byTail[0]
        return null
    }

    /** سوال + پاسخ → تستی یا تشریحی */
    fun build(questionText: String, answerText: String): BuiltQuestion {
        val sp = split(questionText) ?: return BuiltQuestion(questionText, emptyList(), -1, answerText, false)
        val idx = answerIndex(answerText, sp.options)
        return if (idx != null) BuiltQuestion(sp.stem, sp.options, idx, sp.options[idx], false)
        else BuiltQuestion(questionText, emptyList(), -1, answerText, true)
    }

    /** نام گزینه برای نوشتن دوباره در ویرایشگر */
    fun label(i: Int): String = labels[0].getOrElse(i) { (i + 1).toString() }

    /** متنِ یک سوال برای ویرایشگر: سوال تستی با گزینه‌های «الف) ...» هر کدام در یک خط */
    fun editorQuestionText(q: Question): String =
        if (q.isTest) q.q + "\n" + q.options.mapIndexed { i, o -> "${label(i)}) $o" }.joinToString("\n") else q.q

    fun editorAnswerText(q: Question): String = if (q.isTest) label(q.correct) else q.a

    /**
     * متنی را به سه بخش می‌شکند. عنوان‌ها: «=== سوالات ===»، «=== پاسخ‌ها ===»، «=== تحلیل ===».
     * اگر عنوانی پیدا نشد null.
     */
    fun splitSections(text: String): Triple<String, String, String>? {
        val header = Regex("^\\s*(?:={2,}|#{1,6})\\s*(.{1,30}?)\\s*(?:={2,})?\\s*$")
        val q = StringBuilder(); val a = StringBuilder(); val x = StringBuilder()
        var cur: StringBuilder? = null
        var any = false
        for (line in text.replace("\r", "").replace("**", "").split("\n")) {
            val t = header.find(line)?.groupValues?.get(1)?.replace("‌", "")
            val target = when {
                t == null -> null
                t.contains("تحلیل") -> x
                t.contains("پاسخ") -> a
                t.contains("سوال") || t.contains("سؤال") -> q
                else -> null
            }
            if (target != null) {
                cur = target; any = true
            } else cur?.append(line)?.append('\n')
        }
        if (!any || q.isBlank()) return null
        return Triple(q.toString().trim(), a.toString().trim(), x.toString().trim())
    }
}
