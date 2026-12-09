package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.quizapp.Book
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.PersianSort
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import com.example.quizapp.ResultLogic
import com.example.quizapp.SessionLogic
import com.example.quizapp.Exam
import com.example.quizapp.ExamFiles
import com.example.quizapp.ExamPackage
import com.example.quizapp.ExamText
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.ui.theme.GreenPrimary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.quizapp.ui.theme.Tones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ارسال آزمون به‌صورت فایل (برای هر اندازه):
 *  - آزمون نوشتاری: فایل JSON
 *  - آزمون فایل‌دار (PDF/عکس): یک فایل zip شامل همهٔ فایل‌ها
 * لینک فقط برای آزمون‌های نوشتاریِ کوتاه کاربرد دارد.
 *
 * «بدون پاسخ»: آزمون تستی، تشریحی یا ترکیبی؛ معلم می‌تواند (اختیاری) نمرهٔ هر سوال را بنویسد.
 * «ترکیب آزمون‌ها»: سوال‌های چند آزمون (حتی از فصل‌های دیگرِ همین کتاب) در یک آزمونِ تازه جمع می‌شود.
 * هر ارسالِ فایل یک «آزمون ارسال‌شده» (SentExam) می‌سازد: نسخهٔ ثابتِ آزمون با نمرهٔ سوال‌ها، تاریخ و کلاس؛
 * نتیجه‌ها و نمره‌دهی به همان رکورد وصل می‌شوند و آزمونِ ترکیبی لازم نیست وارد کتاب شود.
 */
@Composable
fun ShareExamDialog(
    bookName: String,
    exam: Exam,
    books: List<Book> = emptyList(),
    onBooksChange: ((List<Book>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    // ---- ترکیب چند آزمون ----
    val others: List<Exam> = remember(books, exam) {
        if (exam.isFileExam) emptyList()
        else books.firstOrNull { it.name == bookName }?.exams.orEmpty()
            .filter { it.key != exam.key && !it.isFileExam && it.questions.isNotEmpty() }
    }
    var mixOpen by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    var shuffle by remember { mutableStateOf(false) }
    var seed by remember { mutableStateOf(1L) }
    var mixTitle by remember { mutableStateOf("") }
    val merged = picked.isNotEmpty()
    val work: Exam = remember(picked, shuffle, seed, mixTitle, exam) {
        if (picked.isEmpty()) {
            exam
        } else {
            val extra = others.filter { it.key in picked }
            var qs = exam.questions + extra.flatMap { it.questions }
            if (shuffle) qs = qs.shuffled(java.util.Random(seed))
            exam.copy(
                // آزمونِ ترکیبی آزمونِ تازه‌ای است و شناسهٔ خودش را هنگام ذخیره می‌گیرد
                id = "",
                title = mixTitle.trim().ifBlank { "ترکیبی: ${exam.title} + ${picked.size} آزمون" },
                questions = qs
            )
        }
    }

    // «با پاسخ» (تمرین و امتحان تمرینی در برنامهٔ دانش‌آموز) یا «بدون پاسخ» (امتحان رسمی؛ دانش‌آموز فقط پاسخ می‌دهد و برای معلم می‌فرستد)
    val canSeal = !work.isFileExam && work.questions.isNotEmpty()
    var withAnswers by remember { mutableStateOf(true) }
    val sealed = canSeal && !withAnswers

    // نمرهٔ هر سوال (اختیاری؛ فقط «بدون پاسخ»). با تغییر ترکیب، از نو ساخته می‌شود
    var pointsOpen by remember { mutableStateOf(false) }
    var detailQuestionIndex by remember { mutableStateOf<Int?>(null) }
    var allPoints by remember { mutableStateOf("") }
    var pointTexts by remember(picked, shuffle, seed) {
        // خالی = «خودکار»: ۲۰ تقسیم بر تعداد سوال‌های ارسالی
        mutableStateOf(work.questions.map { if (it.points > 0.0) ResultLogic.scoreText(it.points) else "" })
    }

    // چند سوال ارسال شود (فقط «بدون پاسخ»؛ خالی = همه)
    var countText by remember(picked) { mutableStateOf("") }
    var mixedTestCountText by remember(picked) { mutableStateOf("") }
    var mixedEssayCountText by remember(picked) { mutableStateOf("") }
    var randomPick by remember { mutableStateOf(true) }
    var pickSeed by remember { mutableStateOf(System.nanoTime()) }
    // فهرست نام دانش‌آموزان کلاس: دانش‌آموز نامش را از فهرست انتخاب می‌کند (نه تایپ)، تا نام ناقص یا با فاصلهٔ اضافه ثبت نشود
    val allClasses = remember { GradeStore.classes(context) }
    var rosterOn by remember { mutableStateOf(true) }
    // کلاس پیش‌فرض: آخرین کلاسی که انتخاب شد (مشترک با پنجرهٔ PDF)
    var rosterClassId by remember { mutableStateOf(StudentTarget.defaultClassId(context, allClasses)) }
    // «همهٔ کلاس‌ها»: نام دانش‌آموزانِ همهٔ کلاس‌های دفتر نمرات در فهرست می‌آید (برای دانش‌آموزی که در کلاس دیگری ثبت شده)
    val rosterAll = rosterClassId == ROSTER_ALL_CLASSES
    val rosterClass = allClasses.firstOrNull { it.id == rosterClassId }
        ?: allClasses.firstOrNull { it.id == GradeStore.activeId(context) }
        ?: allClasses.first()
    val rosterPairs = remember(rosterClassId) { StudentTarget.students(allClasses, rosterClassId) }
    val rosterNames = rosterPairs.map { it.first }
    val rosterIds = rosterPairs.map { it.second }
    val total = work.questions.size
    val testTotal = work.questions.count { it.isTest }
    val essayTotal = total - testTotal
    val sendN = (ResultLogic.parseScore(countText)?.toInt() ?: total).coerceIn(1, maxOf(total, 1))
    // انتخاب دستیِ سوال‌ها توسط معلم (null = انتخاب تصادفی بر اساس تعداد)
    var manualPick by remember(picked, shuffle, seed) { mutableStateOf<Set<Int>?>(null) }
    var manualOpen by remember(picked, shuffle, seed) { mutableStateOf(false) }
    val autoIdx: List<Int> = when {
        !sealed -> work.questions.indices.toList()
        merged -> {
            val testN = (ResultLogic.parseScore(mixedTestCountText)?.toInt() ?: testTotal).coerceIn(0, testTotal)
            val essayN = (ResultLogic.parseScore(mixedEssayCountText)?.toInt() ?: essayTotal).coerceIn(0, essayTotal)
            val rnd = java.util.Random(pickSeed)
            (work.questions.indices.filter { work.questions[it].isTest }.shuffled(rnd).take(testN) +
                work.questions.indices.filter { !work.questions[it].isTest }.shuffled(rnd).take(essayN)).sorted()
        }
        sendN >= total -> work.questions.indices.toList()
        else -> work.questions.indices.shuffled(java.util.Random(pickSeed)).take(sendN).sorted()
    }
    val manualNow = manualPick
    val selectedIdx: List<Int> =
        if (sealed && manualNow != null) manualNow.filter { it in work.questions.indices }.sorted() else autoIdx
    // نمرهٔ خودکار هر سوال = ۲۰ ÷ تعداد سوال‌های ارسالی، رو به پایین تا مضرب ۰٫۰۵ (که جمع هرگز از ۲۰ بیشتر نشود)
    val autoPoint: Double = if (selectedIdx.isEmpty()) 1.0
        else (Math.floor(20.0 / selectedIdx.size * 20.0 + 1e-9) / 20.0).coerceAtLeast(0.05)
    fun parsedPoints(): List<Double> =
        work.questions.indices.map { i ->
            val t = pointTexts.getOrNull(i).orEmpty()
            if (t.isBlank()) autoPoint else (ResultLogic.parseScore(t) ?: autoPoint)
        }
    val pointsSum = parsedPoints().let { pts -> selectedIdx.sumOf { pts[it] } }
    // جمع نمرهٔ سوال‌های یک آزمون نباید از ۲۰ بیشتر شود
    val overLimit = sealed && pointsSum > 20.0 + 1e-9

    // آزمون تستی + اتصال آنلاین + حساب معلم ← لینک خیلی کوتاه با کد (فقط «با پاسخ»، و نه برای آزمونِ ترکیبی)
    val canPublishBase = remember(work) { work.isTest && OnlineApi.configured && OnlineApi.account(context) != null }
    val canPublish = canPublishBase && !sealed && !merged

    // ---- کارهای ارسال (منطق قبلی بدون تغییر) ----
    val doSendLink: () -> Unit = {
                            scope.launch {
                                busy = true
                                var code: String? = null
                                if (canPublish) {
                                    try {
                                        code = withContext(Dispatchers.IO) { OnlineApi.publish(context, bookName, work) }
                                    } catch (e: OnlineException) {
                                        Toast.makeText(context, e.userMessage, Toast.LENGTH_LONG).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "انتشار آنلاین انجام نشد", Toast.LENGTH_LONG).show()
                                    }
                                }
                                busy = false
                                val msg = code?.let {
                                    OnlineApi.shareMessage(work.title, work.questions.size, work.timeLimitMin, OnlineApi.linkFor(it), it)
                                }
                                if (msg != null) {
                                    shareTextMessage(context, msg, "ارسال آزمون")
                                    onDismiss()
                                }
                            }
    }
    // مشخصات ارسال (مدرسه، پایه، معلم، تاریخ، ساعت، مدت، پیام): یک بار همین‌جا، بدون پنجرهٔ جدا موقع ارسال
    var sendInfo by remember { mutableStateOf(com.example.quizapp.ExamPrint.PrintInfoStore.defaults(context, exam)) }
    var infoEditOpen by remember { mutableStateOf(false) }
    // نام دانش‌آموز روی برگهٔ PDF: ۰ جای خالی، ۱ همهٔ کلاس، ۲ چند نفر
    var pdfNameMode by remember { mutableStateOf(StudentTarget.savedNameMode(context)) }
    var pdfPicked by remember { mutableStateOf(setOf<String>()) }
    var pdfPickOpen by remember { mutableStateOf(false) }
    val doSendFileWith: (com.example.quizapp.ExamPrint.PrintInfo?) -> Unit = { fInfo ->
                        scope.launch {
                            busy = true
                            try {
                                val pts = parsedPoints()
                                var toSend = if (sealed) work.copy(questions = selectedIdx.map { i -> work.questions[i].copy(points = pts[i]) }) else work
                                if (fInfo != null && fInfo.minutes > 0) toSend = toSend.copy(timeLimitMin = fInfo.minutes)
                                val sendInfo = fInfo?.let { com.example.quizapp.ExamCodec.SendInfo(it.school, it.grade, it.teacher, it.date, it.time, it.note) }
                                // هر ارسال یک رکورد جدا می‌شود (نسخهٔ ثابتِ سوال‌ها و نمره‌ها، تاریخ و کلاس)؛ نتیجه‌ها به همین رکورد وصل می‌شوند.
                                // آزمونِ ترکیبی دیگر وارد کتاب نمی‌شود و آزمونِ کتاب هم با نمرهٔ سوال‌ها عوض نمی‌شود.
                                if (!toSend.isFileExam) {
                                    val cls = if (sealed) rosterClass
                                        else GradeStore.classes(context).let { l -> l.firstOrNull { it.id == GradeStore.activeId(context) } ?: l.first() }
                                    val sources = if (merged) listOf(exam.title) + others.filter { it.key in picked }.map { it.title } else listOf(exam.title)
                                    val rec = SentLogic.create(
                                        bookName, toSend, sealed, sources,
                                        cls.id, SentLogic.classLabel(cls), System.currentTimeMillis()
                                    )
                                    SentStore.add(context, rec)
                                    toSend = rec.exam
                                }
                                val sendExam = toSend
                                val file = withContext(Dispatchers.IO) {
                                    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                                    // فایل‌های ارسالیِ قبلی پاک می‌شوند
                                    dir.listFiles()?.forEach { it.delete() }
                                    val name = safeFileName(sendExam.title) + (if (sealed) "-بدون-پاسخ" else "")
                                    if (sendExam.isFileExam) {
                                        File(dir, "$name.zip").also { f ->
                                            f.outputStream().use { out -> ExamPackage.writeExam(context, bookName, sendExam, out) }
                                        }
                                    } else {
                                        File(dir, "$name.json").also { f ->
                                            f.writeText(ExamText.toShareFileJson(bookName, sendExam, sealed, if (sealed && rosterOn) rosterNames else emptyList(), if (sealed && rosterOn) rosterIds else emptyList(), sendInfo), Charsets.UTF_8)
                                        }
                                    }
                                }
                                launchShare(
                                    context, file,
                                    if (sendExam.isFileExam) "application/zip" else "application/json",
                                    bookName, sendExam, sealed
                                )
                                busy = false
                                onDismiss()
                            } catch (e: Exception) {
                                busy = false
                                Toast.makeText(context, "ساخت فایل آزمون ناموفق بود", Toast.LENGTH_LONG).show()
                            }
                        }
    }
    val doSendFile: () -> Unit = { if (work.isFileExam) doSendFileWith(null) else doSendFileWith(sendInfo) }
    val doSendPdfWith: (com.example.quizapp.ExamPrint.PrintInfo) -> Unit = { pdfInfo ->
                            scope.launch {
                                busy = true
                                try {
                                    // «بدون پاسخ»: برگهٔ سوال با نمره‌ها؛ «با پاسخ»: برگهٔ سوال همراه پاسخ‌نامه (نمره‌ها دست‌نخورده)
                                    val pts = parsedPoints()
                                    val pdfExam = if (sealed) work.copy(questions = selectedIdx.map { i -> work.questions[i].copy(points = pts[i]) }) else work
                                    val pdfMode = if (sealed) com.example.quizapp.ExamPrint.Mode.QUESTIONS else com.example.quizapp.ExamPrint.Mode.QUESTIONS_AND_KEY
                                    val pdf = withContext(Dispatchers.IO) {
                                        com.example.quizapp.ExamPrint.render(context, bookName, pdfExam, pdfMode, pdfInfo)
                                    }
                                    shareFile(context, pdf, "application/pdf", "ارسال آزمون PDF", "برگهٔ آزمون «${pdfExam.title}» — " + (if (sealed) "بدون پاسخ‌نامه" else "همراه پاسخ‌نامه"))
                                    busy = false
                                    onDismiss()
                                } catch (e: Exception) {
                                    busy = false
                                    Toast.makeText(context, "ساخت PDF آزمون ناموفق بود", Toast.LENGTH_LONG).show()
                                }
                            }
    }
    val pdfNames: List<String> = if (!sealed) emptyList() else when (pdfNameMode) {
        1 -> rosterNames
        2 -> rosterNames.filter { it in pdfPicked }
        else -> emptyList()
    }
    val pdfNamesOk = !sealed || pdfNameMode == 0 || pdfNames.isNotEmpty()
    val doSendPdf: () -> Unit = { doSendPdfWith(sendInfo.copy(students = pdfNames)) }

    if (infoEditOpen) {
        PrintInfoDialog(
            exam = work,
            forPdf = false,
            initial = sendInfo,
            confirmText = "ذخیره مشخصات",
            onConfirm = { info -> infoEditOpen = false; sendInfo = info },
            onDismiss = { infoEditOpen = false }
        )
    }
    if (pdfPickOpen) {
        AlertDialog(
            onDismissRequest = { pdfPickOpen = false },
            title = { Text("انتخاب دانش‌آموزان") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { pdfPicked = rosterNames.toSet() }) { Text("همه") }
                        TextButton(onClick = { pdfPicked = emptySet() }) { Text("هیچ‌کدام") }
                    }
                    rosterNames.forEach { n ->
                        CheckRow(checked = n in pdfPicked, title = n, onChange = { on -> pdfPicked = if (on) pdfPicked + n else pdfPicked - n })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pdfPickOpen = false }) { Text("تأیید (${GradeFmt.fa(rosterNames.count { it in pdfPicked }.toString())} نفر)") } }
        )
    }

    val cs = MaterialTheme.colorScheme
    val canSend = !busy && !overLimit && !(sealed && selectedIdx.isEmpty())
    val sendNote: String =
        if (work.isFileExam) {
            "فایل‌های سوال و پاسخ داخل یک zip می‌روند و ممکن است حجیم باشد. دانش‌آموز فایل را باز می‌کند و «باز کردن با آزمون‌یار» را می‌زند؛ یا در برنامه: «آزمون‌ساز ← فایل آزمون»."
        } else if (sealed) {
            "آزمون به‌صورت فایل (بدون پاسخ) ارسال می‌شود؛ ارسال با لینک برای آزمون بدون پاسخ نیست."
        } else if (canPublish) {
            "«ارسال لینک» یک پیام کوتاه با لینک می‌فرستد که با لمس در آزمون‌یار باز می‌شود."
        } else {
            "آزمون به‌صورت فایل ارسال می‌شود. گیرنده فایل را باز می‌کند و «باز کردن با آزمون‌یار» را می‌زند؛ یا در برنامه: «آزمون‌ساز ← فایل آزمون». (برای ارسال با لینک کوتاه، اتصال آنلاین و ورود به حساب معلم لازم است.)"
        }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
            Column(modifier = Modifier.fillMaxSize().imePadding()) {
                // ---- سربرگ ----
                Surface(color = cs.surface, shadowElevation = Ds.headerElevation) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Ds.spaceSm, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconAction("✕", "بستن", { onDismiss() }, tone = IconTone.PLAIN, enabled = !busy, size = 44.dp, iconSize = 18)
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ارسال آزمون", fontSize = Ds.fsHeading, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text(work.title, fontSize = Ds.fsCaption, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }

                // ---- محتوا ----
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceMd),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // خلاصهٔ آزمون
                    Surface(shape = RoundedCornerShape(Ds.radiusLg), color = cs.primaryContainer) {
                        Column(modifier = Modifier.fillMaxWidth().padding(Ds.spaceLg)) {
                            Text(work.title, fontSize = Ds.fsHeading, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                            if (bookName.isNotBlank()) {
                                Text(bookName, fontSize = Ds.fsCaption, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (work.isFileExam) {
                                    Pill("📎 فایل‌دار (PDF / عکس)", cs.surface, cs.onSurface)
                                } else {
                                    Pill(GradeFmt.fa(work.questions.size.toString()) + " سوال", cs.surface, cs.onSurface)
                                    if (testTotal > 0) Pill(GradeFmt.fa(testTotal.toString()) + " تستی", cs.surface, cs.onSurface)
                                    if (essayTotal > 0) Pill(GradeFmt.fa(essayTotal.toString()) + " تشریحی", cs.surface, cs.onSurface)
                                }
                                if (work.timeLimitMin > 0) Pill("⏱ " + GradeFmt.fa(work.timeLimitMin.toString()) + " دقیقه", cs.surface, cs.onSurface)
                            }
                        }
                    }

                    // ---- ترکیب آزمون‌ها ----
                    if (others.isNotEmpty()) {
                        SendSection(
                            "🔀", "ترکیب با آزمون‌های دیگر",
                            if (merged) "${GradeFmt.fa(picked.size.toString())} آزمون به این آزمون اضافه شده" else "اختیاری؛ سوال‌های چند آزمون در یک آزمونِ تازه جمع می‌شود"
                        ) {
                            TextButton(onClick = { mixOpen = !mixOpen }) {
                                Text(if (mixOpen) "▲ بستن فهرست" else "▼ انتخاب آزمون‌ها")
                            }
                            if (mixOpen) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    others.forEach { o ->
                                        CheckRow(
                                            checked = o.key in picked,
                                            title = o.title + (if (o.chapter.isNotBlank()) " ‹ ${o.chapter}" else ""),
                                            desc = GradeFmt.fa(o.questions.size.toString()) + " سوال",
                                            onChange = { on -> picked = if (on) picked + o.key else picked - o.key }
                                        )
                                    }
                                    if (merged) {
                                        CheckRow(
                                            checked = shuffle, title = "سوال‌ها درهم شوند",
                                            onChange = { shuffle = it; seed = System.nanoTime() }
                                        )
                                        OutlinedTextField(
                                            value = mixTitle,
                                            onValueChange = { mixTitle = it.take(80) },
                                            label = { Text("نام آزمونِ ترکیبی") },
                                            placeholder = { Text(work.title) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(Ds.radiusMd),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ---- مشخصات ارسال ----
                    if (!work.isFileExam) {
                        val parts = listOf(
                            sendInfo.school, sendInfo.grade,
                            if (sendInfo.teacher.isNotBlank()) "معلم: " + sendInfo.teacher else "",
                            sendInfo.date,
                            if (sendInfo.time.isNotBlank()) "ساعت " + sendInfo.time else "",
                            if (sendInfo.minutes > 0) GradeFmt.fa(sendInfo.minutes.toString()) + " دقیقه" else ""
                        ).filter { it.isNotBlank() }
                        SendSection("📝", "مشخصات ارسال", "یک بار بنویسید؛ هم فایل آزمون و هم PDF از همین می‌گیرند") {
                            Text(
                                if (parts.isEmpty()) "هنوز چیزی نوشته نشده" else parts.joinToString(" · "),
                                fontSize = Ds.fsSmall, color = cs.onSurfaceVariant, lineHeight = 20.sp
                            )
                            TextButton(onClick = { infoEditOpen = true }) { Text("✏️ ویرایش مشخصات") }
                        }
                    }

                    // ---- با پاسخ / بدون پاسخ ----
                    if (canSeal) {
                        SendSection("🎓", "نوع ارسال", "آزمون با پاسخ ارسال شود یا بدون پاسخ؟") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ModeCard(
                                    selected = withAnswers, icon = "✅", title = "با پاسخ", desc = "تمرین؛ پاسخ در پایان نمایش داده می‌شود",
                                    modifier = Modifier.weight(1f), onClick = { withAnswers = true }
                                )
                                ModeCard(
                                    selected = !withAnswers, icon = "🔒", title = "بدون پاسخ", desc = "امتحان رسمی؛ نتیجه برای شما می‌آید",
                                    modifier = Modifier.weight(1f), onClick = { withAnswers = false }
                                )
                            }
                        }
                    }

                    if (sealed) {
                        // ---- انتخاب سوال‌ها ----
                        SendSection(
                            "🎯", "سوال‌های ارسالی",
                            if (manualNow != null) "انتخاب دستی: ${GradeFmt.fa(selectedIdx.size.toString())} از ${GradeFmt.fa(total.toString())} سوال"
                            else "${GradeFmt.fa(selectedIdx.size.toString())} از ${GradeFmt.fa(total.toString())} سوال (انتخاب تصادفی)"
                        ) {
                            if (merged) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = mixedTestCountText,
                                        onValueChange = { mixedTestCountText = it.filter { c -> c.isDigit() }.take(3) },
                                        label = { Text("تستی (از $testTotal)") }, placeholder = { Text("همه") }, singleLine = true,
                                        shape = RoundedCornerShape(Ds.radiusMd),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = mixedEssayCountText,
                                        onValueChange = { mixedEssayCountText = it.filter { c -> c.isDigit() }.take(3) },
                                        label = { Text("تشریحی (از $essayTotal)") }, placeholder = { Text("همه") }, singleLine = true,
                                        shape = RoundedCornerShape(Ds.radiusMd),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = countText,
                                    onValueChange = { countText = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text("چند سوال از ${total} سوال ارسال شود؟") },
                                    placeholder = { Text("همه") }, singleLine = true,
                                    shape = RoundedCornerShape(Ds.radiusMd),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (total > 1) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = {
                                            if (manualPick == null) manualPick = autoIdx.toSet()
                                            manualOpen = !manualOpen
                                        },
                                        shape = RoundedCornerShape(Ds.radiusSm),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text(if (manualOpen) "▲ بستن" else "✋ انتخاب دستی", maxLines = 1, softWrap = false) }
                                    RandomPawnButton(
                                        number = selectedIdx.size,
                                        onPick = { manualPick = null; manualOpen = false; pickSeed = System.nanoTime() },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (manualOpen && manualNow != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { manualPick = work.questions.indices.toSet() }) { Text("همه") }
                                        TextButton(onClick = { manualPick = emptySet() }) { Text("هیچ‌کدام") }
                                        Text("هر سوالی را تیک بزنید", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        work.questions.forEachIndexed { qi, q ->
                                            CheckRow(
                                                checked = qi in manualNow,
                                                title = "${GradeFmt.fa((qi + 1).toString())}. " + (if (q.isTest) "🔘 " else "✍️ ") + q.q.replace("\n", " ").take(90),
                                                onChange = { on -> manualPick = if (on) manualNow + qi else manualNow - qi }
                                            )
                                        }
                                    }
                                    if (manualNow.isEmpty()) {
                                        Text("حداقل یک سوال را تیک بزنید.", fontSize = Ds.fsCaption, color = com.example.quizapp.ui.theme.Danger)
                                    }
                                }
                            }
                        }

                        // ---- نمرهٔ سوال‌ها ----
                        val err = Tones.error()
                        SendSection(
                            "📊", "نمرهٔ هر سوال",
                            "خودکار: هر سوال ${GradeFmt.fa(ResultLogic.scoreText(autoPoint))} نمره (۲۰ ÷ ${GradeFmt.fa(selectedIdx.size.toString())} سوال). اگر خواستید تغییر دهید؛ جمع نمره‌ها حداکثر ۲۰ است."
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Pill(
                                    "جمع نمره: " + (if (pointsSum > 0.0) GradeFmt.fa(ResultLogic.scoreText(Math.round(pointsSum * 100.0) / 100.0)) else "—") + " از ۲۰",
                                    if (overLimit) err.container else cs.primaryContainer,
                                    if (overLimit) err.content else cs.onPrimaryContainer
                                )
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { pointsOpen = !pointsOpen }) { Text(if (pointsOpen) "▲ بستن" else "▼ تنظیم نمره‌ها") }
                            }
                            if (overLimit) {
                                Text(
                                    "⚠️ جمع نمره‌ها از ۲۰ بیشتر شده؛ نمره‌ها را کم کنید.",
                                    fontSize = Ds.fsSmall, color = com.example.quizapp.ui.theme.Danger, lineHeight = 19.sp
                                )
                            }
                            if (pointsOpen) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = allPoints,
                                        onValueChange = { allPoints = it.take(6) },
                                        label = { Text("نمرهٔ یکسان برای همهٔ سوال‌ها") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(Ds.radiusMd),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            val v = ResultLogic.parseScore(allPoints)
                                            if (v != null) pointTexts = work.questions.map { ResultLogic.scoreText(v) }
                                        },
                                        shape = RoundedCornerShape(Ds.radiusSm),
                                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                    ) { Text("اعمال") }
                                }
                                Spacer(Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    selectedIdx.forEach { i ->
                                        val q = work.questions[i]
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd))
                                                .background(cs.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(30.dp).clip(CircleShape).background(cs.primary),
                                                contentAlignment = Alignment.Center
                                            ) { Text(GradeFmt.fa((i + 1).toString()), fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
                                            Column(modifier = Modifier.weight(1f).clickable { detailQuestionIndex = i }) {
                                                Text(
                                                    (if (q.isTest) "🔘 " else "✍️ ") + q.q.replace("\n", " ").take(72),
                                                    fontSize = Ds.fsSmall, maxLines = 2, color = cs.onSurface
                                                )
                                                Text("نمایش کامل ‹", fontSize = Ds.fsCaption, color = cs.primary)
                                            }
                                            OutlinedTextField(
                                                value = pointTexts.getOrNull(i).orEmpty(),
                                                onValueChange = { t ->
                                                    val l = pointTexts.toMutableList()
                                                    while (l.size <= i) l.add("")
                                                    l[i] = t.take(6)
                                                    pointTexts = l
                                                },
                                                label = { Text("نمره") },
                                                placeholder = { Text(GradeFmt.fa(ResultLogic.scoreText(autoPoint))) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(Ds.radiusSm),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.width(92.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // ---- کلاس و فهرست نام ----
                        SendSection("👥", "کلاس و فهرست نام", "یک بار انتخاب کنید؛ برای فایل آزمون و برگهٔ PDF هر دو همین است") {
                            ClassScopeChooser(
                                classes = allClasses, selectedId = rosterClassId,
                                onSelect = { rosterClassId = it; StudentTarget.saveClassId(context, it) }
                            )
                            Spacer(Modifier.height(10.dp))
                            if (rosterNames.isNotEmpty()) {
                                CheckRow(
                                    checked = rosterOn,
                                    title = "فهرست " + (if (rosterAll) "همهٔ کلاس‌ها" else "همین کلاس") + " داخل فایل برود",
                                    desc = GradeFmt.fa(rosterNames.size.toString()) + " نفر؛ دانش‌آموز نامش را انتخاب می‌کند",
                                    onChange = { rosterOn = it }
                                )
                            } else {
                                val warn = Tones.warn()
                                Text(
                                    "این کلاس دانش‌آموزی ندارد.",
                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warn.content,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusSm)).background(warn.container).padding(Ds.spaceMd)
                                )
                            }
                            if (rosterNames.isNotEmpty() && !work.isFileExam) {
                                Spacer(Modifier.height(10.dp))
                                Text("نام دانش‌آموز روی برگهٔ PDF", fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
                                    ChoicePill("جای خالی", pdfNameMode == 0) { pdfNameMode = 0; StudentTarget.saveNameMode(context, 0) }
                                    ChoicePill("همهٔ فهرست", pdfNameMode == 1) { pdfNameMode = 1; StudentTarget.saveNameMode(context, 1) }
                                    ChoicePill("چند نفر", pdfNameMode == 2) { pdfNameMode = 2; StudentTarget.saveNameMode(context, 2) }
                                }
                                if (pdfNameMode == 2) {
                                    TextButton(onClick = { pdfPickOpen = true }) {
                                        Text("👥 انتخاب نفرات (" + GradeFmt.fa(pdfNames.size.toString()) + " نفر)")
                                    }
                                } else if (pdfNameMode == 1) {
                                    Text("برای هر نفر یک برگ با نام خودش (همه در یک PDF)", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    if (work.isFileExam) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = !busy,
                            onClick = { scope.launch { shareExamFiles(context, work.questionFiles, work.title + " - سوال", "ارسال فایل سوال‌ها") } },
                            shape = RoundedCornerShape(Ds.radiusMd), modifier = Modifier.fillMaxWidth()
                        ) { Text("📄 ارسال فقط PDF / عکس سوال‌ها") }
                        if (work.answerFiles.isNotEmpty()) {
                            androidx.compose.material3.OutlinedButton(
                                enabled = !busy,
                                onClick = { scope.launch { shareExamFiles(context, work.answerFiles, work.title + " - پاسخ", "ارسال فایل پاسخ‌ها") } },
                                shape = RoundedCornerShape(Ds.radiusMd), modifier = Modifier.fillMaxWidth()
                            ) { Text("📄 ارسال فقط PDF / عکس پاسخ‌ها") }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // ---- نوار دکمه‌ها (همیشه پایین) ----
                Surface(color = cs.surface, shadowElevation = Ds.barElevation) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Ds.spaceLg, vertical = 10.dp)) {
                        if (busy) {
                            Text(
                                "در حال آماده‌سازی فایل...", fontSize = Ds.fsSmall, color = cs.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            )
                        }
                        if (canPublish) {
                            Button(
                                enabled = !busy,
                                onClick = doSendLink,
                                shape = RoundedCornerShape(Ds.radiusMd),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                            ) { if (busy) Text("⏳", fontSize = Ds.fsLarge) else AliveIcon("📤", size = 22) }
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.material3.OutlinedButton(
                                enabled = canSend,
                                onClick = doSendFile,
                                shape = RoundedCornerShape(Ds.radiusMd),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { AliveIcon("📎", size = 20) }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                enabled = canSend && pdfNamesOk,
                                onClick = doSendPdf,
                                shape = RoundedCornerShape(Ds.radiusMd),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                            ) { Text("📄 ارسال PDF (با پاسخ‌نامه)", fontWeight = FontWeight.Bold) }
                        } else if (!work.isFileExam && work.questions.isNotEmpty()) {
                            // فایل آزمون و PDF دو دکمهٔ هم‌وزن و پرنقش‌اند؛ زیر هر دو «ارسال به پیام‌رسان‌ها»
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    enabled = canSend,
                                    onClick = doSendFile,
                                    shape = RoundedCornerShape(Ds.radiusMd),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 76.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                                ) { SendBtnContent("📤", "ارسال فایل آزمون") }
                                Button(
                                    enabled = canSend && selectedIdx.isNotEmpty() && pdfNamesOk,
                                    onClick = doSendPdf,
                                    shape = RoundedCornerShape(Ds.radiusMd),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 76.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                ) { SendBtnContent("📄", "ارسال PDF") }
                            }
                        } else {
                            Button(
                                enabled = canSend,
                                onClick = doSendFile,
                                shape = RoundedCornerShape(Ds.radiusMd),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                            ) { AliveIcon("📤", size = 22) }
                        }

                    }
                }
            }
        }
    }
    detailQuestionIndex?.let { qi ->
        val q = work.questions.getOrNull(qi)
        if (q != null) AlertDialog(
            onDismissRequest = { detailQuestionIndex = null },
            title = { Text("سوال ${qi + 1} — ${if (q.isTest) "تستی" else "تشریحی"}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    RichText(text = q.q, color = MaterialTheme.colorScheme.onSurface, fontSize = Ds.fsTitle, lineHeight = 24.sp)
                    if (q.options.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        q.options.forEachIndexed { oi, option ->
                            RichText(text = "${oi + 1}) $option", color = MaterialTheme.colorScheme.onSurface, fontSize = Ds.fsBody)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("پاسخ صحیح / پاسخ‌نامه", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(q.answerText.ifBlank { "پاسخی برای این سوال ثبت نشده است." }, fontSize = Ds.fsBody, lineHeight = 22.sp)
                    if (q.analysis.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("تحلیل", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Text(q.analysis, fontSize = Ds.fsBody, lineHeight = 21.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("نمرهٔ این سوال را در کادر «نمره» کنار همین سوال وارد کنید.", fontSize = Ds.fsCaption, color = Color.Gray)
                }
            },
            confirmButton = { TextButton(onClick = { detailQuestionIndex = null }) { AliveIcon("✕", size = 18) } }
        )
    }
}

// ---------------------------------------------------------------------------
// اجزای ظاهری پنجرهٔ ارسال آزمون
// ---------------------------------------------------------------------------

/** یک بخش (کارت) در پنجرهٔ ارسال: نشان، عنوان، توضیح کوتاه و محتوا (از سیستم طراحی مشترک) */
@Composable
private fun SendSection(icon: String, title: String, subtitle: String = "", content: @Composable () -> Unit) {
    SectionCard(title = title, subtitle = subtitle, icon = icon) { content() }
}

/** محتوای دکمهٔ ارسال: آیکون، عنوان و زیرش «ارسال به پیام‌رسان‌ها» */
@Composable
private fun SendBtnContent(icon: String, title: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AliveIcon(icon, size = 24)
        Text(title, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        Text("ارسال به پیام‌رسان‌ها", fontSize = Ds.fsCaption, maxLines = 1, softWrap = false)
    }
}
