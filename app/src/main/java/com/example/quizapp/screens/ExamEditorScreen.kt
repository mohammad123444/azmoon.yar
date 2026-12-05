package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.PersianDate
import com.example.quizapp.ExamStore
import com.example.quizapp.ExamText
import com.example.quizapp.OptionParser
import com.example.quizapp.Question
import com.example.quizapp.QuestionParser
import com.example.quizapp.ui.theme.GreenPrimary

/** پنل مدیریت — مرحلهٔ ۳: افزودن یا ویرایش آزمون (نام، سوال‌ها، پاسخ‌ها) */
@Composable
fun ExamEditorScreen(
    books: List<Book>,
    bookName: String,
    chapter: String,
    originalKey: String?,
    onBooksChange: (List<Book>) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val book = books.firstOrNull { it.name == bookName }
    val original = book?.exams?.firstOrNull { it.key == originalKey }

    var title by rememberSaveable(originalKey) { mutableStateOf(original?.title ?: "") }
    // آزمون تازه: تا وقتی نام را خودتان دست نزده‌اید، نام پیش‌فرض (تستی ۱، تشریحی ۲، ...) خودکار نوشته می‌شود
    var titleEdited by rememberSaveable(originalKey) { mutableStateOf(originalKey != null) }
    var questionsText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numbered(it.questions.map { q -> OptionParser.editorQuestionText(q) }) } ?: "")
    }
    var answersText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numbered(it.questions.map { q -> OptionParser.editorAnswerText(q) }) } ?: "")
    }

    var analysisText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numberedSparse(it.questions.map { q -> q.analysis }) } ?: "")
    }

    // پیش‌نمایش پیش‌فرض بسته است
    var showPreview by rememberSaveable { mutableStateOf(false) }
    var reviewAll by rememberSaveable { mutableStateOf(false) }

    val questionItems = QuestionParser.parseItems(questionsText)
    // خط‌های یادداشتِ پایان پاسخ‌ها («تکمیل‌شده توسط هوش مصنوعی: ...»، «مغایرت: ...») جزو پاسخ‌ها حساب نمی‌شوند
    val answerSplit = com.example.quizapp.AiReply.splitNotes(answersText)
    val aiNotes = answerSplit.second
    val answerItems = QuestionParser.parseItems(answerSplit.first, compact = true)
    // جفت‌کردن بر اساس شماره: پاسخ n فقط به سوال n وصل می‌شود
    val pairing = QuestionParser.pair(questionItems, answerItems)
    val pairs = pairing.pairs
    val pairError = pairing.error
    // پاسخ تحلیلی اختیاری: به شمارهٔ سوال وصل می‌شود
    val aligned = QuestionParser.alignOptional(questionItems, QuestionParser.parseItems(analysisText))
    val analysisError = aligned.error

    // سوالِ دارای چهار گزینه (الف ب ج د / A B C D / 1 2 3 4) که پاسخش مشخص باشد «تستی» می‌شود؛ بقیه تشریحی‌اند
    val built = pairs.map { (q, a) -> OptionParser.build(q, a) }
    val testCount = built.count { it.isTest }

    // نام پیش‌فرض بر اساس نوع سوال‌ها و شمارهٔ آزمون‌های ثبت‌شدهٔ همین فصل
    val kindName = when {
        built.isEmpty() -> ""
        built.all { it.isTest } -> "تستی"
        built.none { it.isTest } -> "تشریحی"
        else -> "تستی تشریحی"
    }
    val autoTitle = if (kindName.isEmpty()) "" else kindName + " " + persianDigits(nextExamNumber(book, chapter, kindName))
    LaunchedEffect(autoTitle) {
        if (!titleEdited && autoTitle.isNotEmpty()) title = autoTitle
    }
    val effTitle = title.trim().ifBlank { autoTitle }
    val canSave = effTitle.isNotBlank() && pairs.isNotEmpty() && pairError == null && analysisError == null
    val unresolvedCount = built.count { it.unresolved }
    val errTone = com.example.quizapp.ui.theme.Tones.error()
    val warnTone = com.example.quizapp.ui.theme.Tones.warn()
    val okTone = com.example.quizapp.ui.theme.Tones.success()

    // مواردِ مشکوک برای «بررسی پیش از ذخیره»: شمارهٔ سوال ← فهرست برچسب‌ها
    val aiNums = aiNotes.filter { it.kind == "ai" }.flatMap { it.numbers }.toSet()
    val mismatchNums = aiNotes.filter { it.kind == "mismatch" }.flatMap { it.numbers }.toSet()
    fun numOf(i: Int): Int = questionItems.getOrNull(i)?.number ?: (i + 1)
    val flagged = built.mapIndexedNotNull { i, b ->
        val n = numOf(i)
        val tags = mutableListOf<String>()
        if ((listOf(b.stem, b.answer) + b.options).any { it.contains("[؟]") || it.contains("[?]") }) tags.add("❓ ناخوانا ([؟])")
        if (n in aiNums) tags.add("🤖 پاسخ را هوش مصنوعی نوشته")
        if (n in mismatchNums) tags.add("≠ مغایرت با پاسخ دست‌نویس")
        if (b.unresolved) tags.add("گزینه به پاسخ وصل نشد")
        if (tags.isEmpty()) null else n to tags
    }

    // فرمول نامطمئن ([؟] که هوش مصنوعی گذاشته) یا ناتمام ($ بدون جفت، آکولاد ناقص): شمارهٔ سوال‌ها
    val formulaIssues = remember(built.map { it.stem + it.options.joinToString() + it.answer }) {
        built.mapIndexedNotNull { i, b ->
            val parts = listOf(b.stem, b.answer) + b.options
            val bad = parts.any { it.contains("[؟]") || it.contains("[?]") || com.example.quizapp.MathText.brokenFormula(it) }
            if (bad) i + 1 else null
        }
    }

    // هشدار سوال تکراری: با سوال‌های ثبت‌شدهٔ همین فصل و میان سوال‌های تازه مقایسه می‌شود
    val dupHits = remember(built.map { it.stem }, book, chapter, originalKey) {
        com.example.quizapp.DuplicateCheck.find(book, chapter, originalKey, built.map { it.stem })
    }

    // اگر جواب هوش مصنوعی از قبل کپی شده، پیشنهاد چسباندن با یک لمس
    var clipSuggestion by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (originalKey == null && questionsText.isBlank()) {
            try {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val raw = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (raw.isNotBlank() && com.example.quizapp.AiReply.place(raw, "", "", "") != null) clipSuggestion = true
            } catch (e: Exception) { }
        }
    }

    // تاریخ بارگذاری: سوالی که قبلاً ذخیره شده تاریخ خودش را نگه می‌دارد، سوال تازه «جدید» است
    fun savedDate(q: String): Long? = original?.questions?.firstOrNull { it.q == q }?.addedAt

    // چسباندن جواب هوش مصنوعی از کلیپ‌بورد در کادرهای سوال/پاسخ/تحلیل
    fun pasteAi() {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val raw = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        val placement = if (raw.isBlank()) null
        else com.example.quizapp.AiReply.place(raw, questionsText, answersText, analysisText)
        if (placement == null) {
            Toast.makeText(
                context,
                if (raw.isBlank()) "چیزی کپی نشده است؛ جواب هوش مصنوعی را کپی کنید و دوباره بزنید"
                else "بخش سوال/پاسخ در متن کپی‌شده پیدا نشد (یا هر سه کادر پر است)",
                Toast.LENGTH_LONG
            ).show()
        } else {
            questionsText = placement.questions
            answersText = placement.answers
            analysisText = placement.analysis
            Toast.makeText(
                context,
                "جایگذاری شد: " + placement.placed.joinToString("، ") { com.example.quizapp.AiReply.label(it) },
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // آمدن از پیشنهاد «جواب هوش مصنوعی آماده است»: جواب خودکار چسبانده می‌شود
    LaunchedEffect(Unit) {
        if (com.example.quizapp.PendingAi.autoPaste) {
            com.example.quizapp.PendingAi.autoPaste = false
            if (originalKey == null && questionsText.isBlank()) pasteAi()
        }
    }

    // دریافت یک بخش از کلیپ‌بورد (سوال، پاسخ یا پاسخ تحلیلی) و گذاشتن آن فقط در کادر همان بخش
    fun fetchPart(kind: com.example.quizapp.AiKind) {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val raw = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        val chunks = com.example.quizapp.AiReply.split(raw)
        if (chunks.isEmpty()) {
            Toast.makeText(context, "چیزی کپی نشده است؛ متن را کپی کنید و دوباره بزنید", Toast.LENGTH_LONG).show()
            return
        }
        val order = listOf(com.example.quizapp.AiKind.QUESTIONS, com.example.quizapp.AiKind.ANSWERS, com.example.quizapp.AiKind.ANALYSIS)
        val text = (chunks.firstOrNull { (it.kind ?: com.example.quizapp.AiReply.classify(it.text)) == kind }
            ?: if (chunks.size == 1) chunks[0] else chunks.getOrNull(order.indexOf(kind)) ?: chunks[0]).text
        when (kind) {
            com.example.quizapp.AiKind.QUESTIONS -> questionsText = text
            com.example.quizapp.AiKind.ANSWERS -> answersText = text
            com.example.quizapp.AiKind.ANALYSIS -> analysisText = text
        }
        Toast.makeText(context, com.example.quizapp.AiReply.label(kind) + " دریافت شد", Toast.LENGTH_SHORT).show()
    }

    // ذخیرهٔ آزمون؛ هم دکمهٔ بالا و هم دکمهٔ پایین صفحه از همین استفاده می‌کنند
    fun saveExam() {
        val newTitle = effTitle
        val newKey = Exam.keyOf(chapter, newTitle)
        val duplicate = book?.exams?.any { it.key == newKey && it.key != originalKey } == true
        if (duplicate) {
            Toast.makeText(context, "آزمونی با این نام در این فصل هست", Toast.LENGTH_LONG).show()
        } else {
            val now = System.currentTimeMillis()
            val exam = Exam(
                newTitle,
                built.mapIndexed { i, bq ->
                    Question(
                        bq.stem,
                        bq.answer,
                        savedDate(bq.stem) ?: now,
                        aligned.values.getOrElse(i) { "" },
                        if (bq.isTest) bq.options else emptyList(),
                        if (bq.isTest) bq.correct else -1
                    )
                },
                chapter = chapter
            )
            onBooksChange(ExamStore.saveExam(books, bookName, originalKey, exam))
            Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
            onDone()
        }
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("→ بازگشت") }
        Text(
            if (chapter.isBlank()) "کتاب: $bookName" else "کتاب: $bookName — فصل: $chapter",
            color = MaterialTheme.colorScheme.outline
        )
        TitleText(
            title = if (originalKey == null) "افزودن آزمون" else "ویرایش آزمون"
        )
        Spacer(Modifier.height(10.dp))

        // دکمه‌های دریافت: تا وقتی کادرشان خالی است سبز؛ پر که شد به رنگ پس‌زمینه برمی‌گردند
        @Composable
        fun RowScope.FetchButton(label: String, kind: com.example.quizapp.AiKind, filled: Boolean) {
            Button(
                onClick = { fetchPart(kind) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                border = if (filled) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (filled) MaterialTheme.colorScheme.background else GreenPrimary,
                    contentColor = if (filled) MaterialTheme.colorScheme.onBackground else Color.White
                )
            ) {
                Text(label, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FetchButton("📥 دریافت سوال", com.example.quizapp.AiKind.QUESTIONS, questionsText.isNotBlank())
            FetchButton("📥 دریافت پاسخ", com.example.quizapp.AiKind.ANSWERS, answersText.isNotBlank())
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FetchButton("📥 دریافت پاسخ تحلیلی", com.example.quizapp.AiKind.ANALYSIS, analysisText.isNotBlank())
            Button(
                onClick = { saveExam() },
                enabled = canSave,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { Text("💾 ذخیره", fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.Medium) }
        }
        if (!canSave) {
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    pairs.isEmpty() -> "برای ذخیره: سوال‌ها و پاسخ‌ها را بچسبانید."
                    pairError != null || analysisError != null -> "برای ذخیره: خطای قرمزِ پایین را برطرف کنید."
                    else -> "برای ذخیره: نام آزمون را بنویسید."
                },
                fontSize = 12.sp, color = MaterialTheme.colorScheme.outline
            )
        }
        if (formulaIssues.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = errTone.container)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "❗ فرمول سوال ${formulaIssues.take(8).joinToString("، ")}" +
                            (if (formulaIssues.size > 8) " و ${formulaIssues.size - 8} مورد دیگر" else "") + " را بررسی کنید",
                        fontWeight = FontWeight.Bold, fontSize = 14.sp, color = errTone.content
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "هوش مصنوعی در خواندن آن مطمئن نبوده ([؟]) یا فرمول ناتمام است. در پیش‌نمایش پایین ببینید و با کتاب مقایسه کنید؛ بعد [؟] را پاک کنید.",
                        fontSize = 12.sp, lineHeight = 18.sp, color = errTone.content
                    )
                }
            }
        }
        if (dupHits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = warnTone.container)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "⚠️ ${dupHits.size} سوال شبیه سوال‌های قبلی است",
                        fontWeight = FontWeight.Bold, fontSize = 14.sp, color = warnTone.content
                    )
                    dupHits.take(3).forEach { h ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "سوال ${h.number} ≈ «${h.similar.replace("\n", " ").take(45)}» (${h.where})",
                            fontSize = 12.sp, lineHeight = 18.sp, color = warnTone.content
                        )
                    }
                    if (dupHits.size > 3) {
                        Text("و ${dupHits.size - 3} مورد دیگر", fontSize = 12.sp, color = warnTone.content)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("فقط هشدار است؛ اگر عمدی است ذخیره کنید.", fontSize = 11.sp, color = warnTone.content)
                }
            }
        }
        if (built.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val okColor = flagged.isEmpty() && pairError == null
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (okColor) okTone.container else warnTone.container)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("🔎 بررسی پیش از ذخیره", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${built.size} سوال  •  تستی: $testCount  •  تشریحی: ${built.size - testCount}  •  پاسخ: ${answerItems.size}",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface
                    )
                    if (questionItems.size != answerItems.size) {
                        Text(
                            "⚠️ تعداد سوال‌ها (${questionItems.size}) با تعداد پاسخ‌ها (${answerItems.size}) برابر نیست.",
                            fontSize = 12.sp, lineHeight = 18.sp, color = errTone.content
                        )
                    }
                    if (flagged.isEmpty()) {
                        if (pairError == null) Text("✅ مورد مشکوکی پیدا نشد.", fontSize = 12.sp, color = okTone.content)
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text("این سوال‌ها را با فایل اصلی مقایسه کنید:", fontSize = 12.sp, color = warnTone.content)
                        flagged.take(15).forEach { (n, tags) ->
                            Text("• سوال $n: " + tags.joinToString(" · "), fontSize = 12.sp, lineHeight = 18.sp, color = warnTone.content)
                        }
                        if (flagged.size > 15) Text("و ${flagged.size - 15} مورد دیگر", fontSize = 12.sp, color = warnTone.content)
                    }
                    TextButton(onClick = { reviewAll = !reviewAll }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(if (reviewAll) "▲ بستن فهرست سوال‌ها" else "▼ دیدن فهرست کوتاه همهٔ سوال‌ها و پاسخ‌ها", fontSize = 12.sp)
                    }
                    if (reviewAll) {
                        built.forEachIndexed { i, b ->
                            val ans = if (b.isTest && b.correct in b.options.indices) b.options[b.correct] else b.answer
                            Text(
                                "${numOf(i)}. " + b.stem.replace("\n", " ").take(70) + " ← " + ans.replace("\n", " ").take(40),
                                fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        if (originalKey == null && questionsText.isBlank() && answersText.isBlank()) {
            Spacer(Modifier.height(8.dp))
            EditorCard("راهنما: ساخت آزمون با هوش مصنوعی") { AiFlowGuide(current = 4) }
        }
        Spacer(Modifier.height(12.dp))

        EditorCard("سوال، پاسخ و پاسخ تحلیلی") {
            OutlinedTextField(
                value = questionsText,
                onValueChange = { questionsText = it },
                label = { Text("همهٔ سوال‌ها") },
                minLines = 6,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = answersText,
                onValueChange = { answersText = it },
                label = { Text("همهٔ پاسخ‌ها") },
                minLines = 6,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = analysisText,
                onValueChange = { analysisText = it },
                label = { Text("پاسخ‌های تحلیلی (اختیاری)") },
                supportingText = { Text("هر تحلیل با شمارهٔ سوالش شروع شود.") },
                minLines = 4,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        EditorCard("نام آزمون") {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleEdited = true },
                label = { Text("نام آزمون (خودکار؛ هر چه خواستید بنویسید)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { saveExam() },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GreenPrimary,
                contentColor = Color.White
            )
        ) {
            Text("💾 ذخیره", fontSize = 18.sp)
        }
        Spacer(Modifier.height(12.dp))

        // خلاصهٔ وضعیت: سبز اگر درست است، قرمز اگر خطا دارد
        val hasError = pairError != null || analysisError != null
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (hasError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                val fg = if (hasError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                Text(
                    "سوال: ${questionItems.size}  •  پاسخ: ${answerItems.size}" +
                        if (pairs.isNotEmpty()) "  •  تستی: $testCount  •  تشریحی: ${pairs.size - testCount}" else "",
                    color = fg,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                )
                if (pairError != null) Text(pairError, color = fg, fontSize = 13.sp)
                if (analysisError != null) Text(analysisError, color = fg, fontSize = 13.sp)
                if (unresolvedCount > 0) {
                    Text(
                        "⚠️ در $unresolvedCount سوال گزینه هست ولی پاسخ به یکی از گزینه‌ها وصل نشد (مثلاً «ب»)؛ این سوال‌ها تشریحی ذخیره می‌شوند.",
                        color = fg,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // پیش‌نمایش تاشو: با زدن روی سرِ کادر باز و بسته می‌شود
        if (pairs.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPreview = !showPreview }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "👁 پیش‌نمایش (${built.size} سوال)",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(if (showPreview) "▲" else "▼", color = MaterialTheme.colorScheme.outline)
                    }
                    if (showPreview) {
                        Column(
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "بررسی کنید پاسخ زیر هر سوال، پاسخ همان سوال باشد.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            built.forEachIndexed { i, bq ->
                                val date = savedDate(bq.stem)
                                val note = aligned.values.getOrElse(i) { "" }
                                val onCard = MaterialTheme.colorScheme.onSurface
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        RichText("${i + 1}. ${bq.stem}", onCard, 14.sp)
                                        Spacer(Modifier.height(4.dp))
                                        if (bq.isTest) {
                                            bq.options.forEachIndexed { oi, o ->
                                                RichText(
                                                    (if (oi == bq.correct) "✔ " else "   ") + "${OptionParser.label(oi)}) $o",
                                                    if (oi == bq.correct) GreenPrimary else onCard,
                                                    13.sp
                                                )
                                            }
                                            Text("نوع: تستی", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                                        } else {
                                            RichText("پاسخ: ${bq.answer}", GreenPrimary, 14.sp)
                                            Text("نوع: تشریحی", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                                        }
                                        if (note.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            RichText("🔍 تحلیل: $note", MaterialTheme.colorScheme.tertiary, 13.sp)
                                        }
                                        if (date != null) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "📅 تاریخ بارگذاری: " + PersianDate.format(date),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

    }
}

/** کادرِ بخش‌بندی‌شدهٔ ویرایشگر: عنوان کوچک و محتوا، با رنگ‌های پوسته */
@Composable
private fun EditorCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}


private fun persianDigits(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

/** شمارهٔ بعدیِ آزمونی که نامش «<نوع> <عدد>» است، میان آزمون‌های ثبت‌شدهٔ همین فصل (ارقام فارسی یا لاتین) */
private fun nextExamNumber(book: Book?, chapter: String, kind: String): Int {
    val re = Regex("^" + Regex.escape(kind) + "\\s+([0-9۰-۹]+)$")
    val max = book?.exams.orEmpty().filter { it.chapter == chapter }.mapNotNull { e ->
        re.find(e.title.trim())?.groupValues?.get(1)
            ?.map { if (it in '۰'..'۹') '0' + (it - '۰') else it }?.joinToString("")?.toIntOrNull()
    }.maxOrNull() ?: 0
    return max + 1
}
