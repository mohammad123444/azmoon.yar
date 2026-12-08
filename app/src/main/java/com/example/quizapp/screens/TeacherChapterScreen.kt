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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onCreateHere: () -> Unit,
    onBookRenamed: (String) -> Unit,
    onChapterRenamed: (String) -> Unit,
    onBack: () -> Unit
) {
    val exams = books.firstOrNull { it.name == bookName }?.examsIn(chapter) ?: emptyList()
    var shareTarget by remember { mutableStateOf<Exam?>(null) }
    var deleteTarget by remember { mutableStateOf<Exam?>(null) }
    var moveTarget by remember { mutableStateOf<Exam?>(null) }
    var printTarget by remember { mutableStateOf<Exam?>(null) }
    var renameBookOpen by remember { mutableStateOf(false) }
    var renameChapterOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg)
    ) {
        ManageHeader(
            icon = "📖",
            title = if (chapter.isBlank()) "آزمون‌های بدون فصل" else chapter,
            crumb = "مدیریت ‹ $bookName",
            subtitle = "${exams.size} آزمون",
            onBack = onBack
        )
        Spacer(Modifier.height(10.dp))
        NotesCard(bookName = bookName, chapter = chapter, editable = true)

        if (exams.isEmpty()) {
            EmptyHint("📝", "هنوز آزمونی در این فصل نیست.", actionLabel = "ساخت آزمون", onAction = onCreateHere)
        }

        groupExams(exams).forEach { (groupTitle, group) ->
            SectionLabel(groupTitle, group.size)
            PagedForEach(group, "ex" + groupTitle) { _, exam ->
                val pos = exams.indexOf(exam)
                val edit = {
                    if (exam.isFileExam) onEditFile(exam.key)
                    else if (exam.isTest) onEditTest(exam.key)
                    else onEdit(exam.key)
                }
                ItemCard(
                    icon = examKindIcon(exam),
                    title = exam.title,
                    chips = examChips(exam),
                    onClick = { edit() },
                    trailing = {
                        IconRow {
                            CardIconActions(onEdit = { edit() }, onSend = { shareTarget = exam })
                            RowMenu(
                                listOf(
                                    MenuAction("انتقال به بالا", "▲", enabled = pos > 0) {
                                        onBooksChange(ExamStore.moveExam(books, bookName, exam.key, -1))
                                    },
                                    MenuAction("انتقال به پایین", "▼", enabled = pos < exams.lastIndex) {
                                        onBooksChange(ExamStore.moveExam(books, bookName, exam.key, 1))
                                    },
                                    MenuAction("انتقال به فصل دیگر", "📁") { moveTarget = exam },
                                    MenuAction("خروجی چاپی (PDF)", "🖨", enabled = !exam.isFileExam) { printTarget = exam },
                                    MenuAction("حذف آزمون", "🗑", danger = true) { deleteTarget = exam }
                                )
                            )
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    val printing = printTarget
    if (printing != null) {
        PrintExamDialog(bookName = bookName, exam = printing, onDismiss = { printTarget = null })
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
        ShareExamDialog(
            bookName = bookName, exam = sharing,
            books = books, onBooksChange = onBooksChange,
            onDismiss = { shareTarget = null }
        )
    }

    val deleting = deleteTarget
    if (deleting != null) {
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "آزمون «${deleting.title}» با همهٔ سوال‌ها و پاسخ‌هایش حذف می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = books
                undo.offer("آزمون «${deleting.title}» حذف شد", before) { onBooksChange(before) }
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
                        Text("فصل دیگری نیست", color = Color.Gray)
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
            dismissButton = { TextButton(onClick = { moveTarget = null }) { AliveIcon("✕", size = 18) } }
        )
    }
}


/** انتخاب نوع خروجی چاپی (برگهٔ سوال، با پاسخ‌نامه، یا فقط پاسخ‌نامه) و ساخت PDF */
@Composable
private fun PrintExamDialog(bookName: String, exam: Exam, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var askMode by remember { mutableStateOf<com.example.quizapp.ExamPrint.Mode?>(null) }
    fun make(mode: com.example.quizapp.ExamPrint.Mode, info: com.example.quizapp.ExamPrint.PrintInfo? = null) {
        scope.launch {
            busy = true
            try {
                val f = withContext(Dispatchers.IO) { com.example.quizapp.ExamPrint.render(context, bookName, exam, mode, info) }
                shareFile(context, f, "application/pdf", "خروجی چاپی", exam.title)
                onDismiss()
            } catch (e: Throwable) {
                busy = false
                android.widget.Toast.makeText(context, "ساخت PDF انجام نشد", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    askMode?.let { m ->
        PrintInfoDialog(
            exam = exam,
            onConfirm = { info -> askMode = null; make(m, info) },
            onDismiss = { askMode = null }
        )
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("🖨 خروجی چاپی") },
        text = {
            Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Text("«${exam.title}»", fontSize = Ds.fsSmall)
                if (busy) {
                    Text("در حال ساخت...", color = androidx.compose.ui.graphics.Color.Gray)
                } else {
                    androidx.compose.material3.Button(
                        onClick = { askMode = com.example.quizapp.ExamPrint.Mode.QUESTIONS },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("برگهٔ سوال (برای دانش‌آموز)") }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { askMode = com.example.quizapp.ExamPrint.Mode.QUESTIONS_AND_KEY },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("سوال + پاسخ‌نامه") }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { make(com.example.quizapp.ExamPrint.Mode.KEY_ONLY) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("فقط پاسخ‌نامه (برای معلم)") }
                }
            }
        },
        confirmButton = {},
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss, enabled = !busy) { AliveIcon("✕", size = 18) } }
    )
}
