package com.example.quizapp

import android.content.Context
import java.io.File

/**
 * نسخهٔ ایمنی: درست قبل از «ادغام» یا «جایگزینی» پشتیبان، یک پشتیبان کامل از داده‌های فعلی داخل حافظهٔ برنامه
 * ذخیره می‌شود تا اگر بازیابی اشتباه بود بشود برگشت. فقط دو نسخهٔ آخر نگه داشته می‌شود.
 * (فایل از همان قالب پشتیبان است؛ با همان مسیر «بازیابی» دوباره خوانده می‌شود.)
 */
object SafetyCopy {
    private const val DIR = "before-restore"
    private const val PREFIX = "before-restore-"
    private const val KEEP = 2

    private fun dir(context: Context): File = File(context.filesDir, DIR)

    /** true = نسخه ساخته شد. اگر ناقص بماند پاک می‌شود و نسخهٔ قبلی دست‌نخورده می‌ماند. */
    fun create(context: Context, books: List<Book>, now: Long = System.currentTimeMillis()): Boolean {
        val d = dir(context)
        val tmp = File(d, "tmp.part")
        return try {
            d.mkdirs()
            tmp.outputStream().use { out -> ExamPackage.writeBackup(context, books, out) }
            val target = File(d, "$PREFIX$now.zip")
            if (tmp.length() > 0L && tmp.renameTo(target)) {
                prune(d)
                true
            } else {
                tmp.delete()
                false
            }
        } catch (e: Exception) {
            tmp.delete()
            false
        }
    }

    private fun list(d: File): List<File> =
        d.listFiles()?.filter { it.isFile && it.name.startsWith(PREFIX) && it.name.endsWith(".zip") }
            ?.sortedBy { time(it) }.orEmpty()

    private fun prune(d: File) {
        val all = list(d)
        if (all.size > KEEP) all.take(all.size - KEEP).forEach { it.delete() }
    }

    /** تازه‌ترین نسخهٔ ایمنی (یا null) */
    fun latest(context: Context): File? = list(dir(context)).lastOrNull()

    fun time(f: File): Long = f.name.removePrefix(PREFIX).removeSuffix(".zip").toLongOrNull() ?: f.lastModified()
}
