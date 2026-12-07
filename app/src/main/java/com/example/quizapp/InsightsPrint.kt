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
import android.text.TextUtils
import java.io.File

/**
 * «گزارش تفکیکی کلاس» به‌صورت PDF (A4 عمودی، راست‌به‌چپ): برای کسی که کلاس را نمی‌شناسد هم قابل‌فهم است.
 * سربرگ، جمع‌بندی، عددهای اصلی، توزیع نمره، روند، ۳ نفر برتر (سبز)، میانی‌ها (آبی)، ۳ نفر آخر (قرمز)،
 * دانش‌آموزان در خطر و فصل‌های ضعیف. هر بخش به ترتیب و بدون بریدن وسط یک ردیف می‌آید.
 */
object InsightsPrint {
    internal const val W = 595
    internal const val H = 842
    internal const val M = 32f
    private const val BOTTOM = H - 44f
    internal const val CONTENT_W = W - 2 * M

    internal val HEAD = Color.rgb(10, 77, 56)
    internal val GREEN = Color.rgb(46, 125, 50)
    internal val GREEN_L = Color.rgb(232, 245, 233)
    internal val BLUE = Color.rgb(21, 101, 192)
    internal val BLUE_L = Color.rgb(227, 242, 253)
    internal val RED = Color.rgb(198, 40, 40)
    internal val RED_L = Color.rgb(253, 236, 234)
    internal val AMBER = Color.rgb(230, 126, 0)
    internal val AMBER_L = Color.rgb(255, 243, 224)
    internal val GRAY_L = Color.rgb(241, 244, 246)
    internal val TRACK = Color.rgb(224, 228, 231)
    internal val LINE = Color.rgb(207, 216, 220)

    private fun fa(s: String) = GradeFmt.fa(s)
    private fun sc(v: Double) = GradeFmt.fa(ResultLogic.scoreText(v))

    internal fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    internal fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; this.color = color }

    internal class Pg(val doc: PdfDocument, val footer: String) {
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = M

        fun newPage() {
            finish()
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)
            y = M
        }

        /** اگر h در همین صفحه جا نمی‌شود صفحهٔ تازه باز می‌شود */
        fun ensure(h: Float) {
            if (canvas == null || y + h > BOTTOM) newPage()
        }

        fun finish() {
            val c = canvas ?: return
            val p = paint(9f, color = Color.GRAY)
            val t = footer + " — صفحهٔ " + GradeFmt.fa(pageNo.toString())
            c.drawText(t, (W - p.measureText(t)) / 2f, (H - 20).toFloat(), p)
            doc.finishPage(page)
            page = null
            canvas = null
        }
    }

    internal fun layout(text: String, p: TextPaint, width: Float, align: Layout.Alignment, maxLines: Int = Int.MAX_VALUE): StaticLayout {
        val w = width.toInt().coerceAtLeast(4)
        val b = StaticLayout.Builder.obtain(text, 0, text.length, p, w)
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
        if (maxLines != Int.MAX_VALUE) b.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).setEllipsizedWidth(w)
        return b.build()
    }

    /** متن داخل یک مستطیل، وسط‌چین عمودی. align: NORMAL = چسبیده به راست (فارسی)، CENTER، OPPOSITE = چپ */
    internal fun cell(c: Canvas, text: String, l: Float, t: Float, w: Float, h: Float, p: TextPaint, align: Layout.Alignment) {
        if (text.isEmpty()) return
        val pad = 3f
        val ly = layout(text, p, w - 2 * pad, align, maxLines = 1)
        c.save()
        c.translate(l + pad, t + (h - ly.height) / 2f)
        ly.draw(c)
        c.restore()
    }

    /** پاراگراف تمام‌عرض در موقعیت فعلی؛ y را پایین می‌برد */
    internal fun para(w: Pg, text: String, p: TextPaint, gapAfter: Float = 4f, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) {
        if (text.isEmpty()) return
        val ly = layout(text, p, CONTENT_W, align)
        w.ensure(ly.height.toFloat())
        val c = w.canvas!!
        c.save(); c.translate(M, w.y); ly.draw(c); c.restore()
        w.y += ly.height + gapAfter
    }

    private fun sectionTitle(w: Pg, title: String) {
        w.ensure(40f)
        w.y += 8f
        val c = w.canvas!!
        val p = paint(13f, true, HEAD)
        val ly = layout(title, p, CONTENT_W, Layout.Alignment.ALIGN_NORMAL)
        c.save(); c.translate(M, w.y); ly.draw(c); c.restore()
        w.y += ly.height + 3f
        c.drawRect(M, w.y, W - M, w.y + 1.2f, fill(HEAD))
        w.y += 8f
    }

    // ---------- بخش‌ها ----------

    private fun header(w: Pg, rep: Insights.Report, today: String) {
        w.newPage()
        val c = w.canvas!!
        c.drawRect(0f, 0f, W.toFloat(), 108f, fill(HEAD))
        val inner = W - 2 * M
        cell(c, "گزارش وضعیت کلاس", M, 14f, inner, 28f, paint(20f, true, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        cell(c, rep.classLabel, M, 46f, inner, 22f, paint(14f, true, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        cell(c, rep.scopeText, M, 68f, inner, 18f, paint(11f, false, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        val meta = listOfNotNull(
            rep.year.takeIf { it.isNotBlank() }?.let { "سال تحصیلی ${fa(it)}" },
            "تاریخ گزارش: ${fa(today)}"
        ).joinToString(" · ")
        cell(c, meta, M, 86f, inner, 16f, paint(9.5f, false, Color.rgb(207, 232, 220)), Layout.Alignment.ALIGN_NORMAL)
        w.y = 108f + 14f
    }

    private fun levelColors(l: Insights.Level): Pair<Int, Int> = when (l) {
        Insights.Level.EXCELLENT, Insights.Level.GOOD -> GREEN to GREEN_L
        Insights.Level.FAIR -> BLUE to BLUE_L
        Insights.Level.WEAK -> AMBER to AMBER_L
        Insights.Level.CRITICAL -> RED to RED_L
    }

    private fun verdictBox(w: Pg, rep: Insights.Report) {
        val (fg, bg) = levelColors(rep.level)
        val p = paint(11.5f, true, fg)
        val ly = layout(rep.verdict, p, CONTENT_W - 20f, Layout.Alignment.ALIGN_NORMAL)
        val h = ly.height + 18f
        w.ensure(h + 8f)
        val c = w.canvas!!
        c.drawRoundRect(RectF(M, w.y, W - M, w.y + h), 8f, 8f, fill(bg))
        c.drawRect(W - M - 4f, w.y + 6f, W - M, w.y + h - 6f, fill(fg))
        c.save(); c.translate(M + 10f, w.y + 9f); ly.draw(c); c.restore()
        w.y += h + 10f
    }

    private fun tiles(w: Pg, items: List<Pair<String, String>>) {
        val gap = 8f
        val tw = (CONTENT_W - 2 * gap) / 3f
        val th = 46f
        items.chunked(3).forEach { row ->
            w.ensure(th + gap)
            val c = w.canvas!!
            row.forEachIndexed { i, (value, label) ->
                val r = W - M - i * (tw + gap)
                val l = r - tw
                c.drawRoundRect(RectF(l, w.y, r, w.y + th), 8f, 8f, fill(GRAY_L))
                cell(c, value, l, w.y + 4f, tw, 24f, paint(16f, true, HEAD), Layout.Alignment.ALIGN_CENTER)
                cell(c, label, l, w.y + 27f, tw, 16f, paint(9.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
            }
            w.y += th + gap
        }
    }

    /** ردیف میله‌ای: برچسب سمت راست، میله (از راست پر می‌شود) و مقدار سمت چپ */
    private fun barRows(w: Pg, rows: List<Triple<String, Double, Pair<Int, String>>>, labelW: Float) {
        val rowH = 19f
        val valueW = 52f
        rows.forEach { (label, fraction, cv) ->
            w.ensure(rowH)
            val c = w.canvas!!
            val right = W - M
            cell(c, label, right - labelW, w.y, labelW, rowH, paint(9.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_NORMAL)
            val trackR = right - labelW - 4f
            val trackL = M + valueW
            val th = 10f
            val top = w.y + (rowH - th) / 2f
            c.drawRoundRect(RectF(trackL, top, trackR, top + th), 5f, 5f, fill(TRACK))
            val len = ((trackR - trackL) * fraction.coerceIn(0.0, 1.0)).toFloat()
            if (len > 0f) c.drawRoundRect(RectF(trackR - maxOf(len, 6f), top, trackR, top + th), 5f, 5f, fill(cv.first))
            cell(c, cv.second, M, w.y, valueW, rowH, paint(10f, true, Color.BLACK), Layout.Alignment.ALIGN_CENTER)
            w.y += rowH
        }
        w.y += 4f
    }

    private fun trendText(t: Double?): String = when {
        t == null -> ""
        t >= 0.5 -> "▲ " + sc(t)
        t <= -0.5 -> "▼ " + sc(-t)
        else -> "▬"
    }

    private fun rankTable(w: Pg, title: String, strong: Int, light: Int, rows: List<Insights.Ranked>, showTrend: Boolean) {
        if (rows.isEmpty()) return
        val headH = 22f
        val rowH = 20f
        w.ensure(headH + rowH)
        var c = w.canvas!!
        c.drawRoundRect(RectF(M, w.y, W - M, w.y + headH), 6f, 6f, fill(strong))
        cell(c, "$title (${fa(rows.size.toString())})", M + 4f, w.y, CONTENT_W - 8f, headH, paint(11f, true, Color.WHITE), Layout.Alignment.ALIGN_NORMAL)
        w.y += headH
        val ln = Paint().apply { style = Paint.Style.STROKE; color = LINE; strokeWidth = 0.6f }
        val rankW = 34f
        val trendW = if (showTrend) 54f else 0f
        val scoreW = 54f
        rows.forEach { r ->
            w.ensure(rowH)
            c = w.canvas!!
            c.drawRect(M, w.y, W - M, w.y + rowH, fill(light))
            c.drawRect(M, w.y, W - M, w.y + rowH, ln)
            val right = W - M
            cell(c, fa(r.rank.toString()), right - rankW, w.y, rankW, rowH, paint(10.5f, true, strong), Layout.Alignment.ALIGN_CENTER)
            val nameW = CONTENT_W - rankW - trendW - scoreW
            cell(c, r.name, right - rankW - nameW, w.y, nameW, rowH, paint(10.5f), Layout.Alignment.ALIGN_NORMAL)
            if (showTrend) cell(c, trendText(r.trend), M + scoreW, w.y, trendW, rowH, paint(9.5f, false, Color.DKGRAY), Layout.Alignment.ALIGN_CENTER)
            cell(c, sc(r.score), M, w.y, scoreW, rowH, paint(11f, true, strong), Layout.Alignment.ALIGN_CENTER)
            w.y += rowH
        }
        w.y += 10f
    }

    private fun riskRows(w: Pg, risks: List<Insights.Risk>) {
        if (risks.isEmpty()) {
            para(w, "دانش‌آموزی با افتِ پیاپی یا نمرهٔ رو به کاهشِ زیر ۱۰ پیدا نشد.", paint(10.5f, false, GREEN), 6f)
            return
        }
        val shown = risks.take(15)
        shown.forEach { r ->
            val strong = if (r.severe) RED else AMBER
            val light = if (r.severe) RED_L else AMBER_L
            val l1 = layout("${r.name} — ${r.subjectName}: ${r.chain}", paint(10.5f, true, strong), CONTENT_W - 18f, Layout.Alignment.ALIGN_NORMAL)
            val l2 = layout(r.headline, paint(9.5f, false, Color.DKGRAY), CONTENT_W - 18f, Layout.Alignment.ALIGN_NORMAL)
            val h = l1.height + l2.height + 10f
            w.ensure(h + 5f)
            val c = w.canvas!!
            c.drawRoundRect(RectF(M, w.y, W - M, w.y + h), 6f, 6f, fill(light))
            c.save(); c.translate(M + 9f, w.y + 4f); l1.draw(c); c.restore()
            c.save(); c.translate(M + 9f, w.y + 4f + l1.height); l2.draw(c); c.restore()
            w.y += h + 5f
        }
        if (risks.size > shown.size) {
            para(w, "و ${fa((risks.size - shown.size).toString())} مورد دیگر.", paint(9.5f, false, Color.GRAY), 6f)
        }
    }

    /** PDF را در پوشهٔ اشتراک‌گذاری برنامه می‌سازد (روی نخ پس‌زمینه صدا زده شود) */
    fun render(
        context: Context, rep: Insights.Report, risks: List<Insights.Risk>, chapters: List<Insights.ChapterStat>
    ): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val today = GradeFmt.today().ifBlank { PersianDate.format(System.currentTimeMillis()) }
        val safe = ("گزارش کلاس - " + rep.classLabel).replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim()
        val file = File(dir, "$safe.pdf")
        val doc = PdfDocument()
        val w = Pg(doc, "گزارش وضعیت کلاس — آزمون‌یار")
        try {
            header(w, rep, today)
            verdictBox(w, rep)

            tiles(
                w, listOf(
                    sc(rep.average) to "میانگین از ۲۰",
                    sc(rep.median) to "میانه",
                    fa(rep.passPercent.toString()) + "٪" to "درصد قبولی",
                    sc(rep.max) to "بالاترین نمره",
                    sc(rep.min) to "پایین‌ترین نمره",
                    (fa(rep.scored.toString()) + if (rep.scored != rep.enrolled) " از " + fa(rep.enrolled.toString()) else "") to "دانش‌آموز"
                )
            )

            sectionTitle(w, "توزیع نمره‌ها")
            val labels = listOf("۰ تا ۴", "۴ تا ۸", "۸ تا ۱۲", "۱۲ تا ۱۶", "۱۶ تا ۲۰")
            val colors = listOf(RED, RED, AMBER, BLUE, GREEN)
            val maxBin = (rep.histogram.maxOrNull() ?: 1).coerceAtLeast(1)
            barRows(w, rep.histogram.mapIndexed { i, n -> Triple(labels[i], n.toDouble() / maxBin, colors[i] to (fa(n.toString()) + " نفر")) }, 56f)

            if (rep.bars.size >= 2) {
                sectionTitle(w, rep.barsTitle)
                barRows(w, rep.bars.takeLast(12).map { b ->
                    val col = when {
                        b.value >= 14.0 -> GREEN
                        b.value >= 12.0 -> BLUE
                        b.value >= Insights.PASS -> AMBER
                        else -> RED
                    }
                    Triple(b.label.replace("\n", " · "), b.value / 20.0, col to sc(b.value))
                }, 130f)
            }

            sectionTitle(w, "رتبه‌بندی دانش‌آموزان")
            val showTrend = rep.subjectName != null
            rankTable(w, "برترین‌ها", GREEN, GREEN_L, rep.top, showTrend)
            rankTable(w, "دانش‌آموزان میانی", BLUE, BLUE_L, rep.mid, showTrend)
            rankTable(w, "نیازمند توجه", RED, RED_L, rep.bottom, showTrend)
            para(w, "رتبه بر اساس نمرهٔ همین محدودهٔ گزارش است (همهٔ نمره‌ها روی مبنای ۲۰)." + if (showTrend) " ▲▼ تغییر نسبت به آزمون قبلی است." else "", paint(9f, false, Color.GRAY), 6f)

            sectionTitle(w, "دانش‌آموزان در خطر")
            riskRows(w, risks)

            if (chapters.isNotEmpty()) {
                sectionTitle(w, "وضعیت فصل‌ها")
                barRows(w, chapters.take(12).map { c ->
                    val col = when {
                        c.average >= 14.0 -> GREEN
                        c.average >= Insights.WEAK_CHAPTER_AVG -> BLUE
                        else -> RED
                    }
                    Triple(c.label.ifBlank { "—" } + " (${fa(c.count.toString())})", c.average / 20.0, col to sc(c.average))
                }, 150f)
                para(w, "میانگین نمرهٔ نتیجه‌های ثبت‌شده در دفتر؛ عدد داخل پرانتز تعداد نتیجه است.", paint(9f, false, Color.GRAY), 4f)
            }
            if (w.canvas == null) w.newPage()
            w.finish()
            file.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }
}
