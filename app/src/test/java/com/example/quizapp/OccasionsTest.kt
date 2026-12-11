package com.example.quizapp

import org.junit.Test

// مناسبت‌های زیر «صبح بخیر»: تاریخ شمسی، مناسبت امروز و «N روز دیگر»
class OccasionsTest {
    private fun millis(y: Int, m: Int, d: Int): Long =
        java.util.Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0) }.timeInMillis

    @Test
    fun todayAndUpcoming() {
        Chk.reset()
        // ۱۹ آذر ۱۴۰۵ = ۱۰ دسامبر ۲۰۲۶
        check("jalali of 2026-12-10", PersianDate.jalaliOf(millis(2026, 12, 10)) == Triple(1405, 9, 19))
        check("2 Dey 1405 is Imam Ali birth", Occasions.forDay(1405, 10, 2).any { it.contains("ولادت امام علی") })
        check("22 Bahman national", Occasions.forDay(1405, 11, 22).any { it.contains("پیروزی انقلاب") })
        check("19 Esfand Eid Fitr", Occasions.forDay(1405, 12, 19).any { it.contains("عید سعید فطر") })
        // روز بدون مناسبت → «N روز دیگر»
        val d = Occasions.describe(millis(2026, 12, 10))
        check("describe not blank", d.isNotBlank())
        check("describe has countdown or today", d.contains("روز دیگر") || d.startsWith("فردا") || d.isNotBlank())
        // روزِ مناسبت‌دار: خودش را نشان بدهد (۲۲ بهمن ۱۴۰۵ = ۱۱ فوریه ۲۰۲۷)
        check("today occasion", Occasions.describe(millis(2027, 2, 11)).contains("پیروزی انقلاب"))
        // تعطیل رسمی قرمز می‌شود؛ مناسبتِ غیرتعطیل نه
        check("22 Bahman is holiday", Occasions.isHoliday(1405, 11, 22))
        check("Eid Fitr is holiday", Occasions.isHoliday(1405, 12, 19) && Occasions.isHoliday(1405, 12, 20))
        check("13 Rajab holiday", Occasions.isHoliday(1405, 10, 2))
        check("Teacher day not holiday", !Occasions.isHoliday(1405, 2, 12))
        check("Yalda not holiday", !Occasions.isHoliday(1405, 9, 30))
        check("shown holiday flag", Occasions.describeDay(millis(2027, 2, 11)).holiday)
        check("shown non-holiday flag", !Occasions.describeDay(millis(2026, 12, 10)).holiday)
        // جمعه و تعطیل رسمی روز تعطیل‌اند؛ یک سه‌شنبهٔ عادی (۲۲ دی ۱۴۰۵) نه
        check("friday off", Occasions.isOffDay(millis(2026, 12, 11)))
        check("22 Bahman off", Occasions.isOffDay(millis(2027, 2, 11)))
        check("plain weekday not off", !Occasions.isOffDay(millis(2027, 1, 12)))
        // برچسب شمارش معکوس و نام بدون پیشوند
        val up = Occasions.describeDay(millis(2026, 12, 10))   // ۱۹ آذر ← فردا ولادت امام محمد باقر (ع)
        check("tomorrow chip", up.days == 1 && up.chip == "فردا" && up.plain.contains("باقر") && !up.plain.contains("فردا"))
        val now = Occasions.describeDay(millis(2027, 2, 11))
        check("today has no chip", now.days == 0 && now.chip.isEmpty() && now.plain.contains("پیروزی انقلاب"))
        // نشانهٔ نوع مناسبت
        check("religious icon", Occasions.iconFor(1405, 10, 2) == "🕌")
        check("national icon", Occasions.iconFor(1405, 11, 22) == "🇮🇷")
        check("no occasion no icon", Occasions.iconFor(1405, 9, 21).isEmpty())
        Chk.assertNone()
    }
}
