package com.example.quizapp.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.ExamSearch
import com.example.quizapp.SavedSession
import com.example.quizapp.SessionLogic

/**
 * صفحهٔ اصلی (پنل دانش‌آموز):
 *  - خلاصهٔ تعداد کتاب، آزمون و سوال
 *  - کارت «ادامهٔ آزمون» فقط وقتی وضعیت ذخیره‌شدهٔ واقعی هست
 *  - جست‌وجوی کتاب، فصل و آزمون؛ زدن روی نتیجه مستقیم به صفحهٔ همان آزمون می‌رود
 *  - فهرست کتاب‌ها با تعداد فصل و آزمون
 */
@Composable
fun HomeScreen(
    books: List<Book>,
    query: String,
    onQueryChange: (String) -> Unit,
    resume: Pair<SavedSession, Exam>?,
    onResume: (SavedSession, Exam) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenExam: (String, Exam) -> Unit,
    onGoImport: () -> Unit,
    onGoTeacher: () -> Unit
) {
    // کتاب‌های بدون آزمون به دانش‌آموز نشان داده نمی‌شوند
    val visibleBooks = books.filter { it.exams.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (visibleBooks.isEmpty()) {
            PageHeader("آزمون‌های من")
            Spacer(Modifier.height(12.dp))
            EmptyHome(onGoImport = onGoImport, onGoTeacher = onGoTeacher)
        } else {
            HomeContent(visibleBooks, query, onQueryChange, resume, onResume, onOpenBook, onOpenExam)
        }
    }
}

@Composable
private fun ColumnScope.HomeContent(
    visibleBooks: List<Book>,
    query: String,
    onQueryChange: (String) -> Unit,
    resume: Pair<SavedSession, Exam>?,
    onResume: (SavedSession, Exam) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenExam: (String, Exam) -> Unit
) {
    val hasQuery = query.isNotBlank()
    val hits = remember(visibleBooks, query) {
        if (hasQuery) ExamSearch.search(visibleBooks, query) else emptyList()
    }
    val examCount = visibleBooks.sumOf { it.exams.size }
    val questionCount = visibleBooks.sumOf { b -> b.exams.sumOf { it.questions.size } }

    PageHeader(
        title = "آزمون‌های من",
        subtitle = "${visibleBooks.size} کتاب  •  $examCount آزمون  •  $questionCount سوال"
    )
    Spacer(Modifier.height(10.dp))

    val clearIcon: (@Composable () -> Unit)? = if (hasQuery) {
        { TextButton(onClick = { onQueryChange("") }) { Text("✕") } }
    } else {
        null
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("🔎 جست‌وجوی کتاب، فصل یا آزمون") },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        trailingIcon = clearIcon,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(4.dp))

    if (hasQuery) {
        if (hits.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("نتیجه‌ای برای «${query.trim()}» پیدا نشد.", fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "کلمهٔ کوتاه‌تری بنویسید؛ مثلاً فقط نام کتاب.",
                color = MaterialTheme.colorScheme.outline,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("پاک کردن جست‌وجو") }
        } else {
            SectionLabel("نتیجهٔ جست‌وجو", hits.size)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(hits) { hit ->
                    val where = if (hit.exam.chapter.isBlank()) hit.bookName
                    else hit.bookName + " ‹ " + hit.exam.chapter
                    ItemCard(
                        icon = examKindIcon(hit.exam),
                        title = hit.exam.title,
                        subtitle = where,
                        chips = examChips(hit.exam),
                        onClick = { onOpenExam(hit.bookName, hit.exam) }
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (resume != null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    ResumeCard(session = resume.first, exam = resume.second, onResume = { onResume(resume.first, resume.second) })
                }
            }
            item { SectionLabel("کتاب‌های من", visibleBooks.size) }
            items(visibleBooks) { book ->
                ItemCard(
                    icon = "📚",
                    title = book.name,
                    subtitle = ExamSearch.bookSummary(book),
                    onClick = { onOpenBook(book.name) }
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ResumeCard(session: SavedSession, exam: Exam, onResume: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val fg = MaterialTheme.colorScheme.onPrimaryContainer
            Text("▶ ادامهٔ آزمون قبلی", color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text("${session.bookName} — ${exam.title}", color = fg, fontSize = 14.sp)
            Text(SessionLogic.progressText(session), color = fg, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) { Text("ادامه", fontSize = 16.sp) }
        }
    }
}

/** وقتی هنوز هیچ آزمونی نیست: دو مسیر کوتاه و روشن */
@Composable
private fun EmptyHome(onGoImport: () -> Unit, onGoTeacher: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("🎓", fontSize = 36.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "هنوز آزمونی وجود ندارد",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "یکی از دو مسیر زیر را انتخاب کنید.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        SectionLabel("دانش‌آموز")
        ActionCard("📥", "دریافت آزمون", "فایل یا لینک آزمونِ معلم را دریافت کنید", onGoImport, primary = true)
        SectionLabel("معلم")
        ActionCard("👨‍🏫", "رفتن به پنل معلم", "کتاب، فصل و آزمون بسازید", onGoTeacher)
    }
}
