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

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("ارسال آزمون") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    if (work.isFileExam) "«${work.title}» — آزمون فایل‌دار (PDF / عکس)"
                    else "«${work.title}» — ${work.questions.size} سوال",
                    fontSize = 15.sp
                )

                // ---- ترکیب آزمون‌ها ----
                if (others.isNotEmpty()) {
                    TextButton(onClick = { mixOpen = !mixOpen }) {
                        Text((if (mixOpen) "▲ " else "▼ ") + "🔀 ترکیب با آزمون‌های دیگر" + if (merged) " (${picked.size})" else "")
                    }
                    if (mixOpen) {
                        others.forEach { o ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = o.key in picked,
                                    onCheckedChange = { on -> picked = if (on) picked + o.key else picked - o.key }
                                )
                                Text(
                                    o.title + (if (o.chapter.isNotBlank()) " ‹ ${o.chapter}" else "") + " (${o.questions.size})",
                                    fontSize = 14.sp
                                )
                            }
                        }
                        if (merged) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = shuffle, onCheckedChange = { shuffle = it; seed = System.nanoTime() })
                                Text("سوال‌ها درهم شوند", fontSize = 14.sp)
                            }
                            OutlinedTextField(
                                value = mixTitle,
                                onValueChange = { mixTitle = it.take(80) },
                                label = { Text("نام آزمونِ ترکیبی") },
                                placeholder = { Text(work.title) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "آزمونِ ترکیبی وارد کتاب نمی‌شود؛ فقط همین ارسال ثبت می‌شود و نتیجه‌هایش را در «معلم ← 📥 نتیجه‌های رسیده» می‌بینید.",
                                fontSize = 12.sp, color = Color.Gray, lineHeight = 18.sp
                            )
                        }
                    }
                }

                if (canSeal) {
                    Spacer(Modifier.height(10.dp))
                    Text("آزمون با پاسخ ارسال شود یا بدون پاسخ؟", fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        listOf(true to "✅ با پاسخ", false to "🔒 بدون پاسخ").forEach { (v, label) ->
                            val sel = withAnswers == v
                            if (sel) {
                                Button(
                                    onClick = { withAnswers = v },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                ) { Text(label, fontSize = 14.sp, maxLines = 1) }
                            } else {
                                androidx.compose.material3.OutlinedButton(
                                    onClick = { withAnswers = v },
                                    modifier = Modifier.weight(1f)
                                ) { Text(label, fontSize = 14.sp, maxLines = 1) }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (sealed) "دانش‌آموز فایل را با آزمون‌یار باز می‌کند و یک صفحهٔ جدا می‌بیند (بدون ورود به برنامه): نام را می‌نویسد، پاسخ می‌دهد (تستی: انتخاب گزینه، تشریحی: نوشتن) و در پایان فقط دکمهٔ «ارسال» دارد. پاسخ‌ها در «معلم ← 📥 نتیجه‌های رسیده» برای شما باز می‌شود؛ نمرهٔ تستی خودکار است و نمرهٔ تشریحی را شما می‌دهید، بعد دانش‌آموز را مشخص و تأیید می‌کنید."
                        else "دانش‌آموز آزمون را در برنامه ذخیره می‌کند و با «تمرین» یا «امتحان تمرینی» (پاسخ در پایان) کار می‌کند.",
                        fontSize = 12.sp, color = Color.Gray, lineHeight = 18.sp
                    )
                }

                // ---- نمرهٔ هر سوال (اختیاری) ----
                if (sealed) {
                    Spacer(Modifier.height(8.dp))
                    if (merged) {
                        Text("تعداد سوال‌های هر نوع در آزمون ترکیبی", fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = mixedTestCountText,
                                onValueChange = { mixedTestCountText = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("تستی (از $testTotal)") }, placeholder = { Text("همه") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = mixedEssayCountText,
                                onValueChange = { mixedEssayCountText = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("تشریحی (از $essayTotal)") }, placeholder = { Text("همه") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = countText,
                            onValueChange = { countText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("چند سوال از ${total} سوال ارسال شود؟") },
                            placeholder = { Text("همه") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (total > 1) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (manualNow != null) "✋ انتخاب دستی: ${selectedIdx.size} از $total سوال"
                                else "🎲 انتخاب سوال‌ها تصادفی است",
                                fontSize = 14.sp, modifier = Modifier.weight(1f), color = GreenPrimary
                            )
                            TextButton(onClick = {
                                if (manualPick == null) manualPick = autoIdx.toSet()
                                manualOpen = !manualOpen
                            }) { Text(if (manualOpen) "▲ بستن فهرست" else "🎲 انتخاب دوباره") }
                        }
                        if (manualNow != null) {
                            TextButton(onClick = { manualPick = null; manualOpen = false; pickSeed = System.nanoTime() }) {
                                Text("↺ برگشت به انتخاب تصادفی")
                            }
                        }
                        if (manualOpen && manualNow != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { manualPick = work.questions.indices.toSet() }) { Text("همه") }
                                TextButton(onClick = { manualPick = emptySet() }) { Text("هیچ‌کدام") }
                                Text("هر تعداد و هر سوالی را تیک بزنید", fontSize = 12.sp, color = Color.Gray)
                            }
                            work.questions.forEachIndexed { qi, q ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        manualPick = if (qi in manualNow) manualNow - qi else manualNow + qi
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = qi in manualNow,
                                        onCheckedChange = { on -> manualPick = if (on) manualNow + qi else manualNow - qi }
                                    )
                                    Text(
                                        "${qi + 1}. " + (if (q.isTest) "🔘 " else "✍️ ") + q.q.replace("\n", " ").take(90),
                                        fontSize = 13.sp, maxLines = 3, modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (manualNow.isEmpty()) {
                                Text("حداقل یک سوال را تیک بزنید.", fontSize = 12.sp, color = Color.Red)
                            }
                        }
                    }
                    // انتخاب کلاس: همیشه دیده می‌شود (حتی اگر کلاسِ فعالِ دفتر دانش‌آموزی نداشته باشد)؛ نام دانش‌آموزانِ همین کلاس داخل فایل می‌رود
                    Spacer(Modifier.height(6.dp))
                    Text("👥 کلاس این آزمون", fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    allClasses.forEach { c ->
                        val cnt = c.data.students.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct().size
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { rosterClassId = c.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.RadioButton(selected = c.id == rosterClassId, onClick = { rosterClassId = c.id })
                            Text(
                                SentLogic.classLabel(c) + " (" + GradeFmt.fa(cnt.toString()) + " نفر)",
                                fontSize = 13.sp, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (allClasses.size > 1) {
                        val allCnt = allClasses.flatMap { c -> c.data.students.map { it.name.trim() } }.filter { it.isNotEmpty() }.distinct().size
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { rosterClassId = ROSTER_ALL_CLASSES },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.RadioButton(selected = rosterAll, onClick = { rosterClassId = ROSTER_ALL_CLASSES })
                            Text(
                                "همهٔ کلاس‌ها (" + GradeFmt.fa(allCnt.toString()) + " نفر)",
                                fontSize = 13.sp, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (rosterNames.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { rosterOn = !rosterOn },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = rosterOn, onCheckedChange = { rosterOn = it })
                            Text("دانش‌آموز نامش را از فهرست " + (if (rosterAll) "همهٔ کلاس‌ها" else "همین کلاس") + " انتخاب کند (${rosterNames.size} نفر)؛ نام‌ها داخل فایل می‌رود", fontSize = 13.sp, modifier = Modifier.weight(1f))
                        }
                    } else {
                        Text("این کلاس هنوز دانش‌آموزی ندارد؛ در «دفتر نمرات» اضافه کنید یا کلاس دیگری را انتخاب کنید. تا آن موقع دانش‌آموز نامش را تایپ می‌کند.", fontSize = 12.sp, color = Color.Red, lineHeight = 18.sp)
                    }
                    TextButton(onClick = { pointsOpen = !pointsOpen }) {
                        Text((if (pointsOpen) "▲ " else "▼ ") + "🎯 نمرهٔ هر سوال (اختیاری)" +
                            if (pointsSum > 0.0) " • جمع ${ResultLogic.scoreText(Math.round(pointsSum * 100.0) / 100.0)}" else "")
                    }
                    if (pointsOpen) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = allPoints,
                                onValueChange = { allPoints = it.take(6) },
                                label = { Text("نمرهٔ همهٔ سوال‌ها") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                val v = ResultLogic.parseScore(allPoints)
                                if (v != null) pointTexts = work.questions.map { ResultLogic.scoreText(v) }
                            }) { Text("اعمال") }
                        }
                        selectedIdx.forEach { i ->
                            val q = work.questions[i]
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "${i + 1}. " + (if (q.isTest) "🔘 " else "✍️ ") + q.q.replace("\n", " ").take(72) + "  (نمایش کامل)",
                                    fontSize = 13.sp, maxLines = 3, modifier = Modifier.weight(1f).clickable { detailQuestionIndex = i }
                                )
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
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(96.dp)
                                )
                            }
                        }
                        Text(
                            "اگر نمره ننویسید، هر سوال یک نمره حساب می‌شود. جمع نمرهٔ سوال‌ها حداکثر ۲۰ است.",
                            fontSize = 12.sp, color = Color.Gray, lineHeight = 18.sp
                        )
                    }
                    if (overLimit) {
                        Text(
                            "⚠️ جمع نمرهٔ سوال‌ها ${ResultLogic.scoreText(Math.round(pointsSum * 100.0) / 100.0)} شده؛ نباید از ۲۰ بیشتر باشد. نمره‌ها را کم کنید.",
                            fontSize = 13.sp, color = com.example.quizapp.ui.theme.Danger, lineHeight = 19.sp
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    if (work.isFileExam) {
                        "فایل‌های سوال و پاسخ داخل یک zip می‌روند و ممکن است حجیم باشد.\n" +
                            "دانش‌آموز فایل را باز می‌کند و «باز کردن با آزمون‌یار» را می‌زند؛ یا در برنامه: «آزمون‌ساز ← فایل آزمون»."
                    } else {
                        if (sealed) {
                            "آزمون به‌صورت فایل (بدون پاسخ) ارسال می‌شود؛ ارسال با لینک برای آزمون بدون پاسخ نیست."
                        } else if (canPublish) {
                            "«ارسال لینک» یک پیام کوتاه با لینک می‌فرستد که با لمس در آزمون‌یار باز می‌شود."
                        } else {
                            "آزمون به‌صورت فایل ارسال می‌شود. گیرنده فایل را باز می‌کند و «باز کردن با آزمون‌یار» را می‌زند؛ یا در برنامه: «آزمون‌ساز ← فایل آزمون».\n" +
                                "(برای ارسال با لینک کوتاه، اتصال آنلاین و ورود به حساب معلم لازم است.)"
                        }
                    },
                    fontSize = 13.sp,
                    color = Color.Gray,
                    lineHeight = 20.sp
                )
                if (work.isFileExam) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                shareExamFiles(context, work.questionFiles, work.title + " - سوال", "ارسال فایل سوال‌ها")
                            }
                        }
                    ) { Text("📄 ارسال فقط PDF / عکس سوال‌ها") }
                    if (work.answerFiles.isNotEmpty()) {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    shareExamFiles(context, work.answerFiles, work.title + " - پاسخ", "ارسال فایل پاسخ‌ها")
                                }
                            }
                        ) { Text("📄 ارسال فقط PDF / عکس پاسخ‌ها") }
                    }
                }
                if (busy) {
                    Spacer(Modifier.height(8.dp))
                    Text("در حال آماده‌سازی فایل...", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                // ۱) ارسال پیام کوتاه: توضیح + لینک قابل لمس (پیامک، پیام‌رسان‌ها، ...)
                if (canPublish) {
                    Button(
                        enabled = !busy,
                        onClick = {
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
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (busy) "صبر کنید..." else "📤 ارسال لینک") }
                }
                // ۲) ارسال به‌صورت فایل (برای هر اندازه)
                TextButton(
                    enabled = !busy && !overLimit && !(sealed && selectedIdx.isEmpty()),
                    onClick = {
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
                ) { Text(if (canPublish) "📎 ارسال به‌صورت فایل" else "📤 ارسال") }
                // برای «آزمون بدون پاسخ»، گزینهٔ جداگانهٔ PDF استاندارد A4 برای دانش‌آموز
                if (sealed && !work.isFileExam) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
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
                    ) { Text("📄 تبدیل به PDF استاندارد A4 و ارسال به دانش‌آموز") }
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("بستن") }
        }
    )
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
