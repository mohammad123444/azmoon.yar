package com.example.quizapp

import android.content.SharedPreferences
import org.json.JSONArray

/**
 * فهرستی از رشته‌ها در یک کلید SharedPreferences. قبلاً با «|» چسبانده می‌شد (a|b|c)؛ اگر نامِ یکی از موردها
 * خودش «|» داشت (نام بخش یا کتاب را کاربر می‌نویسد)، فهرست بی‌صدا خراب می‌شد. حالا آرایهٔ JSON است.
 * کلیدهای قدیمی فقط خوانده می‌شوند (تا انتخاب‌های ذخیره‌شده گم نشوند) و دفعهٔ بعد با قالب تازه نوشته می‌شوند.
 */
object PrefLists {
    /** متنِ JSON برای نوشتن زیر کلیدِ v2 */
    fun json(items: Collection<String>): String {
        val a = JSONArray()
        items.forEach { a.put(it) }
        return a.toString()
    }

    /**
     * newKey (JSON)؛ اگر نبود، به‌ترتیب هر یک از oldKeys (قالب قدیمیِ جداشده با «|»). null = هیچ‌کدام ذخیره نشده.
     * (کلیدِ قدیمیِ خالی «فهرست خالی» است، نه «ذخیره‌نشده»؛ مثل رفتار قبلی.)
     */
    fun read(sp: SharedPreferences, newKey: String, vararg oldKeys: String): List<String>? {
        sp.getString(newKey, null)?.let { raw ->
            try {
                val a = JSONArray(raw)
                return (0 until a.length()).map { a.optString(it) }
            } catch (e: Exception) {
                // خراب: به کلیدهای قدیمی برمی‌گردیم
            }
        }
        for (k in oldKeys) {
            val raw = sp.getString(k, null) ?: continue
            return raw.split("|").filter { it.isNotBlank() }
        }
        return null
    }
}
