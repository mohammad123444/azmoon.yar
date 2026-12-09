package com.example.quizapp.screens

import android.content.Context
import android.graphics.pdf.PdfDocument
import com.example.quizapp.WebSearch
import com.example.quizapp.PdfPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * فقط صفحه‌های from..to یک PDF را در یک PDF تازه می‌گذارد و منوی اشتراک‌گذاری را باز می‌کند
 * (تلگرام، ایتا، واتساپ، و ...). خروجی: پیام خطا، یا null اگر همه‌چیز درست بود.
 */
suspend fun sharePdfRange(context: Context, pdf: File, from: Int, to: Int, title: String, name: String): String? {
    val out: File? = withContext(Dispatchers.IO) {
        try {
            val total = PdfPages.pageCount(pdf)
            if (from < 1 || from > to || total <= 0) return@withContext null
            val last = minOf(to, total)
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val target = File(dir, "pages_${from}_$last.pdf")
            if (from == 1 && last >= total) {
                pdf.copyTo(target, overwrite = true)
            } else {
                val doc = PdfDocument()
                try {
                    for ((i, p) in (from..last).withIndex()) {
                        val bmp = PdfPages.preview(pdf, p, 1240) ?: throw IllegalStateException()
                        val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, i + 1).create()
                        val page = doc.startPage(info)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        doc.finishPage(page)
                        bmp.recycle()
                    }
                    target.outputStream().use { doc.writeTo(it) }
                } finally {
                    doc.close()
                }
            }
            target
        } catch (e: Throwable) {
            null
        }
    }
    if (out == null) return "ساخت PDF انجام نشد"
    return try {
        shareFile(context, out, "application/pdf", title, name)
        null
    } catch (e: Exception) {
        "برنامه‌ای برای ارسال پیدا نشد"
    }
}

/** حداکثر صفحه‌های همهٔ نمونه‌ها با هم؛ بین فایل‌ها مساوی تقسیم می‌شود تا آزمون آخر جا نماند */
const val MAX_SAMPLE_PAGES = 12

/** حداکثر تعداد نمونه‌آزمون (هر فایل یک آزمون) */
const val MAX_SAMPLE_FILES = 3

/** نمونه‌های ذخیره‌شدهٔ یک کتاب (خالی اگر نیست) */
fun savedTeacherSamples(context: Context, key: String): List<File> =
    File(context.filesDir, "teacher_samples/$key").listFiles()?.filter { it.isFile }
        ?.sortedBy { Regex("(\\d+)").find(it.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }.orEmpty()

fun clearTeacherSamples(context: Context, key: String) {
    File(context.filesDir, "teacher_samples/$key").listFiles()?.forEach { it.delete() }
}

/**
 * نمونه‌سوال معلم (PDF یا عکس) را برای همین کتاب (key) در حافظهٔ برنامه نگه می‌دارد (حداکثر MAX_SAMPLE_FILES فایل).
 * append=false: انتخاب قبلیِ همان کتاب پاک و جایگزین می‌شود؛ append=true: به نمونه‌های موجود اضافه می‌شود تا سقف مجاز.
 * خروجی: فهرست همهٔ نمونه‌های ذخیره‌شده بعد از این کار.
 */
suspend fun importTeacherSamples(
    context: Context, key: String, uris: List<android.net.Uri>, append: Boolean = false
): List<File> = withContext(Dispatchers.IO) {
    val dir = File(context.filesDir, "teacher_samples/$key").apply { mkdirs() }
    if (!append) dir.listFiles()?.forEach { it.delete() }
    val existing = dir.listFiles()?.filter { it.isFile }.orEmpty()
    var next = (existing.mapNotNull { Regex("sample_(\\d+)").find(it.name)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0) + 1
    val room = (MAX_SAMPLE_FILES - existing.size).coerceAtLeast(0)
    for (u in uris.take(room)) {
        try {
            val mime = context.contentResolver.getType(u).orEmpty()
            val f = File(dir, "sample_${next}." + (if (mime.contains("pdf")) "pdf" else "jpg"))
            val input = context.contentResolver.openInputStream(u) ?: continue
            input.use { src -> f.outputStream().use { dst -> src.copyTo(dst) } }
            next++
        } catch (e: Throwable) { }
    }
    savedTeacherSamples(context, key)
}

/** صفحه‌های نمونه‌سوال معلم: (فایل، آیا PDF است، شمارهٔ صفحه در همان فایل)؛ سقف کل MAX_SAMPLE_PAGES و بین فایل‌ها مساوی */
private fun samplePageList(files: List<File>): List<Triple<File, Boolean, Int>> {
    val live = files.filter { it.exists() }.take(MAX_SAMPLE_FILES)
    if (live.isEmpty()) return emptyList()
    val perFile = (MAX_SAMPLE_PAGES / live.size).coerceAtLeast(1)
    val all = mutableListOf<Triple<File, Boolean, Int>>()
    for (f in live) {
        if (com.example.quizapp.ExamFiles.isPdf(f.name)) {
            val c = try { PdfPages.pageCount(f) } catch (e: Throwable) { 0 }
            for (i in 1..minOf(c, perFile)) all.add(Triple(f, true, i))
        } else {
            all.add(Triple(f, false, 1))
        }
    }
    return all.take(MAX_SAMPLE_PAGES)
}

/** پیش‌نمایش صفحه‌های نمونه‌سوال معلم برای نشان دادن داخل پنجرهٔ شبیه‌سازی */
suspend fun sampleThumbs(files: List<File>, width: Int = 800): List<android.graphics.Bitmap> = withContext(Dispatchers.IO) {
    samplePageList(files).mapNotNull { p ->
        try {
            if (p.second) PdfPages.preview(p.first, p.third, width) else decodeForPdf(p.first, width)
        } catch (e: Throwable) { null }
    }
}

suspend fun countSamplePages(files: List<File>): Int = withContext(Dispatchers.IO) { samplePageList(files).size }

/** تعداد صفحه‌های هر نمونه (به ترتیب فایل‌ها، بعد از سقف) */
suspend fun samplePageCounts(files: List<File>): List<Int> = withContext(Dispatchers.IO) {
    val pages = samplePageList(files)
    files.filter { it.exists() }.take(MAX_SAMPLE_FILES).map { f -> pages.count { it.first == f } }
}

/** تعداد کل صفحه‌های فایل‌های آزمون (هر صفحهٔ PDF و هر عکس = یک صفحه) */
suspend fun countExamPages(context: Context, names: List<String>, dir: File? = null): Int = withContext(Dispatchers.IO) {
    var n = 0
    for (name in names) {
        val f = if (dir != null) File(dir, name) else com.example.quizapp.ExamFiles.file(context, name)
        if (!f.exists()) continue
        n += if (com.example.quizapp.ExamFiles.isPdf(name)) {
            try { PdfPages.pageCount(f) } catch (e: Throwable) { 0 }
        } else 1
    }
    n
}

/** صفحهٔ جداکنندهٔ سفید با عنوان «نمونه‌سوال معلم» (بین صفحه‌های کتاب و نمونه‌ها) */
private fun dividerBitmap(): android.graphics.Bitmap {
    val w = 1240
    val h = 1754
    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    c.drawColor(android.graphics.Color.WHITE)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textAlign = android.graphics.Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 90f
    }
    c.drawText("نمونه‌سوال معلم", w / 2f, h / 2f - 20f, paint)
    paint.isFakeBoldText = false
    paint.textSize = 44f
    c.drawText("صفحه‌های بعد نمونه آزمون معلم است، نه کتاب", w / 2f, h / 2f + 70f, paint)
    return bmp
}

private fun decodeForPdf(file: File, targetWidth: Int): android.graphics.Bitmap? {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
    val bmp = android.graphics.BitmapFactory.decodeFile(
        file.absolutePath,
        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    ) ?: return null
    val degrees = try {
        when (android.media.ExifInterface(file.absolutePath).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION,
            android.media.ExifInterface.ORIENTATION_NORMAL
        )) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (e: Exception) { 0f }
    if (degrees == 0f) return bmp
    val m = android.graphics.Matrix().apply { postRotate(degrees) }
    return android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}

/**
 * صفحه‌های from..to (شماره از ۱، روی مجموع همهٔ فایل‌های PDF/عکسِ آزمون) را در یک PDF تازه می‌گذارد
 * و منوی اشتراک‌گذاری را باز می‌کند. خروجی: پیام خطا، یا null اگر درست بود.
 */
suspend fun shareExamFilesRange(
    context: Context, names: List<String>, from: Int, to: Int, title: String, name: String, dir: File? = null,
    samples: List<File> = emptyList()
): String? {
    val out: File? = withContext(Dispatchers.IO) {
        try {
            // فهرست یکدست صفحه‌ها: (فایل، آیا PDF است، شمارهٔ صفحه در همان فایل از ۱)
            val all = mutableListOf<Triple<File, Boolean, Int>>()
            for (n in names) {
                val f = if (dir != null) File(dir, n) else com.example.quizapp.ExamFiles.file(context, n)
                if (!f.exists()) continue
                if (com.example.quizapp.ExamFiles.isPdf(n)) {
                    val c = try { PdfPages.pageCount(f) } catch (e: Throwable) { 0 }
                    for (i in 1..c) all.add(Triple(f, true, i))
                } else {
                    all.add(Triple(f, false, 1))
                }
            }
            if (from < 1 || from > to || all.isEmpty()) return@withContext null
            val last = minOf(to, all.size)
            val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val target = File(outDir, "pages_${from}_$last.pdf")
            val extra = samplePageList(samples) // نمونه‌سوال معلم، بعد از صفحه‌های کتاب
            val singlePdfAll = extra.isEmpty() && names.size == 1 && all.all { it.second } && from == 1 && last >= all.size
            if (singlePdfAll) {
                all[0].first.copyTo(target, overwrite = true)
            } else {
                val doc = PdfDocument()
                try {
                    val bookPart = all.subList(from - 1, last)
                    val pageCount = bookPart.size + extra.size
                    for (i in 0 until pageCount + (if (extra.isNotEmpty()) 1 else 0)) {
                        // بعد از صفحه‌های کتاب، یک صفحهٔ جداکنندهٔ «نمونه‌سوال معلم» می‌آید تا با کتاب قاطی نشود
                        val isDivider = extra.isNotEmpty() && i == bookPart.size
                        val pg = if (isDivider) null else if (i < bookPart.size) bookPart[i] else extra[i - bookPart.size - 1]
                        val bmp: android.graphics.Bitmap = (
                            if (pg == null) dividerBitmap()
                            else if (pg.second) PdfPages.preview(pg.first, pg.third, 1240)
                            else decodeForPdf(pg.first, 1240)
                        ) ?: throw IllegalStateException()
                        val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, i + 1).create()
                        val page = doc.startPage(info)
                        page.canvas.drawBitmap(bmp, 0f, 0f, null)
                        doc.finishPage(page)
                        bmp.recycle()
                    }
                    target.outputStream().use { doc.writeTo(it) }
                } finally {
                    doc.close()
                }
            }
            target
        } catch (e: Throwable) {
            null
        }
    }
    if (out == null) return "ساخت PDF انجام نشد"
    return try {
        shareFile(context, out, "application/pdf", title, name)
        null
    } catch (e: Exception) {
        "برنامه‌ای برای ارسال پیدا نشد"
    }
}
