package com.example.quizapp

/**
 * اعتبارسنجیِ آنچه از متن هوش مصنوعی پارس می‌شود. پارس‌کردن «بی‌صدا» خراب می‌شد: اگر مدل قالب را کمی عوض می‌کرد
 * (مثلاً «| بخش - دستور» یا «Source: p. 14»)، برچسب یا منبع نادیده گرفته می‌شد و کسی نمی‌فهمید.
 * این‌جا هر دو حالت به یک وضعیتِ روشن تبدیل می‌شود تا ویرایشگر هشدار بدهد. همه‌چیز خالص است (بدون Context).
 */

/** شمارهٔ صفحهٔ یک «منبع»: از first تا last (برای یک صفحه برابرند) */
data class PageRef(val first: Int, val last: Int)

enum class SourceIssue {
    /** متنِ منبع هست ولی شمارهٔ صفحه‌ای در آن پیدا نشد (مثلاً «فصل ۲») */
    NO_PAGE,
    /** صفحهٔ صفر یا بازهٔ برعکس */
    INVALID,
    /** بیرون از صفحه‌هایی که فرستاده شد؛ معمولاً یعنی «k+offset» را درست حساب نکرده */
    OUT_OF_RANGE
}

object PageRefs {
    private val keyword = Regex("(?<![\\p{L}])(?:صفح[هۀ]\u0654?|صفحات|ص|pages?|pp?)\\s*\\.?\\s*[:：]?\\s*", RegexOption.IGNORE_CASE)
    private val numbers = Regex("^\\d{1,4}(?:\\s*(?:[-–—،,]|و|تا)\\s*\\d{1,4})*")
    private val onlyNumbers = Regex("^\\d{1,4}(?:\\s*(?:[-–—،,]|و|تا)\\s*\\d{1,4})*$")

    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) when (ch) {
            in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
            in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            else -> sb.append(ch)
        }
        return sb.toString()
    }

    /** «صفحهٔ 14»، «صفحه ۱۴ و ۱۵»، «ص 14-16»، «p. 12» یا فقط «14»؛ null اگر شمارهٔ صفحه‌ای نباشد */
    fun parse(source: String): PageRef? {
        val s = digits(source).trim().trim('«', '»', '"', '[', ']', '(', ')', ' ')
        if (s.isEmpty()) return null
        val list: List<Int>? = if (onlyNumbers.matches(s)) {
            Regex("\\d{1,4}").findAll(s).map { it.value.toInt() }.toList()
        } else {
            // اولین «کلمهٔ صفحه» و شمارهٔ بعد از آن؛ عددهای دیگر متن (مثل «فصل 2») کنار گذاشته می‌شوند
            keyword.findAll(s).firstNotNullOfOrNull { k ->
                numbers.find(s.substring(k.range.last + 1))?.let { m ->
                    Regex("\\d{1,4}").findAll(m.value).map { it.value.toInt() }.toList()
                }
            }
        }
        if (list.isNullOrEmpty()) return null
        return PageRef(list.first(), list.last())
    }
}

object SourceCheck {
    /** مشکلِ یک منبع، یا null اگر سالم (یا خالی) است. range = صفحه‌هایی که برای هوش مصنوعی فرستاده شد (اگر معلوم باشد) */
    fun issue(source: String, range: IntRange?): SourceIssue? {
        if (source.isBlank()) return null
        val ref = PageRefs.parse(source) ?: return SourceIssue.NO_PAGE
        val lo = minOf(ref.first, ref.last)
        val hi = maxOf(ref.first, ref.last)
        if (lo < 1) return SourceIssue.INVALID
        if (range != null && (lo < range.first || hi > range.last)) return SourceIssue.OUT_OF_RANGE
        return null
    }

    /** شمارهٔ سوال ← مشکل، فقط برای منبع‌های مشکل‌دار */
    fun issues(sources: Map<Int, String>, range: IntRange?): Map<Int, SourceIssue> {
        val out = LinkedHashMap<Int, SourceIssue>()
        for ((n, s) in sources) issue(s, range)?.let { out[n] = it }
        return out
    }

    private val leftover = Regex(
        "(?:منبع\\s*[:：]|(?:source|page)\\s*[:：]?\\s*\\d|(?:^|[\\s|｜(\\[])p\\.\\s*\\d|[|｜]\\s*صفح[هۀ]\u0654?\\s*\\d)",
        RegexOption.IGNORE_CASE
    )

    /**
     * بعد از AiReply.splitSources: اگر در متنِ «تمیزِ» پاسخ‌ها هنوز نشانهٔ منبع مانده، یعنی قالب را نشناخت.
     * خروجی: شمارهٔ خط‌های مشکوک (از ۱). فقط الگوهای قوی؛ کلمهٔ سادهٔ «صفحه» در متن پاسخ مشکوک حساب نمی‌شود.
     */
    fun looksUnparsed(cleanAnswers: String): List<Int> =
        cleanAnswers.split("\n").mapIndexedNotNull { i, l -> if (leftover.containsMatchIn(l)) i + 1 else null }
}

enum class TagStatus {
    /** برچسب‌ها سالم و برای همهٔ پاسخ‌ها آمده */
    OK,
    /** برای بعضی پاسخ‌ها برچسب هست و برای بعضی نه */
    PARTIAL,
    /** هیچ برچسبی در متن نبود (و نشانهٔ قالب خراب هم نیست) */
    UNTAGGED,
    /** نشانهٔ برچسب («| بخش …») در متن مانده ولی پارس نشد: قالب را مدل عوض کرده */
    BROKEN_FORMAT
}

/** answers: تعداد پاسخ‌های شماره‌دار؛ tagged: چندتا برچسب (بخش یا نسبت) گرفتند؛ leftoverLines: خط‌های پارس‌نشده */
data class TagReport(val status: TagStatus, val answers: Int, val tagged: Int, val leftoverLines: List<Int>)

object TagCheck {
    private val answerNumber = Regex("^\\s*(\\d{1,4})\\s*[.)\\-–—:،]")
    // «| بخش» یا «| نسبت» (با هر جداکننده‌ای بعدش) که splitTags نخورده؛ |x| ریاضی را نمی‌گیرد
    private val leftover = Regex("[|｜]\\s*(?:بخش|نسبت|section|part|ratio|relation)(?![\\p{L}\\p{Nd}])", RegexOption.IGNORE_CASE)

    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) when (ch) {
            in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
            in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            else -> sb.append(ch)
        }
        return sb.toString()
    }

    /** rawAnswers: متن پاسخ‌ها «قبل از» splitTags */
    fun analyze(rawAnswers: String): TagReport {
        val (clean, tags) = AiReply.splitTags(rawAnswers)
        val answers = rawAnswers.split("\n").count { answerNumber.containsMatchIn(digits(it)) }
        val tagged = tags.values.count { !it.isEmpty }
        val left = clean.split("\n").mapIndexedNotNull { i, l -> if (leftover.containsMatchIn(l)) i + 1 else null }
        val status = when {
            left.isNotEmpty() -> TagStatus.BROKEN_FORMAT
            tagged == 0 -> TagStatus.UNTAGGED
            tagged < answers -> TagStatus.PARTIAL
            else -> TagStatus.OK
        }
        return TagReport(status, answers, tagged, left)
    }
}
