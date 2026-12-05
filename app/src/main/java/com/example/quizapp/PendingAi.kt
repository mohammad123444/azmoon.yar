package com.example.quizapp

import android.content.ClipboardManager
import android.content.Context

/**
 * «جوابِ هوش مصنوعی در راه است»: هنگام ارسال صفحه‌ها از کتابخانه، مقصد (کتاب و فصل) نگه داشته می‌شود تا وقتی
 * جواب را کپی کردید و به برنامه برگشتید، برنامه خودش با یک لمس شما را به ساخت آزمونِ همان فصل ببرد.
 */
object PendingAi {
    private const val PREFS = "pending_ai"
    private const val MAX_AGE_MS = 48L * 3600 * 1000

    /** دکمهٔ «ساخت آزمون» در پیشنهاد زده شد: ویرایشگر جواب را خودش می‌چسباند (فقط یک بار) */
    @Volatile var autoPaste: Boolean = false

    fun set(context: Context, book: String, chapter: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("book", book).putString("chapter", chapter)
            .putLong("time", System.currentTimeMillis()).remove("seen").apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** مقصدِ در انتظار (کتاب، فصل) اگر کمتر از ۴۸ ساعت از ارسال گذشته باشد */
    fun target(context: Context): Pair<String, String>? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val book = sp.getString("book", "").orEmpty()
        if (book.isBlank()) return null
        if (System.currentTimeMillis() - sp.getLong("time", 0L) > MAX_AGE_MS) return null
        return book to sp.getString("chapter", "").orEmpty()
    }

    /**
     * اگر کلیپ‌بورد جواب هوش مصنوعی دارد و هنوز برای همین متن پیشنهاد نداده‌ایم، مقصد را برمی‌گرداند.
     * (متنِ کپی‌شدهٔ پیشنهادشده نشان‌گذاری می‌شود تا هر بار برگشتن به برنامه دوباره نپرسد.)
     */
    fun offer(context: Context): Pair<String, String>? {
        val t = target(context) ?: return null
        val raw = try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        if (raw.isBlank() || AiReply.place(raw, "", "", "") == null) return null
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val h = raw.hashCode().toString()
        if (sp.getString("seen", "") == h) return null
        sp.edit().putString("seen", h).apply()
        return t
    }
}
