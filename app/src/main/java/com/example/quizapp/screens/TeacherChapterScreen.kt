package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.ExamStore
import com.example.quizapp.examLabel
import com.example.quizapp.ui.theme.GreenPrimary

/** مدیریت — مرحلهٔ ۳: آزمون‌های یک فصل */
@Composable
fun TeacherChapterScreen(
    books: List<Book>,
    bookName: String,
    chapter: String,
    onBooksChange: (List<Book>) -> Unit,
    onEdit: (String?) -> Unit,
    onEditFile: (String?) -> Unit,
    onEditTest: (String?) -> Unit,
    onResults: (String) -> Unit,
    onBookRenamed: (String) -> Unit,
    onChapterRenamed: (String) -> Unit,
    onBack: () -> Unit
) {
    val exams = books.firstOrNull { it.name == bookName }?.examsIn(chapter) ?: emptyList()
    var shareTarget by remember { mutableStateOf<Exam?>(null) }
    var deleteTarget by remember { mutableStateOf<Exam?>(null) }
    var moveTarget by remember { mutableStateOf<Exam?>(null) }
    var showNew by remember { mutableStateOf(exams.isEmpty()) }
    var moreFor by remember { mutableStateOf<String?>(null) }
    var renameBookOpen by remember { mutableStateOf(false) }
    var renameChapterOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        PageHeader(
            title = if (chapter.isBlank()) "آزمون‌های بدون فصل" else chapter,
            crumb = "کتاب: $bookName",
            subtitle = "${exams.size} آزمون",
            onBack = onBack,
            onEdit = if (chapter.isBlank()) null else ({ renameChapterOpen = true }),
            crumbEdit = { renameBookOpen = true }
        )
        Spacer(Modifier.height(12.dp))

        // ساخت آزمون جدید: نوع آزمون را انتخاب کنید
        ActionCard(
            icon = if (showNew) "➖" else "➕",
            title = "ساخت آزمون جدید",
            desc = "نوع آزمون را انتخاب کنید",
            onClick = { showNew = !showNew },
            primary = true
        )
        if (showNew) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionCard(
                    "📝", "سوال‌ها و پاسخ‌ها یکجا",
                    "سوال‌ها، پاسخ‌ها و تحلیل را بچسبانید",
                    { onEdit(null) }
                )
                ActionCard(
                    "☑️", "آزمون تستی (گزینه‌به‌گزینه)",
                    "سوال با چهار گزینه و گزینهٔ درست",
                    { onEditTest(null) }
                )
                ActionCard(
                    "📎", "آزمون از PDF یا عکس",
                    "سوال‌ها را از فایل بگیرید",
                    { onEditFile(null) }
                )
            }
        }

        groupExams(exams).forEach { (groupTitle, group) ->
            SectionLabel(groupTitle, group.size)
            group.forEach { exam ->
                val pos = exams.indexOf(exam)
                ItemCard(
                    icon = examKindIcon(exam),
                    title = exam.title,
                    chips = examChips(exam),
                    onClick = {
                        if (exam.isFileExam) onEditFile(exam.key)
                        else if (exam.isTest) onEditTest(exam.key)
                        else onEdit(exam.key)
                    },
                    footer = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(onClick = {
                                if (exam.isFileExam) onEditFile(exam.key)
                                else if (exam.isTest) onEditTest(exam.key)
                                else onEdit(exam.key)
                            }) { Text("✏️ ویرایش") }
                            if (exam.isTest) {
                                TextButton(onClick = { onResults(exam.key) }) { Text("📤 ارسال و نتایج") }
                            } else {
                                TextButton(onClick = { shareTarget = exam }) { Text("📤 ارسال") }
                            }
                            TextButton(onClick = { moreFor = if (moreFor == exam.key) null else exam.key }) { Text("⋯ بیشتر") }
                        }
                        if (moreFor == exam.key) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                TextButton(
                                    onClick = { onBooksChange(ExamStore.moveExam(books, bookName, exam.key, -1)) },
                                    enabled = pos > 0
                                ) { Text("▲") }
                                TextButton(
                                    onClick = { onBooksChange(ExamStore.moveExam(books, bookName, exam.key, 1)) },
                                    enabled = pos < exams.lastIndex
                                ) { Text("▼") }
                                TextButton(onClick = { moveTarget = exam }) { Text("📁 انتقال") }
                                if (exam.isTest) {
                                    TextButton(onClick = { shareTarget = exam }) { Text("📎 فایل") }
                                }
                                TextButton(onClick = { deleteTarget = exam }) { Text("🗑 حذف", color = Color(0xFFC62828)) }
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (renameBookOpen) {
        RenameDialog(
            title = "ویرایش نام کتاب",
            initial = bookName,
            onSave = { name ->
                if (name.isEmpty() || (name != bookName && books.any { it.name == name })) {
                    Toast.makeText(context, "نام معتبر نیست یا تکراری است", Toast.LENGTH_SHORT).show()
                } else {
                    renameBookOpen = false
                    if (name != bookName) {
                        onBooksChange(ExamStore.renameBook(books, bookName, name))
                        onBookRenamed(name)
                    }
                }
            },
            onDismiss = { renameBookOpen = false }
        )
    }

    if (renameChapterOpen) {
        val chapters = books.firstOrNull { it.name == bookName }?.allChapters.orEmpty()
        RenameDialog(
            title = "ویرایش نام فصل",
            initial = chapter,
            onSave = { name ->
                if (name.isEmpty() || (name != chapter && name in chapters)) {
                    Toast.makeText(context, "نام معتبر نیست یا تکراری است", Toast.LENGTH_SHORT).show()
                } else {
                    renameChapterOpen = false
                    if (name != chapter) {
                        onBooksChange(ExamStore.renameChapter(books, bookName, chapter, name))
                        onChapterRenamed(name)
                    }
                }
            },
            onDismiss = { renameChapterOpen = false }
        )
    }

    val sharing = shareTarget
    if (sharing != null) {
        ShareExamDialog(bookName = bookName, exam = sharing, onDismiss = { shareTarget = null })
    }

    val deleting = deleteTarget
    if (deleting != null) {
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "آزمون «${deleting.title}» با همهٔ سوال‌ها و پاسخ‌هایش حذف می‌شود و قابل بازگشت نیست.",
            onConfirm = {
                onBooksChange(ExamStore.deleteExam(books, bookName, deleting.key))
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }

    val moving = moveTarget
    if (moving != null) {
        // مقصدها: همهٔ فصل‌های همهٔ کتاب‌ها، به‌جز جایی که آزمون هم‌اکنون در آن است
        val destinations = books.flatMap { b ->
            b.allChapters.filter { !(b.name == bookName && it == chapter) }.map { b.name to it }
        }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("انتقال «${moving.title}» به...") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (destinations.isEmpty()) {
                        Text("فصل دیگری برای انتقال وجود ندارد. ابتدا یک فصل بسازید.", color = Color.Gray)
                    }
                    destinations.forEach { (toBook, toChapter) ->
                        OutlinedButton(
                            onClick = {
                                val result = ExamStore.moveExamTo(books, bookName, moving.key, toBook, toChapter)
                                if (result == null) {
                                    Toast.makeText(context, "در مقصد آزمونی با همین نام هست", Toast.LENGTH_LONG).show()
                                } else {
                                    onBooksChange(result)
                                    Toast.makeText(context, "منتقل شد", Toast.LENGTH_SHORT).show()
                                    moveTarget = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(if (toBook == bookName) toChapter else "$toBook ← $toChapter") }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { moveTarget = null }) { Text("انصراف") } }
        )
    }
}
