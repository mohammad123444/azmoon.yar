package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.LaunchedEffect
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Exam
import com.example.quizapp.LocalAppSettings
import com.example.quizapp.ui.theme.BlueSecondary
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

private val FileRed = Color(0xFFC62828)
private val FileAnalysisText = Color(0xFF0D47A1)

/**
 * آزمون با فایل سوال (PDF / عکس):
 *  - پاسخ به‌صورت فایل: یک دکمه برای رفتن به پاسخ‌نامه و برگشت (بدون دکمه‌های صحیح/اشتباه گفتم)
 *  - پاسخ نوشتاری: دکمهٔ «پاسخ» ← شمارهٔ سوال ← نمایش پاسخ همان سوال (+ صحیح/اشتباه گفتم)
 */
@Composable
fun FileExamScreen(exam: Exam, onFinish: () -> Unit) {
    val context = LocalContext.current
    val settings = LocalAppSettings.current
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val hasAnswerFiles = exam.answerFiles.isNotEmpty()
    val hasWritten = exam.questions.any { it.a.isNotBlank() }

    var showingAnswers by remember { mutableStateOf(false) }
    // وضعیت جداگانهٔ نمایشگر برای سوال‌ها و پاسخ‌نامه: برگشت از یکی به دیگری، همان صفحه و همان زوم را نشان می‌دهد
    val questionViewer = remember { ViewerState() }
    val answerViewer = remember { ViewerState() }
    // پنل شماره‌های گرد (پاسخ نوشتاری) و پاسخِ بازشده
    var gridOpen by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    var finishDialog by remember { mutableStateOf(false) }
    var sendDialog by remember { mutableStateOf(false) }
    val results = remember { mutableStateMapOf<Int, Boolean>() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = exam.title + if (showingAnswers) " — پاسخ‌نامه" else "",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            // ارسال فایلی که اکنون دیده می‌شود (PDF یا عکس) به برنامه‌های دیگر
            val currentFiles = if (showingAnswers && hasAnswerFiles) exam.answerFiles else exam.questionFiles
            run {
                TextButton(onClick = { sendDialog = true }) { Text("📤 ارسال") }
            }
            if (sendDialog) {
                val viewer = if (showingAnswers && hasAnswerFiles) answerViewer else questionViewer
                SendPagesDialog(
                    files = currentFiles,
                    currentPage = viewer.pageNo + 1,
                    baseName = exam.title + if (showingAnswers) " - پاسخ" else " - سوال",
                    onDismiss = { sendDialog = false }
                )
            }
            TextButton(onClick = onFinish) { Text("✕ خروج") }
        }

        // نمایشگر: صفحه و زومِ هر طرف (سوال / پاسخ‌نامه) جداگانه به خاطر سپرده می‌شود
        DocumentViewer(
            fileNames = if (showingAnswers) exam.answerFiles else exam.questionFiles,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = if (showingAnswers) answerViewer else questionViewer
        )

        // شماره‌های گرد: به تعداد پاسخ‌ها؛ با لمس هر شماره، پاسخش نمایش داده می‌شود
        if (gridOpen && shown == null && hasWritten && !showingAnswers) {
            run {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("شمارهٔ سوال را لمس کنید", color = Color.Gray, fontSize = 13.sp)
                        TextButton(onClick = {
                            gridOpen = false
                            shown = null
                        }) { Text("✕", color = Color.Gray) }
                    }
                    Column(modifier = Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState())) {
                        NumberGrid(
                            numbers = exam.questions.indices.filter { exam.questions[it].a.isNotBlank() }.map { it + 1 },
                            selected = shown,
                            results = results,
                            onPick = { shown = if (shown == it) null else it }
                        )
                    }
                }
            }
        }

        // پاسخ نوشتاریِ سوالِ انتخاب‌شده
        val n = shown
        if (n != null && hasWritten && gridOpen && !showingAnswers) {
            val q = exam.questions.getOrNull(n - 1)
            val answer = q?.a.orEmpty()
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(containerColor = GreenLight)
            ) {
                Column(
                    modifier = Modifier
                        .heightIn(max = 230.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("پاسخ سوال $n", color = GreenDark, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        TextButton(onClick = { shown = null }) { Text("✕", color = GreenDark) }
                    }
                    if (answer.isBlank()) {
                        Text("برای این شماره پاسخی ثبت نشده است.", color = GreenDark, fontSize = 15.sp)
                    } else {
                        RichText(text = answer, color = GreenDark, fontSize = 17.sp, lineHeight = 26.sp)
                        val note = q?.analysis.orEmpty()
                        if (note.isNotBlank()) {
                            var showNote by remember(n) { mutableStateOf(false) }
                            Spacer(Modifier.height(8.dp))
                            if (showNote) {
                                RichText(
                                    text = "🔍 تحلیل: $note",
                                    color = FileAnalysisText,
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp
                                )
                            }
                            TextButton(onClick = { showNote = !showNote }) {
                                Text(if (showNote) "▲ پنهان کردن پاسخ تحلیلی" else "🔍 پاسخ تحلیلی", color = FileAnalysisText)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val graded = results[n]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { results[n] = true },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (graded == false) Color(0xFFE0E0E0) else GreenPrimary,
                                    contentColor = if (graded == false) Color(0xFF757575) else Color.White
                                )
                            ) { Text("✅ صحیح گفتم", fontSize = 14.sp) }
                            Button(
                                onClick = { results[n] = false },
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (graded == true) Color(0xFFE0E0E0) else FileRed,
                                    contentColor = if (graded == true) Color(0xFF757575) else Color.White
                                )
                            ) { Text("❌ اشتباه گفتم", fontSize = 14.sp) }
                        }
                    }
                }
            }
        }

        // نوار دکمه‌ها
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hasAnswerFiles) {
                Button(
                    onClick = { showingAnswers = !showingAnswers },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showingAnswers) BlueSecondary else GreenPrimary,
                        contentColor = if (showingAnswers) Color.Black else Color.White
                    )
                ) {
                    Text(if (showingAnswers) "📝 بازگشت به سوال‌ها" else "✅ مشاهدهٔ پاسخ‌نامه", fontSize = 15.sp)
                }
            }
            if (hasWritten) {
                if (!showingAnswers) {
                    Button(
                        onClick = {
                            // پاسخ باز است ← برگشت به شماره‌ها؛ وگرنه باز/بسته کردن پنل شماره‌ها
                            if (shown != null) {
                                shown = null
                                gridOpen = true
                            } else {
                                gridOpen = !gridOpen
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("🔢 پاسخ", fontSize = 15.sp) }
                }
                OutlinedButton(
                    onClick = { finishDialog = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("🏁 پایان", fontSize = 14.sp) }
            }
        }
    }

    // خلاصهٔ پایان آزمون
    if (finishDialog) {
        val correct = results.filter { it.value }.keys.sorted()
        val wrong = results.filter { !it.value }.keys.sorted()
        AlertDialog(
            onDismissRequest = { finishDialog = false },
            title = { Text("نتیجهٔ آزمون") },
            text = {
                Column {
                    Text("✅ صحیح گفتم: ${correct.size}", fontWeight = FontWeight.Bold)
                    if (correct.isNotEmpty()) Text("سوال‌های " + correct.joinToString("، "), fontSize = 13.sp, color = Color.Gray)
                    Spacer(Modifier.height(8.dp))
                    Text("❌ اشتباه گفتم: ${wrong.size}", fontWeight = FontWeight.Bold)
                    if (wrong.isNotEmpty()) Text("سوال‌های " + wrong.joinToString("، "), fontSize = 13.sp, color = Color.Gray)
                    if (correct.isEmpty() && wrong.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("هنوز برای هیچ سوالی «صحیح/اشتباه گفتم» را نزده‌اید.", fontSize = 13.sp, color = Color.Gray)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onFinish) { Text("خروج از آزمون") } },
            dismissButton = { TextButton(onClick = { finishDialog = false }) { Text("ادامهٔ آزمون") } }
        )
    }
}

/** دایره‌های شماره‌دار هم‌رنگ پاسخ؛ حلقهٔ سبز/قرمز یعنی «صحیح/اشتباه گفتم» زده شده */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumberGrid(
    numbers: List<Int>,
    selected: Int?,
    results: Map<Int, Boolean>,
    onPick: (Int) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        numbers.forEach { n ->
            val isSel = selected == n
            val ring = when (results[n]) {
                true -> GreenPrimary
                false -> FileRed
                null -> GreenDark.copy(alpha = 0.35f)
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isSel) GreenPrimary else GreenLight)
                    .border(2.dp, ring, CircleShape)
                    .clickable { onPick(n) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    n.toString(),
                    color = if (isSel) Color.White else GreenDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}


/**
 * ارسال بخشی از فایل‌های آزمون: از صفحهٔ … تا صفحهٔ … (یا کل فایل) به هر برنامه‌ای (تلگرام، ایتا، واتساپ و ...).
 * برای PDFهایی که از گوشی به برنامه آورده شده‌اند هم همین‌طور کار می‌کند.
 */
@Composable
fun SendPagesDialog(
    files: List<String>, currentPage: Int, baseName: String, onDismiss: () -> Unit, dir: java.io.File? = null,
    withPrompts: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var total by remember { mutableStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // پیام همراه فایل (فقط در کتابخانه): با تیک‌ها ساخته می‌شود و آخرین انتخاب‌ها یادآوری می‌شود
    val prefs = remember { context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE) }
    var tickTest by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_test", false)) }
    var tickEssay by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_essay", false)) }
    var tickAnswers by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_answers", false)) }
    var tickAnalysis by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_analysis", false)) }
    var tickSummary by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_summary", false)) }
    var countTest by remember { mutableStateOf(prefs.getString("p_ntest", "20") ?: "20") }
    var countEssay by remember { mutableStateOf(prefs.getString("p_nessay", "10") ?: "10") }
    var promptText by remember { mutableStateOf("") }

    fun regen() {
        if (!withPrompts) return
        promptText = com.example.quizapp.ExamPrompts.build(
            test = if (tickTest) (countTest.toIntOrNull() ?: 0) else 0,
            essay = if (tickEssay) (countEssay.toIntOrNull() ?: 0) else 0,
            answers = tickAnswers,
            analysis = tickAnalysis,
            summary = tickSummary
        )
        prefs.edit()
            .putBoolean("p_test", tickTest).putBoolean("p_essay", tickEssay)
            .putBoolean("p_answers", tickAnswers).putBoolean("p_analysis", tickAnalysis)
            .putBoolean("p_summary", tickSummary)
            .putString("p_ntest", countTest).putString("p_nessay", countEssay)
            .apply()
    }
    LaunchedEffect(Unit) { regen() }

    LaunchedEffect(files) {
        total = countExamPages(context, files, dir)
        if (total > 0) {
            from = "1"
            to = total.toString()
        }
        loaded = true
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("ارسال صفحه‌ها") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (!loaded) {
                    Text("در حال خواندن فایل...", color = Color.Gray)
                } else if (total == 0) {
                    Text("فایلی برای ارسال پیدا نشد.", color = Color.Gray)
                } else {
                    Text("این فایل $total صفحه دارد. فقط صفحه‌های از … تا … ساخته و فرستاده می‌شود.", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = from,
                            onValueChange = { from = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("از صفحه") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = to,
                            onValueChange = { to = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("تا صفحه") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (withPrompts) {
                        Spacer(Modifier.height(10.dp))
                        Text("پیام همراه فایل برای هوش مصنوعی", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("سوال‌ها", fontSize = 13.sp, color = Color.Gray)
                        TickRow("تستی (۴ گزینه‌ای)", tickTest, !tickSummary, { tickTest = it; regen() }) {
                            if (tickTest) CountField(countTest) { countTest = it; regen() }
                        }
                        if (tickTest && !tickSummary) CountChoices(countTest) { countTest = it; regen() }
                        TickRow("تشریحی", tickEssay, !tickSummary, { tickEssay = it; regen() }) {
                            if (tickEssay) CountField(countEssay) { countEssay = it; regen() }
                        }
                        if (tickEssay && !tickSummary) CountChoices(countEssay) { countEssay = it; regen() }
                        Text("پاسخ‌ها", fontSize = 13.sp, color = Color.Gray)
                        TickRow("پاسخ", tickAnswers, !tickSummary, {
                            tickAnswers = it
                            if (!it) tickAnalysis = false
                            regen()
                        })
                        TickRow("پاسخ تحلیلی (توضیح کوتاه هر سوال)", tickAnalysis, tickAnswers && !tickSummary, {
                            tickAnalysis = it; regen()
                        })
                        Text("یا", fontSize = 13.sp, color = Color.Gray)
                        TickRow("📚 فقط خلاصهٔ نکته‌ها (به‌جای سوال)", tickSummary, true, { tickSummary = it; regen() })
                        if (promptText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = promptText,
                                onValueChange = { promptText = it },
                                label = { Text("متن پیام (قابل ویرایش)") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "این متن همراه فایل فرستاده و هم‌زمان کپی می‌شود؛ اگر برنامهٔ مقصد آن را نیاورد، در کادر پیام Paste کنید. با تغییر تیک‌ها متن دوباره ساخته می‌شود.\n\nبعد از آمدن جواب، آن را کپی کنید و در «معلم ← آزمون ← افزودن آزمون» دکمهٔ «📥 چسباندن جواب هوش مصنوعی» را بزنید.",
                                color = Color.Gray, fontSize = 11.sp
                            )
                        } else {
                            Text("هیچ‌چیز تیک نخورده؛ فقط فایل فرستاده می‌شود.", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                    if (busy) {
                        Spacer(Modifier.height(6.dp))
                        Text("در حال آماده‌سازی...", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (loaded && total > 0) {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        val f = from.toIntOrNull()
                        val t = to.toIntOrNull()
                        if (f == null || t == null || f < 1 || t > total || f > t) {
                            Toast.makeText(context, "صفحه‌ها را درست بنویسید (۱ تا $total)", Toast.LENGTH_LONG).show()
                        } else {
                            scope.launch {
                                busy = true
                                val msg = if (withPrompts && promptText.isNotBlank()) promptText.trim() else baseName
                                if (withPrompts && promptText.isNotBlank()) {
                                    try {
                                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cm.setPrimaryClip(android.content.ClipData.newPlainText("prompt", msg))
                                        Toast.makeText(context, "پیام کپی شد", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) { }
                                }
                                val err = shareExamFilesRange(context, files, f, t, "ارسال صفحه‌های $f تا $t", msg, dir)
                                busy = false
                                if (err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show() else onDismiss()
                            }
                        }
                    }
                ) { Text("📤 ارسال") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!busy) onDismiss() }) { Text("بستن") }
        }
    )
}


@Composable
private fun TickRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = onChange, enabled = enabled)
        Text(
            label,
            fontSize = 14.sp,
            color = if (enabled) Color.Unspecified else Color.Gray,
            modifier = Modifier
                .weight(1f)
                .clickable(enabled = enabled) { onChange(!checked) }
        )
        trailing()
    }
}

@Composable
private fun CountField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(3)) },
        label = { Text("تعداد") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(90.dp)
    )
}


/** انتخاب سریع تعداد سوال (یا عدد دلخواه را در کادر بنویسید) */
@Composable
private fun CountChoices(current: String, onPick: (String) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(5, 10, 15, 20, 25, 30, 40, 50).forEach { n ->
            if (current == n.toString()) {
                Button(onClick = {}, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
                    Text("$n", fontSize = 13.sp)
                }
            } else {
                OutlinedButton(
                    onClick = { onPick(n.toString()) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)
                ) { Text("$n", fontSize = 13.sp) }
            }
        }
    }
}
