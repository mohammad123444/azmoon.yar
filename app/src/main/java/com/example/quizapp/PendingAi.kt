package com.example.quizapp

import android.content.ClipboardManager
import android.content.Context
import org.json.JSONObject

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
            .putLong("time", System.currentTimeMillis()).remove("seen").remove("pfrom").remove("pto").apply()
    }

    /** صفحه‌های کتاب که همراه این ارسال فرستاده شد (برای سنجش «منبع» جواب)؛ باید بعد از [set] صدا زده شود */
    fun setPages(context: Context, from: Int, to: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("pfrom", from).putInt("pto", to).apply()
    }

    /** بازهٔ صفحه‌های ارسال‌شده برای همین کتاب (کمتر از ۴۸ ساعت)؛ null اگر معلوم نیست */
    fun pages(context: Context, book: String): IntRange? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (sp.getString("book", "").orEmpty() != book) return null
        if (System.currentTimeMillis() - sp.getLong("time", 0L) > MAX_AGE_MS) return null
        val f = sp.getInt("pfrom", 0)
        val t = sp.getInt("pto", 0)
        return if (f >= 1 && t >= f) f..t else null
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

    private const val LIB = "library"
    private const val SIM_MAX_AGE_MS = 48L * 3600 * 1000
    private const val SIM_KEY = "sim_pending"

    /**
     * «شبیه‌سازی آزمون معلم» که هنگام ارسال نوشته شد: تعدادِ هر نوع سوال [تستی، جای‌خالی، درست/نادرست، تشریحی] و توزیع
     * بخش‌ها و نسبت‌ها. یک JSON واحد (کتاب + [SimRecord]) است؛ قبلاً دو رشتهٔ چسبیده با «|» بود که با «|» در نام کتاب خراب می‌شد.
     * هر ارسالِ تازه جای قبلی را می‌گیرد.
     */
    fun saveSim(context: Context, book: String, counts: List<Int>?, expect: SpecExpect?, now: Long = System.currentTimeMillis()) {
        val rec = SimRecord(expect?.takeIf { !it.isEmpty() }, counts?.takeIf { it.size == 4 }, now)
        val e = context.getSharedPreferences(LIB, Context.MODE_PRIVATE).edit()
        e.remove("sim_expect").remove("sim_expect_dist") // قالب قدیمی
        if (rec.isEmpty()) e.remove(SIM_KEY)
        else e.putString(SIM_KEY, JSONObject().put("b", book).put("r", rec.toJson()).toString())
        e.apply()
    }

    /**
     * خواسته‌شدهٔ «شبیه‌سازی آزمون معلم» برای همین کتاب، اگر کمتر از ۴۸ ساعت گذشته باشد. هنگام ذخیرهٔ آزمون،
     * همین به خودِ آزمون چسبانده می‌شود.
     */
    fun simRecord(context: Context, book: String): SimRecord? {
        try {
            val sp = context.getSharedPreferences(LIB, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val raw = sp.getString(SIM_KEY, null) ?: return legacySimRecord(sp, book, now)
            val o = JSONObject(raw)
            val rec = SimRecord.fromJson(o.optJSONObject("r")) ?: return null
            return if (o.optString("b") == book && now - rec.at < SIM_MAX_AGE_MS) rec else null
        } catch (e: Exception) {
            return null
        }
    }

    /** قالب قدیمی («n,n,n,n|کتاب|زمان» و «کتاب|زمان|json»)؛ فقط خوانده می‌شود تا ارسالِ نیمه‌کار گم نشود */
    private fun legacySimRecord(sp: android.content.SharedPreferences, book: String, now: Long): SimRecord? {
        var counts: List<Int>? = null
        var at = 0L
        val c = sp.getString("sim_expect", "").orEmpty().split("|")
        val nums = c.getOrNull(0)?.split(",")?.mapNotNull { it.toIntOrNull() }.orEmpty()
        val cAt = c.getOrNull(2)?.toLongOrNull() ?: 0L
        if (nums.size == 4 && c.getOrNull(1) == book && now - cAt < SIM_MAX_AGE_MS) {
            counts = nums
            at = cAt
        }
        var expect: SpecExpect? = null
        val d = sp.getString("sim_expect_dist", "").orEmpty().split("|", limit = 3)
        val dAt = d.getOrNull(1)?.toLongOrNull() ?: 0L
        if (d.size == 3 && d[0] == book && now - dAt < SIM_MAX_AGE_MS) {
            expect = SpecExpect.fromJson(d[2])
            if (expect != null && at == 0L) at = dAt
        }
        return SimRecord(expect, counts, at).takeIf { !it.isEmpty() }
    }

    /** بعد از ذخیرهٔ آزمون: خواسته‌شده به آزمون رفته و دیگر برای آزمونِ بعدیِ همین کتاب نمی‌ماند */
    fun clearSim(context: Context) {
        context.getSharedPreferences(LIB, Context.MODE_PRIVATE).edit()
            .remove(SIM_KEY).remove("sim_expect").remove("sim_expect_dist").apply()
    }
}
