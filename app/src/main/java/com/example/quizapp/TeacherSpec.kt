package com.example.quizapp

/** نوع سوال در برگهٔ آزمون معلم */
enum class SpecType(val title: String) {
    TEST("تستی"),
    BLANK("جای‌خالی"),
    TF("درست و نادرست"),
    ESSAY("تشریحی")
}

/** یک سطر از «نقشهٔ موضوع‌ها»: سوالِ نمونه از کدام بخش یا صفحهٔ کتاب است */
data class TopicRef(val type: SpecType?, val section: String, val page: String)

/**
 * «مشخصات آزمون معلم»: خروجی مرحلهٔ اول (تحلیل نمونه). هوش مصنوعی آن را در قالب ثابتی می‌نویسد،
 * معلم می‌چسباند و برنامه تعدادها را خودکار پر می‌کند؛ مرحلهٔ دوم (ساخت) بر پایهٔ همین مشخصات انجام می‌شود.
 *
 * قالب خروجی (هر مورد یک خط):
 *   تستی: 10 | بارم هر سوال: 0.5
 *   جای‌خالی: 5 | بارم هر سوال: 0.5
 *   درست‌نادرست: 5 | بارم هر سوال: 0.25
 *   تشریحی: 3 | بارم هر سوال: 1
 *   ترتیب: جای‌خالی، تستی، تشریحی
 *   سطح: حفظی 50 درصد، درکی 30 درصد، کاربردی 20 درصد
 *   سختی: متوسط
 *   دستور جای‌خالی: جاهای خالی را کامل کنید
 *   نقشهٔ موضوع‌ها:
 *   1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴
 */
class TeacherSpec(
    val counts: Map<SpecType, Int>,
    val bareme: Map<SpecType, String>,
    val order: List<SpecType>,
    val levels: String,
    val difficulty: String,
    val phrases: Map<SpecType, String>,
    val topics: List<TopicRef>
) {
    val total: Int get() = counts.values.sum()

    /** ترتیب نوع‌ها در برگه؛ فقط نوع‌هایی که تعدادشان بیشتر از صفر است (نوع‌های ناگفته در انتها به ترتیب رایج) */
    fun effectiveOrder(active: Collection<SpecType>): List<SpecType> {
        val first = order.filter { it in active }
        val rest = DEFAULT_ORDER.filter { it in active && it !in first }
        return first + rest
    }

    /** خلاصهٔ چندخطی برای نمایش به معلم */
    fun summaryLines(): List<String> {
        val out = ArrayList<String>()
        val parts = DEFAULT_ORDER.filter { (counts[it] ?: 0) > 0 }.map { t ->
            val b = bareme[t]
            "${t.title}: ${counts[t]}" + (if (!b.isNullOrBlank()) " (بارم $b)" else "")
        }
        if (parts.isNotEmpty()) out.add(parts.joinToString("  •  "))
        if (order.isNotEmpty()) out.add("ترتیب برگه: " + order.joinToString(" ← ") { it.title })
        if (levels.isNotBlank()) out.add("سطح: $levels")
        if (difficulty.isNotBlank()) out.add("سختی: $difficulty")
        val sections = topicCounts()
        if (sections.isNotEmpty()) out.add("نقشهٔ موضوع‌ها: ${sections.size} بخش")
        return out
    }

    /** تعداد سوال‌های نمونه از هر بخش (به ترتیب اولین دیده‌شدن) */
    fun topicCounts(): List<Triple<String, String, Int>> {
        val map = LinkedHashMap<String, Pair<String, Int>>()
        for (t in topics) {
            val key = t.section.ifBlank { t.page }
            if (key.isBlank()) continue
            val old = map[key]
            map[key] = (if (old != null && old.first.isNotBlank()) old.first else t.page) to ((old?.second ?: 0) + 1)
        }
        return map.map { (k, v) -> Triple(k, v.first, v.second) }
    }

    companion object {
        val DEFAULT_ORDER = listOf(SpecType.TEST, SpecType.BLANK, SpecType.TF, SpecType.ESSAY)

        private fun norm(s: String): String {
            val sb = StringBuilder()
            for (ch in s) {
                when (ch) {
                    in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                    in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                    'ي' -> sb.append('ی')
                    'ك' -> sb.append('ک')
                    '‌' -> sb.append(' ')
                    '٫' -> sb.append('.')
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        /** نوع سوال را از روی یک واژه یا عبارت (مثل «جای‌خالی»، «درست و نادرست»، «چهارگزینه‌ای») تشخیص می‌دهد */
        fun typeOf(word: String): SpecType? {
            val w = norm(word).replace("\u200c", "").replace(" ", "").replace("-", "").replace("/", "").replace("_", "")
            return when {
                w.contains("درستونادرست") || w.contains("درستنادرست") || w.contains("صحیحوغلط") || w.contains("صحیحغلط") ||
                    w.contains("درستیانادرست") || w.contains("صحیحیاغلط") -> SpecType.TF
                w.contains("جایخالی") || w.contains("نقطهچین") || w.contains("تکمیلی") || w.contains("جاهایخالی") -> SpecType.BLANK
                w.contains("تستی") || w.contains("چهارگزینه") || w.contains("چندگزینه") -> SpecType.TEST
                w.contains("تشریحی") || w.contains("کوتاهپاسخ") || w.contains("پاسخکوتاه") || w.contains("حلمسئله") -> SpecType.ESSAY
                else -> null
            }
        }

        private val countRe = Regex("^\\s*(?:[-•*]\\s*)?([^:|]{2,30}?)\\s*[:：]\\s*(\\d{1,3})(?![\\d.])")
        private val baremRe = Regex("بارم[^:：\\d]*[:：]?\\s*(\\d+(?:[./]\\d+)?)")
        private val topicRe = Regex("^\\s*(?:\\d{1,3}\\s*[.)\\-]\\s*)?([^|]{2,30}?)\\s*\\|\\s*([^|]*?)\\s*\\|\\s*(.+?)\\s*$")

        private fun clean(raw: String): List<String> =
            norm(raw).replace("\r", "").replace("**", "").replace("__", "").replace("`", "")
                .split("\n").map { it.trim().trimStart('#', '>').trim() }

        /** آیا این متن «مشخصات آزمون معلم» است؟ (برای اینکه با جواب سوال‌ها قاطی نشود) */
        fun looksLike(raw: String): Boolean {
            val t = norm(raw)
            return t.contains("مشخصات آزمون") || (t.contains("نقشه") && t.contains("موضوع")) ||
                (t.contains("ترتیب") && Regex("(تستی|جای[ \u200c]?خالی|تشریحی)\\s*[:：]\\s*\\d").containsMatchIn(t))
        }

        /** null یعنی هیچ تعداد سوالی پیدا نشد */
        fun parse(raw: String): TeacherSpec? {
            val lines = clean(raw)
            val counts = LinkedHashMap<SpecType, Int>()
            val bareme = HashMap<SpecType, String>()
            val phrases = HashMap<SpecType, String>()
            val topics = ArrayList<TopicRef>()
            var order = emptyList<SpecType>()
            var levels = ""
            var difficulty = ""
            var inTopics = false
            for (line in lines) {
                if (line.isEmpty()) continue
                if (line.contains("نقشه") && line.contains("موضوع")) { inTopics = true; continue }
                if (inTopics) {
                    val m = topicRe.find(line)
                    if (m != null) {
                        topics.add(TopicRef(typeOf(m.groupValues[1]), m.groupValues[2].trim(), m.groupValues[3].trim()))
                        continue
                    }
                    if (line.startsWith("دستور") || line.startsWith("ترتیب") || line.startsWith("سطح") || line.startsWith("سختی")) {
                        inTopics = false
                    } else continue
                }
                val colon = line.indexOfFirst { it == ':' || it == '：' }
                val key = if (colon > 0) line.substring(0, colon).trim().trimStart('-', '•', '*', ' ') else ""
                val value = if (colon > 0) line.substring(colon + 1).trim() else ""
                when {
                    key.startsWith("ترتیب") -> {
                        order = value.split("،", ",", "←", "->", ">", "-", "؛", ";")
                            .mapNotNull { typeOf(it) }.distinct()
                    }
                    key.startsWith("سطح") || key.startsWith("ترکیب") -> levels = value
                    key.startsWith("سختی") -> difficulty = value
                    key.startsWith("دستور") -> {
                        val t = typeOf(key.removePrefix("دستورهای").removePrefix("دستور"))
                        if (t != null && value.isNotBlank()) phrases[t] = value.trim('«', '»', '"', ' ')
                    }
                    else -> {
                        val m = countRe.find(line)
                        val t = m?.let { typeOf(it.groupValues[1]) }
                        if (m != null && t != null && !key.startsWith("تعداد کل") && !key.contains("مجموع")) {
                            counts[t] = (counts[t] ?: 0) + (m.groupValues[2].toIntOrNull() ?: 0)
                            baremRe.find(line)?.let { bareme[t] = it.groupValues[1].replace('/', '.') }
                        }
                    }
                }
            }
            val real = counts.filterValues { it > 0 }
            if (real.isEmpty()) return null
            return TeacherSpec(real, bareme, order, levels, difficulty, phrases, topics)
        }
    }
}
