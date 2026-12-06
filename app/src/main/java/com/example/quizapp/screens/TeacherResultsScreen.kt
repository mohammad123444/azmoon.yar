package com.example.quizapp.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.SessionLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import com.example.quizapp.ExamSearch
import com.example.quizapp.ResultCodec
import com.example.quizapp.ResultLogic
import com.example.quizapp.PersianDate
import com.example.quizapp.ResultStore
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import com.example.quizapp.StudentResult
import com.example.quizapp.StoredResult
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

private val ResRed = com.example.quizapp.ui.theme.Danger
private val ResRedLight = com.example.quizapp.ui.theme.DangerLight

/**
 * پنل معلم — نتیجهٔ دانش‌آموزان در یک آزمون تستی.
 * دانش‌آموز «متن نتیجه» را می‌فرستد؛ معلم آن را اینجا وارد می‌کند، نمرهٔ خودکار را می‌بیند
 * و در صورت نیاز نمرهٔ دلخواه خودش را ثبت می‌کند.
 *
 * دو ورودی دارد: آزمونی که در کتاب است (TeacherResultsScreen) و یک «آزمون ارسال‌شده» (SentResultsScreen).
 * هر دو از همان ResultsPanel استفاده می‌کنند.
 */
@Composable
fun TeacherResultsScreen(
    books: List<Book>,
    bookName: String,
    examKey: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val exam = books.firstOrNull { it.name == bookName }?.exams?.firstOrNull { it.key == examKey }
    if (exam == null) {
        Column(modifier = Modifier.padding(16.dp)) {
            TextButton(onClick = onBack) { Text("→ بازگشت") }
            Text("این آزمون پیدا نشد (شاید حذف یا جابه‌جا شده است).")
        }
        return
    }
    val sentList = remember { SentStore.loadAll(context) }
    ResultsPanel(
        bookName = bookName,
        exam = exam,
        heading = "📊 نتایج: ${exam.title}",
        info = null,
        online = true,
        loadResults = { ResultStore.forExam(ResultStore.loadAll(context), bookName, exam, sentList) },
        belongs = { r -> ResultStore.forExam(listOf(StoredResult(r, 0L)), bookName, exam, sentList).isNotEmpty() },
        defaultDate = null,
        preferredClassId = null,
        footer = null,
        onBack = onBack
    )
}

/** نتیجه‌ها و نمره‌دهیِ یک «آزمون ارسال‌شده». onDeleted بعد از حذفِ رکورد (و نتیجه‌هایش) صدا زده می‌شود */
@Composable
fun SentResultsScreen(
    sentId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    val sent = remember(sentId) { SentStore.get(context, sentId) }
    if (sent == null) {
        Column(modifier = Modifier.padding(16.dp)) {
            TextButton(onClick = onBack) { Text("→ بازگشت") }
            Text("این ارسال پیدا نشد (شاید حذف شده است).")
        }
        return
    }
    val sentList = remember(sentId) { SentStore.loadAll(context) }
    var confirmDelete by remember { mutableStateOf(false) }
    ResultsPanel(
        bookName = sent.bookName,
        exam = sent.exam,
        heading = "📨 ${sent.title}",
        info = SentLogic.infoLine(sent),
        online = false,
        loadResults = { SentLogic.resultsFor(sent, ResultStore.loadAll(context), sentList) },
        belongs = { r -> SentLogic.owner(r, sentList)?.id == sent.id },
        defaultDate = PersianDate.format(sent.sentAt),
        preferredClassId = sent.classId.takeIf { it.isNotBlank() },
        footer = {
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("🗑 حذف این ارسال و نتیجه‌هایش", color = ResRed) }
        },
        onBack = onBack
    )
    if (confirmDelete) {
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "رکورد ارسالِ «${sent.title}» و همهٔ نتیجه‌های دانش‌آموزانِ آن حذف می‌شود و قابل بازگشت نیست. نمره‌هایی که در دفتر نمرات ثبت کرده‌اید دست‌نخورده می‌مانند.",
            onConfirm = {
                val ids = SentLogic.resultsFor(sent, ResultStore.loadAll(context), sentList).map { it.result.id }.toSet()
                ResultStore.removeAll(context, ids)
                SentStore.remove(context, sent.id)
                confirmDelete = false
                onDeleted()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun ResultsPanel(
    bookName: String,
    exam: Exam,
    heading: String,
    info: String?,
    online: Boolean,
    loadResults: () -> List<StoredResult>,
    belongs: (StudentResult) -> Boolean,
    defaultDate: String?,
    preferredClassId: String?,
    footer: (@Composable () -> Unit)?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var pasteText by remember { mutableStateOf("") }
    var pasteMessage by remember { mutableStateOf<String?>(null) }
    var pasteOk by remember { mutableStateOf(true) }
    var deleteTarget by remember { mutableStateOf<StoredResult?>(null) }
    var showManual by remember { mutableStateOf(!(online && OnlineApi.configured)) }
    var regEntries by remember { mutableStateOf<List<Pair<String, Double>>?>(null) }

    val results = remember(tick, exam) {
        loadResults().sortedBy { ExamSearch.normalize(it.result.studentName) }
    }

    fun effective(s: StoredResult): Double =
        s.scoreOverride ?: ResultLogic.evaluate(s.result, exam, s.qScores).score20

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("→ بازگشت") }
        Text("کتاب: $bookName", color = Color.Gray)
        Text(heading, style = MaterialTheme.typography.headlineSmall)
        if (info != null) Text(info, color = Color.Gray, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(6.dp))
        if (results.isEmpty()) {
            Text("هنوز نتیجه‌ای وارد نشده است.", color = Color.Gray)
        } else {
            val avg = results.map { effective(it) }.average()
            Text(
                "${results.size} نتیجه • میانگین نمره: ${ResultLogic.scoreText(Math.round(avg * 100.0) / 100.0)} از ۲۰",
                fontSize = 15.sp
            )
        }
        Spacer(Modifier.height(12.dp))

        if (online) {
            OnlineCard(bookName = bookName, exam = exam, onFetched = { tick++ })
            Spacer(Modifier.height(16.dp))
        }

        // ---- ورود دستی نتیجه (راه پشتیبان، وقتی نتیجه با پیام‌رسان رسیده) ----
        TextButton(onClick = { showManual = !showManual }) {
            Text(if (showManual) "▲ پنهان کردن" else "▼ ورود دستی نتیجه (نتیجه‌ای که با پیام رسیده)")
        }
        if (showManual) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("📥 افزودن نتیجهٔ دانش‌آموز", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    "پیامی که دانش‌آموز فرستاده را کپی کنید و اینجا بچسبانید. ارسال دوباره‌اش نتیجهٔ تکراری نمی‌سازد.",
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip
                        val pasted = if (clip != null && clip.itemCount > 0) {
                            clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
                        } else ""
                        if (pasted.isBlank()) {
                            Toast.makeText(context, "چیزی کپی نشده است", Toast.LENGTH_SHORT).show()
                        } else {
                            pasteText = pasted
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("📋 چسباندن از کلیپ‌بورد") }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("متن نتیجه") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val msg = pasteMessage
                if (msg != null) {
                    Text(
                        (if (pasteOk) "✅ " else "❌ ") + msg,
                        color = if (pasteOk) GreenDark else ResRed,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = {
                        val r = ResultCodec.fromText(pasteText)
                        if (r == null) {
                            pasteOk = false
                            pasteMessage = "این متن، نتیجهٔ آزمون‌یار نیست یا ناقص کپی شده. از دانش‌آموز بخواهید دوباره بفرستد."
                        } else {
                            val isNew = ResultStore.add(context, r)
                            val sameExam = belongs(r)
                            pasteOk = sameExam
                            pasteMessage = if (!sameExam) {
                                "ذخیره شد، اما مربوط به آزمون «${r.examTitle}» است، نه این آزمون."
                            } else if (isNew) {
                                "نتیجهٔ ${r.studentName} اضافه شد."
                            } else {
                                "نتیجهٔ ${r.studentName} قبلاً وارد شده بود؛ تکراری ثبت نشد."
                            }
                            if (sameExam) pasteText = ""
                            tick++
                        }
                    },
                    enabled = pasteText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("افزودن نتیجه", fontSize = 16.sp) }
            }
        }
        Spacer(Modifier.height(16.dp))

        }
        Spacer(Modifier.height(8.dp))

        if (results.isNotEmpty()) {
            Button(
                onClick = { regEntries = results.map { it.result.studentName to effective(it) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { Text("📒 ثبت همهٔ نمره‌ها در دفتر نمرات") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val lines = results.joinToString("\n") { s ->
                        "${s.result.studentName}: ${ResultLogic.scoreText(effective(s))}"
                    }
                    copyToClipboard(context, "نمرات «${exam.title}» (از ۲۰)\n$lines")
                    Toast.makeText(context, "فهرست نمرات کپی شد", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("📋 کپی فهرست نمرات") }
            Spacer(Modifier.height(12.dp))
        }

        results.forEach { s ->
            ResultCard(
                stored = s,
                exam = exam,
                onScore = { value ->
                    ResultStore.setScore(context, s.result.id, value)
                    tick++
                },
                onDelete = { deleteTarget = s },
                onRegister = { v -> regEntries = listOf(s.result.studentName to v) },
                onQScores = { m ->
                    ResultStore.setQScores(context, s.result.id, m)
                    tick++
                }
            )
            Spacer(Modifier.height(10.dp))
        }
        if (footer != null) {
            Spacer(Modifier.height(6.dp))
            footer()
        }
        Spacer(Modifier.height(16.dp))
    }

    regEntries?.let { list ->
        RegisterGradeDialog(
            entries = list, defaultTitle = exam.title,
            defaultDate = defaultDate, preferredClassId = preferredClassId,
            onDismiss = { regEntries = null }
        )
    }

    val deleting = deleteTarget
    if (deleting != null) {
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "نتیجهٔ «${deleting.result.studentName}» حذف می‌شود و قابل بازگشت نیست.",
            onConfirm = {
                ResultStore.remove(context, deleting.result.id)
                deleteTarget = null
                tick++
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ResultCard(
    stored: StoredResult,
    exam: Exam,
    onScore: (Double?) -> Unit,
    onDelete: () -> Unit,
    onRegister: (Double) -> Unit,
    onQScores: (Map<Int, Double>) -> Unit
) {
    val context = LocalContext.current
    val r = stored.result
    val ev = ResultLogic.evaluate(r, exam, stored.qScores)
    val auto = ev.score20
    val shown = stored.scoreOverride ?: auto
    var scoreText by remember(r.id, stored.scoreOverride, auto) { mutableStateOf(ResultLogic.scoreText(shown)) }
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = if (ev.fromExam) GreenLight else ResRedLight)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(r.studentName, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
                (if (exam.questions.any { !it.isTest } || exam.questions.any { it.points > 0.0 })
                    "نمره: ${ResultLogic.scoreText(Math.round(ev.earned * 100.0) / 100.0)} از ${ResultLogic.scoreText(Math.round(ev.max * 100.0) / 100.0)} (${ev.percent}٪)"
                else "درست: ${ev.correct} از ${ev.total} (${ev.percent}٪)") +
                    " • زمان: ${ResultLogic.durationText(r.durationSec)}" +
                    (if (r.timeLimitMin > 0) " از ${r.timeLimitMin} دقیقه" else ""),
                color = Color.Black,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            if (ev.changed > 0) {
                Text(
                    "⚠️ ${ev.changed} سوال بعد از ارسال تغییر کرده یا حذف شده و در نمره حساب نشد (ویرایشِ پاسخ‌نامه یا نمره مشکلی ایجاد نمی‌کند).",
                    color = ResRed, fontSize = 12.sp, lineHeight = 18.sp
                )
            }
            if (ev.ungraded > 0) {
                Text(
                    "✍️ ${ev.ungraded} سوال تشریحی هنوز نمره ندارد؛ «دیدن پاسخ‌ها» را بزنید.",
                    color = ResRed, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
            if (!ev.fromExam) {
                Text(
                    "⚠️ آزمون بعد از ارسال تغییر کرده؛ عددِ اعلام‌شدهٔ دانش‌آموز نشان داده می‌شود و جزئیات پاسخ‌ها در دسترس نیست.",
                    color = ResRed,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { scoreText = it.take(6) },
                    label = { Text("نمره (از ۲۰)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val v = ResultLogic.parseScore(scoreText)
                        if (v == null) {
                            Toast.makeText(context, "نمره باید عددی بین ۰ تا ۱۰۰ باشد", Toast.LENGTH_SHORT).show()
                        } else {
                            // نمرهٔ برابر با نمرهٔ خودکار، «دستی» حساب نمی‌شود
                            onScore(if (Math.abs(v - auto) < 0.005) null else v)
                            // نمره فقط در همین فهرست نمی‌ماند: بلافاصله پنجرهٔ «ثبت در دفتر نمرات» باز می‌شود
                            onRegister(v)
                        }
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("ثبت در دفتر") }
            }
            Text(
                if (stored.scoreOverride != null) "نمرهٔ دستی شما ثبت شده • نمرهٔ خودکار: ${ResultLogic.scoreText(auto)}"
                else "نمرهٔ خودکار: ${ResultLogic.scoreText(auto)}",
                color = Color.DarkGray,
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (ev.fromExam) {
                    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "▲ پنهان کردن پاسخ‌ها" else "▼ دیدن پاسخ‌ها") }
                }
                TextButton(onClick = { onRegister(ResultLogic.parseScore(scoreText) ?: shown) }) { Text("📒 ثبت در دفتر") }
                TextButton(onClick = onDelete) { Text("🗑 حذف", color = ResRed) }
            }

            if (expanded && ev.fromExam) {
                // نمرهٔ سوال‌های تشریحی: تغییرها همین‌جا نگه داشته می‌شود و با «ذخیرهٔ نمرهٔ سوال‌ها» اعمال می‌شود
                var draft by remember(r.id, stored.qScores) { mutableStateOf(stored.qScores) }
                var dirty by remember(r.id, stored.qScores) { mutableStateOf(false) }
                val resolved = ResultLogic.resolve(r, exam)
                for (i in r.order.indices) {
                    val q = resolved?.get(i)
                    if (q == null) {
                        Text(
                            "⚠️ ${i + 1}. این سوال بعد از ارسال تغییر کرده یا حذف شده و در نمره حساب نشد.",
                            color = ResRed, fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        continue
                    }
                    val w = q.weight
                    if (q.isTest) {
                        val chosen = r.chosen[i]
                        val ok = chosen == q.correct
                        val given = if (chosen in q.options.indices) "${chosen + 1}) ${q.options[chosen]}" else "بی‌پاسخ"
                        Text(
                            (if (ok) "✅ " else "❌ ") + "${i + 1}. " + q.q,
                            color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp
                        )
                        Text(
                            "پاسخ دانش‌آموز: $given" + if (ok) "" else "  |  درست: ${q.answerText}",
                            color = Color.DarkGray, fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(6.dp))
                    } else {
                        val answer = r.textAt(i)
                        val cur = draft[i]
                        var fieldText by remember(r.id, i, stored.qScores) {
                            mutableStateOf(stored.qScores[i]?.let { ResultLogic.scoreText(it) } ?: "")
                        }
                        Text(
                            "✍️ ${i + 1}. " + q.q + "  (${ResultLogic.scoreText(w)} نمره)",
                            color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp
                        )
                        Text(
                            "پاسخ دانش‌آموز: " + answer.ifBlank { "بی‌پاسخ" },
                            color = Color.DarkGray, fontSize = 12.sp, lineHeight = 18.sp
                        )
                        if (q.a.isNotBlank()) {
                            Text("پاسخ شما: ${q.a}", color = GreenDark, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = fieldText,
                                onValueChange = { t ->
                                    fieldText = t.take(6)
                                    val v = ResultLogic.parseScore(t)
                                    draft = if (v == null) draft - i else draft + (i to v.coerceAtMost(w))
                                    dirty = true
                                },
                                label = { Text("نمره از ${ResultLogic.scoreText(w)}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                fieldText = ResultLogic.scoreText(w); draft = draft + (i to w); dirty = true
                            }) { Text("✔ تأیید") }
                            TextButton(onClick = {
                                val half = Math.round(w / 2.0 * 100.0) / 100.0
                                fieldText = ResultLogic.scoreText(half); draft = draft + (i to half); dirty = true
                            }) { Text("½") }
                            TextButton(onClick = {
                                fieldText = "0"; draft = draft + (i to 0.0); dirty = true
                            }) { Text("۰") }
                        }
                        if (cur != null && cur > w) {
                            Text("بیشتر از نمرهٔ سوال است؛ برابر نمرهٔ سوال حساب می‌شود.", color = ResRed, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                if (exam.questions.any { !it.isTest }) {
                    Button(
                        onClick = {
                            // سوال تشریحیِ بدون پاسخ و بدون نمره، صفر حساب می‌شود
                            val full = draft.toMutableMap()
                            for (i in r.order.indices) {
                                val q = resolved?.get(i) ?: continue
                                if (!q.isTest && full[i] == null && r.textAt(i).isBlank()) full[i] = 0.0
                            }
                            onQScores(full)
                            dirty = false
                        },
                        enabled = dirty,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("ذخیرهٔ نمرهٔ سوال‌ها و محاسبهٔ نمرهٔ کل") }
                }
            }
        }
    }
}

/** انتشار آنلاین آزمون (کد ۶ نویسه‌ای) و دریافت خودکار نتیجه‌ها از سرور */
@Composable
private fun OnlineCard(bookName: String, exam: Exam, onFetched: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fp = remember(exam) { SessionLogic.fingerprint(exam) }
    var code by remember(fp) { mutableStateOf(OnlineApi.codeFor(context, fp)) }
    var account by remember { mutableStateOf(OnlineApi.account(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!OnlineApi.configured || account == null) {
            TeacherAccountCard(onChanged = { account = it })
        }
        if (OnlineApi.configured && account != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = GreenLight)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("🌐 ارسال آنلاین به دانش‌آموزان", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    val c = code
                    if (c == null) {
                        Text(
                            "آزمون را منتشر کنید تا یک کد کوتاه ساخته شود. دانش‌آموز فقط کد را وارد می‌کند و نتیجه‌اش خودکار برای شما می‌آید.",
                            color = Color.Black,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = null
                                    try {
                                        code = withContext(Dispatchers.IO) { OnlineApi.publish(context, bookName, exam) }
                                        ok = true
                                        message = "آزمون منتشر شد."
                                    } catch (e: OnlineException) {
                                        ok = false
                                        message = e.userMessage
                                    } catch (e: Exception) {
                                        ok = false
                                        message = "انتشار انجام نشد. دوباره امتحان کنید."
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                        ) { Text(if (busy) "صبر کنید..." else "🌐 انتشار آنلاین و ساخت کد", fontSize = 16.sp) }
                    } else {
                        Text("کد آزمون:", color = Color.Black, fontSize = 13.sp)
                        Text(c, color = GreenDark, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                shareTextMessage(
                                    context,
                                    OnlineApi.shareMessage(exam.title, exam.questions.size, exam.timeLimitMin, OnlineApi.linkFor(c), c),
                                    "ارسال کد آزمون"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                        ) { Text("📤 ارسال کد به دانش‌آموزان", fontSize = 16.sp) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = null
                                    try {
                                        val f = withContext(Dispatchers.IO) { OnlineApi.fetchResults(context, exam) }
                                        ok = true
                                        message = if (f.total == 0) "هنوز کسی نتیجه نفرستاده است."
                                        else "${f.total} نتیجه روی سرور هست؛ ${f.added} مورد تازه اضافه شد."
                                        onFetched()
                                    } catch (e: OnlineException) {
                                        ok = false
                                        message = e.userMessage
                                    } catch (e: Exception) {
                                        ok = false
                                        message = "دریافت نتیجه‌ها انجام نشد."
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        ) { Text(if (busy) "صبر کنید..." else "🔄 دریافت نتیجه‌ها", fontSize = 16.sp) }
                    }
                    val msg = message
                    if (msg != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            (if (ok) "✅ " else "❌ ") + msg,
                            color = if (ok) GreenDark else ResRed,
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                    }
                }
            }
        }
    }
}
