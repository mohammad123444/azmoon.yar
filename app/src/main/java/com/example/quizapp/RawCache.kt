package com.example.quizapp

/**
 * پارسِ آخرین رشتهٔ خام را نگه می‌دارد. تا وقتی [DocDb.read] همان شیء رشته را برمی‌گرداند (یعنی مجموعه نوشته نشده)،
 * فهرست آماده برمی‌گردد و JSON دوباره پارس نمی‌شود. فقط برای نتیجه‌های تغییرناپذیر و مستقل از زمان.
 */
internal class RawCache<T : Any> {
    private var raw: String? = null
    private var value: T? = null

    @Synchronized
    fun get(r: String?, parse: (String?) -> T): T {
        val cached = value
        if (r != null && r === raw && cached != null) return cached
        val v = parse(r)
        raw = r
        value = v
        return v
    }
}
