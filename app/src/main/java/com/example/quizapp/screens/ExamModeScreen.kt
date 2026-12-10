package com.example.quizapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.shape.CircleShape
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Exam
import com.example.quizapp.ExamClock
import com.example.quizapp.LocalAppSettings
import com.example.quizapp.Question
import com.example.quizapp.ResultCodec
import com.example.quizapp.ResultLogic
import com.example.quizapp.StudentResult
import com.example.quizapp.Evaluation
import com.example.quizapp.SavedSession
import com.example.quizapp.SessionLogic
import com.example.quizapp.WrongStore
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.delay

private val ExamRed = com.example.quizapp.ui.theme.Danger
private val ExamRedLight = com.example.quizapp.ui.theme.DangerLight
private val ExamAmberLight = com.example.quizapp.ui.theme.WarnLight
private val ExamBlueText = com.example.quizapp.ui.theme.InfoText

/**
 * حالت امتحان: پاسخ صحیح تا پایان دیده نمی‌شود.
 * دانش‌آموز پاسخ هر سوال را می‌نویسد، بین سوال‌ها جابه‌جا می‌شود و در پایان نتیجه را می‌بیند.
 * سوال‌های تشریحی را خودش با پاسخ صحیح مقایسه و «درست» یا «نادرست» می‌کند.
 * پاسخ‌ها خودکار ذخیره می‌شوند و هر سوال فقط یک پاسخ دارد.
 */
@Composable
fun ExamModeScreen(
    bookName: String,
    exam: Exam,
    count: Int,
    resume: SavedSession?,
    onSave: (SavedSession) -> Unit,
    onClear: () -> Unit,
    onFinish: () -> Unit,
    studentName: String = ""
) {
    var attempt by remember { mutableIntStateOf(0) }
    val settings = LocalAppSettings.current
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    val startResume = if (attempt == 0) resume else null
    val order = remember(exam, count, attempt) {
        startResume?.order ?: SessionLogic.pickOrder(exam.questions.size, count, settings.shuffle)
    }
    val total = order.size
    val questions = remember(order, exam) { order.map { exam.questions[it] } }
    val fingerprint = remember(exam) { SessionLogic.fingerprint(exam) }

    val answers = remember(exam, count, attempt) {
        mutableStateMapOf<Int, String>().also { m -> startResume?.let { m.putAll(it.answers) } }
    }
    val marks = remember(exam, count, attempt) {
        mutableStateMapOf<Int, Boolean>().also { m -> startResume?.let { m.putAll(it.marks) } }
    }
    var index by remember(exam, count, attempt) { mutableIntStateOf(startResume?.index ?: 0) }
    var finished by remember(exam, count, attempt) { mutableStateOf(startResume?.finished ?: false) }
    var askFinish by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var discarded by remember { mutableStateOf(false) }

    // ---- آزمون زمان‌دار: لحظهٔ شروع ذخیره می‌شود تا خروج و ورود دوباره، ساعت را از اول نکند ----
    val limitMin = exam.timeLimitMin
    val limitMs = limitMin * 60_000L
    val name = (resume?.studentName ?: "").ifBlank { studentName }
    var startedAt by remember(exam, count, attempt) {
        mutableLongStateOf(startResume?.startedAt?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var finishedAt by remember(exam, count, attempt) { mutableLongStateOf(startResume?.finishedAt ?: 0L) }
    // ساعتِ ضدِ عقب‌کشیدن؛ کفِ آن آخرین زمانِ ذخیرهٔ آزمونِ نیمه‌تمام است
    val clock = remember(exam, count, attempt) { ExamClock(floor = startResume?.updatedAt ?: 0L) }
    var nowMs by remember { mutableLongStateOf(clock.now()) }
    LaunchedEffect(finished, attempt, limitMin) {
        while (limitMin > 0 && !finished) {
            delay(1000)
            nowMs = clock.now()
        }
    }
    val remainingSec: Long =
        if (limitMin > 0) ((startedAt + limitMs - nowMs) / 1000).coerceAtLeast(0L) else -1L
    val timeUp = limitMin > 0 && remainingSec == 0L && !finished

    val focusManager = LocalFocusManager.current
    fun finishNow() {
        if (finished) return
        // کیبورد بسته می‌شود و پنجره‌های باز پایان/خروج بسته می‌شوند تا صفحهٔ نتیجه بدون مزاحمت باز شود
        try { focusManager.clearFocus(force = true) } catch (e: Exception) { }
        askFinish = false
        askLeave = false
        try {
            marks.putAll(SessionLogic.finalizeMarks(questions, answers.toMap(), marks.toMap()))
        } catch (e: Exception) {
            // خطا در تصحیح خودکار نباید جلوی پایان آزمون را بگیرد؛ سوال‌های تصحیح‌نشده «نادرست» حساب می‌شوند
            for (i in 0 until total) if (!marks.containsKey(i)) marks[i] = false
        }
        val end = clock.now()
        finishedAt = if (limitMin > 0) minOf(end, startedAt + limitMs) else end
        finished = true
    }

    // پایان زمان: آزمون خودکار تمام می‌شود (حتی اگر پنجرهٔ پرسش باز باشد)
    LaunchedEffect(timeUp) {
        if (timeUp) {
            askFinish = false
            askLeave = false
            finishNow()
        }
    }

    val snapshot = rememberUpdatedState(
        SavedSession(
            bookName = bookName,
            chapter = exam.chapter,
            title = exam.title,
            fingerprint = fingerprint,
            mode = SessionLogic.MODE_EXAM,
            order = order,
            index = index,
            finished = finished,
            answers = answers.toMap(),
            marks = marks.toMap(),
            updatedAt = 0L,
            startedAt = startedAt,
            finishedAt = finishedAt,
            studentName = name,
            timed = limitMin > 0
        )
    )

    // سوال‌های غلط برای «آزمون از اشتباهات من» ثبت می‌شود (و با درست‌شدن، از فهرست برمی‌افتد)
    val wrongContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(finished, marks.toMap()) {
        if (finished) WrongStore.record(wrongContext, bookName, exam.chapter, questions, marks.toMap())
    }

    // ذخیرهٔ خودکار (با کمی تأخیر تا با هر حرف نوشتن ذخیره نشود) و ذخیره هنگام خروج از صفحه
    LaunchedEffect(index, finished, answers.toMap(), marks.toMap()) {
        delay(500)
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

    BackHandler(enabled = !finished) { askLeave = true }

    if (total == 0) {
        Text("برای این آزمون سوالی وجود ندارد", modifier = Modifier.padding(Ds.spaceXl))
        return
    }

    if (finished) {
        val fallbackFinish = remember { System.currentTimeMillis() }
        val tally = SessionLogic.tally(total, marks)
        val result: StudentResult? = if (exam.isTest) {
            StudentResult(
                fingerprint = fingerprint,
                bookName = bookName,
                chapter = exam.chapter,
                examTitle = exam.title,
                studentName = name.ifBlank { "دانش‌آموز" },
                order = order,
                chosen = order.indices.map { answers[it]?.trim()?.toIntOrNull() ?: -1 },
                durationSec = ((finishedAt - startedAt) / 1000).toInt().coerceAtLeast(0),
                finishedAt = if (finishedAt > 0L) finishedAt else fallbackFinish,
                reportedCorrect = tally.correct,
                reportedTotal = total,
                timeLimitMin = limitMin,
                // شناسهٔ آزمون و سوال‌ها: نتیجه به همان «ارسال» (و نسخهٔ سوال‌ها) وصل می‌شود
                examId = exam.id,
                qids = if (exam.id.isNotBlank() && questions.all { it.id.isNotBlank() }) questions.map { it.id } else emptyList(),
                qhashes = if (exam.id.isNotBlank() && questions.all { it.id.isNotBlank() }) questions.map { it.contentHash() } else emptyList()
            )
        } else null
        ExamResultView(
            questions = questions,
            answers = answers,
            marks = marks,
            result = result,
            onMark = { i, ok -> marks[i] = ok },
            onRetry = {
                onClear()
                attempt += 1
            },
            onBack = {
                discarded = true
                onClear()
                onFinish()
            }
        )
        return
    }

    val current = index.coerceIn(0, total - 1)
    val question = questions[current]
    val answeredCount = (0 until total).count { answers[it].orEmpty().isNotBlank() }

    Column(modifier = Modifier.fillMaxSize().imePadding().padding(Ds.spaceLg)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${exam.title} — امتحان", color = Color.Gray, fontSize = Ds.fsSmall, modifier = Modifier.weight(1f))
            if (limitMin > 0) {
                val ps = pulseScale(remainingSec < 60L && !finished)
                Text(
                    "⏱ " + ResultLogic.durationText(remainingSec.toInt()),
                    color = if (remainingSec < 60L) ExamRed else Color.Unspecified,
                    fontSize = Ds.fsLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { scaleX = ps; scaleY = ps }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("سوال ${faInt(current + 1)} از ${faInt(total)}", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold)
            Text(
                "پاسخ‌داده‌شده: ${faInt(answeredCount)}",
                fontSize = Ds.fsSmall,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        val examFrac = animatedFraction(if (total == 0) 0f else answeredCount.toFloat() / total)
        Box(
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(examFrac.coerceIn(0.001f, 1f)).height(6.dp).clip(RoundedCornerShape(50))
                    .background(androidx.compose.material3.MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevRaised)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceLg)) {
                    RichText(text = question.q, color = Color.Black, fontSize = Ds.fsHeading, lineHeight = 28.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (question.isTest) {
                // سوال تستی: یک گزینه انتخاب می‌شود؛ زدن دوباره روی همان گزینه، انتخاب را برمی‌دارد
                question.options.forEachIndexed { oi, opt ->
                    val selected = answers[current] == oi.toString()
                    ExamOptionCard(
                        number = oi + 1,
                        text = opt,
                        selected = selected,
                        onClick = {
                            if (selected) {
                                answers.remove(current)
                            } else {
                                answers[current] = oi.toString()
                            }
                            Unit
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            } else {
                OutlinedTextField(
                    value = answers[current].orEmpty(),
                    onValueChange = { answers[current] = it },
                    label = { Text("پاسخ شما") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        val stripState = rememberLazyListState()
        LaunchedEffect(current) { stripState.animateScrollToItem((current - 2).coerceAtLeast(0)) }
        BottomBar {
            // ردیف ۱: شمارهٔ سوال‌ها (زدن روی هر شماره، همان سوال را باز می‌کند)
            LazyRow(
                state = stripState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(count = total) { i ->
                    val answered = answers[i].orEmpty().isNotBlank()
                    val bg = when {
                        i == current -> GreenPrimary
                        answered -> GreenLight
                        else -> com.example.quizapp.ui.theme.NeutralBg
                    }
                    val fg = when {
                        i == current -> Color.White
                        answered -> GreenDark
                        else -> Color(0xFF424242)
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                            .background(bg)
                            .then(
                                if (answered && i != current) Modifier.border(1.5.dp, GreenPrimary, androidx.compose.material3.MaterialTheme.shapes.small)
                                else Modifier
                            )
                            .clickable { index = i },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${i + 1}", color = fg, fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            // ردیف ۲: قبلی / بعدی / پایان
            BarRow {
                BarButton("→ قبلی", onClick = { index = current - 1 }, kind = BarKind.Outline, enabled = current > 0)
                BarButton("بعدی ←", onClick = { index = current + 1 }, kind = BarKind.Info, enabled = current < total - 1)
                BarButton("🏁 پایان", onClick = { askFinish = true })
            }
        }
    }

    if (askFinish) {
        val unanswered = total - answeredCount
        AlertDialog(
            onDismissRequest = { askFinish = false },
            title = { Text("پایان امتحان؟") },
            text = {
                Text(
                    if (unanswered > 0) "$unanswered سوال را بدون پاسخ گذاشته‌اید. بعد از پایان، پاسخ‌ها تغییر نمی‌کنند."
                    else "بعد از پایان، پاسخ‌ها تغییر نمی‌کنند."
                )
            },
            confirmButton = {
                TextButton(onClick = { finishNow() }) { Text("بله، پایان") }
            },
            dismissButton = { TextButton(onClick = { askFinish = false }) { Text("ادامهٔ امتحان") } }
        )
    }

    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            title = { Text("خروج از امتحان؟") },
            text = { Text("پاسخ‌های شما ذخیره می‌شود. از صفحهٔ اصلی می‌توانید ادامه دهید.") },
            confirmButton = {
                TextButton(onClick = {
                    askLeave = false
                    onFinish()
                }) { Text("خروج") }
            },
            dismissButton = { TextButton(onClick = { askLeave = false }) { Text("ماندن") } }
        )
    }
}

/** نتیجه و بررسی: پاسخ دانش‌آموز کنار پاسخ صحیح؛ هر سوال با دکمهٔ «درست / نادرست» قابل بررسی دستی است */
@Composable
private fun ExamResultView(
    questions: List<Question>,
    answers: Map<Int, String>,
    marks: Map<Int, Boolean>,
    result: StudentResult?,
    onMark: (Int, Boolean) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    // ۰ = همه، ۱ = بررسی‌نشده، ۲ = نادرست
    var filter by remember { mutableIntStateOf(0) }
    val total = questions.size
    val tally = SessionLogic.tally(total, marks)
    val percent = if (total == 0) 0 else tally.correct * 100 / total
    // رگه و هدف روزانه: پایان آزمون یک بار ثبت می‌شود و خلاصه‌اش زیر نمره می‌آید (مثل تمرین)
    val stats = remember { if (total > 0) StudyStats.record(context, total) else null }
    val shown = questions.indices.filter {
        when (filter) {
            1 -> marks[it] == null
            2 -> marks[it] == false
            else -> true
        }
    }
    val labels = listOf("همه ($total)", "⏳ بررسی‌نشده (${tally.pending})", "❌ نادرست (${tally.wrong})")

    Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GreenLight)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(Ds.spaceLg),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("پایان امتحان 🎉", color = GreenDark, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${tally.correct} از $total",
                            color = GreenDark,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text("$percent٪ درست", color = GreenDark, fontSize = Ds.fsTitle)
                        if (result != null) {
                            val ev = Evaluation(tally.correct, total, true)
                            Text(
                                "نمره: ${ResultLogic.scoreText(ev.score20)} از ۲۰  •  زمان: ${ResultLogic.durationText(result.durationSec)}",
                                color = GreenDark,
                                fontSize = Ds.fsTitle
                            )
                        }
                        if (tally.pending > 0) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "⏳ ${tally.pending} سوال بررسی نشده",
                                color = GreenDark,
                                fontSize = Ds.fsSmall,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
                if (stats != null) {
                    Spacer(Modifier.height(Ds.spaceSm))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { StreakResultChip(stats) }
                }
            }
            // (امتحان تمرینی برای خودِ دانش‌آموز است؛ ارسال نتیجه به معلم فقط در «امتحان بدون پاسخ» انجام می‌شود)
            if (shown.isEmpty()) {
                item { Text("موردی نیست.", color = Color.Gray, fontSize = Ds.fsBody) }
            }
            items(shown, key = { it }) { i ->
                ExamReviewCard(
                    modifier = Modifier.animateItem(),
                    number = i + 1,
                    question = questions[i],
                    given = givenText(questions[i], answers[i].orEmpty()),
                    mark = marks[i],
                    onMark = { ok -> onMark(i, ok) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        BottomBar {
            BarSegments(labels = labels, selected = filter, onSelect = { filter = it })
            BarRow {
                BarButton("🔁 امتحان دوباره", onClick = onRetry)
                BarButton("بازگشت", onClick = onBack, kind = BarKind.Outline)
            }
        }
    }
}

@Composable
private fun ExamReviewCard(
    number: Int,
    question: Question,
    given: String,
    mark: Boolean?,
    onMark: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when (mark) {
        true -> GreenLight
        false -> ExamRedLight
        null -> ExamAmberLight
    }
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = bg)) {
        Column(modifier = Modifier.padding(Ds.spaceLg)) {
            Text(
                "سوال $number" + when (mark) {
                    true -> "  ✅"
                    false -> "  ❌"
                    null -> "  ⏳ بررسی نشده"
                },
                color = Color.Black,
                fontSize = Ds.fsSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            RichText(text = question.displayText, color = Color.Black, fontSize = Ds.fsTitle, lineHeight = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text("پاسخ شما:", color = Color.DarkGray, fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold)
            Text(
                if (given.isBlank()) "— بی‌پاسخ —" else given,
                color = Color.Black,
                fontSize = Ds.fsTitle,
                lineHeight = 24.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("پاسخ صحیح:", color = GreenDark, fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold)
            RichText(text = question.answerText, color = GreenDark, fontSize = Ds.fsTitle, lineHeight = 24.sp)
            if (question.analysis.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                RichText(
                    text = "🔍 تحلیل: " + question.analysis,
                    color = ExamBlueText,
                    fontSize = Ds.fsBody,
                    lineHeight = 22.sp
                )
            }
            Spacer(Modifier.height(10.dp))
            // سوال تستی خودکار تصحیح می‌شود؛ دکمهٔ «درست/نادرست» فقط برای سوال تشریحی است
            if (!question.isTest) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onMark(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp).popOnSelect(mark == true),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mark == false) com.example.quizapp.ui.theme.NeutralBg else GreenPrimary,
                        contentColor = if (mark == false) com.example.quizapp.ui.theme.NeutralText else Color.White
                    )
                ) { Text("✅ درست", fontSize = Ds.fsBody) }
                Button(
                    onClick = { onMark(false) },
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp).shakeWhen(mark == false),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mark == true) com.example.quizapp.ui.theme.NeutralBg else ExamRed,
                        contentColor = if (mark == true) com.example.quizapp.ui.theme.NeutralText else Color.White
                    )
                ) { Text("❌ نادرست", fontSize = Ds.fsBody) }
            }
        }
    }
}

/** پاسخ دانش‌آموز برای نمایش در مرور: برای سوال تستی «شماره) متن گزینه» */
private fun givenText(q: Question, raw: String): String {
    if (!q.isTest) return raw
    val idx = raw.trim().toIntOrNull() ?: return ""
    return if (idx in q.options.indices) "${idx + 1}) ${q.options[idx]}" else ""
}

/** ارسال یک متن با منوی اشتراک‌گذاری (واتساپ، تلگرام، ایتا، بله...) */
internal fun shareTextMessage(context: Context, text: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

/** ارسال خودکار نتیجه به معلم (فقط وقتی آزمون با کد آنلاین گرفته شده است) */
@Composable
private fun OnlineSubmitStatus(result: StudentResult) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val available = remember(result.id) { com.example.quizapp.OnlineApi.canSubmit(context, result) }
    // ۰ = در حال ارسال، ۱ = ارسال شد، ۲ = ناموفق
    var state by remember(result.id) { mutableIntStateOf(0) }
    var error by remember(result.id) { mutableStateOf("") }
    var attempt by remember(result.id) { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(result.id, attempt, available) {
        if (available) {
            state = 0
            try {
                val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.example.quizapp.OnlineApi.submitResult(context, result)
                }
                state = if (ok) 1 else 2
            } catch (e: com.example.quizapp.OnlineException) {
                error = e.userMessage
                state = 2
            } catch (e: Exception) {
                error = "ارسال انجام نشد."
                state = 2
            }
        }
    }

    if (available) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when (state) {
                0 -> Text("⏳ در حال ارسال نتیجه به معلم...", fontSize = Ds.fsBody)
                1 -> Text("✅ نتیجه برای معلم ارسال شد.", color = GreenDark, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold)
                else -> {
                    Text("❌ $error", color = com.example.quizapp.ui.theme.Danger, fontSize = Ds.fsBody, lineHeight = 21.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { attempt += 1 },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("🔄 ارسال دوباره") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** گزینهٔ تستی: کارت گرد با شمارهٔ دایره‌ای؛ با انتخاب، رنگ و کادر نرم عوض می‌شود */
@Composable
private fun ExamOptionCard(number: Int, text: String, selected: Boolean, onClick: () -> Unit) {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Ds.radiusMd)
    val bg by animateColorAsState(if (selected) cs.primaryContainer else cs.surface, label = "optBg")
    val line by animateColorAsState(if (selected) cs.primary else cs.outlineVariant, label = "optLine")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(bg)
            .border(if (selected) Ds.borderSelected else Ds.borderThin, line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Ds.spaceMd)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(if (selected) cs.primary else cs.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (selected) "✓" else faInt(number),
                color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                fontSize = Ds.fsSmall,
                fontWeight = FontWeight.Bold
            )
        }
        // گزینه ممکن است فرمول داشته باشد (مثلاً ماتریس یا بردار)؛ لمس از روی فرمول رد می‌شود تا کلیکِ کارت کار کند
        RichText(text = text, color = cs.onSurface, fontSize = Ds.fsTitle, modifier = Modifier.weight(1f), touchable = false)
    }
}
