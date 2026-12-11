package com.example.quizapp

import android.content.Context

/** سختیِ آزمون بعدی نسبت به آزمونی که دانش‌آموز همین حالا داده (بازخورد بعد از آزمون) */
enum class NextLevel(val label: String) {
    SIMILAR("مشابه"),
    HARDER("سخت‌تر"),
    EASIER("آسان‌تر");

    companion object {
        fun of(name: String?): NextLevel? = values().firstOrNull { it.name == name }
    }
}

/**
 * انتخابِ دانش‌آموز بعد از آزمون برای هر کتاب نگه داشته می‌شود و هنگام ساختن پیامِ آزمونِ بعدی (ارسال به هوش مصنوعی)
 * پیش‌فرض می‌شود؛ در پنجرهٔ ارسال هم قابل تغییر یا برداشتن است. جدا از آزمون‌ها و فقط روی همین گوشی.
 */
object NextLevelStore {
    private const val PREFS = "library"

    /** همان کلیدسازیِ پنجرهٔ ارسال (هش نام کتاب) تا هر دو جا یک کتاب را یکی ببینند */
    fun key(bookName: String): String = "next_level@" + bookName.hashCode().toString().replace("-", "m")

    fun get(context: Context, bookName: String): NextLevel? =
        NextLevel.of(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(bookName), null))

    fun set(context: Context, bookName: String, level: NextLevel?) {
        val e = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (level == null) e.remove(key(bookName)) else e.putString(key(bookName), level.name)
        e.apply()
    }

    /** پیشنهاد بر پایهٔ درصد نمرهٔ همین آزمون؛ فقط پیشنهاد است و خودکار انتخاب نمی‌شود */
    fun suggest(percent: Int): NextLevel = when {
        percent >= 85 -> NextLevel.HARDER
        percent < 50 -> NextLevel.EASIER
        else -> NextLevel.SIMILAR
    }

    /** بندِ سختی برای پیام هوش مصنوعی؛ null = انتخابی نیست */
    fun rule(level: NextLevel?, hasTeacherSpec: Boolean): String? {
        if (level == null) return null
        val base = when (level) {
            NextLevel.SIMILAR -> "سوال‌ها هم‌سطح و هم‌سبکِ آزمون قبلیِ دانش‌آموز باشند (نه سخت‌تر و نه آسان‌تر) ولی از جمله‌ها و بخش‌های دیگرِ فایل."
            NextLevel.HARDER -> "سوال‌ها کمی سخت‌تر از آزمون قبلی باشند: بیشتر درکی و کاربردی، گزینه‌های نزدیک‌تر به هم و مرحلهٔ فکری بیشتر؛ ولی در حد آزمون مدرسه، نه سوال المپیادی، و فقط از مطلبِ فایل."
            NextLevel.EASIER -> "سوال‌ها ساده‌تر از آزمون قبلی باشند: بیشتر حفظی و مستقیم، صورت سوال کوتاه و روشن، و گزینه‌های نادرست آشکارتر؛ ولی همچنان از مطلب‌های مهمِ فایل."
        }
        val tail = if (hasTeacherSpec) " این تغییر نسبت به سختیِ «مشخصات آزمون معلم» است؛ از شیوهٔ نوشتن و ساختار آن بیرون نرو." else ""
        return "- سختی نسبت به آزمون قبلی دانش‌آموز: $base$tail\n"
    }
}
