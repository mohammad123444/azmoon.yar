package com.example.quizapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File
import java.util.Locale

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

    private class Writer(val doc: PdfDocument, val footer: String, startPage: Int = 0) {
        var pageNo = startPage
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

    /** فونت وزیرمتن از assets/fonts (همان فونت برنامه)؛ اگر نبود فونت سیستم */
    private class Fonts(val reg: Typeface, val bold: Typeface, val fakeBold: Boolean)

    private fun loadFonts(context: Context): Fonts {
        fun load(file: String): Typeface? = try { Typeface.createFromAsset(context.assets, "fonts/$file") } catch (e: Throwable) { null }
        val reg = load("Vazirmatn-Regular.ttf")
        val bold = load("Vazirmatn-Bold.ttf")
        return when {
            reg != null && bold != null -> Fonts(reg, bold, false)
            reg != null -> Fonts(reg, reg, true)
            else -> Fonts(Typeface.DEFAULT, Typeface.DEFAULT_BOLD, false)
        }
    }

    private var fonts = Fonts(Typeface.DEFAULT, Typeface.DEFAULT_BOLD, false)

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) fonts.bold else fonts.reg
            if (bold && fonts.fakeBold) isFakeBoldText = true
        }

    private fun faStr(s: String): String = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

    /** ۰٫۵ → «۰/۵»، ۱ → «۱» */
    private fun fmtPoints(d: Double): String {
        val t = if (d == d.toLong().toDouble()) d.toLong().toString()
        else String.format(Locale.US, "%.2f", d).trimEnd('0').trimEnd('.')
        return faStr(t.replace('.', '/'))
    }

    private class Head(
        val title: String,
        val grade: String,
        val school: String,
        val teacher: String,
        val date: String,
        val time: String,
        val minutes: Int
    )

    /** مشخصات سربرگِ برگهٔ سوال که معلم هنگام ساخت PDF می‌نویسد (students خالی = یک برگ با جای خالیِ نام) */
    data class PrintInfo(
        val school: String = "",
        val grade: String = "",
        val teacher: String = "",
        val date: String = "",
        val time: String = "",
        val minutes: Int = 0,
        val students: List<String> = emptyList(),
        val note: String = ""
    )

    /** آخرین مقدارهای نوشته‌شده را نگه می‌دارد تا دفعهٔ بعد خودکار پر شود */
    object PrintInfoStore {
        private const val PREFS = "print_info"

        fun defaults(context: Context, exam: Exam): PrintInfo {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val cls = try { GradeStore.classes(context).firstOrNull { it.id == GradeStore.activeId(context) } } catch (e: Throwable) { null }
            return PrintInfo(
                school = p.getString("school", null) ?: cls?.school.orEmpty(),
                grade = p.getString("grade", null) ?: cls?.grade.orEmpty(),
                teacher = p.getString("teacher", "").orEmpty(),
                date = PersianDate.format(System.currentTimeMillis()),
                time = p.getString("time", "").orEmpty(),
                minutes = exam.timeLimitMin
            )
        }

        fun save(context: Context, i: PrintInfo) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("school", i.school).putString("grade", i.grade)
                .putString("teacher", i.teacher).putString("time", i.time).apply()
        }
    }

    /**
     * برگهٔ سوال به سبک برگهٔ امتحانی مدرسه: سربرگ جدولی در هر صفحه، سوال‌ها در جدول با ستون بارم،
     * گزینه‌ها با کادر خالی، جمع بارم هر صفحه و جمع کل.
     */
    private class Sheet(val doc: PdfDocument, val head: Head, val totalPages: Int, val pageOffset: Int = 0, val studentName: String = "") {
        private val MG = 28f
        private val TW = W - 2 * MG
        private val BW = 42f
        private val PAD = 8f
        private val NUM_W = 24f
        private val LINE = 1f
        private val ROW_H = 23f
        private val LIMIT = H - 40f

        var pageNo = 0
        private var page: PdfDocument.Page? = null
        private var cv: Canvas? = null
        private var y = 0f
        private var pageSum = 0.0
        private var contentTop = 0f
        private var totalSum = 0.0
        private var anyPoints = false

        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = LINE; color = Color.rgb(34, 34, 34) }
        private val fill = Paint().apply { style = Paint.Style.FILL; color = Color.rgb(238, 240, 244) }

        private fun lay(text: String, p: TextPaint, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, p, width.coerceAtLeast(10))
                .setAlignment(align)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                .setLineSpacing(2.5f, 1f)
                .build()

        /** متن تک‌خطی داخل یک خانه؛ اگر پهن بود کوچک می‌شود */
        private fun cell(x: Float, yy: Float, w: Float, h: Float, text: String, size: Float, bold: Boolean, centered: Boolean, shaded: Boolean, top: Boolean = false) {
            val c = cv!!
            if (shaded) c.drawRect(x, yy, x + w, yy + h, fill)
            c.drawRect(x, yy, x + w, yy + h, stroke)
            if (text.isBlank()) return
            val p = paint(size, bold)
            while (p.textSize > 6.5f && Layout.getDesiredWidth(text, p) > w - 8f) p.textSize -= 0.5f
            val l = lay(text, p, (w - 8f).toInt(), if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            val ty = if (top) yy + 3f else yy + (h - l.height) / 2f
            c.save(); c.translate(x + 4f, ty); l.draw(c); c.restore()
        }

        private fun drawHeader() {
            val rightW = 150f; val leftW = 140f; val centerW = TW - rightW - leftW
            val xR = W - MG - rightW; val xC = MG + leftW; val xL = MG
            val y0 = y
            cell(xR, y0, rightW, ROW_H, "به نام یکتای بی‌همتا", 10.5f, true, true, true)
            cell(xR, y0 + ROW_H, rightW, ROW_H * 2,
                if (studentName.isNotBlank()) "نام و نام خانوادگی: " + studentName else "نام و نام خانوادگی:", 10f, studentName.isNotBlank(), false, false, top = true)
            cell(xC, y0, centerW, ROW_H, "سوالات آزمون " + head.title, 12f, true, true, true)
            cell(xC, y0 + ROW_H, centerW, ROW_H, "تاریخ امتحان: " + head.date + (if (head.time.isNotBlank()) "      ساعت شروع: " + head.time else ""), 10f, false, true, false)
            val pages = if (totalPages > 0) faStr(totalPages.toString()) else "۲"
            cell(xC, y0 + ROW_H * 2, centerW, ROW_H,
                (if (head.school.isNotBlank()) head.school else "مدرسه: ............") + "      تعداد صفحه: " + pages, 10f, false, true, false)
            cell(xL, y0, leftW, ROW_H, head.grade, 10f, true, true, true)
            cell(xL, y0 + ROW_H, leftW, ROW_H,
                "مدت امتحان: " + (if (head.minutes > 0) faStr(head.minutes.toString()) else "......") + " دقیقه", 10f, false, true, false)
            cell(xL, y0 + ROW_H * 2, leftW, ROW_H,
                "طراح: " + (if (head.teacher.isNotBlank()) head.teacher else "............"), 10f, false, true, false)
            y = y0 + ROW_H * 3 + 8f
            // سطر عنوان جدول سوال‌ها
            val qx = MG + BW
            cell(qx, y, TW - BW, 20f, "متن سوالات (صفحهٔ " + faStr(pageNo.toString()) + ")", 10f, true, true, true)
            cell(MG, y, BW, 20f, "بارم", 10f, true, true, true)
            y += 20f
            contentTop = y
        }

        private fun newPage() {
            finishPage(last = false)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageOffset + pageNo).create())
            cv = page!!.canvas
            cv!!.drawColor(Color.WHITE)
            y = 26f
            pageSum = 0.0
            drawHeader()
        }

        private fun finishPage(last: Boolean) {
            val c = cv ?: return
            val p = paint(10f, true)
            val parts = ArrayList<String>()
            if (anyPoints) parts.add("جمع بارم این صفحه: " + fmtPoints(pageSum) + " نمره")
            if (last) {
                if (anyPoints) parts.add("جمع کل بارم: " + fmtPoints(totalSum) + " نمره")
                parts.add("موفق باشید")
            } else parts.add("ادامهٔ سوالات در صفحهٔ بعد")
            val t = parts.joinToString("   |   ")
            val l = lay(t, p, TW.toInt(), Layout.Alignment.ALIGN_CENTER)
            c.save(); c.translate(MG, y + 6f); l.draw(c); c.restore()
            doc.finishPage(page)
            page = null; cv = null
        }

        private data class Opt(val layout: StaticLayout, val w: Float)

        fun build(exam: Exam): Int {
            val qs = exam.questions
            anyPoints = qs.any { it.points > 0 }
            val textW = TW - BW - 2 * PAD - NUM_W
            val body = paint(11f)
            val optP = paint(10.5f)
            val numP = paint(11f, true)
            if (qs.isEmpty()) newPage()
            qs.forEachIndexed { i, q ->
                val qLay = lay(MathPlain.toPrint(q.q.trim()), body, textW.toInt())
                var h = PAD * 0.7f + qLay.height
                // گزینه‌ها: کنار هم و در صورت نیاز چندخطی (با کادر خالی)
                val optLines = ArrayList<List<Opt>>()
                if (q.isTest) {
                    var cur = ArrayList<Opt>(); var used = 0f
                    for (o in q.options) {
                        val txt = MathPlain.toPrint(o.trim())
                        val tw = Math.ceil(Layout.getDesiredWidth(txt, optP).toDouble()).toFloat().coerceAtMost(textW - 20f)
                        val l = lay(txt, optP, tw.toInt() + 2)
                        val itemW = 8f + 5f + tw + 2f
                        if (cur.isNotEmpty() && used + itemW > textW) { optLines.add(cur); cur = ArrayList(); used = 0f }
                        cur.add(Opt(l, itemW)); used += itemW + 22f
                    }
                    if (cur.isNotEmpty()) optLines.add(cur)
                    h += 3f + optLines.sumOf { ln -> (ln.maxOf { it.layout.height }.coerceAtLeast(10)).toDouble() + 2.0 }.toFloat()
                } else {
                    // جای پاسخ تشریحی: متناسب با طول پاسخ (جای خالی‌کردنی بدون فضای اضافه)
                    if (!q.q.contains("....")) {
                        val lines = (Math.ceil(q.a.trim().length / 75.0).toInt() + 1).coerceIn(2, 7)
                        h += lines * 14f
                    }
                }
                h += PAD * 0.6f
                if (cv == null) newPage()
                if (y + h > LIMIT && y > contentTop + 1f) newPage()
                val c = cv!!
                val top = y
                // خانهٔ سوال و خانهٔ بارم
                c.drawRect(MG + BW, top, W - MG, top + h, stroke)
                c.drawRect(MG, top, MG + BW, top + h, stroke)
                // شمارهٔ سوال (سمت راست) و متن
                val right = W - MG - PAD
                val nl = lay(faStr((i + 1).toString()), numP, NUM_W.toInt())
                c.save(); c.translate(right - NUM_W, top + PAD * 0.7f); nl.draw(c); c.restore()
                c.save(); c.translate(right - NUM_W - textW, top + PAD * 0.7f); qLay.draw(c); c.restore()
                // گزینه‌ها
                var oy = top + PAD * 0.7f + qLay.height + 3f
                for (ln in optLines) {
                    var xr = right - NUM_W
                    val lh = ln.maxOf { it.layout.height }.coerceAtLeast(10)
                    for (o in ln) {
                        val bx = xr - 8f
                        c.drawRect(RectF(bx, oy + 2f, bx + 8f, oy + 10f), stroke)
                        c.save(); c.translate(bx - 5f - (o.w - 13f), oy); o.layout.draw(c); c.restore()
                        xr -= o.w + 22f
                    }
                    oy += lh + 2f
                }
                // بارم
                if (q.points > 0) {
                    val bl = lay(fmtPoints(q.points), numP, BW.toInt(), Layout.Alignment.ALIGN_CENTER)
                    c.save(); c.translate(MG, top + (h - bl.height) / 2f); bl.draw(c); c.restore()
                    pageSum += q.points; totalSum += q.points
                }
                y = top + h
            }
            finishPage(last = true)
            return pageNo
        }
    }

    /** فایل PDF را در پوشهٔ اشتراک‌گذاری برنامه می‌سازد و برمی‌گرداند (باید روی نخ پس‌زمینه صدا زده شود) */
    fun render(context: Context, bookName: String, exam: Exam, mode: Mode, info: PrintInfo? = null): File {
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
        fonts = loadFonts(context)
        val pi = info ?: PrintInfoStore.defaults(context, exam)
        val head = Head(
            title = exam.title,
            grade = pi.grade.ifBlank { bookName },
            school = pi.school.trim(),
            teacher = pi.teacher.trim(),
            date = pi.date.trim(),
            time = pi.time.trim(),
            minutes = pi.minutes
        )
        var used = 0
        val w = Writer(doc, exam.title)
        try {
            val qs = exam.questions
            if (mode != Mode.KEY_ONLY) {
                // یک بار آزمایشی برای شمردن صفحه‌ها (برای «تعداد صفحه» در سربرگ)
                val dry = PdfDocument()
                val n = try { Sheet(dry, head, 0).build(exam) } finally { dry.close() }
                // برای هر دانش‌آموزِ فهرست یک برگ با نامِ خودش؛ بدون فهرست یک برگ با جای خالی
                val names = pi.students.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("") }
                for (nm in names) used += Sheet(doc, head, n, used, nm).build(exam)
            }
            w.pageNo = used
            if (mode != Mode.QUESTIONS) {
                if (mode == Mode.QUESTIONS_AND_KEY) w.newPage()
                w.block("پاسخ‌نامه — " + exam.title, paint(18f, true), gapAfter = 8f)
                w.rule()
                qs.forEachIndexed { i, q ->
                    val ans = if (q.isTest && q.correct in q.options.indices) {
                        labels.getOrElse(q.correct) { fa(q.correct + 1) } + ") " + MathPlain.toPrint(q.options[q.correct].trim())
                    } else MathPlain.toPrint(q.a.trim())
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
