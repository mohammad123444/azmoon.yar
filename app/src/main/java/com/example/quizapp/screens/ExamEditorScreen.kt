package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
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
    val clipboard = LocalClipboardManager.current
    var showPrompt by remember { mutableStateOf(false) }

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
            color = Color.Gray
        )
        Text(
            if (originalKey == null) "افزودن آزمون" else "ویرایش آزمون",
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "۱) نام آزمون را بنویسید.\n" +
                "۲) سوال‌ها را در کادر اول و پاسخ‌ها را در کادر دوم بنویسید (هر مورد با شماره: ۱. ۲. ...).\n" +
                "۳) سوالی که چهار گزینه (الف ب ج د) داشته باشد خودکار «تستی» می‌شود و در آزمون گزینه‌ها را انتخاب می‌کنند؛ سوال بدون گزینه یک کادر خالی برای نوشتن پاسخ دارد. پاسخ سوال تستی را فقط با حرف گزینه بنویسید (مثل «۲. ب»).\n" +
                "۴) پیش‌نمایش پایین را ببینید و ذخیره کنید.",
            color = Color.Gray,
            fontSize = 13.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { showPrompt = !showPrompt }) {
            Text(if (showPrompt) "▲ ساخت سوال با Gemini (چت)" else "▼ ساخت سوال با Gemini (چت) و چسباندن یکجا")
        }
        if (showPrompt) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "۱) دستور زیر را کپی کنید، در Gemini (همراه PDF یا متن کتاب) بفرستید و N را با تعداد سوال عوض کنید.\n" +
                            "۲) جواب Gemini را کامل کپی کنید و «چسباندن خروجی Gemini» را بزنید؛ سه کادر خودکار پر می‌شود.",
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(OptionParser.GEMINI_PROMPT))
                            Toast.makeText(context, "دستور کپی شد", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("📋 کپی دستور برای Gemini") }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            val parts = OptionParser.splitSections(clip)
                            if (parts == null) {
                                Toast.makeText(context, "خروجی با قالب «=== سوالات ===» پیدا نشد. ابتدا جواب Gemini را کپی کنید.", Toast.LENGTH_LONG).show()
                            } else {
                                questionsText = parts.first
                                answersText = parts.second
                                analysisText = parts.third
                                Toast.makeText(context, "کادرها پر شد؛ پیش‌نمایش را بررسی کنید", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("📥 چسباندن خروجی Gemini") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("نام آزمون (مثلاً درس ۱)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = questionsText,
            onValueChange = { questionsText = it },
            label = { Text("همهٔ سوال‌ها") },
            minLines = 6,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = answersText,
            onValueChange = { answersText = it },
            label = { Text("همهٔ پاسخ‌ها") },
            minLines = 6,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = analysisText,
            onValueChange = { analysisText = it },
            label = { Text("پاسخ‌های تحلیلی (اختیاری)") },
            supportingText = {
                Text("هر تحلیل را با شمارهٔ سوالش شروع کنید؛ لازم نیست برای همهٔ سوال‌ها بنویسید.")
            },
            minLines = 4,
            maxLines = 12,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        Text(
            "تعداد سوال‌ها: ${questionItems.size} | تعداد پاسخ‌ها: ${answerItems.size}" +
                if (pairs.isNotEmpty()) " | تستی: $testCount | تشریحی: ${pairs.size - testCount}" else "",
            color = if (pairError == null) GreenPrimary else Color(0xFFC62828),
            fontSize = 14.sp
        )
        if (pairError != null) {
            Text(pairError, color = Color(0xFFC62828), fontSize = 13.sp)
        }
        if (analysisError != null) {
            Text(analysisError, color = Color(0xFFC62828), fontSize = 13.sp)
        }
        if (unresolvedCount > 0) {
            Text(
                "⚠️ در $unresolvedCount سوال گزینه هست ولی پاسخ به یکی از گزینه‌ها وصل نشد (مثلاً «ب»)؛ این سوال‌ها تشریحی ذخیره می‌شوند.",
                color = Color(0xFFE65100),
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }
        Spacer(Modifier.height(12.dp))

        // پیش‌نمایش جفت سوال و پاسخ + تاریخ بارگذاری
        if (pairs.isNotEmpty()) {
            Text(
                "پیش‌نمایش (بررسی کنید پاسخ زیر هر سوال، پاسخ همان سوال باشد):",
                fontSize = 13.sp,
                color = Color.Gray
            )
            Spacer(Modifier.height(8.dp))
            built.forEachIndexed { i, bq ->
                val date = savedDate(bq.stem)
                val note = aligned.values.getOrElse(i) { "" }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        RichText("${i + 1}. ${bq.stem}", Color.Black, 14.sp)
                        Spacer(Modifier.height(4.dp))
                        if (bq.isTest) {
                            bq.options.forEachIndexed { oi, o ->
                                RichText(
                                    (if (oi == bq.correct) "✔ " else "   ") + "${OptionParser.label(oi)}) $o",
                                    if (oi == bq.correct) GreenPrimary else Color.DarkGray,
                                    13.sp
                                )
                            }
                            Text("نوع: تستی (انتخاب گزینه)", fontSize = 11.sp, color = Color.Gray)
                        } else {
                            RichText("پاسخ: ${bq.answer}", GreenPrimary, 14.sp)
                            Text("نوع: تشریحی (کادر خالی برای نوشتن پاسخ)", fontSize = 11.sp, color = Color.Gray)
                        }
                        Spacer(Modifier.height(4.dp))
                        if (note.isNotBlank()) {
                            RichText("🔍 تحلیل: $note", Color(0xFF0D47A1), 13.sp)
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            "📅 تاریخ بارگذاری: " + if (date != null) PersianDate.format(date) else "جدید (هنگام ذخیره ثبت می‌شود)",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(4.dp))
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
