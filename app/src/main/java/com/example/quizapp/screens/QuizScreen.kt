package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Exam
import com.example.quizapp.LocalAppSettings
import com.example.quizapp.PersianDate
import com.example.quizapp.Question
import com.example.quizapp.SavedSession
import com.example.quizapp.SessionLogic
import com.example.quizapp.WrongStore
import com.example.quizapp.ui.theme.BlueSecondary
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

private val RedWrong = com.example.quizapp.ui.theme.Danger
private val RedLight = com.example.quizapp.ui.theme.DangerLight
private val AnalysisBg = com.example.quizapp.ui.theme.InfoLight
private val AnalysisText = com.example.quizapp.ui.theme.InfoText

/**
 * هر سوال در یک صفحه. پایین: «پاسخ» ← «صحیح / اشتباه» ← «سوال بعدی».
 * تا پاسخ دیده و یکی از دو گزینه انتخاب نشود، سوال بعدی باز نمی‌شود.
 * سوال‌ها در هر شروع و شروع مجدد به‌صورت تصادفی انتخاب می‌شوند (هر سوال همراه پاسخ خودش جابه‌جا می‌شود).
 */
@Composable
fun QuizScreen(
    exam: Exam,
    count: Int,
    onFinish: () -> Unit,
    bookName: String = "",
    resume: SavedSession? = null,
    onSave: (SavedSession) -> Unit = {},
    onClear: () -> Unit = {}
) {
    var attempt by remember { mutableIntStateOf(0) }
    val settings = LocalAppSettings.current
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // ادامهٔ آزمون ذخیره‌شده فقط برای بار اول است؛ «شروع مجدد» همیشه تازه شروع می‌شود
    val startResume = if (attempt == 0) resume else null
    val order = remember(exam, count, attempt) {
        startResume?.order ?: SessionLogic.pickOrder(exam.questions.size, count, settings.shuffle)
    }
    val questions = remember(order, exam) { order.map { exam.questions[it] } }
    val total = questions.size
    val fingerprint = remember(exam) { SessionLogic.fingerprint(exam) }

    var index by remember(exam, count, attempt) { mutableIntStateOf(startResume?.index ?: 0) }
    var showAnswer by remember(exam, count, attempt) { mutableStateOf(false) }
    var finished by remember(exam, count, attempt) { mutableStateOf(startResume?.finished ?: false) }
    var reviewing by remember(exam, count, attempt) { mutableStateOf(false) }
    var analysisFor by remember(exam, count, attempt) { mutableStateOf<Int?>(null) }
    // نتیجهٔ هر سوال: true = صحیح، false = اشتباه
    val results = remember(exam, count, attempt) {
        mutableStateMapOf<Int, Boolean>().also { m -> startResume?.let { m.putAll(it.marks) } }
    }
    var discarded by remember { mutableStateOf(false) }
    var askFinish by remember(exam, count, attempt) { mutableStateOf(false) }

    // ذخیرهٔ خودکار پیشرفت (برای «ادامهٔ آزمون» در صفحهٔ اصلی)
    val snapshot = rememberUpdatedState(
        SavedSession(
            bookName = bookName,
            chapter = exam.chapter,
            title = exam.title,
            fingerprint = fingerprint,
            mode = SessionLogic.MODE_PRACTICE,
            order = order,
            index = index,
            finished = finished,
            answers = emptyMap(),
            marks = results.toMap(),
            updatedAt = 0L
        )
    )
    // سوال‌های غلط برای «آزمون از اشتباهات من» ثبت می‌شود (و با درست‌شدن، از فهرست برمی‌افتد)
    val wrongContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(finished, results.toMap()) {
        if (finished) WrongStore.record(wrongContext, bookName, exam.chapter, questions, results.toMap())
    }
    // رگه و هدف روزانه: فقط یک‌بار هنگام تمام‌شدن آزمون ثبت می‌شود (با رفتن به مرور و برگشت، دوباره شمرده نمی‌شود)
    val stats = remember(finished) { if (finished && total > 0) StudyStats.record(wrongContext, total) else null }
    LaunchedEffect(index, finished, results.toMap()) {
        if (!discarded && total > 0) {
            // آزمونِ تمام‌شده دیگر «نیمه‌تمام» نیست؛ ذخیره نمی‌شود و وضعیتش پاک می‌شود
            if (snapshot.value.finished) onClear() else onSave(snapshot.value.copy(updatedAt = System.currentTimeMillis()))
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            if (!discarded && total > 0) {
            // آزمونِ تمام‌شده دیگر «نیمه‌تمام» نیست؛ ذخیره نمی‌شود و وضعیتش پاک می‌شود
            if (snapshot.value.finished) onClear() else onSave(snapshot.value.copy(updatedAt = System.currentTimeMillis()))
        }
        }
    }

    // دکمهٔ بازگشت سیستم در صفحهٔ مرور: برگشت به نتیجه
    BackHandler(enabled = finished && reviewing) { reviewing = false }

    if (total == 0) {
        Text("برای این آزمون سوالی وجود ندارد", modifier = Modifier.padding(Ds.spaceXl))
        return
    }

    if (finished) {
        if (reviewing) {
            QuizReview(questions = questions, results = results, onBack = { reviewing = false })
        } else {
            QuizResult(
                bookName = bookName,
                stats = stats,
                total = total,
                correct = results.values.count { it },
                wrong = results.values.count { !it },
                onReview = { reviewing = true },
                onRetry = {
                    onClear()
                    attempt += 1
                },
                onFinish = {
                    discarded = true
                    onClear()
                    onFinish()
                }
            )
        }
        return
    }

    val current = index.coerceIn(0, total - 1)
    val question = questions[current]
    val isLast = current == total - 1
    val graded = results[current]
    val canGoNext = showAnswer && graded != null

    Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
        // بخش قابل اسکرول: سوال، پاسخ و پاسخ تحلیلی
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "${exam.title} — سوال ${faInt(current + 1)} از ${faInt(total)}",
                color = Color.Gray,
                fontSize = Ds.fsSmall
            )
            Spacer(Modifier.height(6.dp))
            val quizFrac = animatedFraction((current + 1).toFloat() / total)
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxWidth().height(6.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxWidth(quizFrac.coerceIn(0.001f, 1f)).height(6.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevRaised)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceLg)) {
                    RichText(
                        text = question.displayText,
                        color = Color.Black,
                        fontSize = Ds.fsHeading,
                        lineHeight = 28.sp
                    )
                    if (settings.showDate) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "📅 تاریخ بارگذاری: ${PersianDate.format(question.addedAt)}",
                            color = Color.Gray,
                            fontSize = Ds.fsCaption
                        )
                    }
                }
            }

            // پاسخ زیر سوال نمایش داده می‌شود
            if (showAnswer) {
                Spacer(Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GreenLight)
                ) {
                    Column(modifier = Modifier.padding(Ds.spaceLg)) {
                        Text("پاسخ:", color = GreenDark, fontWeight = FontWeight.Bold, fontSize = Ds.fsTitle)
                        Spacer(Modifier.height(6.dp))
                        RichText(
                            text = question.answerText,
                            color = GreenDark,
                            fontSize = Ds.fsHeading,
                            lineHeight = 28.sp
                        )
                    }
                }

                // پاسخ تحلیلی (فقط اگر معلم برای این سوال نوشته باشد)
                if (question.analysis.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { analysisFor = if (analysisFor == current) null else current },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(if (analysisFor == current) "🔍 بستن پاسخ تحلیلی" else "🔍 پاسخ تحلیلی")
                    }
                    if (analysisFor == current) {
                        Spacer(Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = AnalysisBg)
                        ) {
                            Column(modifier = Modifier.padding(Ds.spaceLg)) {
                                Text(
                                    "پاسخ تحلیلی:",
                                    color = AnalysisText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = Ds.fsTitle
                                )
                                Spacer(Modifier.height(6.dp))
                                RichText(
                                    text = question.analysis,
                                    color = AnalysisText,
                                    fontSize = Ds.fsTitle,
                                    lineHeight = 27.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // نوار پایین: دو ردیف دکمهٔ کوچک
        BottomBar {
            BarRow {
                BarButton("👁 پاسخ", onClick = { showAnswer = true }, enabled = !showAnswer)
                BarButton(
                    if (graded == true) "✔ صحیح" else "صحیح",
                    onClick = { results[current] = true },
                    kind = if (graded == false) BarKind.Muted else BarKind.Primary,
                    enabled = showAnswer
                )
                BarButton(
                    if (graded == false) "✔ اشتباه" else "اشتباه",
                    onClick = { results[current] = false },
                    kind = if (graded == true) BarKind.Muted else BarKind.Danger,
                    enabled = showAnswer
                )
            }
            BarRow {
                if (!isLast) {
                    BarButton(
                        "سوال بعدی ←",
                        onClick = {
                            index = current + 1
                            showAnswer = false
                            analysisFor = null
                        },
                        kind = BarKind.Info,
                        enabled = canGoNext
                    )
                }
                // پایان آزمون همیشه در دسترس است، ولی پیش از پایان از کاربر پرسیده می‌شود
                BarButton(
                    "🏁 پایان آزمون",
                    onClick = { askFinish = true },
                    kind = if (isLast && canGoNext) BarKind.Info else BarKind.Outline
                )
            }
        }
    }

    if (askFinish) {
        val unanswered = total - results.size
        AlertDialog(
            onDismissRequest = { askFinish = false },
            title = { Text("پایان آزمون؟") },
            text = {
                Text(
                    if (unanswered > 0) "$unanswered سوال را هنوز «صحیح» یا «اشتباه» نزده‌اید. مطمئنید آزمون تمام شود؟"
                    else "مطمئنید آزمون تمام شود؟"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askFinish = false
                    analysisFor = null
                    showAnswer = false
                    reviewing = false
                    finished = true
                }) { Text("بله، پایان") }
            },
            dismissButton = { TextButton(onClick = { askFinish = false }) { Text("ادامهٔ آزمون") } }
        )
    }
}

@Composable
private fun QuizResult(
    bookName: String,
    stats: StudyStats.Snap?,
    total: Int,
    correct: Int,
    wrong: Int,
    onReview: () -> Unit,
    onRetry: () -> Unit,
    onFinish: () -> Unit
) {
    val percent = if (total == 0) 0 else correct * 100 / total
    val good = percent >= 70
    val strongTick = rememberStrongTick()
    LaunchedEffect(Unit) { if (good) strongTick() }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ScoreCelebration(correct = correct, total = total, wrong = wrong)
                if (stats != null) {
                    Spacer(Modifier.height(Ds.spaceMd))
                    StreakResultChip(stats)
                }
                if (bookName.isNotBlank() && total > 0) {
                    Spacer(Modifier.height(Ds.spaceMd))
                    NextLevelCard(bookName, percent)
                }
            }

            Spacer(Modifier.height(8.dp))
            BottomBar {
                BarRow {
                    BarButton("📋 مرور", onClick = onReview, kind = BarKind.Info)
                    BarButton("🔁 شروع مجدد", onClick = onRetry)
                }
                BarRow {
                    BarButton("بازگشت", onClick = onFinish, kind = BarKind.Outline)
                }
            }
        }
        if (good) FinishBurst(Modifier.fillMaxSize())
    }
}

/** بازخورد بعد از آزمون: «آزمون بعدی چطور باشد؟» (مشابه، سخت‌تر، آسان‌تر)؛ انتخاب برای ساختن پیام آزمون بعدی یادآوری می‌شود */
@Composable
private fun NextLevelCard(bookName: String, percent: Int) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var picked by remember(bookName) { mutableStateOf(com.example.quizapp.NextLevelStore.get(context, bookName)) }
    val suggested = remember(percent) { com.example.quizapp.NextLevelStore.suggest(percent) }
    androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Ds.spaceMd), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("آزمون بعدی چطور باشد؟", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
            Text(
                "پیشنهاد: ${suggested.label}",
                fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.example.quizapp.NextLevel.values().forEach { lv ->
                    val on = picked == lv
                    val pick = {
                        picked = if (on) null else lv
                        com.example.quizapp.NextLevelStore.set(context, bookName, picked)
                    }
                    if (on) {
                        androidx.compose.material3.Button(
                            onClick = pick, modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                        ) { Text(lv.label, maxLines = 1, fontSize = Ds.fsSmall) }
                    } else {
                        androidx.compose.material3.OutlinedButton(onClick = pick, modifier = Modifier.weight(1f)) {
                            Text(lv.label, maxLines = 1, fontSize = Ds.fsSmall)
                        }
                    }
                }
            }
        }
    }
}

/** مرور بعد از آزمون: سوال‌ها و پاسخ‌های «صحیح» و «اشتباه» یکجا (لیست تنبل: فقط موارد دیده‌شده ساخته می‌شوند) */
@Composable
private fun QuizReview(
    questions: List<Question>,
    results: Map<Int, Boolean>,
    onBack: () -> Unit
) {
    // ۰ = همه، ۱ = فقط صحیح، ۲ = فقط اشتباه
    var filter by remember { mutableIntStateOf(0) }
    val correctIdx = questions.indices.filter { results[it] == true }
    val wrongIdx = questions.indices.filter { results[it] == false }
    val labels = listOf(
        "همه (${questions.size})",
        "صحیح (${correctIdx.size})",
        "اشتباه (${wrongIdx.size})"
    )

    Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
        Text("مرور آزمون", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))

        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (filter != 2) {
                item {
                    Text(
                        "✅ صحیح (${correctIdx.size})",
                        color = GreenDark,
                        fontWeight = FontWeight.Bold,
                        fontSize = Ds.fsTitle,
                        modifier = Modifier.padding(bottom = Ds.spaceSm)
                    )
                }
                if (correctIdx.isEmpty()) {
                    item { Text("موردی نیست.", color = Color.Gray, fontSize = Ds.fsBody) }
                }
                items(correctIdx, key = { "c$it" }) { i ->
                    ReviewCard(i + 1, questions[i], GreenLight, GreenDark, Modifier.animateItem())
                    Spacer(Modifier.height(8.dp))
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
            if (filter != 1) {
                item {
                    Text(
                        "❌ اشتباه (${wrongIdx.size})",
                        color = RedWrong,
                        fontWeight = FontWeight.Bold,
                        fontSize = Ds.fsTitle,
                        modifier = Modifier.padding(bottom = Ds.spaceSm)
                    )
                }
                if (wrongIdx.isEmpty()) {
                    item { Text("موردی نیست.", color = Color.Gray, fontSize = Ds.fsBody) }
                }
                items(wrongIdx, key = { "w$it" }) { i ->
                    ReviewCard(i + 1, questions[i], RedLight, RedWrong, Modifier.animateItem())
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        BottomBar {
            BarSegments(labels = labels, selected = filter, onSelect = { filter = it })
            BarRow {
                BarButton("→ بازگشت به نتیجه", onClick = onBack, kind = BarKind.Outline)
            }
        }
    }
}

@Composable
private fun ReviewCard(number: Int, q: Question, background: Color, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = background)
    ) {
        Column(modifier = Modifier.padding(Ds.spaceLg)) {
            Text("سوال $number", color = accent, fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            RichText(text = q.displayText, color = Color.Black, fontSize = Ds.fsTitle, lineHeight = 24.sp)
            Spacer(Modifier.height(8.dp))
            RichText(text = "پاسخ: " + q.answerText, color = accent, fontSize = Ds.fsTitle, lineHeight = 24.sp)
            if (q.analysis.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                RichText(
                    text = "🔍 تحلیل: " + q.analysis,
                    color = AnalysisText,
                    fontSize = Ds.fsBody,
                    lineHeight = 22.sp
                )
            }
        }
    }
}
