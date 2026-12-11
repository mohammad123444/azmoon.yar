package com.example.quizapp

/**
 * ترتیب طبیعی فصل‌ها: «فصل اول، دوم، سوم …» و «فصل ۱، ۲، ۱۰» به ترتیب عدد (نه حروف) می‌آیند، حتی اگر فصل‌ها
 * به ترتیب دیگری ساخته شده باشند. اعداد فارسی/عربی/لاتین و عددهای حرفی (اول، دوم، … بیستم؛ یک، دو، …) یکی حساب می‌شوند.
 * نام‌های بدون عدد (مثلاً «مقدمه») اول می‌آیند و بین خودشان به ترتیب الفبای فارسی‌اند.
 * نام‌های عددی: اول بخش حرفی (مثلاً «درس» پیش از «فصل» به الفبا)، بعد شماره.
 */
object ChapterOrder {
    private val words: Map<String, Int> = mapOf(
        "اول" to 1, "یکم" to 1, "دوم" to 2, "سوم" to 3, "چهارم" to 4, "پنجم" to 5, "ششم" to 6, "هفتم" to 7, "هشتم" to 8,
        "نهم" to 9, "دهم" to 10, "یازدهم" to 11, "دوازدهم" to 12, "سیزدهم" to 13, "چهاردهم" to 14, "پانزدهم" to 15,
        "شانزدهم" to 16, "هفدهم" to 17, "هجدهم" to 18, "نوزدهم" to 19, "بیستم" to 20, "سیام" to 30,
        "یک" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5, "شش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10
    )

    private sealed class Tok {
        class Num(val n: Long) : Tok()
        class Txt(val s: String) : Tok()
    }

    private fun tokens(name: String): List<Tok> {
        val s = ExamSearch.normalize(name).trim()
        val out = ArrayList<Tok>()
        val buf = StringBuilder()
        fun flushText() {
            if (buf.isEmpty()) return
            for (w in buf.toString().split(' ').filter { it.isNotEmpty() }) {
                val n = words[w]
                out.add(if (n != null) Tok.Num(n.toLong()) else Tok.Txt(w))
            }
            buf.clear()
        }
        var i = 0
        while (i < s.length) {
            if (s[i] in '0'..'9') {
                flushText()
                var j = i
                while (j < s.length && s[j] in '0'..'9') j++
                out.add(Tok.Num(s.substring(i, j).take(15).toLong()))
                i = j
            } else {
                buf.append(s[i]); i++
            }
        }
        flushText()
        return out
    }

    fun compare(a: String, b: String): Int {
        val ta = tokens(a)
        val tb = tokens(b)
        val na = ta.any { it is Tok.Num }
        val nb = tb.any { it is Tok.Num }
        if (na != nb) return if (na) 1 else -1 // بدون عدد اول
        for (i in 0 until minOf(ta.size, tb.size)) {
            val x = ta[i]
            val y = tb[i]
            val d = when {
                x is Tok.Num && y is Tok.Num -> x.n.compareTo(y.n)
                x is Tok.Txt && y is Tok.Txt -> PersianSort.compare(x.s, y.s)
                x is Tok.Num -> 1
                else -> -1
            }
            if (d != 0) return d
        }
        if (ta.size != tb.size) return ta.size - tb.size
        return PersianSort.compare(a, b)
    }

    val comparator: Comparator<String> = Comparator { a, b -> compare(a, b) }
}
