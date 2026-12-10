package com.example.quizapp

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.CRC32

/**
 * ذخیرهٔ اصلی برنامه (SQLite، بدون وابستگی تازه). تغییر ساختار فقط با افزودن مرحله به [steps] (بالای Helper).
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
    private val lock = Any()

    /**
     * نسخهٔ ساختار دیتابیس و مهاجرت‌ها.
     *
     * قانون: وقتی ساختار عوض می‌شود (جدول یا ستون تازه، شاخص تازه، تبدیل دادهٔ قدیمی)، یک مرحلهٔ تازه به «انتهای» [steps]
     * اضافه کنید. مرحله‌ای که منتشر شده هرگز ویرایش یا حذف نشود. نسخهٔ دیتابیس خودکار برابر تعداد مرحله‌ها + ۱ است.
     *  - نصب تازه: [create] نسخهٔ ۱ را می‌سازد و بعد همهٔ مرحله‌ها اجرا می‌شود (یک منبع حقیقت برای هر دو راه).
     *  - به‌روزرسانی: فقط مرحله‌های جدید اجرا می‌شود، داخل یک تراکنش (خطا = برگشت کامل). قبلش از فایل دیتابیس نسخهٔ
     *    پشتیبانِ `.pre-upgrade.bak` کنار آن ساخته می‌شود.
     *  - هر مرحله باید با کد نسخهٔ قبلی برنامه هم سازگار بماند (فقط افزودنی)، چون نصب نسخهٔ قدیمی‌تر دیتابیس را خراب نمی‌کند؛
     *    برگشت به نسخهٔ قدیمی‌تر برنامه بدون خطا باز می‌شود.
     * نمونه:
     *   { db -> db.execSQL("ALTER TABLE docs ADD COLUMN upd INTEGER NOT NULL DEFAULT 0") },
     */
    internal val steps: List<(SQLiteDatabase) -> Unit> = listOf()

    /** نسخهٔ فعلیِ ساختار */
    internal val schemaVersion: Int get() = steps.size + 1

    /** ساختار نسخهٔ ۱ (هرگز تغییر نمی‌کند؛ تغییرها فقط در [steps]) */
    private fun create(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE docs(coll TEXT NOT NULL, id TEXT NOT NULL, ord INTEGER NOT NULL, h TEXT NOT NULL, body TEXT NOT NULL, PRIMARY KEY(coll, id))")
        db.execSQL("CREATE INDEX docs_ord ON docs(coll, ord)")
        db.execSQL("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
    }

    /** مرحله‌های «from → to» را به ترتیب اجرا می‌کند (نسخه‌ها از ۱ شروع می‌شوند) */
    internal fun migrate(db: SQLiteDatabase, from: Int, to: Int, list: List<(SQLiteDatabase) -> Unit> = steps) {
        var v = from
        while (v < to) {
            list[v - 1](db) // مرحلهٔ v: نسخهٔ v → v+1
            v++
        }
    }

    private class Helper(context: Context) : SQLiteOpenHelper(context.applicationContext, DB_NAME, null, schemaVersion) {
        override fun onCreate(db: SQLiteDatabase) {
            create(db)
            migrate(db, 1, schemaVersion)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // نسخهٔ پشتیبان فایل؛ ناموفق بودنش مانع مهاجرت نمی‌شود
            try {
                val f = java.io.File(db.path)
                f.copyTo(java.io.File(f.path + ".pre-upgrade.bak"), overwrite = true)
            } catch (e: Exception) { /* نادیده گرفته می‌شود */ }
            migrate(db, oldVersion, newVersion)
        }

        // نصبِ نسخهٔ قدیمی‌تر برنامه: بدون خطا باز می‌شود (مرحله‌ها فقط افزودنی‌اند)
        override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }
    }

    // کلید = مسیر فایل دیتابیس. در برنامه فقط یک مسیر هست؛ تست‌ها چند Context جدا با دیتابیس جدا می‌سازند.
    private val helpers = HashMap<String, Helper>()

    private fun dbKey(context: Context): String = context.applicationContext.getDatabasePath(DB_NAME).path

    private fun db(context: Context): SQLiteDatabase =
        synchronized(lock) { helpers.getOrPut(dbKey(context)) { Helper(context) } }.writableDatabase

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

    /**
     * حافظهٔ میانیِ خواندن: تا وقتی مجموعه نوشته نشده، همان رشته (همان شیء) برمی‌گردد و به SQLite سر نمی‌زنیم.
     * فقط [write] آن را باطل می‌کند و همهٔ نوشتن‌ها از همان‌جا می‌گذرد. رشتهٔ یکسان به لایهٔ بالاتر اجازه می‌دهد
     * پارس را هم با مقایسهٔ هویت ([RawCache]) نگه دارد.
     */
    private val readCache = HashMap<String, String?>()

    /** آرایهٔ JSON مجموعه به‌صورت رشته؛ null = هیچ دادهٔ ذخیره‌شده‌ای نیست */
    fun read(context: Context, c: Coll): String? = synchronized(lock) {
        val ck = dbKey(context) + "|" + c.name
        if (readCache.containsKey(ck)) return@synchronized readCache[ck]
        val v = readFromDb(context, c)
        if (v.fromDb) readCache[ck] = v.text
        v.text
    }

    /** پیش‌خوانی در پس‌زمینه (هنگام باز شدن برنامه) تا اولین صفحه‌ها روی نخ اصلی منتظر دیسک نمانند */
    fun warmUp(context: Context, colls: List<Coll>) {
        for (c in colls) try { read(context, c) } catch (e: Exception) { /* بعداً هنگام نیاز دوباره تلاش می‌شود */ }
    }

    private class Read(val text: String?, val fromDb: Boolean)

    private fun readFromDb(context: Context, c: Coll): Read {
        val db = db(context)
        val legacy = migrate(context, db, c)
        if (legacy != null) return Read(legacy, false) // دادهٔ قدیمیِ منتقل‌نشده: در حافظهٔ میانی نمی‌ماند
        val sb = StringBuilder("[")
        var count = 0
        db.rawQuery("SELECT body FROM docs WHERE coll=? ORDER BY ord", arrayOf(c.name)).use {
            while (it.moveToNext()) {
                if (count++ > 0) sb.append(',')
                sb.append(it.getString(0))
            }
        }
        if (count == 0 && !hasMeta(db, "has:" + c.name)) return Read(null, true)
        return Read(sb.append(']').toString(), true)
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
            readCache.remove(dbKey(context) + "|" + c.name) // چه موفق چه ناموفق، دفعهٔ بعد از دیتابیس خوانده شود
        }
    }
}
