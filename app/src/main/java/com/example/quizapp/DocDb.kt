package com.example.quizapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.CRC32

/**
 * ذخیرهٔ اصلی برنامه (SQLite، بدون وابستگی تازه).
 *
 * هر مجموعه (کتاب‌ها، کلاس‌ها، ارسال‌ها، نتیجه‌ها، وضعیت آزمون‌ها، اشتباهات) یک آرایهٔ JSON بود که با هر تغییر
 * کاملاً در SharedPreferences بازنویسی می‌شد. حالا هر عضو آرایه یک ردیف جدا دارد:
 *  - نوشتن داخل یک تراکنش است (یا همه ذخیره می‌شود یا هیچ؛ قطع شدن وسط نوشتن دادهٔ نیمه‌کاره نمی‌گذارد)
 *  - فقط ردیف‌های تغییرکرده نوشته می‌شوند
 *  - بار اول، دادهٔ قدیمیِ SharedPreferences خودکار منتقل می‌شود؛ نسخهٔ قدیمی پاک نمی‌شود و به‌عنوان پشتیبان می‌ماند
 * شکل داده برای بقیهٔ برنامه عوض نشده: read همان رشتهٔ آرایهٔ JSON را برمی‌گرداند و write همان را می‌گیرد.
 */
object DocDb {
    /** مجموعه: نام، محل قدیمیِ داده در SharedPreferences و راه ساختن شناسهٔ هر عضو */
    class Coll(val name: String, val legacyPrefs: String, val legacyKey: String, val idOf: (JSONObject) -> String)

    private const val DB_NAME = "azmoonyar.db"
    private const val DB_VERSION = 1
    private val lock = Any()

    private class Helper(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE docs(coll TEXT NOT NULL, id TEXT NOT NULL, ord INTEGER NOT NULL, h TEXT NOT NULL, body TEXT NOT NULL, PRIMARY KEY(coll, id))")
            db.execSQL("CREATE INDEX docs_ord ON docs(coll, ord)")
            db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { /* نسخهٔ ۱ است؛ هنوز تغییری نیست */ }
    }

    @Volatile private var helper: Helper? = null

    private fun db(context: Context): SQLiteDatabase =
        (helper ?: synchronized(lock) { helper ?: Helper(context).also { helper = it } }).writableDatabase

    private fun hash(body: String): String {
        val c = CRC32()
        c.update(body.toByteArray(Charsets.UTF_8))
        return c.value.toString(16) + ":" + body.length
    }

    private fun hasMeta(db: SQLiteDatabase, k: String): Boolean =
        db.rawQuery("SELECT 1 FROM meta WHERE k=?", arrayOf(k)).use { it.moveToFirst() }

    private fun setMeta(db: SQLiteDatabase, k: String) {
        db.insertWithOnConflict("meta", null, ContentValues().apply { put("k", k); put("v", "1") }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** همهٔ ردیف‌ها را با آرایهٔ جدید یکی می‌کند (فقط تفاوت‌ها نوشته می‌شود). باید داخل تراکنش صدا زده شود. */
    private fun applyRows(db: SQLiteDatabase, c: Coll, arr: JSONArray) {
        val old = HashMap<String, Pair<String, Int>>() // id -> (hash, ord)
        db.rawQuery("SELECT id, h, ord FROM docs WHERE coll=?", arrayOf(c.name)).use {
            while (it.moveToNext()) old[it.getString(0)] = it.getString(1) to it.getInt(2)
        }
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val el = arr.get(i)
            val body = el.toString()
            var id = (el as? JSONObject)?.let { o -> try { c.idOf(o) } catch (e: Exception) { "" } }.orEmpty()
            if (id.isBlank()) id = "#$i"
            // شناسهٔ تکراری (نباید پیش بیاید) داده را گم نمی‌کند: عضو بعدی شناسهٔ جدا می‌گیرد
            var uid = id
            var n = 1
            while (!seen.add(uid)) uid = id + "~" + (n++)
            val h = hash(body)
            val prev = old[uid]
            if (prev == null || prev.first != h || prev.second != i) {
                db.insertWithOnConflict(
                    "docs", null,
                    ContentValues().apply { put("coll", c.name); put("id", uid); put("ord", i); put("h", h); put("body", body) },
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
        }
        for (id in old.keys) if (id !in seen) db.delete("docs", "coll=? AND id=?", arrayOf(c.name, id))
        setMeta(db, "has:" + c.name)
    }

    private fun migrate(context: Context, db: SQLiteDatabase, c: Coll): String? {
        if (hasMeta(db, "mig:" + c.name)) return null
        val raw = context.getSharedPreferences(c.legacyPrefs, Context.MODE_PRIVATE).getString(c.legacyKey, null)
        if (raw == null) {
            setMeta(db, "mig:" + c.name)
            return null
        }
        val arr = try { JSONArray(raw) } catch (e: Exception) { return raw } // دادهٔ خراب منتقل نمی‌شود؛ لایهٔ بالاتر خودش آن را مدیریت می‌کند
        db.beginTransaction()
        try {
            applyRows(db, c, arr)
            val cnt = db.rawQuery("SELECT COUNT(*) FROM docs WHERE coll=?", arrayOf(c.name)).use { it.moveToFirst(); it.getInt(0) }
            if (cnt != arr.length()) throw IllegalStateException("migration count mismatch")
            setMeta(db, "mig:" + c.name)
            db.setTransactionSuccessful()
        } catch (e: Exception) {
            return raw // انتقال ناموفق: دادهٔ قدیمی دست‌نخورده می‌ماند و دفعهٔ بعد دوباره تلاش می‌شود
        } finally {
            db.endTransaction()
        }
        return null
    }

    /** آرایهٔ JSON مجموعه به‌صورت رشته؛ null = هیچ دادهٔ ذخیره‌شده‌ای نیست */
    fun read(context: Context, c: Coll): String? = synchronized(lock) {
        val db = db(context)
        val legacy = migrate(context, db, c)
        if (legacy != null) return@synchronized legacy
        val sb = StringBuilder("[")
        var count = 0
        db.rawQuery("SELECT body FROM docs WHERE coll=? ORDER BY ord", arrayOf(c.name)).use {
            while (it.moveToNext()) {
                if (count++ > 0) sb.append(',')
                sb.append(it.getString(0))
            }
        }
        if (count == 0 && !hasMeta(db, "has:" + c.name)) return@synchronized null
        sb.append(']').toString()
    }

    /** آرایهٔ JSON (رشته) را ذخیره می‌کند */
    fun write(context: Context, c: Coll, raw: String) = synchronized(lock) {
        val arr = JSONArray(raw)
        val db = db(context)
        db.beginTransaction()
        try {
            applyRows(db, c, arr)
            setMeta(db, "mig:" + c.name) // از این به بعد دادهٔ قدیمی SharedPreferences خوانده نمی‌شود
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
