package com.example.quizapp

/**
 * اعتبارسنجیِ «مشخصات آزمون معلم» پیش از ثبت (جوابی که معلم از هوش مصنوعی paste می‌کند).
 * به‌جای یک پیام کلیِ «پیدا نشد»، دقیق می‌گوید چه چیزی اشکال دارد و یک «پیام اصلاح» برای هوش مصنوعی می‌سازد.
 *
 * - خطا (errors): چیزی قابل ثبت نیست (متن خالی، مشخصات نیست، هیچ تعدادی خوانده نشد).
 * - هشدار مهم (serious): ثبت می‌شود ولی احتمالاً متن ناقص یا خراب است (مثلاً نقشهٔ موضوع‌ها نیمه‌کاره)؛ از معلم تأیید گرفته می‌شود.
 * - نکتهٔ جزئی (minor): ثبت می‌شود و فقط یادآوری است.
 */
object SpecCheck {
    class Result(
        val spec: TeacherSpec?,
        val errors: List<String>,
        val serious: List<String>,
        val minor: List<String>
    ) {
        /** بدون هیچ خطا و هشدار مهم؛ بدون پرسش ثبت شود */
        val clean: Boolean get() = spec != null && errors.isEmpty() && serious.isEmpty()
        val problems: List<String> get() = errors + serious
    }

    private fun digits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                'ي' -> sb.append('ی')
                'ك' -> sb.append('ک')
                '‌' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private val keyStarts = listOf("دستور", "ترتیب", "سطح", "سختی", "سبک", "نمونه")

    fun check(raw: String): Result {
        val text = digits(raw).replace("\r", "").replace("**", "").replace("__", "").replace("`", "")
        if (text.isBlank()) {
            return Result(null, listOf("متنی کپی نشده است."), emptyList(), emptyList())
        }
        val spec = TeacherSpec.parse(raw)
        val lines = text.split("\n").map { it.trim().trimStart('#', '>').trim() }
        if (spec == null) return Result(null, explainFailure(text, lines), emptyList(), emptyList())

        val serious = ArrayList<String>()
        val minor = ArrayList<String>()

        // ۱) نقشهٔ موضوع‌ها: سطرهای خوانده‌نشده، ناقص‌بودن، ناهماهنگی با تعداد سوال‌ها
        val mapAt = lines.indexOfFirst { it.contains("نقشه") && it.contains("موضوع") }
        if (mapAt >= 0) {
            val rows = ArrayList<String>()
            for (i in mapAt + 1 until lines.size) {
                val l = lines[i]
                if (l.isEmpty()) continue
                if (keyStarts.any { l.startsWith(it) }) break
                if (l.contains('|')) rows.add(l) else if (l.contains(':') && !l.contains('|')) break
            }
            if (spec.topics.isEmpty()) {
                serious.add("«نقشهٔ موضوع‌ها» هست ولی هیچ سطرش خوانده نشد. هر سطر باید این شکل باشد: «نوع | فصل و درس | صفحه | بخش: ... | نسبت: ...».")
            } else {
                val bad = rows.size - spec.topics.size
                if (bad > 0) {
                    serious.add("$bad سطر از نقشهٔ موضوع‌ها خوانده نشد (شکل سطر درست نیست یا ناقص کپی شده).")
                }
                val noType = spec.topics.count { it.type == null }
                if (noType > 0) minor.add("$noType سطر نقشه نوع سوال مشخصی ندارد (تستی، جای‌خالی، ...).")
                val noPage = spec.topics.count { TeacherSpec.pageSpans(it.page) == null }
                if (noPage * 2 > spec.topics.size) {
                    serious.add("بیشتر سطرهای نقشه شمارهٔ صفحه ندارند ($noPage از ${spec.topics.size})؛ برای ارسال بازهٔ صفحه به شمارهٔ صفحه نیاز است.")
                } else if (noPage > 0) {
                    minor.add("$noPage سطر نقشه شمارهٔ صفحه ندارد.")
                }
                // نقشه باید برای هر سوالِ نمونه یک سطر داشته باشد؛ خیلی کمتر یعنی احتمالاً وسط متن قطع شده
                val total = spec.total
                if (total >= 5 && spec.topics.size * 10 < total * 7) {
                    serious.add("نقشهٔ موضوع‌ها ${spec.topics.size} سطر دارد ولی مجموع سوال‌ها $total است؛ احتمالاً جواب نیمه‌کاره کپی شده.")
                }
                if (spec.topics.size > total + 3) {
                    serious.add("نقشهٔ موضوع‌ها ${spec.topics.size} سطر دارد ولی مجموع سوال‌ها فقط $total است؛ شاید تعدادها اشتباه نوشته شده باشند.")
                }
                for ((t, c) in spec.counts) {
                    val n = spec.topics.count { it.type == t }
                    if (n > c) serious.add("برای «${t.title}» $n سطر در نقشه هست ولی تعدادش $c نوشته شده.")
                }
            }
        } else {
            minor.add("«نقشهٔ موضوع‌ها» در متن نیست؛ برنامه فقط تعداد سوال‌ها را دارد و مقایسهٔ بخش‌ها ممکن نیست.")
        }

        // ۲) قطع‌شدن در انتهای متن
        val last = lines.lastOrNull { it.isNotEmpty() }.orEmpty()
        if (last.endsWith("|") || last.endsWith("...") || last.endsWith("…")) {
            serious.add("آخرین خط متن نیمه‌کاره به نظر می‌رسد: «${last.takeLast(40)}». احتمالاً بقیهٔ جواب کپی نشده.")
        }

        // ۳) ترتیب و بارم
        if (lines.none { it.startsWith("ترتیب") }) {
            minor.add("خط «ترتیب» نیست؛ ترتیب پیش‌فرض (تستی، جای‌خالی، درست‌نادرست، تشریحی) به کار می‌رود.")
        } else {
            val missing = spec.order.filter { (spec.counts[it] ?: 0) == 0 }
            if (missing.isNotEmpty()) minor.add("در «ترتیب» نوعی آمده که تعدادی ندارد: ${missing.joinToString("، ") { it.title }}.")
            if (spec.order.isEmpty()) minor.add("خط «ترتیب» خوانده نشد؛ ترتیب پیش‌فرض به کار می‌رود.")
        }
        val noBareme = spec.counts.keys.filter { spec.bareme[it].isNullOrBlank() }
        if (noBareme.isNotEmpty()) minor.add("بارمِ هر سوال برای ${noBareme.joinToString("، ") { it.title }} نیست.")

        // ۴) درصدهای «سطح»: جمع باید حدود ۱۰۰ باشد
        val pcts = Regex("(\\d{1,3})\\s*(?:درصد|%)").findAll(digits(spec.levels)).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        if (pcts.size >= 2 && pcts.sum() !in 95..105) {
            serious.add("درصدهای «سطح» (${pcts.joinToString(" + ")}) روی هم ${pcts.sum()} می‌شود، نه ۱۰۰.")
        }
        if (spec.levels.isBlank()) minor.add("خط «سطح» نیست یا خالی است.")

        // ۵) تعدادهای غیرعادی
        for ((t, c) in spec.counts) {
            if (c > 60) serious.add("تعداد «${t.title}» برابر $c است که برای یک آزمون غیرعادی است؛ شاید عدد دیگری (مثل شمارهٔ صفحه) خوانده شده.")
        }
        return Result(spec, emptyList(), serious, minor)
    }

    /** چرا هیچ تعدادی خوانده نشد؟ تا حد امکان دقیق */
    private fun explainFailure(text: String, lines: List<String>): List<String> {
        val out = ArrayList<String>()
        val looks = TeacherSpec.looksLike(text)
        val typeNoColon = lines.firstOrNull { l ->
            TeacherSpec.typeOf(l.substringBefore('|').take(30)) != null &&
                !l.contains(':') && !l.contains('：') && Regex("\\d").containsMatchIn(l) && !l.contains('|')
        }
        val typeNoNumber = lines.firstOrNull { l ->
            val k = l.indexOfFirst { it == ':' || it == '：' }
            k > 0 && TeacherSpec.typeOf(l.substring(0, k)) != null && !Regex("^\\s*\\d").containsMatchIn(l.substring(k + 1))
        }
        when {
            !looks && lines.none { TeacherSpec.typeOf(it) != null } ->
                out.add("این متن شبیه «مشخصات آزمون» نیست (شاید جوابِ دیگری یا متنِ اشتباه کپی شده).")
            typeNoColon != null ->
                out.add("خطی مثل «${typeNoColon.take(40)}» دونقطه ندارد. شکل درست: «تستی: 10».")
            typeNoNumber != null ->
                out.add("جلوی «${typeNoNumber.take(40)}» عدد نیست. شکل درست: «تستی: 10».")
            else ->
                out.add("هیچ خطِ «نوع سوال: تعداد» پیدا نشد (مثلاً «تستی: 10» یا «جای‌خالی: 5»).")
        }
        if (text.length < 40) out.add("متن خیلی کوتاه است؛ احتمالاً فقط بخشی از جواب کپی شده.")
        return out
    }

    /** پیامی که معلم به هوش مصنوعی می‌فرستد تا همین مشخصات را درست و کامل دوباره بنویسد */
    fun fixMessage(problems: List<String>): String {
        val list = problems.mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n")
        return "مشخصات آزمون معلمی که نوشتی در برنامه اشکال دارد:\n$list\n\n" +
            "لطفاً همان مشخصات را از اول و کامل، با همان قالب ثابت، دوباره بنویس و اشکال‌های بالا را اصلاح کن. " +
            "هر مورد در یک خط، بدون توضیح اضافه و بدون جدول؛ نقشهٔ موضوع‌ها را تا آخر بنویس و وسطش قطع نکن."
    }
}
