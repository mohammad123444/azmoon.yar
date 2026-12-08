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
    /** پشتیبان دستی و خودکار هم‌زمان روی یک فایل موقت ننویسند */
    private val writeLock = Any()
    /** اگر محل پشتیبان انتخاب شده باشد، بعد از این‌همه روز بی‌پشتیبانی خودکار پشتیبان گرفته می‌شود */
    private const val AUTO_DAYS = 1L
    /** بعد از شکست، تا این مدت دوباره تلاش نمی‌شود (باتری و حافظه) */
    private const val AUTO_RETRY_MS = 6L * 3600 * 1000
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

    /**
     * پشتیبان‌گیری خودکار و بی‌صدا روی همان فایلی که کاربر یک‌بار انتخاب کرده؛ از پس‌زمینه صدا زده شود.
     * اگر محل انتخاب نشده یا هنوز یک روز نگذشته باشد کاری نمی‌کند. اگر برنامه خالی باشد (مثلاً دادهٔ پاک‌شده)
     * هم نمی‌نویسد، تا پشتیبان سالمِ قبلی با فایل خالی جایگزین نشود. شکست، محل پشتیبان را پاک نمی‌کند.
     */
    fun autoIfDue(context: Context, books: List<Book>, hasGradebookData: Boolean): Boolean {
        val uri = get(context) ?: return false
        if (books.isEmpty() && !hasGradebookData) return false
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - sp.getLong("time", 0L) < AUTO_DAYS * DAY_MS) return false
        if (now - sp.getLong("autoTry", 0L) < AUTO_RETRY_MS) return false
        sp.edit().putLong("autoTry", now).apply()
        val ok = write(context, uri, books)
        if (ok) markDone(context)
        return ok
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
    fun write(context: Context, uri: Uri, books: List<Book>): Boolean = synchronized(writeLock) {
        val tmp = java.io.File(context.cacheDir, "backup-tmp.zip")
        try {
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
