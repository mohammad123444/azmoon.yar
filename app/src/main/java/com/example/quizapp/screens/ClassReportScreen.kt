package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamStore
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.InboxLogic
import com.example.quizapp.Insights
import com.example.quizapp.InsightsPrint
import com.example.quizapp.ResultLogic
import com.example.quizapp.ResultStore
import com.example.quizapp.SentStore
import com.example.quizapp.ui.theme.Tone
import com.example.quizapp.ui.theme.Tones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun fa(n: Int) = GradeFmt.fa(n.toString())
private fun sc(v: Double) = GradeFmt.fa(ResultLogic.scoreText(v))

@Composable
private fun levelTone(l: Insights.Level): Tone = when (l) {
    Insights.Level.EXCELLENT, Insights.Level.GOOD -> Tones.success()
    Insights.Level.FAIR -> Tones.info()
    Insights.Level.WEAK -> Tones.warn()
    Insights.Level.CRITICAL -> Tones.error()
}

private val BarShape = androidx.compose.foundation.shape.RoundedCornerShape(50)

// ======================================================================================
// گزارش تفکیکی کلاس
// ======================================================================================

/**
 * «گزارش تفکیکی»: معلم کلاس، درس و آزمون را انتخاب می‌کند و یک گزارش یک‌صفحه‌ایِ قابل‌فهم برای هر کسی می‌گیرد:
 * وضعیت کلاس، توزیع نمره، ۳ نفر برتر (سبز)، میانی‌ها (آبی)، ۳ نفر آخر (قرمز)، دانش‌آموزان در خطر و فصل‌های ضعیف.
 * همین گزارش به‌صورت PDF هم اشتراک‌گذاشته می‌شود.
 */
@Composable
fun ClassReportScreen(
    books: List<Book>,
    presetClassId: String,
    onBooksChange: (List<Book>) -> Unit,
    /** کارنامهٔ دانش‌آموزانِ همین کلاس (شناسهٔ کلاسِ انتخاب‌شده) */
    onOpenReportCards: (classId: String) -> Unit = {},
    /** نمره‌های ریزِ یک درس در دفتر نمرات (کلاس، درس) */
    onOpenGrades: (classId: String, subjectId: String) -> Unit = { _, _ -> },
    /** مرور نتیجهٔ ثبت‌شدهٔ یک دانش‌آموز (شناسهٔ نتیجه، کلاس) */
    onOpenResult: (resultId: String, classId: String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val classes = remember { GradeStore.classes(context) }
    val results = remember { ResultStore.loadAll(context) }

    var classId by rememberSaveable {
        mutableStateOf(
            presetClassId.takeIf { id -> classes.any { it.id == id } } ?: GradeStore.activeId(context)
        )
    }
    var subjectId by rememberSaveable { mutableStateOf("") }   // خالی = همهٔ درس‌ها
    var examId by rememberSaveable { mutableStateOf("") }      // خالی = همهٔ آزمون‌ها
    var busy by remember { mutableStateOf(false) }
    var pickerOpen by remember { mutableStateOf(false) }
    val messages = remember { mutableStateMapOf<String, String>() }

    val cls = classes.firstOrNull { it.id == classId } ?: classes.first()
    val subject = cls.data.subjects.firstOrNull { it.id == subjectId }
    val exam = subject?.exams?.firstOrNull { it.id == examId }

    val allExamPicks = remember(cls, subject?.id) {
        (if (subject != null) listOf(subject) else cls.data.subjects).flatMap { sub -> sub.exams.map { ExamPick(sub, it) } }
    }
    val report = remember(cls, subject?.id, exam?.id) { Insights.report(cls, subject?.id, exam?.id) }
    val risks = remember(cls, subject?.id) { Insights.atRisk(cls, subject?.id) }
    val chapters = remember(cls, subject?.id, exam?.id) {
        Insights.chapterStats(results, classes, cls.id, subject?.id, exam?.id)
    }
    val today = remember { GradeFmt.today() }
    // آخرین نتیجهٔ ثبت‌شده‌ٔ یک دانش‌آموز در همین کلاس (و در صورت داشتن درس، همان درس)
    fun latestResultId(studentId: String, subjectId: String?): String? =
        results.filter { st ->
            val g = st.reg
            g != null && g.studentId == studentId && g.classId == cls.id && (subjectId.isNullOrBlank() || g.subjectId == subjectId)
        }.maxByOrNull { it.receivedAt }?.result?.id

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(
            title = "گزارش تفکیکی", crumb = "معلم", onBack = onBack,
            action = {
                if (report != null) HeaderActionButton(if (busy) "صبر کنید..." else "📄 PDF") {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            try {
                                val f = withContext(Dispatchers.IO) { InsightsPrint.render(context, report, risks, chapters) }
                                shareFile(context, f, "application/pdf", "گزارش کلاس", "گزارش وضعیت کلاس — آزمون‌یار")
                            } catch (e: Exception) {
                                Toast.makeText(context, "ساخت PDF انجام نشد", Toast.LENGTH_SHORT).show()
                            }
                            busy = false
                        }
                    }
                }
            }
        )
        Spacer(Modifier.height(Ds.spaceMd))
        androidx.compose.material3.OutlinedButton(
            onClick = { onOpenReportCards(cls.id) },
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) { Text("🧾 کارنامهٔ دانش‌آموزان این کلاس") }
        Spacer(Modifier.height(Ds.spaceMd))

        // ---- انتخاب: کلاس، درس، آزمون ----
        if (classes.size > 1) {
            ClassPicker(classes = classes, selectedId = cls.id, onSelect = { id ->
                if (id != classId) { classId = id; subjectId = ""; examId = "" }
            })
        }
        if (cls.data.subjects.isNotEmpty()) {
            Spacer(Modifier.height(Ds.spaceSm))
            FilterRow("درس") {
                ChoicePill("همهٔ درس‌ها", subject == null) { subjectId = ""; examId = "" }
                cls.data.subjects.forEach { s ->
                    ChoicePill(s.name, s.id == subject?.id) { if (s.id != subjectId) { subjectId = s.id; examId = "" } }
                }
            }
        }
        if (allExamPicks.isNotEmpty()) {
            Spacer(Modifier.height(Ds.spaceSm))
            ExamPickerField(
                label = if (subject != null) "آزمون ${subject.name}" else "آزمون (از همهٔ درس‌ها)",
                value = if (exam != null) {
                    GradeFmt.showDate(exam.date) + (if (exam.title.isNotBlank()) " · " + exam.title else "")
                } else "همهٔ آزمون‌ها — برای پیدا کردن یک آزمون بزنید (${fa(allExamPicks.size)} آزمون)",
                onClick = { pickerOpen = true },
                onClear = if (exam != null) ({ examId = "" }) else null
            )
            val latest = allExamPicks.maxWithOrNull(compareBy<ExamPick>({ it.exam.date }, { it.exam.id }))
            if (latest != null && latest.exam.id != exam?.id) {
                Spacer(Modifier.height(Ds.spaceSm))
                Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
                    ChoicePill("آخرین آزمون", false) { subjectId = latest.subject.id; examId = latest.exam.id }
                }
            }
        }
        Spacer(Modifier.height(Ds.spaceMd))

        if (report == null) {
            EmptyHint(
                "📈",
                if (cls.data.students.isEmpty()) "این کلاس هنوز دانش‌آموزی ندارد\nاز «دفتر نمرات» دانش‌آموزان و نمره‌ها را وارد کنید."
                else "برای این انتخاب نمره‌ای ثبت نشده است\nکلاس، درس یا آزمون دیگری را انتخاب کنید."
            )
            return@Column
        }

        // ---- سربرگ ----
        HeroCard {
            Text("گزارش وضعیت کلاس", fontSize = Ds.fsCaption, color = Color.White.copy(alpha = 0.85f))
            Text(report.classLabel, fontSize = Ds.fsXl, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(Ds.spaceXs))
            Text(report.scopeText, fontSize = Ds.fsBody, color = Color.White)
            Text(
                listOfNotNull(
                    report.year.takeIf { it.isNotBlank() }?.let { "سال تحصیلی ${GradeFmt.fa(it)}" },
                    "تاریخ گزارش: ${GradeFmt.fa(today)}"
                ).joinToString(" · "),
                fontSize = Ds.fsCaption, color = Color.White.copy(alpha = 0.85f)
            )
        }
        Spacer(Modifier.height(Ds.spaceMd))
        InfoBanner(levelTone(report.level), report.verdict)
        Spacer(Modifier.height(Ds.spaceMd))

        // ---- عدد‌های اصلی ----
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
            StatTile(sc(report.average), "میانگین از ۲۰", Modifier.weight(1f))
            StatTile(sc(report.median), "میانه", Modifier.weight(1f))
            StatTile(fa(report.passPercent) + "٪", "قبولی", Modifier.weight(1f))
        }
        Spacer(Modifier.height(Ds.spaceSm))
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
            StatTile(sc(report.max), "بالاترین", Modifier.weight(1f))
            StatTile(sc(report.min), "پایین‌ترین", Modifier.weight(1f))
            StatTile(fa(report.scored) + if (report.scored != report.enrolled) " از " + fa(report.enrolled) else "", "دانش‌آموز", Modifier.weight(1f))
        }

        // ---- توزیع نمره ----
        SectionLabel("وضعیت نمره‌ها")
        val labels = listOf("۰ تا ۴", "۴ تا ۸", "۸ تا ۱۲", "۱۲ تا ۱۶", "۱۶ تا ۲۰")
        val maxBin = (report.histogram.maxOrNull() ?: 1).coerceAtLeast(1)
        report.histogram.forEachIndexed { i, cnt ->
            val tone = when (i) { 0, 1 -> Tones.error(); 2 -> Tones.warn(); 3 -> Tones.info(); else -> Tones.success() }
            ReportBar(labels[i], cnt.toFloat() / maxBin, tone.content, fa(cnt) + " نفر")
        }

        // ---- روند ----
        if (report.bars.size >= 2) {
            SectionLabel(report.barsTitle)
            report.bars.forEach { b ->
                val tone = when {
                    b.value >= 14.0 -> Tones.success()
                    b.value >= 12.0 -> Tones.info()
                    b.value >= Insights.PASS -> Tones.warn()
                    else -> Tones.error()
                }
                ReportBar(b.label.replace("\n", " · "), (b.value / 20.0).toFloat().coerceIn(0f, 1f), tone.content, sc(b.value), labelWidth = 96)
            }
        }

        // ---- رتبه‌ها: تاشو؛ ۳ نفر اول سبز، ۳ نفر آخر قرمز، بقیه آبی ----
        Spacer(Modifier.height(Ds.spaceLg))
        val rankedAll = remember(report) { report.ranked.sortedBy { it.rank } }
        FoldCard(icon = "🏆", title = "رتبه‌بندی دانش‌آموزان (${fa(rankedAll.size)} نفر)", stateKey = "rankAll") {
            Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                Tones.success().let { Pill("۳ نفر اول", it.container, it.content) }
                Tones.info().let { Pill("میانی", it.container, it.content) }
                Tones.error().let { Pill("۳ نفر آخر", it.container, it.content) }
            }
            Spacer(Modifier.height(Ds.spaceSm))
            RankAllList(
                rankedAll, report.subjectName != null,
                onRowClick = if (subject != null) ({ r -> onOpenGrades(cls.id, subject.id) }) else null
            )
            Text(
                "رتبه بر اساس " + when {
                    exam != null -> "نمرهٔ همین آزمون"
                    subject != null -> "میانگین آزمون‌های این درس"
                    else -> "میانگین کل درس‌ها"
                } + " است. ▲▼ تغییر نسبت به آزمون قبلی را نشان می‌دهد." +
                    (if (subject != null) " برای دیدن نمره‌های ریزِ این درس، روی یک ردیف بزنید." else ""),
                fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Ds.spaceSm)
            )
        }

        // ---- دانش‌آموز در خطر ----
        SectionLabel("دانش‌آموزان در خطر")
        if (risks.isEmpty()) {
            InfoBanner(Tones.success(), "✅ دانش‌آموزی با افتِ پیاپی یا نمرهٔ رو به کاهشِ زیر ۱۰ پیدا نشد.")
        } else {
            val sent = remember { SentStore.loadAll(context) }
            risks.take(12).forEachIndexed { idx, r ->
                val key = r.classId + "|" + r.studentId + "|" + r.subjectId
                StaggerIn(idx) {
                    Column {
                        RiskCard(
                            r,
                            message = messages[key],
                            onGrades = { onOpenGrades(r.classId, r.subjectId) },
                            onResult = latestResultId(r.studentId, r.subjectId)?.let { rid -> { onOpenResult(rid, r.classId) } },
                            onRemedial = {
                                val index = InboxLogic.Index(books, sent)
                                val picks = Insights.wrongQuestionsFor(r.studentId, results, { s ->
                                    val src = index.source(s.result)
                                    src.exam?.let { e -> src.bookName.ifBlank { s.result.bookName } to e }
                                })
                                val made = Insights.individualRemedial(r.name, picks, System.currentTimeMillis())
                                if (made == null) {
                                    messages[key] = "نتیجهٔ ثبت‌شده‌ای از این دانش‌آموز نیست که سوال‌های غلطش معلوم باشد. آزمون‌هایش را از «ورود آزمون‌های پاسخ داده شده» تأیید و ثبت کنید تا این دکمه سوال‌های غلطش را جمع کند."
                                } else {
                                    val (bookName, e) = made
                                    val unique = ExamStore.withUniqueTitle(books, bookName, e)
                                    onBooksChange(ExamStore.saveExam(books, bookName, null, unique))
                                    messages[key] = "✅ «${unique.title}» با ${fa(unique.questions.size)} سوال در کتاب «$bookName» ساخته شد. از بخش مدیریت برایش بفرستید."
                                    Toast.makeText(context, "آزمون تقویتی فردی ساخته شد", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        Spacer(Modifier.height(Ds.spaceSm))
                    }
                }
            }
            if (risks.size > 12) {
                Text("و ${fa(risks.size - 12)} مورد دیگر (در PDF نیز ۱۵ مورد اول می‌آید).", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ---- فصل‌ها ----
        if (chapters.isNotEmpty()) {
            SectionLabel("وضعیت فصل‌ها")
            chapters.take(12).forEach { c ->
                val tone = when {
                    c.average >= 14.0 -> Tones.success()
                    c.average >= Insights.WEAK_CHAPTER_AVG -> Tones.info()
                    else -> Tones.error()
                }
                ReportBar(c.label.ifBlank { "—" } + " (${fa(c.count)})", (c.average / 20.0).toFloat().coerceIn(0f, 1f), tone.content, sc(c.average), labelWidth = 120)
            }
            Text(
                "میانگین نمرهٔ نتیجه‌هایی که در دفتر ثبت کرده‌اید؛ عدد داخل پرانتز تعداد نتیجه است. فصلِ کم‌تر از ${fa(Insights.MIN_CHAPTER_RESULTS)} نتیجه هنوز حکم قطعی نیست.",
                fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Ds.spaceXs)
            )
        }
        Spacer(Modifier.height(Ds.spaceXl))
    }

    if (pickerOpen) {
        ExamPickerDialog(
            items = allExamPicks,
            selectedId = exam?.id.orEmpty(),
            showSubject = subject == null,
            onPick = { p ->
                if (p == null) examId = "" else { subjectId = p.subject.id; examId = p.exam.id }
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false }
        )
    }
}

@Composable
private fun FilterRow(label: String, content: @Composable () -> Unit) {
    Column {
        Text(label, fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Ds.spaceXs))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) { content() }
    }
}

/** یک ردیف نمودار میله‌ای: برچسب، میله و مقدار */
@Composable
private fun ReportBar(label: String, fraction: Float, color: Color, value: String, labelWidth: Int = 64) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = Ds.fsCaption, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(labelWidth.dp))
        Box(
            modifier = Modifier.weight(1f).height(16.dp).clip(BarShape).background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (fraction > 0f) Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0.02f, 1f)).clip(BarShape).background(color))
        }
        Text(value, fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.width(56.dp).padding(start = Ds.spaceSm))
    }
}

private fun trendText(t: Double?): String = when {
    t == null -> ""
    t >= 0.5 -> "▲ " + sc(t)
    t <= -0.5 -> "▼ " + sc(-t)
    else -> "▬"
}

/** همهٔ دانش‌آموزان در یک فهرست: ۳ نفر اول سبز، ۳ نفر آخر قرمز و بقیه آبی */
@Composable
private fun RankAllList(rows: List<Insights.Ranked>, showTrend: Boolean, onRowClick: ((Insights.Ranked) -> Unit)? = null) {
    val n = rows.size
    PagedForEach(rows, "rankAllList", pageSize = 40) { i, r ->
        val tone = when {
            i < 3 -> Tones.success()
            i >= n - 3 -> Tones.error()
            else -> Tones.info()
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(MaterialTheme.shapes.small)
                .background(tone.container)
                .then(if (onRowClick != null) Modifier.clickable { onRowClick(r) } else Modifier)
                .padding(horizontal = Ds.spaceSm, vertical = 7.dp)
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(tone.content.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Text(fa(r.rank), fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = tone.content) }
            Spacer(Modifier.width(Ds.spaceSm))
            Text(r.name, fontSize = Ds.fsBody, color = tone.content, maxLines = 1, modifier = Modifier.weight(1f))
            if (showTrend) {
                val t = trendText(r.trend)
                if (t.isNotEmpty()) Text(t, fontSize = Ds.fsCaption, color = tone.content.copy(alpha = 0.8f), modifier = Modifier.padding(horizontal = Ds.spaceSm))
            }
            Text(sc(r.score), fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold, color = tone.content, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
        }
    }
}

/** کارتِ رنگیِ یک گروه از دانش‌آموزان (سبز، آبی یا قرمز) */
@Composable
private fun RankCard(title: String, tone: Tone, rows: List<Insights.Ranked>, showTrend: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = tone.container),
        border = BorderStroke(1.dp, tone.content.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceMd)) {
            Text(title + " (${fa(rows.size)})", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = tone.content)
            Spacer(Modifier.height(Ds.spaceSm))
            PagedForEach(rows, "rank" + title) { _, r ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Box(
                        modifier = Modifier.size(26.dp).clip(CircleShape).background(tone.content.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Text(fa(r.rank), fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = tone.content) }
                    Spacer(Modifier.width(Ds.spaceSm))
                    Text(r.name, fontSize = Ds.fsBody, color = tone.content, maxLines = 1, modifier = Modifier.weight(1f))
                    if (showTrend) {
                        val t = trendText(r.trend)
                        if (t.isNotEmpty()) Text(t, fontSize = Ds.fsCaption, color = tone.content.copy(alpha = 0.8f), modifier = Modifier.padding(horizontal = Ds.spaceSm))
                    }
                    Text(sc(r.score), fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold, color = tone.content, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun RiskCard(r: Insights.Risk, message: String?, onGrades: () -> Unit, onResult: (() -> Unit)?, onRemedial: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val tone = if (r.severe) Tones.error() else Tones.warn()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        border = BorderStroke(1.dp, tone.content.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceMd)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.name, fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Pill(if (r.severe) "خطر جدی" else "افت", tone.container, tone.content)
            }
            Text("${r.subjectName}: ${r.chain}", fontSize = Ds.fsBody, color = tone.content, fontWeight = FontWeight.Bold)
            Text(r.headline, fontSize = Ds.fsSmall, color = cs.onSurfaceVariant, lineHeight = 20.sp)
            Spacer(Modifier.height(Ds.spaceSm))
            TextAction("ساخت آزمون تقویتی فردی", onRemedial, tone = IconTone.PRIMARY, modifier = Modifier.fillMaxWidth(), height = 44.dp)
            Spacer(Modifier.height(Ds.spaceXs))
            Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
                TextAction("📒 نمره‌ها در دفتر", onGrades, modifier = Modifier.weight(1f), height = 44.dp)
                if (onResult != null) TextAction("📄 آخرین نتیجه", onResult, modifier = Modifier.weight(1f), height = 44.dp)
            }
            if (message != null) {
                Spacer(Modifier.height(Ds.spaceSm))
                Text(message, fontSize = Ds.fsCaption, color = cs.onSurfaceVariant, lineHeight = 19.sp)
            }
        }
    }
}

// ======================================================================================
// صبح‌نامه (بالای منوی «معلم»)
// ======================================================================================

/**
 * کارت «صبح‌نامه»: تصویری از امروز؛ چه چیزی منتظر تأیید است، کدام فصل‌ها ضعیف‌اند و چه کسانی افت کرده‌اند.
 * هر سطر قابل‌لمس است و به همان‌جا می‌رود. اگر هنوز داده‌ای نیست، چیزی نشان داده نمی‌شود.
 */
@Composable
fun MorningBriefCard(onOpenResults: () -> Unit, onOpenReport: (classId: String) -> Unit) {
    val context = LocalContext.current
    val data = remember {
        val classes = GradeStore.classes(context)
        val results = ResultStore.loadAll(context)
        val has = results.isNotEmpty() || classes.any { it.data.students.isNotEmpty() }
        if (!has) null else Insights.brief(classes, results, System.currentTimeMillis()) to has
    } ?: return
    val brief = data.first
    val cs = MaterialTheme.colorScheme
    val topClass = brief.topRisks.firstOrNull()?.classId.orEmpty()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceMd)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("☀️ صبح‌نامه", fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer, modifier = Modifier.weight(1f))
                Text(GradeFmt.fa(GradeFmt.today()), fontSize = Ds.fsCaption, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
            }
            Spacer(Modifier.height(Ds.spaceSm))
            if (brief.isEmpty) {
                Text("✅ کار فوری‌ای نیست؛ همه‌چیز مرتب است.", fontSize = Ds.fsBody, color = cs.onPrimaryContainer)
            }
            if (brief.pending > 0) {
                BriefLine("📥", "${fa(brief.pending)} نتیجه منتظر تأیید است", onOpenResults)
            }
            brief.weakChapters.take(2).forEach { w ->
                BriefLine(
                    "📚",
                    "${w.className}: ${w.stat.label.ifBlank { "یک فصل" }} ضعیف است (میانگین ${sc(w.stat.average)})",
                    { onOpenReport(w.stat.classId) }
                )
            }
            if (brief.weakChapters.size > 2) {
                Text("و ${fa(brief.weakChapters.size - 2)} فصل ضعیف دیگر", fontSize = Ds.fsCaption, color = cs.onPrimaryContainer.copy(alpha = 0.8f), modifier = Modifier.padding(start = Ds.spaceXl))
            }
            if (brief.riskStudents > 0) {
                BriefLine(
                    "⚠️",
                    "${fa(brief.riskStudents)} دانش‌آموز افت کرده‌اند" + if (brief.severeStudents > 0) " (${fa(brief.severeStudents)} مورد جدی)" else "",
                    { onOpenReport(topClass) }
                )
            }
            if (brief.newThisWeek > 0) {
                BriefLine("🗓", "این هفته ${fa(brief.newThisWeek)} نتیجهٔ تازه رسید", onOpenResults)
            }
        }
    }
}

@Composable
private fun BriefLine(icon: String, text: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 7.dp)
    ) {
        AliveIcon(icon, size = 16, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Ds.spaceSm))
        Text(text, fontSize = Ds.fsBody, color = cs.onPrimaryContainer, modifier = Modifier.weight(1f), lineHeight = 21.sp)
        Text("‹", fontSize = Ds.fsLarge, color = cs.onPrimaryContainer.copy(alpha = 0.7f))
    }
}
