package com.example.quizapp.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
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
import com.example.quizapp.ExamSearch
import com.example.quizapp.ResultCodec
import com.example.quizapp.ResultLogic
import com.example.quizapp.SessionLogic
import com.example.quizapp.SharedExam
import com.example.quizapp.StudentResult
import org.json.JSONArray
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.delay

private fun faNum(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

/**
 * «امتحان بدون پاسخ»: صفحهٔ جدا برای دانش‌آموز (بدون سرتیتر و تب‌های برنامه).
 * ۱) نام (لازم)  ۲) پاسخ‌دادن به سوال‌ها  ۳) فقط دکمهٔ «ارسال» برای معلم.
 * پاسخ صحیح در این فایل نیست؛ نمره را معلم از روی پاسخ‌ها و آزمونِ خودش می‌بیند.
 */
@Composable
fun SealedExamScreen(shared: SharedExam, onExit: () -> Unit) {
    val context = LocalContext.current
    val exam = shared.exam
    val n = exam.questions.size
    val limitSec = exam.timeLimitMin * 60

    // مرحله: ۰ = نام، ۱ = پاسخ‌دادن، ۲ = پایان (ارسال)
    var phase by remember { mutableIntStateOf(0) }
    var name by rememberSaveable {
        mutableStateOf(
            context.getSharedPreferences("exam_student", Context.MODE_PRIVATE).getString("name", "").orEmpty()
                // اگر معلم فهرست کلاس را گذاشته، فقط نامِ موجود در فهرست از قبل پر می‌شود
                .let { saved -> if (shared.roster.isEmpty() || saved in shared.roster) saved else "" }
        )
    }
    // گزینهٔ انتخابیِ هر سوال (از ۰؛ ۱- یعنی بی‌پاسخ) به‌صورت متن ذخیره می‌شود تا با چرخش صفحه از دست نرود
    var chosenText by rememberSaveable { mutableStateOf(List(n) { -1 }.joinToString(",")) }
    // پاسخ متنیِ سوال‌های تشریحی (JSON، تا با چرخش صفحه از دست نرود)
    var textsJson by rememberSaveable { mutableStateOf(JSONArray(List(n) { "" }).toString()) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var finishedAt by remember { mutableLongStateOf(0L) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val chosen: List<Int> = remember(chosenText) {
        val l = chosenText.split(",").map { it.toIntOrNull() ?: -1 }
        if (l.size == n) l else List(n) { -1 }
    }
    val texts: List<String> = remember(textsJson) {
        try {
            val a = JSONArray(textsJson)
            if (a.length() == n) List(n) { a.optString(it, "") } else List(n) { "" }
        } catch (e: Exception) { List(n) { "" } }
    }
    val answered = exam.questions.indices.count { i ->
        if (exam.questions[i].isTest) chosen[i] >= 0 else texts[i].isNotBlank()
    }

    fun finish() {
        if (phase == 1) {
            finishedAt = System.currentTimeMillis()
            phase = 2
        }
    }

    // زمان‌سنج (فقط اگر آزمون زمان داشته باشد)
    LaunchedEffect(phase, limitSec) {
        while (phase == 1) {
            nowMs = System.currentTimeMillis()
            if (limitSec > 0 && (nowMs - startedAt) / 1000 >= limitSec) {
                finish()
                break
            }
            delay(1000)
        }
    }

    BackHandler(enabled = true) {
        if (phase == 2) onExit() else confirmExit = true
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
        when (phase) {
            0 -> IntroPart(shared, name, { name = it.replace(Regex("\\s{2,}"), " ").take(60) }, onStart = {
                context.getSharedPreferences("exam_student", Context.MODE_PRIVATE).edit().putString("name", name.trim()).apply()
                startedAt = System.currentTimeMillis()
                nowMs = startedAt
                phase = 1
            }, onExit = onExit)

            1 -> {
                // نوار بالا: پیشرفت و زمان باقی‌مانده
                val remain = if (limitSec > 0) (limitSec - (nowMs - startedAt) / 1000).coerceAtLeast(0) else -1L
                Row(
                    modifier = Modifier.fillMaxWidth().clip(androidx.compose.material3.MaterialTheme.shapes.small).background(GreenLight).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${faNum(answered)} از ${faNum(n)} پاسخ داده شد",
                        color = GreenDark, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (remain >= 0) {
                        Text(
                            "⏱ " + ResultLogic.durationText(remain.toInt()),
                            color = if (remain < 60) com.example.quizapp.ui.theme.Danger else GreenDark,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(exam.questions) { qi, q ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Text("${faNum(qi + 1)}.", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = GreenDark)
                                    Spacer(Modifier.height(0.dp))
                                    Box(modifier = Modifier.padding(start = 8.dp).weight(1f)) {
                                        RichText(text = q.q, color = Color.Black, fontSize = 17.sp, lineHeight = 26.sp)
                                    }
                                }
                                if (q.points > 0.0) {
                                    Text("(${ResultLogic.scoreText(q.points)} نمره)", color = Color.Gray, fontSize = 12.sp)
                                }
                                Spacer(Modifier.height(8.dp))
                                if (!q.isTest) {
                                    OutlinedTextField(
                                        value = texts[qi],
                                        onValueChange = { v ->
                                            val l = texts.toMutableList()
                                            l[qi] = v.take(5000)
                                            textsJson = JSONArray(l).toString()
                                        },
                                        label = { Text("پاسخ تشریحی خود را اینجا بنویسید", color = Color(0xFF263238)) },
                                        minLines = 3,
                                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color(0xFF111111),
                                            unfocusedTextColor = Color(0xFF111111),
                                            focusedContainerColor = Color(0xFFFFFDE7),
                                            unfocusedContainerColor = Color(0xFFFFFDE7),
                                            focusedBorderColor = Color(0xFF2E7D32),
                                            unfocusedBorderColor = Color(0xFF757575),
                                            cursorColor = Color(0xFF2E7D32),
                                            focusedLabelColor = Color(0xFF2E7D32),
                                            unfocusedLabelColor = Color(0xFF424242)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                q.options.forEachIndexed { oi, opt ->
                                    val sel = chosen[qi] == oi
                                    val set = {
                                        val l = chosen.toMutableList()
                                        l[qi] = if (sel) -1 else oi // زدن دوباره، انتخاب را برمی‌دارد
                                        chosenText = l.joinToString(",")
                                    }
                                    if (sel) {
                                        Button(
                                            onClick = set,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                        ) { Text("✔ ${faNum(oi + 1)}) $opt", fontSize = 15.sp) }
                                    } else {
                                        OutlinedButton(
                                            onClick = set,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) { Text("${faNum(oi + 1)}) $opt", fontSize = 15.sp) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (answered < n) confirmFinish = true else finish() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("پایان آزمون", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }

            else -> DonePart(shared, name.trim().ifBlank { "دانش‌آموز" }, chosen, texts, answered, startedAt, finishedAt, onExit)
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("پایان آزمون؟") },
            text = { Text("${faNum(n - answered)} سوال بی‌پاسخ مانده است. بعد از پایان نمی‌توانید پاسخ‌ها را تغییر دهید.") },
            confirmButton = { TextButton(onClick = { confirmFinish = false; finish() }) { Text("پایان آزمون") } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("ادامه می‌دهم") } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("خروج از آزمون؟") },
            text = { Text(if (phase == 1) "پاسخ‌هایتان فرستاده نمی‌شود و از دست می‌رود." else "آزمون بسته می‌شود.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onExit() }) { Text("خروج") } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("ادامه می‌دهم") } }
        )
    }
}

@Composable
private fun IntroPart(
    shared: SharedExam,
    name: String,
    onName: (String) -> Unit,
    onStart: () -> Unit,
    onExit: () -> Unit
) {
    val exam = shared.exam
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Text("📝", fontSize = 40.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(exam.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(
            shared.book + (if (exam.chapter.isNotBlank()) " ‹ ${exam.chapter}" else ""),
            color = Color.Gray, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "${faNum(exam.questions.size)} سوال" + (if (exam.timeLimitMin > 0) " • ${faNum(exam.timeLimitMin)} دقیقه" else ""),
            fontSize = 15.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "پاسخ‌ها در این آزمون نمایش داده نمی‌شوند. در پایان، پاسخ‌هایتان را برای معلم می‌فرستید و او نتیجه را می‌بیند.",
            color = Color.Gray, fontSize = 13.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
        var typeManually by remember { mutableStateOf(false) }
        var filter by remember { mutableStateOf("") }
        if (shared.roster.isNotEmpty() && !typeManually) {
            Text("نام خود را از فهرست انتخاب کنید", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (name.isNotBlank()) {
                Text("✅ $name", fontSize = 16.sp, color = GreenPrimary, modifier = Modifier.padding(vertical = 4.dp))
            }
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it.take(40) },
                label = { Text("جست‌وجوی نام") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val shown = remember(filter, shared.roster) {
                val q = ExamSearch.tokens(filter)
                shared.roster.filter { n -> val k = ExamSearch.normalize(n); q.all { k.contains(it) } }
            }
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                LazyColumn {
                    itemsIndexed(shown) { _, n ->
                        Text(
                            n,
                            fontSize = 16.sp,
                            fontWeight = if (n == name) FontWeight.Bold else FontWeight.Normal,
                            color = if (n == name) GreenPrimary else Color.Black,
                            modifier = Modifier.fillMaxWidth().clickable { onName(n) }.padding(vertical = 10.dp, horizontal = 8.dp)
                        )
                    }
                }
            }
            TextButton(onClick = { typeManually = true; onName("") }) { Text("نامم در فهرست نیست", color = Color.Gray) }
        } else {
            OutlinedTextField(
                value = name,
                onValueChange = onName,
                label = { Text("نام و نام خانوادگی (کامل بنویسید)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (shared.roster.isNotEmpty()) {
                TextButton(onClick = { typeManually = false; onName("") }) { Text("انتخاب از فهرست", color = Color.Gray) }
            }
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onStart,
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("شروع آزمون", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("بستن", color = Color.Gray) }
    }
}

@Composable
private fun DonePart(
    shared: SharedExam,
    name: String,
    chosen: List<Int>,
    texts: List<String>,
    answered: Int,
    startedAt: Long,
    finishedAt: Long,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val exam = shared.exam
    val n = exam.questions.size
    val result = StudentResult(
        fingerprint = shared.fingerprint.ifBlank { SessionLogic.fingerprint(exam) },
        bookName = shared.book,
        chapter = exam.chapter,
        examTitle = exam.title,
        studentName = name,
        order = List(n) { it },
        chosen = chosen,
        durationSec = ((finishedAt - startedAt) / 1000).toInt().coerceAtLeast(0),
        finishedAt = finishedAt,
        reportedCorrect = 0,
        reportedTotal = n,
        timeLimitMin = exam.timeLimitMin,
        texts = if (texts.any { it.isNotBlank() }) texts else emptyList(),
        examId = exam.id,
        qids = if (exam.id.isNotBlank() && exam.questions.all { it.id.isNotBlank() }) exam.questions.map { it.id } else emptyList(),
        qhashes = if (exam.id.isNotBlank() && exam.questions.all { it.id.isNotBlank() }) exam.questions.map { it.contentHash() } else emptyList(),
        // نام از فهرست انتخاب شده؟ شناسهٔ همان دانش‌آموز در دفتر معلم همراه نتیجه می‌رود
        studentId = shared.roster.indexOf(name).takeIf { it >= 0 }?.let { shared.rosterIds.getOrNull(it) }.orEmpty()
    )
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("✅", fontSize = 48.sp)
        Spacer(Modifier.height(8.dp))
        Text("آزمون تمام شد", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "${faNum(answered)} از ${faNum(n)} سوال پاسخ داده شد • ⏱ ${ResultLogic.durationText(result.durationSec)}",
            color = Color.Gray, fontSize = 14.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "برای دیدن نتیجه، پاسخ‌هایتان را برای معلم بفرستید.",
            fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { shareTextMessage(context, ResultCodec.toSealedShareText(result, answered), "ارسال پاسخ‌ها به معلم") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("📤 ارسال برای معلم", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onExit) { Text("بستن", color = Color.Gray) }
    }
}
