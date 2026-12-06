package com.example.quizapp

import org.json.JSONObject
import java.security.MessageDigest

/** خطای خواندن فایل پشتیبان؛ علت برای نمایش پیام روشن به کاربر نگه داشته می‌شود */
class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { NEWER, CORRUPT, TOO_BIG }

    fun userMessage(): String = when (reason) {
        Reason.NEWER -> "این پشتیبان با نسخهٔ جدیدتری از آزمون‌یار ساخته شده. برنامه را به‌روز کنید و دوباره امتحان کنید. آزمون‌های شما بدون تغییر ماندند."
        Reason.CORRUPT -> "فایل پشتیبان ناقص یا خراب است (احتمالاً هنگام ارسال یا ذخیره آسیب دیده). فایل پشتیبان دیگری انتخاب کنید. آزمون‌های شما بدون تغییر ماندند."
        Reason.TOO_BIG -> "حجم فایل پشتیبان از حد مجاز بیشتر است و خوانده نشد. آزمون‌های شما بدون تغییر ماندند."
    }
}

/**
 * برگهٔ مشخصاتِ فایل پشتیبان (manifest.json، آخرین ورودیِ zip):
 *  - ver: نسخهٔ قالب. پشتیبانِ نسخهٔ بالاترِ از [FORMAT] خوانده نمی‌شود (به‌جای خواندنِ نادرست، پیام «برنامه را به‌روز کنید»).
 *  - sha: چک‌سام SHA-256 داده‌های backup.json و extras.json؛ هر ناهماهنگی یعنی فایل خراب است.
 *  - files: تعداد فایل‌های PDF/عکس؛ کمبود یعنی zip ناقص رسیده.
 * پشتیبان‌های قدیمی (بدون manifest) همچنان خوانده می‌شوند. فایل‌های PDF/عکس را خودِ zip با CRC کنترل می‌کند.
 */
object BackupManifest {
    const val ENTRY = "manifest.json"
    /** نسخهٔ قالبی که این برنامه می‌نویسد؛ با تغییر ناسازگار در قالب، یکی بالا ببرید */
    const val FORMAT = 2

    // سقف‌ها در برابر فایل ساختگی یا zip-bomb (خیلی بیشتر از مصرف واقعی)
    const val MAX_JSON_BYTES = 100L * 1024 * 1024
    const val MAX_FILE_BYTES = 300L * 1024 * 1024
    const val MAX_TOTAL_BYTES = 2L * 1024 * 1024 * 1024
    const val MAX_ENTRIES = 20000

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun build(shas: Map<String, String>, fileCount: Int, now: Long): String {
        val sha = JSONObject()
        shas.forEach { (k, v) -> sha.put(k, v) }
        return JSONObject().put("ver", FORMAT).put("created", now).put("files", fileCount).put("sha", sha).toString()
    }

    /** اگر فایل نسخهٔ جدیدتر یا خراب باشد [BackupException] می‌اندازد */
    fun verify(manifestJson: String, actualShas: Map<String, String>, fileCount: Int) {
        val o = try { JSONObject(manifestJson) } catch (e: Exception) { throw BackupException(BackupException.Reason.CORRUPT) }
        if (o.optInt("ver", 0) > FORMAT) throw BackupException(BackupException.Reason.NEWER)
        val sha = o.optJSONObject("sha")
        if (sha != null) {
            for (k in sha.keys()) {
                val actual = actualShas[k]
                if (actual == null || actual != sha.optString(k)) throw BackupException(BackupException.Reason.CORRUPT)
            }
        }
        if (o.has("files") && o.optInt("files", -1) != fileCount) throw BackupException(BackupException.Reason.CORRUPT)
    }
}
