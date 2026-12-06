package com.example.quizapp.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch
import com.example.quizapp.ui.theme.Tones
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
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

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

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        when (phase) {
            0 -> IntroPart(shared, name, { name = it.replace(Regex("\\s{2,}"), " ").take(60) }, onStart = {
                context.getSharedPreferences("exam_student", Context.MODE_PRIVATE).edit().putString("name", name.trim()).apply()
                startedAt = System.currentTimeMillis()
                nowMs = startedAt
                phase = 1
            }, onExit = onExit)

            1 -> {
                val cs = MaterialTheme.colorScheme
                val remain = if (limitSec > 0) (limitSec - (nowMs - startedAt) / 1000).coerceAtLeast(0) else -1L
                val lowTime = remain in 0..59
                val errTone = Tones.error()
                // ---- نوار بالا: عنوان، پیشرفت، زمان و شمارهٔ سوال‌ها ----
                Surface(color = cs.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1)
                                Text(
                                    "${faNum(answered)} از ${faNum(n)} سوال پاسخ داده شد",
                                    fontSize = 12.sp, color = cs.onSurfaceVariant
                                )
                            }
                            if (remain >= 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (lowTime) errTone.container else cs.primaryContainer
                                ) {
                                    Text(
                                        "⏱ " + ResultLogic.durationText(remain.toInt()),
                                        fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                        color = if (lowTime) errTone.content else cs.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        // نوار پیشرفت
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(6.dp)
                                .clip(RoundedCornerShape(50)).background(cs.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (n > 0) (answered.toFloat() / n).coerceIn(0f, 1f) else 0f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(cs.primary)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        // شمارهٔ سوال‌ها: پرشدهٔ سبز = پاسخ داده شده؛ با لمس به همان سوال می‌رود
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            itemsIndexed(exam.questions) { qi, q ->
                                val done = if (q.isTest) chosen[qi] >= 0 else texts[qi].isNotBlank()
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                        .background(if (done) cs.primary else cs.surfaceVariant)
                                        .clickable { scope.launch { listState.animateScrollToItem(qi) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        faNum(qi + 1), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        color = if (done) cs.onPrimary else cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                // ---- سوال‌ها ----
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(exam.questions) { qi, q ->
                        val done = if (q.isTest) chosen[qi] >= 0 else texts[qi].isNotBlank()
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = cs.surface),
                            border = BorderStroke(1.dp, if (done) cs.primary.copy(alpha = 0.55f) else cs.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier.size(32.dp).clip(CircleShape).background(cs.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(faNum(qi + 1), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Pill(
                                        if (q.isTest) "تستی" else "تشریحی",
                                        cs.secondaryContainer, cs.onSecondaryContainer
                                    )
                                    if (q.points > 0.0) {
                                        Spacer(Modifier.width(6.dp))
                                        Pill("${faNum2(ResultLogic.scoreText(q.points))} نمره", cs.surfaceVariant, cs.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    if (done) Text("✓ پاسخ داده شد", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.primary)
                                }
                                Spacer(Modifier.height(14.dp))
                                RichText(text = q.q, color = cs.onSurface, fontSize = 17.sp, lineHeight = 28.sp)
                                Spacer(Modifier.height(14.dp))
                                if (!q.isTest) {
                                    OutlinedTextField(
                                        value = texts[qi],
                                        onValueChange = { v ->
                                            val l = texts.toMutableList()
                                            l[qi] = v.take(5000)
                                            textsJson = JSONArray(l).toString()
                                        },
                                        label = { Text("پاسخ خود را اینجا بنویسید") },
                                        minLines = 4,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                q.options.forEachIndexed { oi, opt ->
                                    val sel = chosen[qi] == oi
                                    val shape = RoundedCornerShape(14.dp)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(shape)
                                            .background(if (sel) cs.primaryContainer else Color.Transparent)
                                            .border(if (sel) 2.dp else 1.dp, if (sel) cs.primary else cs.outlineVariant, shape)
                                            .clickable {
                                                val l = chosen.toMutableList()
                                                l[qi] = if (sel) -1 else oi // زدن دوباره، انتخاب را برمی‌دارد
                                                chosenText = l.joinToString(",")
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier.size(30.dp).clip(CircleShape)
                                                .background(if (sel) cs.primary else cs.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                if (sel) "✓" else faNum(oi + 1), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                                color = if (sel) cs.onPrimary else cs.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            opt, fontSize = 15.sp, lineHeight = 23.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                            color = if (sel) cs.onPrimaryContainer else cs.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
                // ---- نوار پایین ----
                Surface(color = cs.surface, shadowElevation = 8.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Button(
                            onClick = { if (answered < n) confirmFinish = true else finish() },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                        ) { Text("پایان آزمون", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                        if (answered < n) {
                            Text(
                                "${faNum(n - answered)} سوال هنوز بی‌پاسخ است",
                                fontSize = 12.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            )
                        }
                    }
                }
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

/** عددهای انگلیسیِ داخل یک متن (مثل 2.5) را فارسی می‌کند */
private fun faNum2(t: String): String = t.map { if (it in '0'..'9') '۰' + (it - '0') else if (it == '.') '٫' else it }.joinToString("")

@Composable
private fun IntroPart(
    shared: SharedExam,
    name: String,
    onName: (String) -> Unit,
    onStart: () -> Unit,
    onExit: () -> Unit
) {
    val exam = shared.exam
    val cs = MaterialTheme.colorScheme
    val tests = exam.questions.count { it.isTest }
    val essays = exam.questions.size - tests
    var typeManually by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    val useRoster = shared.roster.isNotEmpty() && !typeManually
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp)) {
            // ---- سربرگ آزمون ----
            Box(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(GreenDark, GreenPrimary)))
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) { Text("📝", fontSize = 28.sp) }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        exam.title, fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                    val sub = shared.book + (if (exam.chapter.isNotBlank()) " ‹ ${exam.chapter}" else "")
                    if (sub.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(sub, fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val chip = Color.White.copy(alpha = 0.2f)
                        Pill("${faNum(exam.questions.size)} سوال", chip, Color.White)
                        if (exam.timeLimitMin > 0) Pill("⏱ ${faNum(exam.timeLimitMin)} دقیقه", chip, Color.White)
                    }
                    if (tests > 0 && essays > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${faNum(tests)} تستی • ${faNum(essays)} تشریحی",
                            fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // ---- توضیح ----
            val info = Tones.info()
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(info.container).padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text("🔒", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "پاسخ‌های درست در این آزمون نمایش داده نمی‌شوند. در پایان، پاسخ‌هایتان را برای معلم می‌فرستید و او نتیجه را می‌بیند." +
                        (if (exam.timeLimitMin > 0) " زمان آزمون با زدن «شروع آزمون» شروع می‌شود." else ""),
                    fontSize = 13.sp, lineHeight = 21.sp, color = info.content, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(18.dp))
            // ---- نام ----
            Text("نام شما", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
            Spacer(Modifier.height(8.dp))
            if (useRoster) {
                if (name.isNotBlank()) {
                    val ok = Tones.success()
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ok.container).padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✓", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ok.content)
                        Spacer(Modifier.width(10.dp))
                        Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ok.content, modifier = Modifier.weight(1f))
                        Text("تغییر", fontSize = 12.sp, color = ok.content, modifier = Modifier.clickable { onName("") })
                    }
                    Spacer(Modifier.height(10.dp))
                } else {
                    Text("نام خود را از فهرست زیر انتخاب کنید", fontSize = 13.sp, color = cs.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it.take(40) },
                    label = { Text("جست‌وجوی نام") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val shown = remember(filter, shared.roster) {
                    val q = ExamSearch.tokens(filter)
                    shared.roster.filter { n -> val k = ExamSearch.normalize(n); q.all { k.contains(it) } }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp), color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant)
                ) {
                    if (shown.isEmpty()) {
                        Text(
                            "نامی با این جست‌وجو پیدا نشد", fontSize = 13.sp, color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp)
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                            itemsIndexed(shown) { idx, n ->
                                val sel = n == name
                                Row(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(if (sel) cs.primaryContainer else Color.Transparent)
                                        .clickable { onName(n) }
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(22.dp).clip(CircleShape)
                                            .border(2.dp, if (sel) cs.primary else cs.outline, CircleShape)
                                            .background(if (sel) cs.primary else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) { if (sel) Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        n, fontSize = 16.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                        color = if (sel) cs.onPrimaryContainer else cs.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (idx < shown.size - 1) {
                                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant))
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { typeManually = true; onName("") }) {
                    Text("نامم در فهرست نیست", color = cs.onSurfaceVariant)
                }
            } else {
                OutlinedTextField(
                    value = name,
                    onValueChange = onName,
                    label = { Text("نام و نام خانوادگی (کامل بنویسید)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (shared.roster.isNotEmpty()) {
                    TextButton(onClick = { typeManually = false; onName("") }) { Text("انتخاب از فهرست", color = cs.onSurfaceVariant) }
                }
            }
        }
        // ---- دکمه‌ها (همیشه پایین صفحه) ----
        Surface(color = cs.surface, shadowElevation = 8.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Button(
                    onClick = onStart,
                    enabled = name.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text(if (name.isBlank()) "ابتدا نام خود را انتخاب کنید" else "شروع آزمون", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) { Text("بستن", color = cs.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun StatBox(value: String, label: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 12.sp, color = cs.onSurfaceVariant)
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
    val cs = MaterialTheme.colorScheme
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
    val unanswered = n - answered
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(84.dp).clip(CircleShape).background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) { Text("✓", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = cs.primary) }
        Spacer(Modifier.height(16.dp))
        Text("آزمون تمام شد", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 15.sp, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox(faNum(answered), "پاسخ داده", Modifier.weight(1f))
            StatBox(faNum(unanswered), "بی‌پاسخ", Modifier.weight(1f))
            StatBox(faNum2(ResultLogic.durationText(result.durationSec)), "زمان", Modifier.weight(1f))
        }
        Spacer(Modifier.height(18.dp))
        val tone = if (unanswered > 0) Tones.warn() else Tones.success()
        Text(
            if (unanswered > 0) "${faNum(unanswered)} سوال را بی‌پاسخ گذاشتید. بعد از ارسال، معلم همین پاسخ‌ها را می‌بیند."
            else "همهٔ سوال‌ها پاسخ داده شد. حالا پاسخ‌هایتان را برای معلم بفرستید تا نتیجه را ببیند.",
            fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = tone.content,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tone.container).padding(14.dp)
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = { shareTextMessage(context, ResultCodec.toSealedShareText(result, answered), "ارسال پاسخ‌ها به معلم") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("📤 ارسال برای معلم", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onExit) { Text("بستن", color = cs.onSurfaceVariant) }
    }
}
