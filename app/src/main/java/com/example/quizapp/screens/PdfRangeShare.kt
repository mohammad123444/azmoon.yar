package com.example.quizapp.screens

import android.content.Context
import android.graphics.pdf.PdfDocument
import com.example.quizapp.WebSearch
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
            val total = WebSearch.pageCount(pdf)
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
                        val bmp = WebSearch.preview(pdf, p, 1240) ?: throw IllegalStateException()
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

/** تعداد کل صفحه‌های فایل‌های آزمون (هر صفحهٔ PDF و هر عکس = یک صفحه) */
suspend fun countExamPages(context: Context, names: List<String>, dir: File? = null): Int = withContext(Dispatchers.IO) {
    var n = 0
    for (name in names) {
        val f = if (dir != null) File(dir, name) else com.example.quizapp.ExamFiles.file(context, name)
        if (!f.exists()) continue
        n += if (com.example.quizapp.ExamFiles.isPdf(name)) {
            try { WebSearch.pageCount(f) } catch (e: Throwable) { 0 }
        } else 1
    }
    n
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
    context: Context, names: List<String>, from: Int, to: Int, title: String, name: String, dir: File? = null
): String? {
    val out: File? = withContext(Dispatchers.IO) {
        try {
            // فهرست یکدست صفحه‌ها: (فایل، آیا PDF است، شمارهٔ صفحه در همان فایل از ۱)
            val all = mutableListOf<Triple<File, Boolean, Int>>()
            for (n in names) {
                val f = if (dir != null) File(dir, n) else com.example.quizapp.ExamFiles.file(context, n)
                if (!f.exists()) continue
                if (com.example.quizapp.ExamFiles.isPdf(n)) {
                    val c = try { WebSearch.pageCount(f) } catch (e: Throwable) { 0 }
                    for (i in 1..c) all.add(Triple(f, true, i))
                } else {
                    all.add(Triple(f, false, 1))
                }
            }
            if (from < 1 || from > to || all.isEmpty()) return@withContext null
            val last = minOf(to, all.size)
            val outDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val target = File(outDir, "pages_${from}_$last.pdf")
            val singlePdfAll = names.size == 1 && all.all { it.second } && from == 1 && last >= all.size
            if (singlePdfAll) {
                all[0].first.copyTo(target, overwrite = true)
            } else {
                val doc = PdfDocument()
                try {
                    for ((i, p) in all.subList(from - 1, last).withIndex()) {
                        val bmp = (if (p.second) WebSearch.preview(p.first, p.third, 1240) else decodeForPdf(p.first, 1240))
                            ?: throw IllegalStateException()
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
