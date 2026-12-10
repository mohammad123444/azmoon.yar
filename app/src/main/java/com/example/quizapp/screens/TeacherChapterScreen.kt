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
import androidx.compose.ui.text.font.FontWeight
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
    var simTarget by remember { mutableStateOf<Exam?>(null) }
    var renameBookOpen by remember { mutableStateOf(false) }
    var renameChapterOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()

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
                    chips = examChips(exam, withSim = true),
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
                                    MenuAction("مقایسه با نمونهٔ معلم", "📊", enabled = exam.sim != null && !exam.isFileExam) { simTarget = exam },
                                    MenuAction("خروجی سریع (JSON)", "📎") { scope.launch { quickSendExam(context, bookName, exam) } },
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

    val simming = simTarget
    if (simming != null) {
        SimReportDialog(exam = simming, onDismiss = { simTarget = null })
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
                        onBooksChange(ExamStore.renameBook(context, books, bookName, name))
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
                        onBooksChange(ExamStore.renameChapter(context, books, bookName, chapter, name))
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


/** خروجی چاپی: نوع خروجی، مشخصات سربرگ و نام دانش‌آموزان در یک پنجره؛ بعد ساخت PDF */
@Composable
private fun PrintExamDialog(bookName: String, exam: Exam, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun make(mode: com.example.quizapp.ExamPrint.Mode, info: com.example.quizapp.ExamPrint.PrintInfo) {
        scope.launch {
            busy = true
            try {
                val f = withContext(Dispatchers.IO) {
                    com.example.quizapp.ExamPrint.render(context, bookName, exam, mode, if (mode == com.example.quizapp.ExamPrint.Mode.KEY_ONLY) null else info)
                }
                shareFile(context, f, "application/pdf", "خروجی چاپی", exam.title)
                onDismiss()
            } catch (e: Throwable) {
                busy = false
                android.widget.Toast.makeText(context, "ساخت PDF انجام نشد", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    if (busy) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {},
            title = { Text("🖨 خروجی چاپی") },
            text = { Text("در حال ساخت...", color = androidx.compose.ui.graphics.Color.Gray) },
            confirmButton = {}
        )
    } else {
        PrintInfoDialog(
            exam = exam,
            onConfirmMode = { info, mode -> make(mode, info) },
            onDismiss = onDismiss
        )
    }
}


/** نتیجهٔ مقایسهٔ آزمونِ ذخیره‌شده با نمونهٔ معلم (از خواسته‌شده و برچسب‌هایی که همراه آزمون ذخیره شده‌اند) */
@Composable
private fun SimReportDialog(exam: Exam, onDismiss: () -> Unit) {
    val rep = remember(exam) { com.example.quizapp.SpecCompare.savedReport(exam) }
    val warnTone = com.example.quizapp.ui.theme.Tones.warn()
    val okTone = com.example.quizapp.ui.theme.Tones.success()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مقایسه با نمونهٔ معلم") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("آزمون: ${exam.title}", fontSize = Ds.fsSmall, color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(8.dp))
                if (rep == null || !rep.hasAny) {
                    Text("برای این آزمون چیزی برای مقایسه ثبت نشده است.", fontSize = Ds.fsSmall)
                } else {
                    if (rep.countDiffs.isNotEmpty()) {
                        Text("⚠️ تعداد با خواسته نمی‌خواند", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = warnTone.content)
                        rep.countDiffs.forEach { Text("• $it", fontSize = Ds.fsCaption, color = warnTone.content) }
                        Spacer(Modifier.height(8.dp))
                    }
                    listOf("بخش‌های کتاب" to rep.part, "نسبت به کتاب" to rep.relation).forEach { (title, r) ->
                        if (r != null) {
                            val pct = Math.round(r.distance * 100).toInt()
                            Text(
                                (if (r.warn) "⚠️ " else "✅ ") + title + (if (r.warn) ": با نمونه فرق دارد (حدود ${pct}٪ سوال‌ها جابه‌جا شوند)" else ": نزدیک نمونه"),
                                fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = if (r.warn) warnTone.content else okTone.content
                            )
                            r.rows.forEach { row ->
                                Text(
                                    (if (row.flagged) "• ⚠️ " else "• ") + com.example.quizapp.SpecCompare.rowText(row),
                                    fontSize = Ds.fsCaption, color = if (row.flagged) warnTone.content else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (r.total > r.tagged) Text("${r.total - r.tagged} سوال بی‌برچسب", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    if (rep.part == null && rep.relation == null && exam.sim?.expect != null) {
                        Text(
                            "مقایسهٔ بخش‌ها و نسبت‌ها انجام نشد: کمتر از ${com.example.quizapp.SpecCompare.MIN_TAGGED} سوال برچسب «بخش / نسبت» دارد.",
                            fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (rep.style.isNotEmpty()) {
                        val anyW = rep.style.any { it.warn }
                        Text(
                            (if (anyW) "⚠️ " else "✅ ") + "سبک تستی‌ها: " + (if (anyW) "با نمونه فرق دارد" else "نزدیک نمونه"),
                            fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = if (anyW) warnTone.content else okTone.content
                        )
                        rep.style.forEach {
                            Text("• " + it.text, fontSize = Ds.fsCaption, color = if (it.warn) warnTone.content else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}
