package com.example.quizapp

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * محل فایل پشتیبان که کاربر یک‌بار انتخاب کرده است.
 * دفعات بعد پشتیبان‌گیری روی همان فایل نوشته می‌شود (جایگزین قبلی) و فایل جدید ساخته نمی‌شود.
 */
object BackupTarget {
    private const val PREFS = "backup_target"

    fun get(context: Context): Uri? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("uri", null)?.let { Uri.parse(it) }

    private const val DAY_MS = 24L * 3600 * 1000
    /** بعد از این‌همه روز بی‌پشتیبانی، یادآوری و رنگ هشدار نشان داده می‌شود */
    const val STALE_DAYS = 14

    /** چند روز از [last] گذشته؛ null = هرگز پشتیبان گرفته نشده */
    fun daysSince(last: Long, now: Long = System.currentTimeMillis()): Int? =
        if (last <= 0L) null else maxOf(0L, (now - last) / DAY_MS).toInt()

    fun isStale(last: Long, now: Long = System.currentTimeMillis()): Boolean =
        (daysSince(last, now) ?: Int.MAX_VALUE) >= STALE_DAYS

    /** «امروز»، «دیروز» یا «n روز پیش» (با رقم فارسی) */
    fun agoText(last: Long, now: Long = System.currentTimeMillis()): String {
        val d = daysSince(last, now) ?: return "هرگز"
        val fa = d.toString().map { '۰' + (it - '0') }.joinToString("")
        return when (d) { 0 -> "امروز"; 1 -> "دیروز"; else -> "$fa روز پیش" }
    }

    fun lastTime(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("time", 0L)

    /** محل جدید را نگه می‌دارد و دسترسی دائمی به آن می‌گیرد */
    fun set(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: Exception) {
            // برخی ارائه‌دهنده‌ها دسترسی دائمی نمی‌دهند؛ دفعهٔ بعد فایل جدید پرسیده می‌شود
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("uri", uri.toString()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("uri").apply()
    }

    /** بیش از ۱۴ روز از آخرین پشتیبان (یا از آخرین «بعداً») گذشته است؟ */
    fun reminderDue(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = maxOf(sp.getLong("time", 0L), sp.getLong("snooze", 0L))
        return System.currentTimeMillis() - last > STALE_DAYS * DAY_MS
    }

    fun snoozeReminder(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("snooze", System.currentTimeMillis()).apply()
    }

    fun markDone(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("time", System.currentTimeMillis()).apply()
    }

    /**
     * نوشتن پشتیبان روی فایل (محتوای قبلی جایگزین می‌شود)؛ true یعنی موفق.
     * ابتدا پشتیبان کامل در حافظهٔ موقت ساخته می‌شود و فقط اگر سالم بود روی فایل قبلی نوشته می‌شود؛
     * پس خطا هنگام ساخت، پشتیبان قبلی را خراب نمی‌کند.
     */
    fun write(context: Context, uri: Uri, books: List<Book>): Boolean {
        val tmp = java.io.File(context.cacheDir, "backup-tmp.zip")
        return try {
            tmp.outputStream().use { out -> ExamPackage.writeBackup(context, books, out) }
            if (tmp.length() <= 0L) {
                false
            } else {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    tmp.inputStream().use { it.copyTo(out) }
                    out.flush()
                } != null
            }
        } catch (e: Exception) {
            false
        } finally {
            tmp.delete()
        }
    }
}
