package com.example.quizapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.Layout
import com.example.quizapp.InsightsPrint.AMBER
import com.example.quizapp.InsightsPrint.AMBER_L
import com.example.quizapp.InsightsPrint.BLUE
import com.example.quizapp.InsightsPrint.BLUE_L
import com.example.quizapp.InsightsPrint.CONTENT_W
import com.example.quizapp.InsightsPrint.GRAY_L
import com.example.quizapp.InsightsPrint.GREEN
import com.example.quizapp.InsightsPrint.GREEN_L
import com.example.quizapp.InsightsPrint.H
import com.example.quizapp.InsightsPrint.HEAD
import com.example.quizapp.InsightsPrint.LINE
import com.example.quizapp.InsightsPrint.M
import com.example.quizapp.InsightsPrint.RED
import com.example.quizapp.InsightsPrint.RED_L
import com.example.quizapp.InsightsPrint.TRACK
import com.example.quizapp.InsightsPrint.W
import com.example.quizapp.InsightsPrint.cell
import com.example.quizapp.InsightsPrint.fill
import com.example.quizapp.InsightsPrint.layout
import com.example.quizapp.InsightsPrint.paint
import java.io.File

/**
 * کارنامهٔ پیشرفت تحصیلی به‌صورت PDF (A4 عمودی، راست‌به‌چپ)، یک صفحه برای هر دانش‌آموز:
 * سربرگ، میانگین و وضعیت، جدول درس‌ها با مقایسه با کلاس، نمودار پیشرفت ترم، نقاط قوت و ضعف،
 * پیام برای والدین و جای امضا. برای نمایش به والدین و مدیر طراحی شده است.
 */
object ReportCardPrint {
    private fun fa(s: String) = GradeFmt.fa(s)
    private fun sc(v: Double) = fa(ResultLogic.scoreText(v))

    private fun colorOf(v: Double): Int = when {
        v >= 14.0 -> GREEN
        v >= 12.0 -> BLUE
        v >= Insights.PASS -> AMBER
        else -> RED
    }

    private fun header(w: InsightsPrint.Pg, c: ReportCards.Card, today: String) {
        w.newPage()
        val cv = w.canvas!!
        cv.drawRect(0f, 0f, W.toFloat(), 98f, fill(HEAD))
        val inner = W - 2 * M
        cell(cv, "کارنامهٔ پیشرفت تحصیلی", M, 8f, inner, 18f, paint(11f, false, Color.rgb(207, 232, 220)), Layout.Alignment.ALIGN_NORMAL)
        cell(cv, c.studentName, M, 24f, inner, 32f, paint(23f, true, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        cell(cv, c.classLabel, M, 58f, inner, 20f, paint(12.5f, true, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        val meta = listOfNotNull(
            c.year.takeIf { it.isNotBlank() }?.let { "سال تحصیلی ${fa(it)}" },
            "تاریخ: ${fa(today)}"
        ).joinToString(" · ")
        cell(cv, meta, M, 78f, inner, 16f, paint(9.5f, false, Color.rgb(207, 232, 220)), Layout.Alignment.ALIGN_NORMAL)
        w.y = 98f + 12f
    }

    private fun tiles(w: InsightsPrint.Pg, c: ReportCards.Card) {
        val items = ArrayList<Triple<String, String, Int>>()
        items.add(Triple(sc(c.overall), "میانگین کل از ۲۰", colorOf(c.overall)))
        items.add(Triple(c.level.let { ReportCards.levelWord(c.overall) }, "وضعیت", colorOf(c.overall)))
        c.classOverall?.let { items.add(Triple(sc(it), "میانگین کلاس", HEAD)) }
        if (c.trend != ReportCards.TrendKind.UNKNOWN) {
            items.add(
                Triple(
                    (when (c.trend) { ReportCards.TrendKind.UP -> "▲ "; ReportCards.TrendKind.DOWN -> "▼ "; else -> "▬ " }) + c.trend.text,
                    "روند اخیر",
                    when (c.trend) { ReportCards.TrendKind.UP -> GREEN; ReportCards.TrendKind.DOWN -> RED; else -> BLUE }
                )
            )
        }
        c.rank?.let { items.add(Triple("${fa(it.toString())} از ${fa(c.classSize.toString())}", "رتبه در کلاس", HEAD)) }
        if (c.pos + c.neg > 0) items.add(Triple("${fa(c.pos.toString())} / ${fa(c.neg.toString())}", "مثبت / منفی", if (c.neg > c.pos) AMBER else GREEN))
        val n = items.size
        val gap = 8f
        val tw = (CONTENT_W - (n - 1) * gap) / n
        val th = 46f
        w.ensure(th + 10f)
        val cv = w.canvas!!
        items.forEachIndexed { i, (value, label, col) ->
            val r = W - M - i * (tw + gap)
            val l = r - tw
            cv.drawRoundRect(RectF(l, w.y, r, w.y + th), 8f, 8f, fill(GRAY_L))
            cv.drawRect(l + 8f, w.y, r - 8f, w.y + 3f, fill(col))
            cell(cv, value, l, w.y + 5f, tw, 24f, paint(if (value.length > 9) 11f else 15f, true, col), Layout.Alignment.ALIGN_CENTER)
            cell(cv, label, l, w.y + 28f, tw, 15f, paint(9.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
        }
        w.y += th + 10f
    }

    private fun title(w: InsightsPrint.Pg, text: String) {
        w.ensure(34f)
        val cv = w.canvas!!
        val ly = layout(text, paint(12.5f, true, HEAD), CONTENT_W, Layout.Alignment.ALIGN_NORMAL)
        cv.save(); cv.translate(M, w.y); ly.draw(cv); cv.restore()
        w.y += ly.height + 2f
        cv.drawRect(M, w.y, W - M, w.y + 1.2f, fill(HEAD))
        w.y += 7f
    }

    private fun subjectTable(w: InsightsPrint.Pg, c: ReportCards.Card) {
        title(w, "نمرهٔ درس‌ها")
        val lines = c.lines.take(12)
        val rowH = (170f / lines.size.coerceAtLeast(1)).coerceIn(15f, 20f)
        val nameW = 120f
        val avgW = 48f
        val clsW = 58f
        val trendW = 46f
        w.ensure(rowH * (lines.size + 1))
        var cv = w.canvas!!
        val right = W - M
        val hp = paint(9f, true, Color.WHITE)
        cv.drawRect(M, w.y, right, w.y + 18f, fill(HEAD))
        cell(cv, "درس", right - nameW, w.y, nameW, 18f, hp, Layout.Alignment.ALIGN_NORMAL)
        cell(cv, "نمره", right - nameW - avgW, w.y, avgW, 18f, hp, Layout.Alignment.ALIGN_CENTER)
        cell(cv, "میانگین کلاس", right - nameW - avgW - clsW, w.y, clsW, 18f, hp, Layout.Alignment.ALIGN_CENTER)
        cell(cv, "تغییر", M, w.y, trendW, 18f, hp, Layout.Alignment.ALIGN_CENTER)
        w.y += 18f
        val ln = Paint().apply { style = Paint.Style.STROKE; color = LINE; strokeWidth = 0.6f }
        lines.forEachIndexed { i, s ->
            w.ensure(rowH)
            cv = w.canvas!!
            if (i % 2 == 0) cv.drawRect(M, w.y, right, w.y + rowH, fill(Color.rgb(250, 251, 252)))
            cv.drawRect(M, w.y, right, w.y + rowH, ln)
            val col = colorOf(s.avg)
            cell(cv, s.name, right - nameW, w.y, nameW, rowH, paint(10.5f), Layout.Alignment.ALIGN_NORMAL)
            cell(cv, sc(s.avg), right - nameW - avgW, w.y, avgW, rowH, paint(11f, true, col), Layout.Alignment.ALIGN_CENTER)
            cell(cv, s.classAvg?.let { sc(it) } ?: "—", right - nameW - avgW - clsW, w.y, clsW, rowH, paint(10f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
            // میلهٔ نمره (از راست) و خط نشانگر میانگین کلاس
            val barR = right - nameW - avgW - clsW - 6f
            val barL = M + trendW + 6f
            val bh = 8f
            val top = w.y + (rowH - bh) / 2f
            cv.drawRoundRect(RectF(barL, top, barR, top + bh), 4f, 4f, fill(TRACK))
            val len = ((barR - barL) * (s.avg / 20.0).coerceIn(0.0, 1.0)).toFloat()
            if (len > 0f) cv.drawRoundRect(RectF(barR - maxOf(len, 5f), top, barR, top + bh), 4f, 4f, fill(col))
            s.classAvg?.let {
                val x = barR - ((barR - barL) * (it / 20.0).coerceIn(0.0, 1.0)).toFloat()
                cv.drawRect(x - 0.8f, top - 2f, x + 0.8f, top + bh + 2f, fill(Color.DKGRAY))
            }
            val t = s.trend
            val tt = when {
                t == null -> ""
                t >= 0.5 -> "▲ " + sc(t)
                t <= -0.5 -> "▼ " + sc(-t)
                else -> "▬"
            }
            val tc = when { t == null -> Color.GRAY; t >= 0.5 -> GREEN; t <= -0.5 -> RED; else -> Color.GRAY }
            cell(cv, tt, M, w.y, trendW, rowH, paint(9.5f, true, tc), Layout.Alignment.ALIGN_CENTER)
            w.y += rowH
        }
        if (c.lines.size > lines.size) {
            InsightsPrint.para(w, "و ${fa((c.lines.size - lines.size).toString())} درس دیگر.", paint(9f, false, Color.GRAY), 2f)
        }
        InsightsPrint.para(w, "خط تیره روی هر میله = میانگین کلاس · ▲▼ = تغییر نسبت به آزمون قبل", paint(8.5f, false, Color.GRAY), 4f)
    }

    private fun dashed(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; this.color = color; strokeWidth = width
        pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
    }

    private fun solid(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; this.color = color; strokeWidth = width; strokeJoin = Paint.Join.ROUND
    }

    /** نمودار خطی پیشرفت: نمرهٔ دانش‌آموز (سبز) در برابر میانگین کلاس (خاکستری)؛ زمان از راست به چپ می‌رود */
    private fun chart(w: InsightsPrint.Pg, c: ReportCards.Card) {
        title(w, "نمودار پیشرفت ترم")
        val pts = c.points
        if (pts.size < 2) {
            InsightsPrint.para(w, "برای رسم نمودار حداقل دو آزمون لازم است.", paint(10f, false, Color.GRAY), 8f)
            return
        }
        val h = 125f
        w.ensure(h + 22f)
        val cv: Canvas = w.canvas!!
        val l = M + 22f
        val r = W - M - 6f
        val top = w.y + 8f
        val bottom = w.y + h - 20f
        fun yOf(v: Double): Float = bottom - (bottom - top) * (v / 20.0).coerceIn(0.0, 1.0).toFloat()
        val grid = Paint().apply { style = Paint.Style.STROKE; color = LINE; strokeWidth = 0.6f }
        for (v in listOf(0, 5, 10, 15, 20)) {
            val y = yOf(v.toDouble())
            if (v != 10) cv.drawLine(l, y, r, y, grid)
            cell(cv, fa(v.toString()), M - 2f, y - 7f, 22f, 14f, paint(8f, false, Color.GRAY), Layout.Alignment.ALIGN_CENTER)
        }
        // خط قبولی (۱۰)
        cv.drawLine(l, yOf(10.0), r, yOf(10.0), dashed(RED, 0.9f))
        val n = pts.size
        fun xOf(i: Int): Float = if (n == 1) (l + r) / 2f else r - (r - l) * i / (n - 1).toFloat()

        // میانگین کلاس
        val cp = Path()
        var started = false
        pts.forEachIndexed { i, p ->
            val v = p.classAvg ?: return@forEachIndexed
            if (!started) { cp.moveTo(xOf(i), yOf(v)); started = true } else cp.lineTo(xOf(i), yOf(v))
        }
        if (started) cv.drawPath(cp, dashed(Color.GRAY, 1.6f))

        // نمرهٔ دانش‌آموز
        val sp = Path()
        pts.forEachIndexed { i, p -> if (i == 0) sp.moveTo(xOf(i), yOf(p.score)) else sp.lineTo(xOf(i), yOf(p.score)) }
        cv.drawPath(sp, solid(GREEN, 2.4f))
        val dot = fill(GREEN)
        val dotIn = fill(Color.WHITE)
        pts.forEachIndexed { i, p ->
            cv.drawCircle(xOf(i), yOf(p.score), 3.6f, dot)
            cv.drawCircle(xOf(i), yOf(p.score), 1.7f, dotIn)
            if (n <= 10) cell(cv, sc(p.score), xOf(i) - 16f, yOf(p.score) - 17f, 32f, 12f, paint(8.5f, true, GREEN), Layout.Alignment.ALIGN_CENTER)
        }
        // تاریخ‌ها
        val step = if (n <= 8) 1 else 2
        pts.forEachIndexed { i, p ->
            if (i % step == 0) cell(cv, p.label, xOf(i) - 20f, bottom + 3f, 40f, 12f, paint(7.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
        }
        w.y += h + 2f
        // راهنما
        val lp = paint(9f, false, Color.DKGRAY)
        cv.drawLine(W - M - 70f, w.y + 6f, W - M - 50f, w.y + 6f, solid(GREEN, 2.4f))
        cell(cv, "نمرهٔ دانش‌آموز", W - M - 160f, w.y, 86f, 12f, lp, Layout.Alignment.ALIGN_NORMAL)
        cv.drawLine(W - M - 250f, w.y + 6f, W - M - 230f, w.y + 6f, dashed(Color.GRAY, 1.6f))
        cell(cv, "میانگین کلاس", W - M - 330f, w.y, 86f, 12f, lp, Layout.Alignment.ALIGN_NORMAL)
        cv.drawLine(W - M - 410f, w.y + 6f, W - M - 390f, w.y + 6f, dashed(RED, 0.9f))
        cell(cv, "حد قبولی (۱۰)", W - M - 490f, w.y, 86f, 12f, lp, Layout.Alignment.ALIGN_NORMAL)
        w.y += 22f
    }

    private fun bulletBox(cv: Canvas, left: Float, top: Float, width: Float, height: Float, strong: Int, light: Int, head: String, items: List<String>, emptyText: String) {
        cv.drawRoundRect(RectF(left, top, left + width, top + height), 8f, 8f, fill(light))
        cv.drawRect(left + width - 4f, top + 8f, left + width, top + height - 8f, fill(strong))
        cell(cv, head, left + 6f, top + 4f, width - 18f, 18f, paint(11f, true, strong), Layout.Alignment.ALIGN_NORMAL)
        val text = if (items.isEmpty()) emptyText else items.joinToString("\n") { "• $it" }
        val ly = layout(text, paint(10f, false, Color.BLACK), width - 22f, Layout.Alignment.ALIGN_NORMAL)
        cv.save(); cv.translate(left + 8f, top + 24f); ly.draw(cv); cv.restore()
    }

    private fun strengthsAndWeaknesses(w: InsightsPrint.Pg, c: ReportCards.Card) {
        val half = (CONTENT_W - 10f) / 2f
        val sTxt = if (c.strengths.isEmpty()) "هنوز نقطهٔ قوت برجسته‌ای ثبت نشده" else c.strengths.joinToString("\n") { "• $it" }
        val wTxt = if (c.weaknesses.isEmpty()) "مورد نگران‌کننده‌ای دیده نمی‌شود" else c.weaknesses.joinToString("\n") { "• $it" }
        val hs = layout(sTxt, paint(10f), half - 22f, Layout.Alignment.ALIGN_NORMAL).height
        val hw = layout(wTxt, paint(10f), half - 22f, Layout.Alignment.ALIGN_NORMAL).height
        val h = maxOf(hs, hw) + 34f
        w.ensure(h + 10f)
        val cv = w.canvas!!
        val right = W - M
        bulletBox(cv, right - half, w.y, half, h, GREEN, GREEN_L, "نقاط قوت", c.strengths, "هنوز نقطهٔ قوت برجسته‌ای ثبت نشده")
        bulletBox(cv, M, w.y, half, h, RED, RED_L, "نیازمند تمرین بیشتر", c.weaknesses, "مورد نگران‌کننده‌ای دیده نمی‌شود")
        w.y += h + 8f
    }

    private fun parentBox(w: InsightsPrint.Pg, c: ReportCards.Card) {
        val ly = layout(c.message, paint(10.5f, false, Color.BLACK), CONTENT_W - 24f, Layout.Alignment.ALIGN_NORMAL)
        val h = ly.height + 36f
        w.ensure(h + 10f)
        val cv = w.canvas!!
        cv.drawRoundRect(RectF(M, w.y, W - M, w.y + h), 8f, 8f, fill(BLUE_L))
        cv.drawRect(W - M - 4f, w.y + 8f, W - M, w.y + h - 8f, fill(BLUE))
        cell(cv, "پیام معلم برای والدین", M + 8f, w.y + 4f, CONTENT_W - 24f, 20f, paint(11f, true, BLUE), Layout.Alignment.ALIGN_NORMAL)
        cv.save(); cv.translate(M + 10f, w.y + 27f); ly.draw(cv); cv.restore()
        w.y += h + 10f
    }

    private fun signatures(w: InsightsPrint.Pg) {
        w.ensure(48f)
        val cv = w.canvas!!
        val labels = listOf("امضای معلم", "امضای مدیر", "امضای ولی")
        val gap = 16f
        val sw = (CONTENT_W - 2 * gap) / 3f
        val lp = Paint().apply { style = Paint.Style.STROKE; color = Color.GRAY; strokeWidth = 0.8f }
        labels.forEachIndexed { i, t ->
            val r = W - M - i * (sw + gap)
            val l = r - sw
            val y = w.y + 26f
            cv.drawLine(l, y, r, y, lp)
            cell(cv, t, l, y + 2f, sw, 16f, paint(9.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
        }
        w.y += 46f
    }

    /**
     * کارنامهٔ دانش‌آموزان را در یک PDF می‌سازد (روی نخ پس‌زمینه صدا زده شود).
     * studentIds: یک نفر یا همهٔ کلاس. null برمی‌گردد اگر هیچ‌کدام نمره نداشت.
     */
    fun render(
        context: Context, cls: GClass, studentIds: List<String>, results: List<StoredResult>,
        showRank: Boolean, teacherNote: String
    ): File? {
        val cards = studentIds.mapNotNull { ReportCards.card(cls, it, results, showRank, teacherNote) }
        if (cards.isEmpty()) return null
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val today = GradeFmt.today().ifBlank { PersianDate.format(System.currentTimeMillis()) }
        val base = if (cards.size == 1) "کارنامه - " + cards[0].studentName else "کارنامه - " + Insights.classLabel(cls)
        val safe = base.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim()
        val file = File(dir, "$safe.pdf")
        val doc = PdfDocument()
        val w = InsightsPrint.Pg(doc, "کارنامهٔ پیشرفت تحصیلی — آزمون‌یار")
        try {
            cards.forEach { c ->
                header(w, c, today)
                tiles(w, c)
                subjectTable(w, c)
                chart(w, c)
                strengthsAndWeaknesses(w, c)
                parentBox(w, c)
                signatures(w)
            }
            w.finish()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }
}
