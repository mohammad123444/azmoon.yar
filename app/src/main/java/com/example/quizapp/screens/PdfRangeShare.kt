package com.example.quizapp.screens

import android.content.Context
import android.graphics.pdf.PdfDocument
import com.example.quizapp.WebSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * فقط صفحه‌های from..to یک PDF را در یک PDF تازه می‌گذارد و منوی اشتراک‌گذاری را باز می‌کند
 * (تلگرام، ایتا، واتساپ، برنامهٔ Gemini و ...). خروجی: پیام خطا، یا null اگر همه‌چیز درست بود.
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
