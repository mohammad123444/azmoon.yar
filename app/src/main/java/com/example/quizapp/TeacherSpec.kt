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

/** یک سوالِ «معرف» از نمونهٔ معلم، عیناً؛ فقط برای یاد گرفتنِ شیوهٔ نوشتن (گزینه‌های تستی با « / » جدا شده‌اند) */
data class StyleSample(val type: SpecType, val text: String)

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
 *   سوال منفی تستی: 20 درصد   (اختیاری؛ سهم تستی‌های منفی)
 *   همهٔ موارد یا هیچ‌کدام: 0 درصد   (اختیاری؛ سهم تستی‌هایی که چنین گزینه‌ای دارند)
 *   سبک تستی: صورت سوال: «کدام گزینه ...»، منفی حدود 20 درصد؛ گزینه‌ها: هم‌طول   (اختیاری؛ برای هر نوع یک خط)
 *   نمونه‌های سبک:   (اختیاری؛ حداکثر MAX_STYLE برای هر نوع)
 *   تستی | کدام گزینه ... ؟ الف) ... / ب) ... / ج) ... / د) ...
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

    /** سوال‌های معرفِ معلم برای یاد گرفتن سبک نوشتن (اختیاری؛ در تحلیل‌های قدیمی خالی است) */
    var styleSamples: List<StyleSample> = emptyList()

    /** توصیف سبک نوشتنِ هر نوع (شکل صورت سوال، گزینه‌ها، جای خالی، جملهٔ نادرست، ...)؛ اختیاری و در تحلیل‌های قدیمی خالی */
    var styleNotes: Map<SpecType, String> = emptyMap()

    /** سهم (درصد) تستی‌های «منفی» (کدام نادرست است و مانند آن) و تستی‌های دارای گزینهٔ «همهٔ موارد/هیچ‌کدام» در نمونه؛ null = گفته نشده */
    var negativePct: Int? = null
    var allNonePct: Int? = null

    /** اگر نقشهٔ موضوع‌ها به بازهٔ صفحه‌های فرستاده‌شده محدود شده باشد (inPages): همان بازه، و تعداد سوال‌های نمونه که بیرونش بود */
    var pageRange: IntRange? = null
        private set
    var outsideTopics: Int = 0
        private set

    /**
     * «فقط شیوه»: نمونهٔ معلم از فصل‌ها یا صفحه‌های دیگرِ کتاب است، پس نقشهٔ موضوع‌ها (فصل و صفحهٔ خاصِ نمونه) کنار رفته
     * و فقط چیزهایی مانده که در هر فصل تکرار می‌شوند: تعداد و ترتیب نوع‌ها، سطح، سختی، سبک نوشتن، توزیع «بخش‌های کتاب»
     * و نسبت «عین کتاب / موقعیت تازه». موضوع‌ها را هوش مصنوعی از خودِ فایلِ فرستاده‌شده انتخاب می‌کند.
     */
    var styleOnly: Boolean = false
        private set

    /** نسبت‌های «نسبت به کتاب» که هنگام styleOnly از نقشهٔ کاملِ نمونه ثابت شده‌اند (null = از سطرهای نقشه حساب شود) */
    private var relFrozen: List<Pair<String, Int>>? = null

    /** نسخهٔ تازه با نقشهٔ موضوع‌ها و توزیع بخش‌های داده‌شده؛ بازهٔ صفحه و شمارندهٔ بیرون‌ازبازه همراه می‌ماند */
    private fun derive(
        t: List<TopicRef>, p: List<Pair<String, Int>>?, range: IntRange? = pageRange, outside: Int = outsideTopics,
        rels: List<Pair<String, Int>>? = relFrozen, only: Boolean = styleOnly
    ): TeacherSpec =
        TeacherSpec(counts, bareme, order, levels, difficulty, phrases, t).also {
            it.partsEdit = p?.takeIf { l -> l.isNotEmpty() }
            it.pageRange = range
            it.outsideTopics = outside
            it.relFrozen = rels
            it.styleOnly = only
            it.styleSamples = styleSamples
            it.styleNotes = styleNotes
            it.negativePct = negativePct
            it.allNonePct = allNonePct
        }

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
        // در حالت «فقط شیوه» نقشه خالی است و توزیعِ بخش‌ها همان partsEdit است؛ برگشت به «توزیع تحلیل» آن را پاک نمی‌کند
        derive(topics, if (p == null && styleOnly) partsEdit else p)

    /** توزیع بخش‌ها با در نظر گرفتن اصلاح معلم */
    fun effectiveParts(): List<Pair<String, Int>> = partsEdit?.takeIf { it.isNotEmpty() } ?: partCounts()

    /** تعداد سوال‌های نمونه به تفکیک «نسبت به کتاب» (به ترتیب ثابت RELATIONS) */
    fun relationCounts(): List<Pair<String, Int>> {
        relFrozen?.let { return it }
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
        return derive(t, p)
    }

    /**
     * نسخهٔ محدود به صفحه‌های فرستاده‌شده (from تا to، شمارهٔ صفحهٔ کتاب): سطرهای نقشهٔ موضوع‌ها که همهٔ صفحه‌هایشان بیرون بازه است
     * حذف می‌شود و توزیع بخش‌ها و نسبت‌ها از سطرهای باقی‌مانده دوباره حساب می‌شود. سطری که شمارهٔ صفحه‌اش خوانده نشود
     * (مثلاً «[؟]») نگه داشته می‌شود. اگر چیزی بیرون بازه نبود، همین شیء برمی‌گردد.
     * اگر معلم «بخش‌های کتاب» را دستی اصلاح کرده، هر بخش به نسبت سوال‌های باقی‌ماندهٔ همان بخش در نقشه کم می‌شود
     * (بخشی که در نقشه نیست و دستی اضافه شده همان‌طور می‌ماند؛ بخشی که هیچ سوالش در بازه نیست حذف می‌شود).
     */
    fun inPages(from: Int, to: Int): TeacherSpec {
        if (from < 1 || to < from || topics.isEmpty()) return this
        val kept = topics.filter { pageSpans(it.page)?.none { sp -> sp.first <= to && sp.last >= from } != true }
        if (kept.size == topics.size) return this
        // هیچ سوالِ نمونه‌ای از این صفحه‌ها نیست (نمونه از فصل‌های دیگر است): موضوع‌ها کنار می‌روند ولی شیوه و نسبت‌ها می‌مانند
        if (kept.isEmpty()) return toStyleOnly(from, to)
        val edited = partsEdit
        val newParts: List<Pair<String, Int>>? = if (edited == null) null else {
            fun count(list: List<TopicRef>): Map<String, Int> {
                val m = HashMap<String, Int>()
                for (t in list) {
                    val k = SpecCompare.key(t.part)
                    if (k.isNotEmpty() && t.part.trim() != "نامشخص") m[k] = (m[k] ?: 0) + 1
                }
                return m
            }
            val before = count(topics)
            val after = count(kept)
            edited.mapNotNull { (name, c) ->
                val k = SpecCompare.key(name)
                val b = before[k] ?: 0
                when {
                    b == 0 -> name to c
                    (after[k] ?: 0) == 0 -> null
                    else -> name to Math.round(c.toDouble() * (after.getValue(k)) / b).toInt().coerceAtLeast(1)
                }
            }
        }
        return derive(kept, newParts, from..to, outsideTopics + (topics.size - kept.size))
    }

    /**
     * نسخهٔ «فقط شیوه» برای فایلی که صفحه‌های from تا to را دارد: نقشهٔ موضوع‌ها (فصل و صفحهٔ خاصِ نمونه) خالی می‌شود،
     * ولی توزیع «بخش‌های کتاب» (با اصلاح معلم) و نسبت‌های «نسبت به کتاب» از کلِ نمونه ثابت می‌ماند، چون در هر فصل تکرار می‌شوند.
     */
    fun toStyleOnly(from: Int, to: Int): TeacherSpec {
        if (styleOnly) return this
        return derive(emptyList(), effectiveParts(), from..to, outsideTopics + topics.size, relationCounts(), true)
    }

    /** بازهٔ صفحه‌هایی که سطرهای نقشهٔ موضوع‌ها از آن‌ها آمده‌اند (کوچک‌ترین تا بزرگ‌ترین شمارهٔ خوانده‌شده)؛ null = صفحه‌ای خوانده نشد */
    fun sampleCoverage(): IntRange? {
        var lo = Int.MAX_VALUE
        var hi = 0
        for (t in topics) {
            val spans = pageSpans(t.page) ?: continue
            for (r in spans) { lo = minOf(lo, r.first); hi = maxOf(hi, r.last) }
        }
        return if (hi in 1 until Int.MAX_VALUE && lo <= hi) lo..hi else null
    }

    /**
     * نمونه برای فایلِ صفحه‌های from تا to: اگر نمونه کمتر از نیمی از این صفحه‌ها را پوشش بدهد (مثلاً نمونه فقط از فصل ۱ و ۲ است
     * و فایل فصل‌های دیگر هم دارد) نقشهٔ موضوع‌ها کنار می‌رود و فقط شیوه می‌ماند، وگرنه همه سوال‌ها به همان فصل‌های نمونه می‌چسبند.
     * styleOnlyOverride: true = همیشه «فقط شیوه»؛ false = همیشه نقشهٔ موضوع‌ها (فقط بازه را محدود می‌کند)؛ null = خودکار.
     */
    fun forRange(from: Int, to: Int, styleOnlyOverride: Boolean? = null): TeacherSpec {
        if (from < 1 || to < from || topics.isEmpty()) return this
        if (styleOnlyOverride == true) return toStyleOnly(from, to)
        if (styleOnlyOverride == null) {
            val c = sampleCoverage()
            if (c != null) {
                val overlap = maxOf(0, minOf(c.last, to) - maxOf(c.first, from) + 1)
                if (overlap * 2 < (to - from + 1)) return toStyleOnly(from, to)
            }
        }
        return inPages(from, to)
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
        if (negativePct != null || allNonePct != null) {
            out.add("تستی: " + listOfNotNull(
                negativePct?.let { "منفی $it٪" }, allNonePct?.let { "همهٔ موارد/هیچ‌کدام $it٪" }
            ).joinToString("  •  "))
        }
        if (styleNotes.isNotEmpty()) {
            out.add("سبک نوشتن: " + DEFAULT_ORDER.filter { styleNotes.containsKey(it) }.joinToString("  •  ") { it.title })
        }
        if (styleSamples.isNotEmpty()) {
            out.add("نمونهٔ سبک معلم: " + DEFAULT_ORDER.mapNotNull { t ->
                styleSamples.count { it.type == t }.takeIf { it > 0 }?.let { "${t.title} $it" }
            }.joinToString("  •  "))
        }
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

        /** حداکثر نمونهٔ سبک برای هر نوع سوال، و حداکثر طول هر نمونه (برای کوتاه ماندن پیام) */
        const val MAX_STYLE = 3
        const val MAX_STYLE_LEN = 400
        const val MAX_NOTE_LEN = 300

        /**
         * چند «مشخصات» (مثلاً آزمون‌های چند سال) را یکی می‌کند: تعدادِ هر نوع میانگینِ سال‌هایی است که آن نوع را داشته‌اند،
         * بارم و دستورها از اولین سالی که نوشته، و نقشهٔ موضوع‌ها و بخش‌های کتاب جمعِ همه است.
         */
        fun merge(list: List<TeacherSpec>, weights: List<Double>? = null): TeacherSpec? {
            if (list.isEmpty()) return null
            if (list.size == 1) return list[0]
            // وزن هر مشخصات (مثلاً سال تازه‌تر بیشتر)؛ بدون وزن یا با وزن‌های ناهماهنگ، همه برابرند = میانگین ساده
            val w = if (weights != null && weights.size == list.size) weights.map { it.coerceAtLeast(0.01) } else list.map { 1.0 }
            val meanW = w.average()
            val counts = LinkedHashMap<SpecType, Int>()
            val bareme = HashMap<SpecType, String>()
            val phrases = HashMap<SpecType, String>()
            for (t in DEFAULT_ORDER) {
                val idx = list.indices.filter { (list[it].counts[t] ?: 0) > 0 }
                if (idx.isNotEmpty()) {
                    val num = idx.sumOf { w[it] * (list[it].counts[t] ?: 0) }
                    counts[t] = Math.round(num / idx.sumOf { w[it] }).toInt().coerceAtLeast(1)
                }
                list.firstNotNullOfOrNull { it.bareme[t]?.takeIf { b -> b.isNotBlank() } }?.let { bareme[t] = it }
                list.firstNotNullOfOrNull { it.phrases[t]?.takeIf { b -> b.isNotBlank() } }?.let { phrases[t] = it }
            }
            if (counts.isEmpty()) return null
            val order = list.firstOrNull { it.order.isNotEmpty() }?.order ?: emptyList()
            val levels = list.map { it.levels }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            val difficulty = list.map { it.difficulty }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
            val topics = list.flatMap { it.topics }
            val parts = LinkedHashMap<String, Double>()
            for ((i, sp) in list.withIndex()) for ((k, v) in sp.effectiveParts()) parts[k] = (parts[k] ?: 0.0) + v * (w[i] / meanW)
            // نمونه‌های سبک: از هر سال به نوبت (تا هر سال سهمی داشته باشد) و حداکثر MAX_STYLE برای هر نوع
            val style = ArrayList<StyleSample>()
            for (t in DEFAULT_ORDER) {
                val lists = list.map { sp -> sp.styleSamples.filter { it.type == t } }
                var i = 0
                var taken = 0
                while (taken < MAX_STYLE && lists.any { i < it.size }) {
                    for (l in lists) if (taken < MAX_STYLE && i < l.size) { style.add(l[i]); taken++ }
                    i++
                }
            }
            // توصیف سبک: اگر سال‌ها فرق داشت، حداکثر دو توصیفِ متفاوت کنار هم
            val notes = LinkedHashMap<SpecType, String>()
            for (t in DEFAULT_ORDER) {
                val d = list.mapNotNull { it.styleNotes[t]?.takeIf { n -> n.isNotBlank() } }.distinct().take(2)
                if (d.isNotEmpty()) notes[t] = d.joinToString(" / ").take(MAX_NOTE_LEN * 2)
            }
            return TeacherSpec(counts, bareme, order, levels, difficulty, phrases, topics)
                .withParts(parts.map { it.key to Math.round(it.value).toInt().coerceAtLeast(1) })
                .also {
                    it.styleSamples = style; it.styleNotes = notes
                    it.negativePct = weightedPct(list, w) { sp -> sp.negativePct }
                    it.allNonePct = weightedPct(list, w) { sp -> sp.allNonePct }
                }
        }

        /** میانگین وزنیِ یک درصد (فقط مشخصاتی که آن را گفته‌اند)؛ null = هیچ‌کدام نگفته‌اند */
        private fun weightedPct(list: List<TeacherSpec>, w: List<Double>, sel: (TeacherSpec) -> Int?): Int? {
            val idx = list.indices.filter { sel(list[it]) != null }
            if (idx.isEmpty()) return null
            return Math.round(idx.sumOf { w[it] * (sel(list[it]) ?: 0) } / idx.sumOf { w[it] }).toInt()
        }

        /**
         * صفحه‌های یک سطر نقشهٔ موضوع‌ها («صفحهٔ ۱۴»، «صفحهٔ 14 و 15»، «ص ۱۴-۱۶»، «14 تا 16») به‌صورت فهرست بازه؛
         * null = شمارهٔ صفحه‌ای پیدا نشد (نامشخص). عدد داخل پرانتز و عددهای پیش از واژهٔ «صفحه» (مثلاً شمارهٔ درس) حساب نمی‌شود.
         */
        fun pageSpans(page: String): List<IntRange>? {
            var s = norm(page).replace(Regex("[(\\[（][^)\\]）]*[)\\]）]"), " ")
            val at = s.indexOf("صفحه")
            if (at >= 0) s = s.substring(at)
            val out = ArrayList<IntRange>()
            for (m in Regex("(?<!\\d)(\\d{1,4})(?!\\d)(?:\\s*(?:تا|[-–—~])\\s*(\\d{1,4})(?!\\d))?").findAll(s)) {
                val a = m.groupValues[1].toIntOrNull() ?: continue
                val b = m.groupValues[2].toIntOrNull() ?: a
                out.add(minOf(a, b)..maxOf(a, b))
            }
            return out.ifEmpty { null }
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

        /** خطی که «کلید: مقدار» مشخصاتِ اصلی است (پایان‌دهندهٔ نقشهٔ موضوع‌ها و نمونه‌های سبک) */
        private fun isKeyLine(line: String): Boolean {
            if (line.startsWith("دستور") || line.startsWith("ترتیب") || line.startsWith("سطح") || line.startsWith("سختی") || line.startsWith("سبک")) return true
            // کلیدِ درصدی فقط وقتی «کلید: مقدار» است و پیش از دونقطه «|» نیست (وگرنه سطرِ نقشه‌ای مثل «اعداد منفی» را اشتباه می‌گیرد)
            val c = line.indexOfFirst { it == ':' || it == '：' }
            return c > 0 && !line.substring(0, c).contains('|') && isPctKey(line.substring(0, c))
        }

        private fun isPctKey(key: String): Boolean {
            val k = key.trim().trimStart('-', '•', '*', ' ')
            return k.length <= 40 && (k.contains("منفی") || (k.contains("همه") && k.contains("هیچ")))
        }

        private fun pctOf(value: String): Int? =
            Regex("\\d{1,3}(?:\\.\\d+)?").find(value)?.value?.toDoubleOrNull()?.let { Math.round(it).toInt().coerceIn(0, 100) }

        /** مثل clean ولی بدون یکدست‌سازی (نیم‌فاصله و ارقام فارسی می‌مانند)؛ سطر به سطر هم‌تراز با clean */
        private fun cleanKeep(raw: String): List<String> =
            raw.replace("\r", "").replace("**", "").replace("__", "").replace("`", "")
                .split("\n").map { it.trim().trimStart('#', '>').trim() }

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
            val keep = cleanKeep(raw)
            val style = ArrayList<StyleSample>()
            val notes = LinkedHashMap<SpecType, String>()
            var negPct: Int? = null
            var allNone: Int? = null
            var inStyle = false
            val counts = LinkedHashMap<SpecType, Int>()
            val bareme = HashMap<SpecType, String>()
            val phrases = HashMap<SpecType, String>()
            val topics = ArrayList<TopicRef>()
            var order = emptyList<SpecType>()
            var levels = ""
            var difficulty = ""
            var inTopics = false
            for ((li, line) in lines.withIndex()) {
                if (line.isEmpty()) continue
                if (line.contains("نقشه") && line.contains("موضوع")) { inTopics = true; inStyle = false; continue }
                if (line.contains("نمونه") && line.contains("سبک") && !line.contains("|") && !line.startsWith("سبک") && !line.startsWith("-")) { inStyle = true; inTopics = false; continue }
                if (inStyle && isKeyLine(line)) inStyle = false
                if (inStyle) {
                    // «نوع | متن سوال»؛ متن از نسخهٔ بدون یکدست‌سازی گرفته می‌شود تا نیم‌فاصله‌ها بماند
                    val bar = line.indexOf('|')
                    val head = if (bar > 0) line.substring(0, bar).replace(Regex("^\\s*(?:[-•*]\\s*)?\\d{1,3}\\s*[.)\\-]\\s*"), "") else ""
                    val t = if (bar > 0) typeOf(head) else null
                    if (t != null) {
                        val orig = keep.getOrNull(li).orEmpty()
                        val ob = orig.indexOf('|')
                        val text = (if (ob >= 0) orig.substring(ob + 1) else line.substring(bar + 1)).trim().trim('«', '»', '"').trim()
                        if (text.length >= 8 && style.count { it.type == t } < MAX_STYLE) style.add(StyleSample(t, text.take(MAX_STYLE_LEN)))
                        continue
                    }
                    if (isKeyLine(line)) inStyle = false else continue
                }
                if (inTopics) {
                    val tr = if (isKeyLine(line)) null else parseTopic(line)
                    if (tr != null) {
                        topics.add(tr)
                        continue
                    }
                    if (isKeyLine(line)) {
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
                    isPctKey(key) && !key.startsWith("سبک") -> {
                        val v = pctOf(value)
                        if (v != null) { if (key.contains("منفی")) negPct = v else allNone = v }
                    }
                    key.startsWith("سبک") -> {
                        // متن از نسخهٔ بدون یکدست‌سازی می‌آید تا نیم‌فاصله بماند
                        val orig = keep.getOrNull(li).orEmpty()
                        val ov = orig.indexOfFirst { it == ':' || it == '：' }.let { k -> if (k >= 0) orig.substring(k + 1).trim() else value }
                        val t = typeOf(key.removePrefix("سبک"))
                        if (t != null && ov.length >= 6) notes[t] = ov.take(MAX_NOTE_LEN)
                    }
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
            return TeacherSpec(real, bareme, order, levels, difficulty, phrases, topics).also { it.styleSamples = style; it.styleNotes = notes; it.negativePct = negPct; it.allNonePct = allNone }
        }
    }
}
