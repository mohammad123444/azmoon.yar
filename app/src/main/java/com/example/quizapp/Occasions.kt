package com.example.quizapp

import java.util.Calendar

/**
 * مناسبت‌های ملی و مذهبی برای کارت «صبح بخیر».
 *  - مناسبت‌های شمسی هر سال ثابت‌اند (solar).
 *  - مناسبت‌های مذهبی (قمری) هر سال روی تاریخ شمسیِ دیگری می‌افتند و باید از تقویم رسمیِ همان سال وارد شوند
 *    (religious). فعلاً فقط ۱۴۰۵ پر است؛ برای سال‌های دیگر فقط مناسبت‌های شمسی نشان داده می‌شود.
 *    برای سال تازه، یک ورودی `۱۴۰۶ to mapOf(...)` به religious اضافه کنید (کلید = ماه*۱۰۰ + روز).
 */
object Occasions {
    private fun k(m: Int, d: Int) = m * 100 + d

    private val solar: Map<Int, List<String>> = mapOf(
        k(1, 1) to listOf("آغاز نوروز و سال نو"),
        k(1, 2) to listOf("عید نوروز"),
        k(1, 3) to listOf("عید نوروز"),
        k(1, 4) to listOf("عید نوروز"),
        k(1, 12) to listOf("روز جمهوری اسلامی ایران"),
        k(1, 13) to listOf("روز طبیعت (سیزده‌بدر)"),
        k(1, 18) to listOf("روز سلامتی"),
        k(1, 25) to listOf("روز بزرگداشت فردوسی"),
        k(2, 1) to listOf("روز بزرگداشت سعدی"),
        k(2, 10) to listOf("روز ملی خلیج فارس"),
        k(2, 12) to listOf("روز معلم"),
        k(3, 3) to listOf("آزادسازی خرمشهر"),
        k(3, 14) to listOf("رحلت امام خمینی (ره)"),
        k(3, 15) to listOf("قیام ۱۵ خرداد"),
        k(4, 7) to listOf("شهادت دکتر بهشتی و روز قوه قضاییه"),
        k(5, 14) to listOf("روز مشروطیت"),
        k(5, 17) to listOf("روز خبرنگار"),
        k(5, 26) to listOf("بازگشت آزادگان به وطن"),
        k(6, 1) to listOf("روز پزشک (بزرگداشت ابوعلی سینا)"),
        k(6, 2) to listOf("آغاز هفته دولت"),
        k(6, 5) to listOf("روز داروساز (بزرگداشت رازی)"),
        k(6, 11) to listOf("روز بزرگداشت ابوریحان بیرونی"),
        k(6, 17) to listOf("قیام ۱۷ شهریور"),
        k(6, 27) to listOf("روز شعر و ادب پارسی (استاد شهریار)"),
        k(6, 31) to listOf("آغاز هفته دفاع مقدس"),
        k(7, 1) to listOf("آغاز سال تحصیلی"),
        k(7, 8) to listOf("روز بزرگداشت مولوی"),
        k(7, 20) to listOf("روز بزرگداشت حافظ"),
        k(8, 13) to listOf("روز دانش‌آموز"),
        k(8, 24) to listOf("روز کتاب و کتابخوانی"),
        k(9, 5) to listOf("روز بسیج مستضعفان"),
        k(9, 7) to listOf("روز نیروی دریایی"),
        k(9, 10) to listOf("روز مجلس"),
        k(9, 16) to listOf("روز دانشجو"),
        k(9, 25) to listOf("روز پژوهش و فناوری"),
        k(9, 30) to listOf("شب یلدا"),
        k(10, 9) to listOf("روز بصیرت و میثاق امت با ولایت"),
        k(10, 13) to listOf("شهادت سردار حاج قاسم سلیمانی"),
        k(10, 19) to listOf("قیام مردم قم"),
        k(11, 12) to listOf("بازگشت امام خمینی (ره) و آغاز دهه فجر"),
        k(11, 19) to listOf("روز نیروی هوایی"),
        k(11, 22) to listOf("پیروزی انقلاب اسلامی ایران"),
        k(11, 29) to listOf("قیام مردم تبریز"),
        k(12, 5) to listOf("روز مهندس"),
        k(12, 14) to listOf("روز احسان و نیکوکاری"),
        k(12, 15) to listOf("روز درختکاری"),
        k(12, 22) to listOf("روز شهدا"),
        k(12, 29) to listOf("ملی شدن صنعت نفت ایران"),
    )

    /** مناسبت‌های مذهبی به تاریخ شمسی (از تقویم رسمی ۱۴۰۵) */
    private val religious: Map<Int, Map<Int, List<String>>> = mapOf(
        1405 to mapOf(
            k(9, 20) to listOf("ولادت امام محمد باقر (ع)"),
            k(9, 22) to listOf("شهادت امام علی النقی (ع)"),
            k(9, 29) to listOf("ولادت امام محمد تقی (ع)"),
            k(10, 2) to listOf("ولادت امام علی (ع) و روز پدر"),
            k(10, 4) to listOf("وفات حضرت زینب (س)"),
            k(10, 14) to listOf("شهادت امام موسی کاظم (ع)"),
            k(10, 16) to listOf("مبعث حضرت رسول اکرم (ص)"),
            k(10, 22) to listOf("ولادت امام حسین (ع) و روز پاسدار"),
            k(10, 23) to listOf("ولادت حضرت ابوالفضل (ع) و روز جانباز"),
            k(10, 24) to listOf("ولادت امام زین‌العابدین (ع)"),
            k(10, 30) to listOf("ولادت حضرت علی اکبر (ع) و روز جوان"),
            k(11, 4) to listOf("ولادت حضرت قائم (عج) و نیمه شعبان"),
            k(11, 28) to listOf("وفات حضرت خدیجه (س)"),
            k(12, 3) to listOf("ولادت امام حسن مجتبی (ع)"),
            k(12, 6) to listOf("شب قدر"),
            k(12, 7) to listOf("ضربت خوردن حضرت علی (ع)"),
            k(12, 8) to listOf("شب قدر"),
            k(12, 9) to listOf("شهادت حضرت علی (ع)"),
            k(12, 10) to listOf("شب قدر"),
            k(12, 19) to listOf("عید سعید فطر"),
            k(12, 20) to listOf("تعطیل به مناسبت عید فطر"),
        )
    )

    /** روزهای تعطیل رسمی شمسی (نوروز، ۱۲ و ۱۳ فروردین، ۱۴ و ۱۵ خرداد، ۲۲ بهمن، ۲۹ اسفند) */
    private val solarHolidays: Set<Int> = setOf(
        k(1, 1), k(1, 2), k(1, 3), k(1, 4), k(1, 12), k(1, 13), k(3, 14), k(3, 15), k(11, 22), k(12, 29)
    )

    /** تعطیلی‌های رسمیِ مذهبی به تاریخ شمسی (۱۳ و ۲۷ رجب، نیمه شعبان، ۲۱ رمضان، عید فطر و روز بعد). برای سال تازه اضافه کنید. */
    private val religiousHolidays: Map<Int, Set<Int>> = mapOf(
        1405 to setOf(k(10, 2), k(10, 16), k(11, 4), k(12, 9), k(12, 19), k(12, 20))
    )

    /** آیا این روز تعطیل رسمی است؟ (جمعه‌ها جدا حساب می‌شوند و اینجا نیستند) */
    fun isHoliday(jy: Int, jm: Int, jd: Int): Boolean {
        val key = k(jm, jd)
        return key in solarHolidays || religiousHolidays[jy]?.contains(key) == true
    }

    /** آیا آن لحظه روزِ تعطیل است؟ (جمعه یا تعطیل رسمی) */
    fun isOffDay(millis: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return true
        val (jy, jm, jd) = PersianDate.jalaliOf(millis)
        return isHoliday(jy, jm, jd)
    }

    /** نشانهٔ نوع مناسبت: 🕌 مذهبی، 🇮🇷 ملی (اگر هر دو بود هر دو) */
    fun iconFor(jy: Int, jm: Int, jd: Int): String {
        val key = k(jm, jd)
        val rel = religious[jy]?.get(key).orEmpty().isNotEmpty()
        val nat = solar[key].orEmpty().isNotEmpty()
        return (if (rel) "🕌" else "") + (if (nat) "🇮🇷" else "")
    }

    /** مناسبت‌های یک روزِ شمسی: اول مذهبی، بعد ملی */
    fun forDay(jy: Int, jm: Int, jd: Int): List<String> {
        val key = k(jm, jd)
        return (religious[jy]?.get(key) ?: emptyList()) + (solar[key] ?: emptyList())
    }

    private fun fa(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

    /**
     * متن زیر «صبح بخیر»: مناسبت‌های امروز؛ اگر امروز مناسبتی نبود، نزدیک‌ترین مناسبتِ ۹۰ روز آینده («فردا: …» یا «۳ روز دیگر: …»).
     * اگر هیچ‌کدام نبود، متن خالی برمی‌گردد.
     */
    fun describe(millis: Long): String = describeDay(millis).text

    /** متن زیر «صبح بخیر» به‌همراه اینکه روزِ نشان‌داده‌شده تعطیل رسمی است یا نه (برای قرمزشدن) */
    class Shown(
        val text: String, val holiday: Boolean,
        /** چند روز تا مناسبت (۰ = امروز) */ val days: Int = 0,
        /** فقط نام مناسبت، بدون «فردا/N روز دیگر» */ val plain: String = "",
        /** برچسب شمارش معکوس: «فردا» یا «۳ روز مانده»؛ برای امروز خالی */ val chip: String = "",
        /** 🕌 مذهبی / 🇮🇷 ملی */ val icon: String = ""
    )

    fun describeDay(millis: Long): Shown {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        for (i in 0..90) {
            val (jy, jm, jd) = PersianDate.jalaliOf(cal.timeInMillis)
            val list = forDay(jy, jm, jd)
            if (list.isNotEmpty()) {
                val text = list.joinToString(" ، ")
                val shown = when (i) {
                    0 -> text
                    1 -> "فردا: $text"
                    else -> fa(i) + " روز دیگر: " + text
                }
                val chip = when (i) { 0 -> ""; 1 -> "فردا"; else -> fa(i) + " روز مانده" }
                return Shown(shown, isHoliday(jy, jm, jd), i, text, chip, iconFor(jy, jm, jd))
            }
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return Shown("", false)
    }
}
