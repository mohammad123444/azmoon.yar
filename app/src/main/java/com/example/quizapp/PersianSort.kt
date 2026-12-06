package com.example.quizapp

/**
 * مرتب‌سازی بر اساس ترتیب حروف الفبای فارسی (ا ب پ ت ث ج چ ح خ د ذ ر ز ژ س ش ص ض ط ظ ع غ ف ق ک گ ل م ن و ه ی).
 * ي/ی، ك/ک، آ/أ/إ/ا یکسان حساب می‌شوند و نیم‌فاصله و اعراب نادیده گرفته می‌شود؛ فاصله از همهٔ حرف‌ها جلوتر است.
 * حرف‌های غیرفارسی (لاتین، رقم) بعد از حرف‌های فارسی می‌آیند.
 */
object PersianSort {
    private const val ALPHABET = "ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی"

    private fun rank(c: Char): Int = when {
        c == ' ' -> 0
        else -> {
            val i = ALPHABET.indexOf(c)
            if (i >= 0) i + 10 else 1000 + c.code
        }
    }

    fun compare(a: String, b: String): Int {
        val x = ExamSearch.normalize(a).trim()
        val y = ExamSearch.normalize(b).trim()
        val n = minOf(x.length, y.length)
        for (i in 0 until n) {
            val d = rank(x[i]) - rank(y[i])
            if (d != 0) return d
        }
        if (x.length != y.length) return x.length - y.length
        return a.compareTo(b)
    }

    val comparator: Comparator<String> = Comparator { a, b -> compare(a, b) }

    fun sortNames(names: List<String>): List<String> = names.sortedWith(comparator)
}
