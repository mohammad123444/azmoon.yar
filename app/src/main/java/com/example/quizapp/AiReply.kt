package com.example.quizapp

/**
 * جواب کپی‌شدهٔ هوش مصنوعی را به سه بخش «سوال‌ها»، «پاسخ‌ها» و «پاسخ تحلیلی» تقسیم می‌کند
 * تا با یک لمس در کادرهای ویرایشگر آزمون جایگذاری شود.
 *
 * ترتیب تشخیص بخش‌ها:
 *  ۱) بلاک‌های کد (```) ؛ بلاک اول سوال، دوم پاسخ، سوم تحلیل (همان ترتیبی که پیام آماده می‌خواهد)
 *  ۲) عنوان‌های «سوال‌ها»، «پاسخ‌ها»، «پاسخ تحلیلی» در متن
 *  ۳) شروع دوبارهٔ شماره‌گذاری از ۱.
 * اگر فقط یک بخش کپی شده باشد، از روی محتوایش (گزینه‌دار بودن / فقط حرف گزینه) یا اولین کادر خالی تعیین می‌شود.
 */
enum class AiKind { QUESTIONS, ANSWERS, ANALYSIS }

class AiChunk(val kind: AiKind?, val text: String)

/** یادداشتی که هوش مصنوعی در پایان بلاک پاسخ‌ها آورده است؛ kind: "ai" (تکمیل‌شده با هوش مصنوعی) یا "mismatch" (مغایرت/ناهماهنگ) */
class AiNote(val kind: String, val numbers: Set<Int>)

class AiPlacement(val questions: String, val answers: String, val analysis: String, val placed: List<AiKind>)

object AiReply {
    private val fence = Regex("```[^\\n`]*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
    private val topNumber = Regex("^\\s*(\\d{1,3})\\s*\\.\\s")
    private val optionA = Regex("(?<![\\p{L}\\p{Nd}])\\(?\\s*(?:الف|A)\\s*[).:]")
    private val optionB = Regex("(?<![\\p{L}\\p{Nd}])\\(?\\s*(?:ب|B)\\s*[).:]")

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

    /** اگر خط یک عنوان بخش باشد، نوعش را می‌دهد */
    private fun headingKind(line: String): AiKind? {
        val t = line.trim().trim('#', '*', '_', '>', ':', '-', '–', '—', ' ', '«', '»', '`')
        if (t.isEmpty() || t.length > 32 || t.first().isDigit() || t.first() in '۰'..'۹') return null
        return when {
            t.contains("تحلیل") -> AiKind.ANALYSIS
            t.contains("پاسخ") || t.contains("جواب") -> AiKind.ANSWERS
            t.contains("سوال") || t.contains("سؤال") -> AiKind.QUESTIONS
            else -> null
        }
    }

    private fun byHeadings(text: String): List<AiChunk>? {
        val out = ArrayList<AiChunk>()
        var kind: AiKind? = null
        val buf = StringBuilder()
        var seen = false
        fun flush() {
            val t = buf.toString().trim()
            if (seen && t.isNotEmpty()) out.add(AiChunk(kind, t))
            buf.setLength(0)
        }
        for (line in text.split("\n")) {
            val h = headingKind(line)
            if (h != null) {
                flush()
                kind = h
                seen = true
            } else if (seen) {
                buf.append(line).append("\n")
            }
        }
        flush()
        return if (out.size >= 2) out.take(3) else null
    }

    private fun byRestart(text: String): List<AiChunk> {
        val out = ArrayList<AiChunk>()
        val buf = StringBuilder()
        var prev = 0
        for (line in text.split("\n")) {
            val m = topNumber.find(normalizeDigits(line))
            val n = m?.groupValues?.get(1)?.toIntOrNull()
            if (n != null) {
                if (n == 1 && prev >= 2) {
                    val t = buf.toString().trim()
                    if (t.isNotEmpty()) out.add(AiChunk(null, t))
                    buf.setLength(0)
                }
                prev = n
            }
            buf.append(line).append("\n")
        }
        val last = buf.toString().trim()
        if (last.isNotEmpty()) out.add(AiChunk(null, last))
        return out.take(3)
    }

    fun split(raw: String): List<AiChunk> {
        val text = raw.replace("\r", "").trim()
        if (text.isEmpty()) return emptyList()
        val blocks = fence.findAll(text).map { it.groupValues[1].trim() }.filter { it.isNotEmpty() }.toList()
        if (blocks.size >= 2) return blocks.take(3).map { AiChunk(null, it) }
        val single = if (blocks.size == 1) blocks[0] else text.replace("```", "")
        return byHeadings(single) ?: byRestart(single)
    }

    /** نوع یک تکه را از روی محتوایش حدس می‌زند؛ اگر مطمئن نباشد null */
    fun classify(text: String): AiKind? {
        if (optionA.findAll(text).count() >= 2 && optionB.findAll(text).count() >= 2) return AiKind.QUESTIONS
        val items = QuestionParser.parseItems(text, compact = true)
        if (items.size >= 2 && items.all { it.text.length <= 3 }) return AiKind.ANSWERS
        return null
    }

    /**
     * q / a / n: محتوای فعلی سه کادر. خروجی null یعنی چیزی برای جایگذاری پیدا نشد.
     * بخش‌های پیدا‌شده جای محتوای قبلیِ همان کادر را می‌گیرند؛ کادرهای دیگر دست نمی‌خورند.
     */
    fun place(raw: String, q: String, a: String, n: String): AiPlacement? {
        // «مشخصات آزمون معلم» (خروجی مرحلهٔ تحلیل نمونه) جواب سوال نیست
        if (TeacherSpec.looksLike(raw)) return null
        val chunks = split(raw)
        if (chunks.isEmpty()) return null

        val order = listOf(AiKind.QUESTIONS, AiKind.ANSWERS, AiKind.ANALYSIS)
        val kinds: List<AiKind>
        if (chunks.size == 1) {
            val c = chunks[0]
            val k = c.kind ?: classify(c.text) ?: when {
                q.isBlank() -> AiKind.QUESTIONS
                a.isBlank() -> AiKind.ANSWERS
                n.isBlank() -> AiKind.ANALYSIS
                else -> return null
            }
            kinds = listOf(k)
        } else {
            val guess = chunks.map { it.kind ?: classify(it.text) }
            val known = guess.filterNotNull()
            kinds = if (known.size == known.toSet().size) {
                // تکراری نیست: جای نوع‌های نامشخص را اولین نوع‌های استفاده‌نشده می‌گیرند
                val free = order.filter { it !in known }.toMutableList()
                guess.map { it ?: free.removeAt(0) }
            } else {
                chunks.indices.map { order[it] }
            }
        }

        var nq = q
        var na = a
        var nn = n
        kinds.forEachIndexed { i, k ->
            val t = chunks[i].text
            when (k) {
                AiKind.QUESTIONS -> nq = t
                AiKind.ANSWERS -> na = t
                AiKind.ANALYSIS -> nn = t
            }
        }
        return AiPlacement(nq, na, nn, kinds)
    }

    private val noteLine = Regex("^\\s*[*\\-•]?\\s*(تکمیل[\\s‌]?شده[^:：]*|مغایرت|ناهماهنگ)\\s*[:：]\\s*(.*)$")

    /**
     * خط‌های یادداشتِ پایان بلاک پاسخ‌ها («تکمیل‌شده توسط هوش مصنوعی: ۳، ۵» و «مغایرت/ناهماهنگ: ۲») را جدا می‌کند
     * تا جزو متن آخرین پاسخ نشود. خروجی: متن پاسخ‌های تمیز و یادداشت‌ها.
     */
    fun splitNotes(answers: String): Pair<String, List<AiNote>> {
        val notes = ArrayList<AiNote>()
        val kept = ArrayList<String>()
        for (line in answers.split("\n")) {
            val m = noteLine.find(line)
            if (m == null) { kept.add(line); continue }
            val nums = Regex("\\d+").findAll(normalizeDigits(m.groupValues[2])).mapNotNull { it.value.toIntOrNull() }.toSet()
            notes.add(AiNote(if (m.groupValues[1].startsWith("تکمیل")) "ai" else "mismatch", nums))
        }
        return kept.joinToString("\n") to notes
    }

    private val trailingSource = Regex("\\s*(?:[|｜]|\\[|\\()\\s*منبع\\s*[:：]\\s*(.*?)\\s*[\\])]?\\s*$")
    private val lineSource = Regex("^\\s*[|｜\\-•*]?\\s*[\\[(]?\\s*منبع\\s*[:：]\\s*(.*?)\\s*[\\])]?\\s*$")
    private val answerNumber = Regex("^\\s*(\\d{1,4})\\s*[.)\\-–—:،]")

    /**
     * «منبع» هر پاسخ («3. ب | منبع: صفحهٔ 14») را از متن پاسخ‌ها جدا می‌کند تا جزو پاسخ نشود.
     * خروجی: متن پاسخ‌های تمیز و نقشهٔ «شمارهٔ سوال ← منبع». منبعِ «[؟]» یا خالی ثبت نمی‌شود.
     */
    fun splitSources(answers: String): Pair<String, Map<Int, String>> {
        val sources = LinkedHashMap<Int, String>()
        val kept = ArrayList<String>()
        var current: Int? = null
        fun put(src: String) {
            val s = src.trim().trim('«', '»', '"', ' ')
            val n = current
            if (n != null && s.isNotEmpty() && !s.contains("؟") && !s.contains("?") && n !in sources) sources[n] = s
        }
        for (line in answers.split("\n")) {
            val num = answerNumber.find(normalizeDigits(line))?.groupValues?.get(1)?.toIntOrNull()
            if (num != null) current = num
            val only = lineSource.find(line)
            if (only != null && num == null) { put(only.groupValues[1]); continue }
            val tail = trailingSource.find(line)
            if (tail != null) {
                put(tail.groupValues[1])
                val rest = line.substring(0, tail.range.first).trimEnd()
                if (rest.isNotEmpty()) kept.add(rest)
            } else kept.add(line)
        }
        return kept.joinToString("\n") to sources
    }

    private val tagSeg = Regex("\\s*[|｜]\\s*(بخش|نسبت)\\s*[:：]\\s*([^|｜]*?)(?=\\s*(?:[|｜]|$))")
    private val tagOnlyLine = Regex("^\\s*[|｜\\-•*]?\\s*(بخش|نسبت)\\s*[:：]")

    /**
     * برچسب‌های «| بخش: ... | نسبت: ...» آخر هر پاسخ را جدا می‌کند تا جزو پاسخ نشود (باید پیش از splitSources صدا زده شود).
     * خروجی: متن پاسخ‌های تمیز و نقشهٔ «شمارهٔ سوال ← برچسب». سوالِ بی‌برچسب در نقشه نیست.
     */
    fun splitTags(answers: String): Pair<String, Map<Int, QuestionTag>> {
        val tags = LinkedHashMap<Int, QuestionTag>()
        val kept = ArrayList<String>()
        var current: Int? = null
        fun put(kind: String, value: String) {
            val n = current ?: return
            val v = value.trim().trim('«', '»', '"', ' ')
            if (v.isEmpty() || v.contains("؟") || v.contains("?")) return
            val old = tags[n] ?: QuestionTag()
            tags[n] = if (kind == "بخش") { if (old.part.isEmpty()) old.copy(part = v) else old }
            else { if (old.relation.isEmpty()) old.copy(relation = v) else old }
        }
        for (line in answers.split("\n")) {
            val num = answerNumber.find(normalizeDigits(line))?.groupValues?.get(1)?.toIntOrNull()
            if (num != null) current = num
            // خطی که فقط برچسب دارد (برای پاسخ چندخطی)
            if (num == null && tagOnlyLine.containsMatchIn(line)) {
                for (m in tagSeg.findAll("|" + line.trimStart('|', '｜', '-', '•', '*', ' '))) put(m.groupValues[1], m.groupValues[2])
                continue
            }
            val ms = tagSeg.findAll(line).toList()
            if (ms.isEmpty()) { kept.add(line); continue }
            for (m in ms) put(m.groupValues[1], m.groupValues[2])
            val rest = tagSeg.replace(line, "").trimEnd()
            if (rest.isNotEmpty()) kept.add(rest)
        }
        return kept.joinToString("\n") to tags
    }

    fun label(k: AiKind): String = when (k) {
        AiKind.QUESTIONS -> "سوال‌ها"
        AiKind.ANSWERS -> "پاسخ‌ها"
        AiKind.ANALYSIS -> "پاسخ تحلیلی"
    }
}
