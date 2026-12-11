package com.example.quizapp

import org.junit.Test

// ترتیب فصل‌ها (اول، دوم، سوم … / ۱، ۲، ۱۰) و ترتیب الفبایی کتاب‌ها
class ChapterOrderTest {
    private fun sorted(vararg names: String) = names.toList().sortedWith(ChapterOrder.comparator)

    @Test
    fun chaptersFollowNaturalOrder() {
        Chk.reset()
        check("ordinal words", sorted("فصل سوم", "فصل اول", "فصل دوم") == listOf("فصل اول", "فصل دوم", "فصل سوم"))
        check("later words", sorted("فصل دهم", "فصل نهم", "فصل یازدهم", "فصل چهارم") == listOf("فصل چهارم", "فصل نهم", "فصل دهم", "فصل یازدهم"))
        check("digits numeric not alphabetic", sorted("فصل ۱۰", "فصل ۲", "فصل ۱") == listOf("فصل ۱", "فصل ۲", "فصل ۱۰"))
        check("latin and arabic digits same", sorted("فصل 3", "فصل ٢", "فصل ۱") == listOf("فصل ۱", "فصل ٢", "فصل 3"))
        check("words and digits mix", sorted("فصل ۳", "فصل اول", "فصل دوم") == listOf("فصل اول", "فصل دوم", "فصل ۳"))
        check("unnumbered first", sorted("فصل ۱", "مقدمه") == listOf("مقدمه", "فصل ۱"))
        check("registered later still ordered", sorted("فصل دوم", "فصل اول") == listOf("فصل اول", "فصل دوم"))
        // Book.allChapters: فصل‌های ساخته‌شده + فصل‌های آزمون‌دار، با هر ترتیب ثبت، مرتب
        val b = Book("ریاضی", emptyList(), listOf("فصل سوم", "فصل اول"))
        check("allChapters sorted", b.allChapters == listOf("فصل اول", "فصل سوم"))
        // کتاب‌ها به ترتیب الفبای فارسی
        val bs = ExamStore.ordered(listOf(Book("ریاضی", emptyList()), Book("آمار", emptyList()), Book("ادبیات", emptyList()), Book("پیام", emptyList())))
        // آ مثل ا حساب می‌شود: «ادبیات» پیش از «آمار» (د پیش از م)
        check("books alphabetical", bs.map { it.name } == listOf("ادبیات", "آمار", "پیام", "ریاضی"))
        Chk.assertNone()
    }
}
