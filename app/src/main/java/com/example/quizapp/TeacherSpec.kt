package com.example.quizapp

/** نوع سوال در برگهٔ آزمون معلم */
enum class SpecType(val title: String) {
    TEST("تستی"),
    BLANK("جای‌خالی"),
    TF("درست و نادرست"),
    ESSAY("تشریحی")
}

/** یک سطر از «نقشهٔ موضوع‌ها»: سوالِ نمونه از کدام بخش یا صفحهٔ کتاب است */
data class TopicRef(
    val type: SpecType?, val section: String, val page: String,
    /** نوع بخشِ کتاب که سوال از آن آمده (مثلاً واژه‌آموزی، پایان درس، کلیدواژه، تمرین)؛ خالی = نامشخص */
    val part: String = "",
    /** نسبت سوال به کتاب؛ یکی از RELATIONS یا خالی */
    val relation: String = ""
)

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
 *   1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
 *   (دو ستون آخر اختیاری‌اند؛ مشخصات قدیمی بدون آن‌ها هم خوانده می‌شود)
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

    /** توزیع «بخش‌های کتاب» که معلم دستی اصلاح کرده؛ null یعنی همان توزیع تحلیل نمونه */
    var partsEdit: List<Pair<String, Int>>? = null

    /** تعداد سوال‌های نمونه از هر «بخش کتاب» (واژه‌آموزی، پایان درس، ...) به ترتیب اولین دیده‌شدن */
    fun partCounts(): List<Pair<String, Int>> {
        val map = LinkedHashMap<String, Int>()
        for (t in topics) {
            val k = t.part.trim()
            if (k.isEmpty() || k == "نامشخص") continue
            map[k] = (map[k] ?: 0) + 1
        }
        return map.map { it.key to it.value }
    }

    /** نسخهٔ تازه با توزیع بخش‌های اصلاح‌شده (null = برگشت به توزیع تحلیل)؛ برای اینکه Compose تغییر را ببیند */
    fun withParts(p: List<Pair<String, Int>>?): TeacherSpec =
        TeacherSpec(counts, bareme, order, levels, difficulty, phrases, topics).also { it.partsEdit = p?.takeIf { l -> l.isNotEmpty() } }

    /** توزیع بخش‌ها با در نظر گرفتن اصلاح معلم */
    fun effectiveParts(): List<Pair<String, Int>> = partsEdit?.takeIf { it.isNotEmpty() } ?: partCounts()

    /** تعداد سوال‌های نمونه به تفکیک «نسبت به کتاب» (به ترتیب ثابت RELATIONS) */
    fun relationCounts(): List<Pair<String, Int>> {
        val map = LinkedHashMap<String, Int>()
        for (t in topics) {
            if (t.relation.isBlank()) continue
            map[t.relation] = (map[t.relation] ?: 0) + 1
        }
        return RELATIONS.filter { map.containsKey(it) }.map { it to map.getValue(it) }
    }

    /**
     * نسخهٔ بدون «بخش‌هایی که سوال نشود»: سطرهای نقشهٔ موضوع‌ها و بخش‌های کتابی که نامشان با یکی از skip بخواند حذف می‌شود
     * (مثلاً «بیشتر بدانیم») تا توزیع نمونه سوالی از آن‌ها نخواهد. skip خالی یا بی‌تأثیر = همین شیء.
     */
    fun without(skip: List<String>): TeacherSpec {
        val ks = skip.map { SpecCompare.key(it) }.filter { it.length >= 2 }.distinct()
        if (ks.isEmpty()) return this
        fun hit(s: String): Boolean {
            val k = SpecCompare.key(s)
            if (k.isEmpty()) return false
            return ks.any { it == k || (it.length >= 3 && k.length >= 3 && (k.contains(it) || it.contains(k))) }
        }
        val t = topics.filter { !hit(it.part) && !hit(it.section) }
        val p = effectiveParts().filter { !hit(it.first) }
        if (t.size == topics.size && p.size == effectiveParts().size) return this
        return TeacherSpec(counts, bareme, order, levels, difficulty, phrases, t).also { it.partsEdit = p.takeIf { l -> l.isNotEmpty() } }
    }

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
        val bookParts = effectiveParts()
        if (bookParts.isNotEmpty()) out.add("بخش‌های کتاب: " + bookParts.joinToString("  •  ") { "${it.first} ${it.second}" })
        val rel = relationCounts()
        if (rel.isNotEmpty()) out.add("نسبت به کتاب: " + rel.joinToString("  •  ") { "${it.first} ${it.second}" })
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

        /**
         * چند «مشخصات» (مثلاً آزمون‌های چند سال) را یکی می‌کند: تعدادِ هر نوع میانگینِ سال‌هایی است که آن نوع را داشته‌اند،
         * بارم و دستورها از اولین سالی که نوشته، و نقشهٔ موضوع‌ها و بخش‌های کتاب جمعِ همه است.
         */
        fun merge(list: List<TeacherSpec>): TeacherSpec? {
            if (list.isEmpty()) return null
            if (list.size == 1) return list[0]
            val counts = LinkedHashMap<SpecType, Int>()
            val bareme = HashMap<SpecType, String>()
            val phrases = HashMap<SpecType, String>()
            for (t in DEFAULT_ORDER) {
                val vals = list.map { it.counts[t] ?: 0 }.filter { it > 0 }
                if (vals.isNotEmpty()) counts[t] = Math.round(vals.sum().toDouble() / vals.size).toInt().coerceAtLeast(1)
                list.firstNotNullOfOrNull { it.bareme[t]?.takeIf { b -> b.isNotBlank() } }?.let { bareme[t] = it }
                list.firstNotNullOfOrNull { it.phrases[t]?.takeIf { b -> b.isNotBlank() } }?.let { phrases[t] = it }
            }
            if (counts.isEmpty()) return null
            val order = list.firstOrNull { it.order.isNotEmpty() }?.order ?: emptyList()
            val levels = list.map { it.levels }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            val difficulty = list.map { it.difficulty }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            val topics = list.flatMap { it.topics }
            val parts = LinkedHashMap<String, Int>()
            for (sp in list) for ((k, v) in sp.effectiveParts()) parts[k] = (parts[k] ?: 0) + v
            return TeacherSpec(counts, bareme, order, levels, difficulty, phrases, topics)
                .withParts(parts.map { it.key to it.value })
        }

        /** نسبت یک سوال به کتاب (برچسب‌های ثابت؛ برنامه هر نوشتهٔ هوش مصنوعی را به یکی از این‌ها نگاشت می‌کند) */
        const val REL_VERBATIM = "عین کتاب"
        const val REL_NEW_DATA = "عدد یا داده تازه"
        const val REL_NEW_SITUATION = "موقعیت تازه"
        const val REL_MIXED = "ترکیب چند بخش"
        val RELATIONS = listOf(REL_VERBATIM, REL_NEW_DATA, REL_NEW_SITUATION, REL_MIXED)

        /** نوشتهٔ آزاد را به یکی از RELATIONS نگاشت می‌کند؛ ناشناخته = خالی */
        fun relationOf(word: String): String {
            val w = norm(word).replace(" ", "")
            return when {
                w.contains("ترکیب") || w.contains("چندبخش") -> REL_MIXED
                w.contains("عدد") || w.contains("داده") || w.contains("تغییر") -> REL_NEW_DATA
                w.contains("موقعیت") || w.contains("تازه") || w.contains("کاربرد") -> REL_NEW_SITUATION
                w.contains("عین") || w.contains("مستقیم") || w.contains("همان") || w.contains("خودکتاب") -> REL_VERBATIM
                else -> ""
            }
        }

        /** متنِ «نام بخش: تعداد» (هر بخش یک خط) را به توزیع بخش‌ها تبدیل می‌کند؛ سطر نامعتبر نادیده گرفته می‌شود */
        fun parseParts(text: String): List<Pair<String, Int>> {
            val out = ArrayList<Pair<String, Int>>()
            for (raw in norm(text).split("\n")) {
                val line = raw.trim().trimStart('-', '•', '*', ' ')
                if (line.isEmpty()) continue
                val m = Regex("^(.+?)\\s*[:：=]\\s*(\\d{1,3})\\s*(?:سوال)?\\s*$").find(line)
                val name = (m?.groupValues?.get(1) ?: line).trim()
                val n = m?.groupValues?.get(2)?.toIntOrNull() ?: 1
                if (name.length < 2 || n <= 0) continue
                val idx = out.indexOfFirst { it.first == name }
                if (idx >= 0) out[idx] = name to (out[idx].second + n) else out.add(name to n)
            }
            return out
        }

        /** برعکس parseParts: برای نمایش در پنجرهٔ ویرایش */
        fun partsToText(parts: List<Pair<String, Int>>): String = parts.joinToString("\n") { "${it.first}: ${it.second}" }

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

        /** یک سطر «نقشهٔ موضوع‌ها»: نوع | بخش درس | صفحه | بخش: ... | نسبت: ... (دو ستون آخر اختیاری و بی‌ترتیب) */
        private fun parseTopic(line: String): TopicRef? {
            val m = topicRe.find(line) ?: return null
            val cols = line.split("|").map { it.trim() }
            val head = cols[0].replace(Regex("^\\d{1,3}\\s*[.)\\-]\\s*"), "")
            var part = ""
            var rel = ""
            val pageParts = ArrayList<String>()
            for (c in cols.drop(2)) {
                val k = c.indexOfFirst { it == ':' || it == '：' }
                val key = if (k > 0) c.substring(0, k).trim() else ""
                val v = if (k > 0) c.substring(k + 1).trim() else ""
                when {
                    key.startsWith("بخش") && !key.contains("درس") -> part = v.trim('«', '»', '"', ' ')
                    key.startsWith("نسبت") -> rel = relationOf(v)
                    else -> pageParts.add(c)
                }
            }
            val page = pageParts.firstOrNull() ?: m.groupValues[3].trim()
            return TopicRef(typeOf(head), cols.getOrElse(1) { "" }, page, part, rel)
        }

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
                    val tr = parseTopic(line)
                    if (tr != null) {
                        topics.add(tr)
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
