package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

    val questionItems = QuestionParser.parseItems(questionsText)
    val answerItems = QuestionParser.parseItems(answersText, compact = true)
    // جفت‌کردن بر اساس شماره: پاسخ n فقط به سوال n وصل می‌شود
    val pairing = QuestionParser.pair(questionItems, answerItems)
    val pairs = pairing.pairs
    val pairError = pairing.error
    // پاسخ تحلیلی اختیاری: به شمارهٔ سوال وصل می‌شود
    val aligned = QuestionParser.alignOptional(questionItems, QuestionParser.parseItems(analysisText))
    val analysisError = aligned.error
    val canSave = title.isNotBlank() && pairs.isNotEmpty() && pairError == null && analysisError == null

    // سوالِ دارای چهار گزینه (الف ب ج د / A B C D / 1 2 3 4) که پاسخش مشخص باشد «تستی» می‌شود؛ بقیه تشریحی‌اند
    val built = pairs.map { (q, a) -> OptionParser.build(q, a) }
    val testCount = built.count { it.isTest }
    val unresolvedCount = built.count { it.unresolved }

    // تاریخ بارگذاری: سوالی که قبلاً ذخیره شده تاریخ خودش را نگه می‌دارد، سوال تازه «جدید» است
    fun savedDate(q: String): Long? = original?.questions?.firstOrNull { it.q == q }?.addedAt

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
        TitleWithHelp(
            title = if (originalKey == null) "افزودن آزمون" else "ویرایش آزمون",
            help = "۱) نام آزمون را بنویسید.\n" +
                "۲) سوال‌ها را در کادر اول و پاسخ‌ها را در کادر دوم، شماره‌دار بنویسید (۱. ۲. ...).\n" +
                "۳) سوالی که چهار گزینه (الف ب ج د) دارد خودکار «تستی» می‌شود؛ پاسخش را فقط با حرف گزینه بنویسید (مثل «۲. ب»). سوال بدون گزینه، یک کادر خالی برای نوشتن پاسخ دارد.\n" +
                "۴) پیش‌نمایش پایین را ببینید و ذخیره کنید.\n\n" +
                "دکمهٔ «چسباندن جواب هوش مصنوعی»: جواب را کامل کپی کنید؛ با این دکمه خودکار در کادرها می‌نشیند."
        )
        Spacer(Modifier.height(10.dp))

        // جواب هوش مصنوعی را کپی کنید؛ با یک لمس در کادرهای سوال/پاسخ/تحلیل جا می‌گیرد
        Button(
            onClick = {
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
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("📥 چسباندن جواب هوش مصنوعی") }
        Spacer(Modifier.height(12.dp))

        EditorCard("نام آزمون") {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("نام آزمون (مثلاً درس ۱)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        EditorCard("سوال‌ها، پاسخ‌ها و تحلیل") {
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

        Button(
            onClick = {
                val newTitle = title.trim()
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
            },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GreenPrimary,
                contentColor = Color.White
            )
        ) {
            Text("💾 ذخیره", fontSize = 18.sp)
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
