package com.example.quizapp.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.ui.theme.BlueSecondary

/**
 * پنل دانش‌آموز — آزمون‌های یک فصل، دسته‌بندی‌شده بر اساس نوع (تستی، ترکیبی، تشریحی، فایل).
 * روی آزمون بزنید تا شروع شود؛ برای ترکیب چند آزمونِ متنی، تیک بزنید.
 */
@Composable
fun StudentChapterScreen(book: Book, chapter: String, onSelect: (Exam) -> Unit, onBack: () -> Unit) {
    var selected by remember(book.name, chapter) { mutableStateOf(setOf<String>()) }
    val exams = book.examsIn(chapter)
    val textExams = exams.filter { !it.isFileExam }
    val chosen = textExams.filter { it.key in selected }
    val chosenQuestions = chosen.sumOf { it.questions.size }
    val allSelected = textExams.isNotEmpty() && chosen.size == textExams.size

    Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PageHeader(
                title = if (chapter.isBlank()) "آزمون‌های بدون فصل" else chapter,
                crumb = book.name,
                onBack = onBack
            )
            NotesCard(bookName = book.name, chapter = chapter, editable = false)

            // «آزمون از اشتباهات من»: سوال‌هایی که قبلاً غلط جواب داده شده؛ با درست‌جواب‌دادن از فهرست برمی‌افتد
            val wrongContext = androidx.compose.ui.platform.LocalContext.current
            var wrong by remember(book.name, chapter) { mutableStateOf(com.example.quizapp.WrongStore.forChapter(wrongContext, book.name, chapter)) }
            var askClearWrong by remember { mutableStateOf(false) }
            if (wrong.isNotEmpty()) {
                ItemCard(
                    icon = "❌",
                    title = "آزمون از اشتباهات من",
                    subtitle = "${wrong.size} سوال",
                    onClick = { onSelect(Exam("اشتباهات من", wrong, chapter = chapter)) },
                    trailing = { IconAction("🗑", "پاک کردن", { askClearWrong = true }, tone = IconTone.DANGER, size = 38.dp, iconSize = 17) }
                )
            }
            if (askClearWrong) {
                val undo = LocalUndo.current
                ConfirmDeleteDialog(
                    title = "آیا مطمئن هستید؟",
                    message = "فهرست اشتباهات این فصل پاک می‌شود (به آزمون‌ها دست نمی‌خورد).",
                    onConfirm = {
                        val snap = com.example.quizapp.WrongStore.exportRaw(wrongContext)
                        undo.offer("فهرست اشتباهات فصل پاک شد") {
                            com.example.quizapp.WrongStore.importRaw(wrongContext, snap)
                            wrong = com.example.quizapp.WrongStore.forChapter(wrongContext, book.name, chapter)
                        }
                        com.example.quizapp.WrongStore.clearChapter(wrongContext, book.name, chapter)
                        wrong = emptyList()
                        askClearWrong = false
                    },
                    onDismiss = { askClearWrong = false }
                )
            }

            val hasReview = com.example.quizapp.NotesStore.hasReviews(
                androidx.compose.ui.platform.LocalContext.current, book.name, chapter
            )
            if (exams.isEmpty() && !hasReview) {
                Text("آزمونی نیست", color = MaterialTheme.colorScheme.outline)
            }
            if (textExams.size >= 2) {
                TextButton(onClick = {
                    selected = if (allSelected) emptySet() else textExams.map { it.key }.toSet()
                }) {
                    Text(if (allSelected) "لغو انتخاب همه" else "انتخاب همه")
                }
            }

            groupExams(exams).forEach { (groupTitle, group) ->
                SectionLabel(groupTitle, group.size)
                PagedForEach(group, "ex" + groupTitle) { _, exam ->
                    ItemCard(
                        icon = examKindIcon(exam),
                        title = exam.title,
                        chips = examChips(exam),
                        onClick = { onSelect(exam) },
                        leading = {
                            if (!exam.isFileExam) {
                                Checkbox(
                                    checked = exam.key in selected,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + exam.key else selected - exam.key
                                    }
                                )
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // ترکیب چند آزمون
        if (chosen.size >= 2) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val title = if (chosen.size <= 3) {
                        chosen.joinToString(" + ") { it.title }
                    } else {
                        "ترکیب ${chosen.size} آزمون"
                    }
                    onSelect(Exam(title, chosen.flatMap { it.questions }, chapter = chapter))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlueSecondary,
                    contentColor = Color.Black
                )
            ) {
                Text("🔀 ترکیب ${chosen.size} آزمون ($chosenQuestions سوال)", fontSize = Ds.fsTitle)
            }
        }
    }
}
