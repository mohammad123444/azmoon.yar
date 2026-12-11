package com.example.quizapp

import org.junit.Test

// اعتبارسنجی مشخصات چسبانده‌شده (SpecCheck): متن سالم، متن ناقص، متن اشتباه، پیام اصلاح
// کامپایل با: SpecCheck.kt TeacherSpec.kt SpecCompare.kt + Checks.kt

private val GOOD = """
    مشخصات آزمون معلم
    تستی: 2 | بارم هر سوال: 0.5
    جای‌خالی: 1 | بارم هر سوال: 0.5
    ترتیب: جای‌خالی، تستی
    سطح: حفظی 50 درصد، درکی 50 درصد
    نقشهٔ موضوع‌ها:
    1. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۴ | بخش: واژه‌آموزی | نسبت: عین کتاب
    2. تستی | فصل ۲ درس ۱ | صفحهٔ ۱۵ | بخش: پایان درس | نسبت: موقعیت تازه
    3. جای‌خالی | فصل ۲ درس ۲ | صفحهٔ ۲۰ | بخش: واژه‌آموزی | نسبت: عین کتاب
""".trimIndent()

class SpecCheckTest {
    @Test
    fun allChecks() {
        Chk.reset()

        val ok = SpecCheck.check(GOOD)
        check("good parses", ok.spec != null && ok.spec!!.total == 3)
        check("good is clean", ok.clean && ok.errors.isEmpty() && ok.serious.isEmpty())

        check("blank = error", SpecCheck.check("  \n ").let { it.spec == null && it.errors.isNotEmpty() })
        check("unrelated text = error", SpecCheck.check("سلام، چطوری؟").let { it.spec == null && it.errors.isNotEmpty() && !it.clean })

        val noColon = SpecCheck.check("تستی 10\nجای‌خالی 5")
        check("missing colon explained", noColon.spec == null && noColon.errors.any { it.contains("دونقطه") })

        // نقشه نیمه‌کاره: ۱۰ تستی ولی فقط ۲ سطر
        val cut = GOOD.replace("تستی: 2 |", "تستی: 10 |")
            .lines().filter { !it.startsWith("3.") }.joinToString("\n")
        val rc = SpecCheck.check(cut)
        check("truncated map is serious", rc.spec != null && !rc.clean && rc.serious.any { it.contains("نیمه") })

        // آخرین خط قطع‌شده
        val tail = SpecCheck.check(GOOD + "\n4. تستی |")
        check("cut last line flagged", tail.serious.any { it.contains("نیمه‌کاره") })

        // جمع درصدهای سطح
        val lv = SpecCheck.check(GOOD.replace("درکی 50 درصد", "درکی 30 درصد"))
        check("levels sum flagged", lv.serious.any { it.contains("سطح") })

        // نقشهٔ بدون صفحه
        val nop = SpecCheck.check(GOOD.replace("صفحهٔ ۱۴", "؟").replace("صفحهٔ ۱۵", "؟"))
        check("missing pages flagged", nop.serious.any { it.contains("صفحه") })

        // نبود ترتیب: فقط نکتهٔ جزئی، ثبت می‌شود
        val noOrder = SpecCheck.check(GOOD.lines().filter { !it.startsWith("ترتیب") }.joinToString("\n"))
        check("missing order is minor", noOrder.clean && noOrder.minor.any { it.contains("ترتیب") })

        val msg = SpecCheck.fixMessage(listOf("الف", "ب"))
        check("fix message lists problems", msg.contains("1. الف") && msg.contains("2. ب") && msg.contains("از اول"))

        Chk.assertNone()
    }
}
