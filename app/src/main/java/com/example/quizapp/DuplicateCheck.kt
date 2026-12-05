package com.example.quizapp

/**
 * هشدار «سوال تکراری»: سوال‌های تازه را با سوال‌های ثبت‌شدهٔ همان فصل (و با هم) مقایسه می‌کند.
 * شباهت = اشتراک واژه‌ها (بدون توجه به فاصله، نشانه‌گذاری و تفاوت‌های ي/ی و ك/ک)؛ فقط هشدار می‌دهد و جلوی ذخیره را نمی‌گیرد.
 */
object DuplicateCheck {
    /** شمارهٔ سوال تازه (از ۱)، متن آن، متن سوال مشابه و جای آن (عنوان آزمون یا «همین آزمون») */
    class Hit(val number: Int, val text: String, val similar: String, val where: String)

    private const val THRESHOLD = 0.8
    private const val MIN_WORDS = 3
    private val nonWord = Regex("[^\\p{L}\\p{N}]+")

    private fun words(s: String): Set<String> =
        ExamSearch.normalize(s).replace(nonWord, " ").trim().split(" ").filter { it.isNotEmpty() }.toSet()

    private fun similar(a: Set<String>, b: Set<String>): Boolean {
        if (a.size < MIN_WORDS || b.size < MIN_WORDS) return false
        val inter = a.count { it in b }
        val union = a.size + b.size - inter
        return union > 0 && inter.toDouble() / union >= THRESHOLD
    }

    /**
     * fresh: متن سوال‌های تازه؛ chapter: فصل آزمون؛ ignoreKey: کلید آزمونی که در حال ویرایش است (با خودش مقایسه نشود).
     */
    fun find(book: Book?, chapter: String, ignoreKey: String?, fresh: List<String>): List<Hit> {
        if (fresh.isEmpty()) return emptyList()
        val existing = ArrayList<Triple<Set<String>, String, String>>() // واژه‌ها، متن، عنوان آزمون
        book?.exams.orEmpty().filter { it.chapter == chapter && it.key != ignoreKey }.forEach { e ->
            e.questions.forEach { q -> existing.add(Triple(words(q.q), q.q, e.title)) }
        }
        val freshWords = fresh.map { words(it) }
        val hits = ArrayList<Hit>()
        for (i in fresh.indices) {
            val w = freshWords[i]
            val old = existing.firstOrNull { similar(w, it.first) }
            if (old != null) {
                hits.add(Hit(i + 1, fresh[i], old.second, old.third))
                continue
            }
            // تکرار میان خودِ سوال‌های تازه (فقط با سوال قبلی‌تر؛ تا هر جفت یک بار گزارش شود)
            val j = (0 until i).firstOrNull { similar(w, freshWords[it]) }
            if (j != null) hits.add(Hit(i + 1, fresh[i], fresh[j], "همین آزمون، سوال ${j + 1}"))
        }
        return hits
    }
}
