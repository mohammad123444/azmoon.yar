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

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("exam", text))
}

/** شناسهٔ ویژهٔ «همهٔ کلاس‌ها» در انتخابِ فهرست نام دانش‌آموزان */
private const val ROSTER_ALL_CLASSES = "*all-classes*"

private fun safeFileName(title: String): String =
    title.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_').ifEmpty { "azmoon-exam" }

/** فایل را با FileProvider در اختیار برنامهٔ انتخاب‌شده (واتساپ، تلگرام، ایتا، بله...) می‌گذارد */
private fun launchShare(context: Context, file: File, mime: String, bookName: String, exam: Exam, sealed: Boolean = false) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            if (sealed) "📝 آزمون «${exam.title}»\nبا «باز کردن با آزمون‌یار» باز کنید؛ نام خود را بنویسید، پاسخ دهید و در پایان «ارسال» را بزنید."
            else "📝 ${exam.title}\nبا «باز کردن با آزمون‌یار» دریافت کنید."
        )
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "ارسال آزمون"))
}

/** ارسال یک فایل دلخواه (مثل فایل پشتیبان) از طریق منوی اشتراک‌گذاری */
fun shareFile(context: Context, file: File, mime: String, title: String, text: String) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}


private fun mimeOf(f: File): String = when (f.extension.lowercase()) {
    "pdf" -> "application/pdf"
    "png" -> "image/png"
    "webp" -> "image/webp"
    else -> "image/jpeg"
}

/** یک یا چند فایل (PDF یا عکس) را با منوی اشتراک‌گذاری به برنامه‌های دیگر می‌فرستد */
fun shareFiles(context: Context, files: List<File>, title: String, text: String = "") {
    if (files.isEmpty()) return
    val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
    val mimes = files.map { mimeOf(it) }.distinct()
    val mime = when {
        mimes.size == 1 -> mimes[0]
        mimes.all { it.startsWith("image/") } -> "image/*"
        else -> "*/*"
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
    }
    intent.apply {
        type = mime
        if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
        val clip = ClipData.newRawUri("", uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        clipData = clip
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, title))
    } catch (e: Exception) {
        Toast.makeText(context, "برنامه‌ای برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    }
}

/** فایل‌های داخل حافظهٔ آزمون (PDF / عکس) را با نام خوانا کپی می‌کند و برای برنامه‌های دیگر می‌فرستد */
suspend fun shareExamFiles(context: Context, names: List<String>, baseName: String, title: String) {
    val files = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val base = safeFileName(baseName)
            names.mapIndexedNotNull { i, n ->
                val src = ExamFiles.file(context, n)
                if (!src.exists()) null
                else File(dir, base + (if (names.size > 1) "-${i + 1}" else "") + "." + src.extension)
                    .also { src.copyTo(it, overwrite = true) }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    if (files.isEmpty()) {
        Toast.makeText(context, "فایلی برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    } else {
        shareFiles(context, files, title)
    }
}

/** ارسال یک فایل PDF موقت (مثلاً فایلی که از اینترنت یا گوشی گرفته شده) */
suspend fun shareLooseFile(context: Context, src: File, baseName: String, title: String) {
    val out = withContext(Dispatchers.IO) {
        try {
            if (!src.exists()) null
            else File(File(context.cacheDir, "shared").apply { mkdirs() }, safeFileName(baseName.ifBlank { "azmoon" }) + "." + src.extension)
                .also { src.copyTo(it, overwrite = true) }
        } catch (e: Exception) {
            null
        }
    }
    if (out == null) Toast.makeText(context, "فایلی برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    else shareFiles(context, listOf(out), title)
}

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
        mutableStateOf(work.questions.map { if (it.points > 0.0) ResultLogic.scoreText(it.points) else "" })
    }
    fun parsedPoints(): List<Double> =
        work.questions.indices.map { i ->
            val t = pointTexts.getOrNull(i).orEmpty()
            if (t.isBlank()) 0.0 else (ResultLogic.parseScore(t) ?: 0.0)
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
    // کلاس پیش‌فرض: کلاسِ فعالِ دفتر؛ اگر دانش‌آموزی ندارد، اولین کلاسی که دانش‌آموز دارد
    var rosterClassId by remember {
        val active = GradeStore.activeId(context)
        val activeHas = allClasses.firstOrNull { it.id == active }?.data?.students?.any { it.name.isNotBlank() } == true
        mutableStateOf(
            if (activeHas) active
            else allClasses.firstOrNull { c -> c.data.students.any { it.name.isNotBlank() } }?.id ?: active
        )
    }
    // «همهٔ کلاس‌ها»: نام دانش‌آموزانِ همهٔ کلاس‌های دفتر نمرات در فهرست می‌آید (برای دانش‌آموزی که در کلاس دیگری ثبت شده)
    val rosterAll = rosterClassId == ROSTER_ALL_CLASSES
    val rosterClass = allClasses.firstOrNull { it.id == rosterClassId }
        ?: allClasses.firstOrNull { it.id == GradeStore.activeId(context) }
        ?: allClasses.first()
    val rosterPairs = remember(rosterClassId) {
        (if (rosterAll) allClasses.flatMap { it.data.students } else rosterClass.data.students)
            .map { it.name.trim() to it.id }.filter { it.first.isNotEmpty() }
            .distinctBy { it.first }.sortedWith { a, b -> PersianSort.compare(a.first, b.first) }
    }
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
    val doSendFile: () -> Unit = {
                        scope.launch {
                            busy = true
                            try {
                                val pts = parsedPoints()
                                var toSend = if (sealed) work.copy(questions = selectedIdx.map { i -> work.questions[i].copy(points = pts[i]) }) else work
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
                                            f.writeText(ExamText.toShareFileJson(bookName, sendExam, sealed, if (sealed && rosterOn) rosterNames else emptyList(), if (sealed && rosterOn) rosterIds else emptyList()), Charsets.UTF_8)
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
    val doSendPdf: () -> Unit = {
                            scope.launch {
                                busy = true
                                try {
                                    val pts = parsedPoints()
                                    val pdfExam = work.copy(questions = selectedIdx.map { i -> work.questions[i].copy(points = pts[i]) })
                                    val pdf = withContext(Dispatchers.IO) {
                                        com.example.quizapp.ExamPrint.render(context, bookName, pdfExam, com.example.quizapp.ExamPrint.Mode.QUESTIONS)
                                    }
                                    shareFile(context, pdf, "application/pdf", "ارسال آزمون PDF", "برگهٔ آزمون «${pdfExam.title}» — بدون پاسخ‌نامه")
                                    busy = false
                                    onDismiss()
                                } catch (e: Exception) {
                                    busy = false
                                    Toast.makeText(context, "ساخت PDF آزمون ناموفق بود", Toast.LENGTH_LONG).show()
                                }
                            }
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
                Surface(color = cs.surface, shadowElevation = 3.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(enabled = !busy) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) { Text("✕", fontSize = 18.sp, color = cs.onSurfaceVariant) }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ارسال آزمون", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                            Text(work.title, fontSize = 12.sp, color = cs.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }

                // ---- محتوا ----
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // خلاصهٔ آزمون
                    Surface(shape = RoundedCornerShape(20.dp), color = cs.primaryContainer) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(work.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                            if (bookName.isNotBlank()) {
                                Text(bookName, fontSize = 12.sp, color = cs.onPrimaryContainer.copy(alpha = 0.8f))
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
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "آزمونِ ترکیبی وارد کتاب نمی‌شود؛ فقط همین ارسال ثبت می‌شود و نتیجه‌هایش را در «معلم ← 📥 نتیجه‌های رسیده» می‌بینید.",
                                            fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 18.sp
                                        )
                                    }
                                }
                            }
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
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (sealed) "دانش‌آموز فایل را با آزمون‌یار باز می‌کند و یک صفحهٔ جدا می‌بیند: نام را انتخاب می‌کند، پاسخ می‌دهد و در پایان فقط «ارسال» را می‌زند. پاسخ‌ها در «معلم ← 📥 نتیجه‌های رسیده» برای شما باز می‌شود؛ نمرهٔ تستی خودکار است و نمرهٔ تشریحی را شما می‌دهید."
                                else "دانش‌آموز آزمون را در برنامه ذخیره می‌کند و با «تمرین» یا «امتحان تمرینی» (پاسخ در پایان) کار می‌کند.",
                                fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 19.sp
                            )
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
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = mixedEssayCountText,
                                        onValueChange = { mixedEssayCountText = it.filter { c -> c.isDigit() }.take(3) },
                                        label = { Text("تشریحی (از $essayTotal)") }, placeholder = { Text("همه") }, singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = countText,
                                    onValueChange = { countText = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text("چند سوال از ${total} سوال ارسال شود؟") },
                                    placeholder = { Text("همه") }, singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (total > 1) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = {
                                            if (manualPick == null) manualPick = autoIdx.toSet()
                                            manualOpen = !manualOpen
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text(if (manualOpen) "▲ بستن فهرست" else "✋ انتخاب دستی سوال‌ها") }
                                    if (manualNow != null) {
                                        TextButton(onClick = { manualPick = null; manualOpen = false; pickSeed = System.nanoTime() }) {
                                            Text("↺ تصادفی")
                                        }
                                    } else {
                                        TextButton(onClick = { pickSeed = System.nanoTime() }) { Text("🎲 انتخاب دوباره") }
                                    }
                                }
                                if (manualOpen && manualNow != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { manualPick = work.questions.indices.toSet() }) { Text("همه") }
                                        TextButton(onClick = { manualPick = emptySet() }) { Text("هیچ‌کدام") }
                                        Text("هر سوالی را تیک بزنید", fontSize = 12.sp, color = cs.onSurfaceVariant)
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
                                        Text("حداقل یک سوال را تیک بزنید.", fontSize = 12.sp, color = com.example.quizapp.ui.theme.Danger)
                                    }
                                }
                            }
                        }

                        // ---- نمرهٔ سوال‌ها ----
                        val err = Tones.error()
                        SendSection(
                            "📊", "نمرهٔ هر سوال",
                            "اختیاری؛ اگر ننویسید هر سوال یک نمره حساب می‌شود. جمع نمره‌ها حداکثر ۲۰ است."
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
                                    fontSize = 13.sp, color = com.example.quizapp.ui.theme.Danger, lineHeight = 19.sp
                                )
                            }
                            if (pointsOpen) {
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = allPoints,
                                        onValueChange = { allPoints = it.take(6) },
                                        label = { Text("نمرهٔ پیش‌فرض همهٔ سوال‌ها") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            val v = ResultLogic.parseScore(allPoints)
                                            if (v != null) pointTexts = work.questions.map { ResultLogic.scoreText(v) }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                    ) { Text("اعمال") }
                                }
                                Spacer(Modifier.height(8.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    selectedIdx.forEach { i ->
                                        val q = work.questions[i]
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                                .background(cs.surfaceVariant.copy(alpha = 0.5f)).padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.size(30.dp).clip(CircleShape).background(cs.primary),
                                                contentAlignment = Alignment.Center
                                            ) { Text(GradeFmt.fa((i + 1).toString()), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
                                            Column(modifier = Modifier.weight(1f).clickable { detailQuestionIndex = i }) {
                                                Text(
                                                    (if (q.isTest) "🔘 " else "✍️ ") + q.q.replace("\n", " ").take(72),
                                                    fontSize = 13.sp, maxLines = 2, color = cs.onSurface
                                                )
                                                Text("نمایش کامل ‹", fontSize = 11.sp, color = cs.primary)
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
                                                singleLine = true,
                                                shape = RoundedCornerShape(12.dp),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.width(92.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // ---- کلاس و فهرست نام ----
                        SendSection("👥", "کلاس و فهرست نام", "دانش‌آموز نامش را از فهرست انتخاب می‌کند؛ نه تایپ") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allClasses.forEach { c ->
                                    val cnt = c.data.students.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct().size
                                    ChoiceRow(
                                        selected = c.id == rosterClassId,
                                        title = SentLogic.classLabel(c),
                                        desc = GradeFmt.fa(cnt.toString()) + " نفر",
                                        onClick = { rosterClassId = c.id }
                                    )
                                }
                                if (allClasses.size > 1) {
                                    val allCnt = allClasses.flatMap { c -> c.data.students.map { it.name.trim() } }.filter { it.isNotEmpty() }.distinct().size
                                    ChoiceRow(
                                        selected = rosterAll,
                                        title = "همهٔ کلاس‌ها",
                                        desc = GradeFmt.fa(allCnt.toString()) + " نفر",
                                        onClick = { rosterClassId = ROSTER_ALL_CLASSES }
                                    )
                                }
                            }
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
                                    "این کلاس هنوز دانش‌آموزی ندارد؛ در «دفتر نمرات» اضافه کنید یا کلاس دیگری را انتخاب کنید. تا آن موقع دانش‌آموز نامش را تایپ می‌کند.",
                                    fontSize = 12.sp, lineHeight = 18.sp, color = warn.content,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(warn.container).padding(12.dp)
                                )
                            }
                        }
                    }

                    // ---- توضیح روش ارسال ----
                    val info = Tones.info()
                    Text(
                        sendNote, fontSize = 12.sp, lineHeight = 19.sp, color = info.content,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(info.container).padding(14.dp)
                    )
                    if (work.isFileExam) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = !busy,
                            onClick = { scope.launch { shareExamFiles(context, work.questionFiles, work.title + " - سوال", "ارسال فایل سوال‌ها") } },
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        ) { Text("📄 ارسال فقط PDF / عکس سوال‌ها") }
                        if (work.answerFiles.isNotEmpty()) {
                            androidx.compose.material3.OutlinedButton(
                                enabled = !busy,
                                onClick = { scope.launch { shareExamFiles(context, work.answerFiles, work.title + " - پاسخ", "ارسال فایل پاسخ‌ها") } },
                                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                            ) { Text("📄 ارسال فقط PDF / عکس پاسخ‌ها") }
                        }
                    }
                    if (sealed && !work.isFileExam) {
                        androidx.compose.material3.OutlinedButton(
                            enabled = !busy && !overLimit && selectedIdx.isNotEmpty(),
                            onClick = doSendPdf,
                            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                        ) { Text("📄 ارسال به‌صورت PDF استاندارد A4") }
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // ---- نوار دکمه‌ها (همیشه پایین) ----
                Surface(color = cs.surface, shadowElevation = 8.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (busy) {
                            Text(
                                "در حال آماده‌سازی فایل...", fontSize = 13.sp, color = cs.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                            )
                        }
                        if (canPublish) {
                            Button(
                                enabled = !busy,
                                onClick = doSendLink,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                            ) { Text(if (busy) "صبر کنید..." else "📤 ارسال لینک", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.material3.OutlinedButton(
                                enabled = canSend,
                                onClick = doSendFile,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("📎 ارسال به‌صورت فایل") }
                        } else {
                            Button(
                                enabled = canSend,
                                onClick = doSendFile,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                            ) { Text("📤 ارسال", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        }
                        TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                            Text("بستن", color = cs.onSurfaceVariant)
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
                    Text(q.q, fontSize = 16.sp, lineHeight = 24.sp)
                    if (q.options.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        q.options.forEachIndexed { oi, option -> Text("${oi + 1}) $option", fontSize = 14.sp) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("پاسخ صحیح / پاسخ‌نامه", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(q.answerText.ifBlank { "پاسخی برای این سوال ثبت نشده است." }, fontSize = 15.sp, lineHeight = 22.sp)
                    if (q.analysis.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("تحلیل", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Text(q.analysis, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("نمرهٔ این سوال را در کادر «نمره» کنار همین سوال وارد کنید.", fontSize = 12.sp, color = Color.Gray)
                }
            },
            confirmButton = { TextButton(onClick = { detailQuestionIndex = null }) { Text("بستن") } }
        )
    }
}

// ---------------------------------------------------------------------------
// اجزای ظاهری پنجرهٔ ارسال آزمون
// ---------------------------------------------------------------------------

/** یک بخش (کارت) در پنجرهٔ ارسال: نشان، عنوان، توضیح کوتاه و محتوا */
@Composable
private fun SendSection(icon: String, title: String, subtitle: String = "", content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp), color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, 36)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 18.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

/** گزینهٔ تکی (دایره‌ای) */
@Composable
private fun ChoiceRow(selected: Boolean, title: String, desc: String = "", onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) cs.primaryContainer else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(CircleShape)
                .border(2.dp, if (selected) cs.primary else cs.outline, CircleShape)
                .background(if (selected) cs.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) { if (selected) Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title, fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) cs.onPrimaryContainer else cs.onSurface
            )
            if (desc.isNotBlank()) Text(desc, fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

/** گزینهٔ چندتایی (مربعی) */
@Composable
private fun CheckRow(checked: Boolean, title: String, desc: String = "", onChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .background(if (checked) cs.primaryContainer else Color.Transparent)
            .border(if (checked) 2.dp else 1.dp, if (checked) cs.primary else cs.outlineVariant, shape)
            .clickable { onChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                .border(2.dp, if (checked) cs.primary else cs.outline, RoundedCornerShape(6.dp))
                .background(if (checked) cs.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) { if (checked) Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title, fontSize = 13.sp, lineHeight = 20.sp, maxLines = 3,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                color = if (checked) cs.onPrimaryContainer else cs.onSurface
            )
            if (desc.isNotBlank()) Text(desc, fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 17.sp)
        }
    }
}

/** کارت بزرگِ انتخاب نوع ارسال (با پاسخ / بدون پاسخ) */
@Composable
private fun ModeCard(selected: Boolean, icon: String, title: String, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier.clip(shape)
            .background(if (selected) cs.primaryContainer else Color.Transparent)
            .border(if (selected) 2.dp else 1.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 26.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            title, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = if (selected) cs.onPrimaryContainer else cs.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            desc, fontSize = 11.sp, lineHeight = 16.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = cs.onSurfaceVariant
        )
    }
}
