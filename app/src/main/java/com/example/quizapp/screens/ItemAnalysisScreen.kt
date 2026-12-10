package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quizapp.Book
import com.example.quizapp.GradeFmt
import com.example.quizapp.InboxLogic
import com.example.quizapp.ItemAnalysis
import com.example.quizapp.ResultLogic
import com.example.quizapp.ResultStore
import com.example.quizapp.SentStore
import com.example.quizapp.ui.theme.Tone
import com.example.quizapp.ui.theme.Tones

private fun fa(n: Int) = GradeFmt.fa(n.toString())

@Composable
private fun levelTone(l: ItemAnalysis.Level): Tone = when (l) {
    ItemAnalysis.Level.EASY -> Tones.success()
    ItemAnalysis.Level.MEDIUM -> Tones.warn()
    ItemAnalysis.Level.HARD -> Tones.error()
}

/** «تحلیل آزمون»: آمار کلاس، توزیع نمره و سخت‌ترین سوال‌ها برای نتیجه‌های رسیدهٔ یک آزمون */
@Composable
fun ItemAnalysisScreen(
    books: List<Book>,
    groupKey: String,
    onBooksChange: (List<Book>) -> Unit,
    /** مرور نتیجهٔ دانش‌آموزانِ همین آزمون (شناسهٔ اولین نتیجه؛ منتظرِ بررسی‌ها اول‌اند) */
    onOpenResult: (resultId: String) -> Unit = {},
    /** باز کردن ویرایشگرِ خودِ آزمون (نام کتاب، آزمون)؛ null = نشان داده نشود */
    onEditExam: ((bookName: String, exam: com.example.quizapp.Exam) -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val group = remember(books, groupKey) {
        InboxLogic.groups(ResultStore.loadAll(context), books, SentStore.loadAll(context)).firstOrNull { it.key == groupKey }
    }
    val report = remember(group) { group?.let { ItemAnalysis.analyze(it.items, it.source.exam) } }
    var sortMode by remember { mutableIntStateOf(0) } // ۰ سخت‌ترین اول، ۱ به ترتیب سوال
    var remedialCount by remember(report) { mutableIntStateOf(report?.let { ItemAnalysis.defaultRemedialCount(it) } ?: 0) }
    var createdTitle by remember(groupKey) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "تحلیل آزمون", crumb = group?.title ?: "ورود آزمون‌های پاسخ داده شده", onBack = onBack)
        Spacer(Modifier.height(Ds.spaceMd))

        if (group != null && report != null) {
            val firstId = group.items.firstOrNull()?.result?.id
            val exam = group.source.exam
            Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
                if (firstId != null) OutlinedButton(
                    onClick = { onOpenResult(firstId) },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("👥 نتیجهٔ دانش‌آموزان") }
                if (exam != null && onEditExam != null) OutlinedButton(
                    onClick = { onEditExam(group.source.bookName, exam) },
                    modifier = Modifier.weight(1f).height(44.dp)
                ) { Text("✏️ ویرایش آزمون") }
            }
            Spacer(Modifier.height(Ds.spaceMd))
        }

        if (group == null || report == null) {
            EmptyHint(
                "📊",
                if (group != null && group.source.exam == null)
                    "آزمونِ این نتیجه‌ها پیدا نشد\nبرای تحلیل، خودِ آزمون باید روی همین گوشی باشد."
                else "نتیجه‌ای برای تحلیل نیست\nبعد از رسیدن نتیجهٔ دانش‌آموزان، تحلیل اینجا ساخته می‌شود."
            )
            return@Column
        }

        // ---- خلاصهٔ کلاس ----
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
            StatBox("دانش‌آموز", fa(report.studentCount), Modifier.weight(1f))
            StatBox("میانگین", GradeFmt.fa(ResultLogic.scoreText(report.average20)), Modifier.weight(1f))
            StatBox("قبولی", fa(report.passPercent) + "٪", Modifier.weight(1f))
        }
        Spacer(Modifier.height(Ds.spaceSm))
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
            StatBox("بالاترین", GradeFmt.fa(ResultLogic.scoreText(report.max20)), Modifier.weight(1f))
            StatBox("میانه", GradeFmt.fa(ResultLogic.scoreText(report.median20)), Modifier.weight(1f))
            StatBox("پایین‌ترین", GradeFmt.fa(ResultLogic.scoreText(report.min20)), Modifier.weight(1f))
        }
        if (report.skipped > 0) {
            Spacer(Modifier.height(Ds.spaceSm))
            Text(
                "ℹ️ ${fa(report.skipped)} نتیجه به‌خاطر تغییر یا حذف آزمون بعد از ارسال، در تحلیل نیامد.",
                fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // ---- توزیع نمره ----
        SectionLabel("وضعیت نمره‌ها")
        val labels = listOf("۰ تا ۴", "۴ تا ۸", "۸ تا ۱۲", "۱۲ تا ۱۶", "۱۶ تا ۲۰")
        val maxBin = (report.histogram.maxOrNull() ?: 1).coerceAtLeast(1)
        report.histogram.forEachIndexed { i, cnt ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(labels[i], fontSize = Ds.fsCaption, modifier = Modifier.width(64.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier.weight(1f).height(18.dp).clip(RoundedCornerBar)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (cnt > 0) {
                        Box(
                            modifier = Modifier.fillMaxHeight().fillMaxWidth(cnt.toFloat() / maxBin)
                                .clip(RoundedCornerBar).background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Text(fa(cnt), fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp).padding(start = Ds.spaceSm))
            }
        }

        // ---- آزمون تقویتی ----
        val srcExam = group.source.exam
        if (srcExam != null && !srcExam.isFileExam && report.rows.isNotEmpty()) {
            SectionLabel("آزمون تقویتی")
            val hardest = ItemAnalysis.hardestFirst(report)
            val picked = hardest.take(remedialCount.coerceIn(1, hardest.size))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceMd)) {
                    Text(
                        "سوال‌هایی که کلاس بیشتر غلط زده در یک آزمون تازه جمع می‌شود. تعداد سوال‌ها را خودتان تعیین کنید.",
                        fontSize = Ds.fsSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Ds.spaceSm))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        TextAction("کمتر", { remedialCount = (remedialCount - 1).coerceAtLeast(1) }, enabled = picked.size > 1, height = 36.dp)
                        Text(
                            "${fa(picked.size)} سوال از ${fa(hardest.size)}",
                            fontSize = Ds.fsBody, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(horizontal = Ds.spaceSm),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        TextAction("بیشتر", { remedialCount = (remedialCount + 1).coerceAtMost(hardest.size) }, enabled = picked.size < hardest.size, height = 36.dp)
                    }
                    Spacer(Modifier.height(Ds.spaceSm))
                    Text(
                        picked.sortedBy { it.number }.joinToString("، ") { "سوال ${fa(it.number)} (${fa(it.percent)}٪)" },
                        fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(Ds.spaceMd))
                    val done = createdTitle
                    if (done == null) {
                        TextAction(
                            "ساخت آزمون تقویتی",
                            {
                                val bookName = group.source.bookName.ifBlank { "آزمون‌های تقویتی" }
                                val exam = com.example.quizapp.ExamStore.withUniqueTitle(
                                    books, bookName, ItemAnalysis.remedialExam(srcExam, picked)
                                )
                                onBooksChange(com.example.quizapp.ExamStore.saveExam(books, bookName, null, exam))
                                createdTitle = "«${exam.title}» در کتاب «$bookName» ساخته شد. از بخش مدیریت می‌توانید برای دانش‌آموزان بفرستید."
                                Toast.makeText(context, "آزمون تقویتی ساخته شد", Toast.LENGTH_SHORT).show()
                            },
                            tone = IconTone.PRIMARY, modifier = Modifier.fillMaxWidth(), height = 48.dp
                        )
                    } else {
                        val ok = Tones.success()
                        Text(
                            "✅ $done", fontSize = Ds.fsSmall, color = ok.content,
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(ok.container).padding(Ds.spaceSm)
                        )
                    }
                }
            }
        }

        // ---- سوال‌ها ----
        SectionLabel("تحلیل سوال‌ها", report.rows.size)
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
            ChoicePill("سخت‌ترین اول", sortMode == 0) { sortMode = 0 }
            ChoicePill("به ترتیب سوال", sortMode == 1) { sortMode = 1 }
        }
        Spacer(Modifier.height(Ds.spaceSm))
        val rows = if (sortMode == 0) report.rows.sortedBy { it.percent } else report.rows
        PagedForEach(rows, "itemrows" + sortMode) { rowIndex, r ->
            StaggerIn(rowIndex) {
                Column {
                    QuestionStatCard(r)
                    Spacer(Modifier.height(Ds.spaceSm))
                }
            }
        }

        Spacer(Modifier.height(Ds.spaceSm))
        OutlinedButton(
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("analysis", ItemAnalysis.summaryText(group.title, report)))
                Toast.makeText(context, "خلاصهٔ تحلیل کپی شد", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text("📋 کپی خلاصهٔ تحلیل") }
        Spacer(Modifier.height(Ds.spaceXl))
    }
}

private val RoundedCornerBar = androidx.compose.foundation.shape.RoundedCornerShape(50)

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cs.primaryContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = Ds.spaceMd), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = Ds.fsLarge, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
            Text(label, fontSize = Ds.fsCaption, color = cs.onPrimaryContainer)
        }
    }
}

@Composable
private fun QuestionStatCard(r: ItemAnalysis.Row) {
    val cs = MaterialTheme.colorScheme
    val tone = levelTone(r.level)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cs.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceMd)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("سوال ${fa(r.number)}", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Pill(ItemAnalysis.levelText(r.level) + " · " + fa(r.percent) + "٪", tone.container, tone.content)
            }
            Spacer(Modifier.height(Ds.spaceXs))
            Text(
                r.text.take(140) + if (r.text.length > 140) "…" else "",
                fontSize = Ds.fsSmall, color = cs.onSurfaceVariant, maxLines = 3
            )
            Spacer(Modifier.height(Ds.spaceSm))
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerBar).background(cs.surfaceVariant)) {
                if (r.percent > 0) {
                    Box(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(r.percent / 100f)
                            .clip(RoundedCornerBar).background(tone.content)
                    )
                }
            }
            if (r.isTest) {
                Spacer(Modifier.height(Ds.spaceSm))
                r.optionCounts.forEachIndexed { oi, cnt ->
                    val mark = when {
                        oi == r.correctIndex -> " ✓"
                        oi == r.topWrong -> " ✗ پرانتخاب‌ترین غلط"
                        else -> ""
                    }
                    Text(
                        "گزینهٔ ${fa(oi + 1)}: ${fa(cnt)} نفر$mark",
                        fontSize = Ds.fsCaption,
                        color = if (oi == r.correctIndex) cs.primary else cs.onSurfaceVariant,
                        fontWeight = if (oi == r.correctIndex) FontWeight.Bold else FontWeight.Normal
                    )
                }
                if (r.blank > 0) {
                    Text("بی‌پاسخ: ${fa(r.blank)} نفر", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                }
            } else if (r.blank > 0) {
                Spacer(Modifier.height(Ds.spaceXs))
                Text("بی‌پاسخ: ${fa(r.blank)} نفر", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
            }
            r.discrimination?.let { d ->
                Spacer(Modifier.height(Ds.spaceXs))
                Text(
                    "📈 ${ItemAnalysis.discriminationText(d)} (${GradeFmt.fa(String.format(java.util.Locale.US, "%.2f", d))})",
                    fontSize = Ds.fsCaption, color = cs.onSurfaceVariant
                )
            }
            if (r.suspectKey) {
                Spacer(Modifier.height(Ds.spaceSm))
                val warn = Tones.warn()
                Text(
                    "⚠️ بیشتر دانش‌آموزان گزینهٔ دیگری را انتخاب کرده‌اند. پاسخ‌نامهٔ این سوال را یک بار دیگر وارسی کنید.",
                    fontSize = Ds.fsCaption, color = warn.content,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(warn.container).padding(Ds.spaceSm)
                )
            }
        }
    }
}

/** «تحلیل سوال‌های آزمون»: فهرست آزمون‌هایی که نتیجه دارند؛ با زدن هر کدام تحلیلش باز می‌شود */
@Composable
fun AnalysisListScreen(
    books: List<Book>,
    onBack: () -> Unit,
    onOpen: (groupKey: String) -> Unit
) {
    val context = LocalContext.current
    val groups = remember(books) {
        InboxLogic.groups(ResultStore.loadAll(context), books, SentStore.loadAll(context))
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "تحلیل سوال‌های آزمون", crumb = "معلم", onBack = onBack)
        Spacer(Modifier.height(Ds.spaceMd))
        if (groups.isEmpty()) {
            EmptyHint("📊", "هنوز نتیجه‌ای نرسیده است\nبعد از رسیدن نتیجهٔ دانش‌آموزان، تحلیل هر آزمون اینجا می‌آید.")
            return@Column
        }
        val queryState = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
        val query = queryState.value
        SearchField(query, { queryState.value = it }, "جستجوی آزمون (نام، کتاب، فصل یا تاریخ)")
        Spacer(Modifier.height(Ds.spaceSm))
        val tokens = com.example.quizapp.ExamSearch.normalize(query).trim().split(' ').filter { it.isNotBlank() }
        val shownGroups = groups.filter { g ->
            val hay = com.example.quizapp.ExamSearch.normalize(g.title + " " + g.info)
            tokens.all { hay.contains(it) }
        }
        if (shownGroups.isEmpty()) {
            EmptyHint("🔎", "آزمونی پیدا نشد\nعبارت ساده‌تری بنویسید.")
        }
        shownGroups.forEachIndexed { i, g ->
            val ready = g.source.exam != null
            StaggerIn(i) {
                Column {
                    ItemCard(
                        icon = "📊",
                        title = g.title,
                        subtitle = "${fa(g.items.size)} نتیجه" +
                            (if (g.info.isNotBlank()) " · " + g.info else "") +
                            (if (!ready) "\nآزمون روی این گوشی نیست؛ تحلیل ممکن نیست" else ""),
                        showSubtitle = true,
                        onClick = if (ready) ({ onOpen(g.key) }) else null
                    )
                    Spacer(Modifier.height(Ds.spaceSm))
                }
            }
        }
        Spacer(Modifier.height(Ds.spaceXl))
    }
}
