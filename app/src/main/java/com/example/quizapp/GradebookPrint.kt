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
import android.text.TextUtils
import java.io.File

/**
 * خروجی PDF دفتر نمرات (A4 افقی، راست‌به‌چپ).
 * برای هر درس یک جدول: ردیف، نام، ستون هر آزمون (نمرهٔ مبنای ۲۰) و میانگین؛ ردیف آخر میانگین کلاس.
 * اگر آزمون‌ها زیاد باشد جدول در چند بخش زیر هم می‌آید. در پایان (برای «همهٔ دروس») جدول خلاصهٔ میانگین هر درس و میانگین کل.
 */
object GradebookPrint {
    private const val W = 842
    private const val H = 595
    private const val M = 30f
    private const val BOTTOM = H - 36f
    private const val ROW_H = 22f
    private const val HEAD_H = 40f
    private const val EXAMS_PER_PART = 8

    private val HEAD_BG = Color.rgb(69, 90, 100)
    private val ACCENT_BG = Color.rgb(46, 125, 50)
    private val ACCENT_LIGHT = Color.rgb(232, 245, 233)
    private val LINE = Color.rgb(176, 190, 197)

    private fun fa(s: String): String = GradeFmt.fa(s)

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private class Writer(val doc: PdfDocument, val footer: String) {
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = M

        fun newPage() {
            finishPage()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = M
        }

        fun finishPage() {
            val c = canvas ?: return
            val p = paint(9f, color = Color.GRAY)
            val t = footer + " — صفحهٔ " + fa(pageNo.toString())
            c.drawText(t, (W - p.measureText(t)) / 2f, (H - 16).toFloat(), p)
            doc.finishPage(page)
            page = null
            canvas = null
        }
    }

    /** متن داخل یک مستطیل (وسط‌چین عمودی)؛ center=false یعنی چسبیده به راست برای متن فارسی */
    private fun cellText(c: Canvas, text: String, l: Float, t: Float, w: Float, h: Float, p: TextPaint, center: Boolean, maxLines: Int) {
        if (text.isEmpty()) return
        val pad = 3f
        val tw = (w - 2 * pad).toInt().coerceAtLeast(4)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, p, tw)
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setEllipsizedWidth(tw)
            .setMaxLines(maxLines)
            .build()
        c.save()
        c.translate(l + pad, t + (h - layout.height) / 2f)
        layout.draw(c)
        c.restore()
    }

    /**
     * یک جدول؛ ستون ۰ سمت راست است. accentFrom: از این ستون به بعد (سمت چپ) سبز می‌شوند (میانگین).
     * اگر جدول به پایین صفحه برسد، صفحهٔ بعد با سرستون تکرار می‌شود.
     */
    private fun table(
        w: Writer, heading: String, sub: String, colW: List<Float>, header: List<String>,
        rows: List<List<String>>, boldLast: Boolean, accentFrom: Int
    ) {
        fun colRight(i: Int): Float = W - M - colW.take(i).sum()

        fun title() {
            if (w.canvas == null) w.newPage()
            val c = w.canvas!!
            val hp = paint(16f, true)
            val hl = StaticLayout.Builder.obtain(heading, 0, heading.length, hp, (W - 2 * M).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
            c.save(); c.translate(M, w.y); hl.draw(c); c.restore()
            w.y += hl.height + 2f
            if (sub.isNotEmpty()) {
                val sp = paint(10f, color = Color.DKGRAY)
                val sl = StaticLayout.Builder.obtain(sub, 0, sub.length, sp, (W - 2 * M).toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
                c.save(); c.translate(M, w.y); sl.draw(c); c.restore()
                w.y += sl.height + 6f
            } else w.y += 4f
        }

        fun headerRow() {
            val c = w.canvas!!
            val bg = Paint().apply { style = Paint.Style.FILL }
            val ln = Paint().apply { style = Paint.Style.STROKE; color = LINE; strokeWidth = 0.6f }
            val hp = paint(9f, true, Color.WHITE)
            for (i in colW.indices) {
                val r = colRight(i)
                val l = r - colW[i]
                bg.color = if (accentFrom in 0..i) ACCENT_BG else HEAD_BG
                c.drawRect(l, w.y, r, w.y + HEAD_H, bg)
                c.drawRect(l, w.y, r, w.y + HEAD_H, ln)
                cellText(c, header[i], l, w.y, colW[i], HEAD_H, hp, center = true, maxLines = 3)
            }
            w.y += HEAD_H
        }

        if (w.canvas == null || w.y > M) w.newPage()
        title()
        // اگر جا برای سرستون و حداقل یک ردیف نیست، از صفحهٔ بعد شروع می‌کنیم
        if (w.y + HEAD_H + ROW_H > BOTTOM) { w.newPage(); title() }
        headerRow()

        val ln = Paint().apply { style = Paint.Style.STROKE; color = LINE; strokeWidth = 0.6f }
        val fill = Paint().apply { style = Paint.Style.FILL }
        rows.forEachIndexed { ri, row ->
            if (w.y + ROW_H > BOTTOM) {
                w.newPage()
                w.y = M
                headerRow()
            }
            val c = w.canvas!!
            val isLast = boldLast && ri == rows.lastIndex
            for (i in colW.indices) {
                val r = colRight(i)
                val l = r - colW[i]
                if (isLast || (accentFrom in 0..i)) {
                    fill.color = ACCENT_LIGHT
                    c.drawRect(l, w.y, r, w.y + ROW_H, fill)
                }
                c.drawRect(l, w.y, r, w.y + ROW_H, ln)
                val p = paint(if (i == 1) 10f else 10.5f, bold = isLast || (accentFrom in 0..i))
                cellText(c, row[i], l, w.y, colW[i], ROW_H, p, center = i != 1, maxLines = 1)
            }
            w.y += ROW_H
        }
        w.y += 16f
    }

    private const val MARKS_W = 56f

    /** «مثبت / منفی» یک دانش‌آموز (subjectId خالی = همهٔ درس‌ها)؛ بدون هیچ‌کدام «—» */
    private fun marksText(data: GradeData, studentId: String, subjectId: String?): String {
        val (p, n) = GradeStore.markCounts(data, studentId, subjectId)
        return if (p == 0 && n == 0) "—" else "${fa(p.toString())} / ${fa(n.toString())}"
    }

    private fun parts(n: Int): List<IntRange> {
        if (n == 0) return listOf(IntRange.EMPTY)
        val out = ArrayList<IntRange>()
        var s = 0
        while (s < n) { out.add(s until minOf(n, s + EXAMS_PER_PART)); s += EXAMS_PER_PART }
        return out
    }

    private fun subjectTables(w: Writer, data: GradeData, subj: GSubject, today: String) {
        val exams = subj.exams.sortedBy { it.date }
        val ps = parts(exams.size)
        ps.forEachIndexed { pi, range ->
            val last = pi == ps.lastIndex
            val ex = if (range.isEmpty()) emptyList() else exams.subList(range.first, range.last + 1)
            val withMarks = last && data.marks.any { it.subjectId == subj.id }
            val colW = ArrayList<Float>()
            colW.add(26f); colW.add(130f)
            ex.forEach { _ -> colW.add(if (withMarks) 60f else 64f) }
            val accentFrom = if (last) colW.size else -1
            if (last) { colW.add(60f) }
            if (withMarks) colW.add(MARKS_W)
            val header = ArrayList<String>()
            header.add("ردیف"); header.add("دانش‌آموز")
            ex.forEach { e ->
                header.add(GradeFmt.showDate(e.date) + (if (e.title.isNotBlank()) "\n" + e.title else "") +
                    (if (e.max != 20.0) "\n(از ${GradeFmt.score(e.max)} ← ۲۰)" else ""))
            }
            if (last) { header.add("میانگین") }
            if (withMarks) header.add("مثبت / منفی")
            val rows = ArrayList<List<String>>()
            data.students.forEachIndexed { i, st ->
                val r = ArrayList<String>()
                r.add(fa((i + 1).toString())); r.add(st.name)
                ex.forEach { e -> r.add(GradeFmt.score(e.scores[st.id])) }
                if (last) { r.add(GradeFmt.score(GradeStore.average(subj, st.id))) }
                if (withMarks) r.add(marksText(data, st.id, subj.id))
                rows.add(r)
            }
            val ar = ArrayList<String>()
            ar.add(""); ar.add("میانگین کلاس")
            ex.forEach { e -> ar.add(GradeFmt.score(GradeStore.examAverage(e))) }
            if (last) {
                val avgs = data.students.mapNotNull { GradeStore.average(subj, it.id) }
                ar.add(GradeFmt.score(if (avgs.isEmpty()) null else GradeStore.round2(avgs.average())))
            }
            if (withMarks) ar.add("")
            rows.add(ar)
            val heading = "درس: ${subj.name}" + if (ps.size > 1) " (بخش ${fa((pi + 1).toString())} از ${fa(ps.size.toString())})" else ""
            val sub = "دفتر نمرات · ${fa(today)} · همهٔ نمره‌ها روی مبنای ۲۰" + (if (last) " · میانگین بر پایهٔ همین نمره‌هاست" else "")
            table(w, heading, sub, colW, header, rows, boldLast = true, accentFrom = accentFrom)
        }
    }

    private fun summaryTables(w: Writer, data: GradeData, today: String) {
        val subs = data.subjects.filter { it.exams.isNotEmpty() }
        if (subs.isEmpty() || data.students.isEmpty()) return
        val ps = parts(subs.size)
        ps.forEachIndexed { pi, range ->
            val last = pi == ps.lastIndex
            val sl = subs.subList(range.first, range.last + 1)
            val withMarks = last && data.marks.isNotEmpty()
            val colW = ArrayList<Float>()
            colW.add(26f); colW.add(130f)
            sl.forEach { _ -> colW.add(if (withMarks) 62f else 70f) }
            val accentFrom = if (last) colW.size else -1
            if (last) colW.add(70f)
            if (withMarks) colW.add(MARKS_W)
            val header = ArrayList<String>()
            header.add("ردیف"); header.add("دانش‌آموز")
            sl.forEach { header.add("میانگین\n${it.name}") }
            if (last) header.add("میانگین کل")
            if (withMarks) header.add("مثبت / منفی")
            val rows = ArrayList<List<String>>()
            data.students.forEachIndexed { i, st ->
                val r = ArrayList<String>()
                r.add(fa((i + 1).toString())); r.add(st.name)
                sl.forEach { r.add(GradeFmt.score(GradeStore.average(it, st.id))) }
                if (last) r.add(GradeFmt.score(GradeStore.overall(data, st.id)))
                if (withMarks) r.add(marksText(data, st.id, null))
                rows.add(r)
            }
            val ar = ArrayList<String>()
            ar.add(""); ar.add("میانگین کلاس")
            sl.forEach { s ->
                val a = data.students.mapNotNull { GradeStore.average(s, it.id) }
                ar.add(GradeFmt.score(if (a.isEmpty()) null else GradeStore.round2(a.average())))
            }
            if (last) {
                val a = data.students.mapNotNull { GradeStore.overall(data, it.id) }
                ar.add(GradeFmt.score(if (a.isEmpty()) null else GradeStore.round2(a.average())))
            }
            if (withMarks) ar.add("")
            rows.add(ar)
            val heading = "خلاصهٔ میانگین دانش‌آموزان" + if (ps.size > 1) " (بخش ${fa((pi + 1).toString())} از ${fa(ps.size.toString())})" else ""
            table(w, heading, "دفتر نمرات · ${fa(today)} · نمره‌ها روی مبنای ۲۰", colW, header, rows, boldLast = true, accentFrom = accentFrom)
        }
    }

    /** PDF را در پوشهٔ اشتراک‌گذاری برنامه می‌سازد (روی نخ پس‌زمینه صدا زده شود). onlySubjectId = null یعنی همهٔ دروس + خلاصه */
    fun render(context: Context, data: GradeData, onlySubjectId: String?): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val today = GradeFmt.today().ifBlank { PersianDate.format(System.currentTimeMillis()) }
        val chosen = if (onlySubjectId == null) data.subjects.filter { it.exams.isNotEmpty() }
        else data.subjects.filter { it.id == onlySubjectId }
        val name = if (onlySubjectId == null) "دفتر نمرات" else "دفتر نمرات - " + (chosen.firstOrNull()?.name ?: "درس")
        val safe = name.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim()
        val file = File(dir, "$safe.pdf")
        val doc = PdfDocument()
        val w = Writer(doc, "دفتر نمرات")
        try {
            chosen.forEach { subjectTables(w, data, it, today) }
            if (onlySubjectId == null) summaryTables(w, data, today)
            if (w.canvas == null) w.newPage()
            w.finishPage()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }
}
