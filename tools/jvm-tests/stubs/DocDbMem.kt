package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * جایگزین حافظه‌ایِ DocDb برای تست‌های JVM (شبیه‌ساز اندروید SQLite ندارد).
 * هنگام کامپایل تست‌هایی که به ResultStore، SentStore و مانند آن‌ها نیاز دارند، این فایل را «به‌جای» app/.../DocDb.kt بدهید.
 * رابط عمومی همان است: Coll، read، write (شناسهٔ تکراری مثل نسخهٔ اصلی عضو را گم نمی‌کند؛ ترتیب حفظ می‌شود).
 */
object DocDb {
    class Coll(val name: String, val legacyPrefs: String, val legacyKey: String, val idOf: (JSONObject) -> String)

    private val data = HashMap<String, String>()

    private fun key(context: Context, c: Coll) = context.filesDir.absolutePath + "|" + c.name

    fun read(context: Context, c: Coll): String? = synchronized(data) {
        data[key(context, c)] ?: context.getSharedPreferences(c.legacyPrefs, Context.MODE_PRIVATE).getString(c.legacyKey, null)
    }

    fun write(context: Context, c: Coll, raw: String) = synchronized(data) {
        JSONArray(raw) // خراب بودن مثل نسخهٔ اصلی خطا می‌دهد
        data[key(context, c)] = raw
    }
}
