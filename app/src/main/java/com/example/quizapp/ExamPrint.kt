package com.example.quizapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File

/**
 * خروجی چاپی آزمون (PDF، اندازهٔ A4، راست‌به‌چپ): برگهٔ سوال و/یا پاسخ‌نامه.
 * متن با StaticLayout نوشته می‌شود تا حروف فارسی درست به هم بچسبند و جهت متن درست باشد.
 */
object ExamPrint {
    enum class Mode { QUESTIONS, QUESTIONS_AND_KEY, KEY_ONLY }

    private const val W = 595
    private const val H = 842
    private const val M = 44
    private const val CONTENT_W = W - 2 * M
    private const val BOTTOM = H - 48

    private val labels = listOf("الف", "ب", "ج", "د", "ه", "و")

    private fun fa(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

    private class Writer(val doc: PdfDocument, val footer: String) {
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = M.toFloat()

        fun newPage() {
            finishPage()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = M.toFloat()
        }

        fun finishPage() {
            val c = canvas ?: return
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.GRAY }
            val t = footer + " — صفحهٔ " + fa(pageNo)
            c.drawText(t, (W - p.measureText(t)) / 2f, (H - 22).toFloat(), p)
            doc.finishPage(page)
            page = null
            canvas = null
        }

        /** یک بلوک متن؛ اگر در ادامهٔ صفحه جا نشود به صفحهٔ بعد می‌رود (و اگر از یک صفحه بلندتر باشد خط‌به‌خط تقسیم می‌شود) */
        fun block(text: String, paint: TextPaint, gapAfter: Float = 6f, indent: Int = 0, keepTogether: Boolean = true) {
            if (canvas == null) newPage()
            val width = CONTENT_W - indent
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(3f, 1f)
                .build()
            val pageSpace = (BOTTOM - M).toFloat()
            if (keepTogether && layout.height <= pageSpace && y + layout.height > BOTTOM) newPage()
            var line = 0
            while (line < layout.lineCount) {
                var end = line
                while (end < layout.lineCount && y + (layout.getLineBottom(end) - layout.getLineTop(line)) <= BOTTOM) end++
                if (end == line) {
                    if (y > M) { newPage(); continue }
                    end = line + 1 // حتی یک خط جا نمی‌شود: به‌اجبار می‌نویسیم
                }
                val c = canvas!!
                val top = layout.getLineTop(line)
                val bottom = layout.getLineBottom(end - 1)
                c.save()
                c.translate((M + 0).toFloat(), y - top)
                c.clipRect(0f, top.toFloat(), width.toFloat() + indent, bottom.toFloat())
                layout.draw(c)
                c.restore()
                y += (bottom - top)
                line = end
                if (line < layout.lineCount) newPage()
            }
            y += gapAfter
        }

        fun space(h: Float) {
            y += h
            if (y > BOTTOM) newPage()
        }

        fun rule() {
            if (canvas == null) newPage()
            val p = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.8f }
            canvas!!.drawLine(M.toFloat(), y, (W - M).toFloat(), y, p)
            y += 8f
        }
    }

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    /** فایل PDF را در پوشهٔ اشتراک‌گذاری برنامه می‌سازد و برمی‌گرداند (باید روی نخ پس‌زمینه صدا زده شود) */
    fun render(context: Context, bookName: String, exam: Exam, mode: Mode): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val safe = exam.title.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim().ifBlank { "exam" }
        val suffix = when (mode) {
            Mode.QUESTIONS -> "سوال"
            Mode.QUESTIONS_AND_KEY -> "سوال و پاسخنامه"
            Mode.KEY_ONLY -> "پاسخنامه"
        }
        val file = File(dir, "$safe - $suffix.pdf")
        val doc = PdfDocument()
        val w = Writer(doc, exam.title)
        try {
            val qs = exam.questions
            if (mode != Mode.KEY_ONLY) {
                w.block(exam.title, paint(20f, true), gapAfter = 4f)
                val sub = bookName + (if (exam.chapter.isNotBlank()) " ‹ ${exam.chapter}" else "") + " — " + fa(qs.size) + " سوال"
                w.block(sub, paint(12f, color = Color.DKGRAY), gapAfter = 8f)
                w.block("نام و نام خانوادگی: ............................        تاریخ: ................", paint(12f), gapAfter = 6f)
                w.rule()
                w.space(4f)
                qs.forEachIndexed { i, q ->
                    val sb = StringBuilder(fa(i + 1)).append(") ").append(q.q.trim())
                    if (q.isTest) {
                        q.options.forEachIndexed { k, o -> sb.append("\n    ").append(labels.getOrElse(k) { fa(k + 1) }).append(") ").append(o.trim()) }
                    }
                    w.block(sb.toString(), paint(13f), gapAfter = if (q.isTest) 10f else 70f)
                }
            }
            if (mode != Mode.QUESTIONS) {
                if (mode == Mode.QUESTIONS_AND_KEY) w.newPage()
                w.block("پاسخ‌نامه — " + exam.title, paint(18f, true), gapAfter = 8f)
                w.rule()
                qs.forEachIndexed { i, q ->
                    val ans = if (q.isTest && q.correct in q.options.indices) {
                        labels.getOrElse(q.correct) { fa(q.correct + 1) } + ") " + q.options[q.correct].trim()
                    } else q.a.trim()
                    w.block(fa(i + 1) + ") " + ans, paint(12.5f), gapAfter = 7f, keepTogether = false)
                }
            }
            w.finishPage()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }
}
