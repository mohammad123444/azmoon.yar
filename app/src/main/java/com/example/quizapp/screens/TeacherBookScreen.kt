package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamStore
import com.example.quizapp.ui.theme.GreenPrimary

/** مدیریت — مرحلهٔ ۲: فصل‌های یک کتاب (داخل هر فصل، آزمون‌ها ساخته می‌شوند) */
@Composable
fun TeacherBookScreen(
    books: List<Book>,
    bookName: String,
    onBooksChange: (List<Book>) -> Unit,
    onOpenChapter: (String) -> Unit,
    onBookRenamed: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val book = books.firstOrNull { it.name == bookName }
    val chapters = book?.allChapters ?: emptyList()
    val unsorted = book?.unsortedExams ?: emptyList()
    val unsortedReview = com.example.quizapp.NotesStore.hasReviews(context, bookName, "")

    var renameTarget by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var renameBookOpen by remember { mutableStateOf(false) }

    var addOpen by remember { mutableStateOf(false) }

    // کتابِ کتابخانه‌ای که این پوشه به آن وصل است (اتصال با شناسه است؛ با تغییر نام هر طرف می‌ماند)
    var linkPick by remember { mutableStateOf(false) }
    val libraryBooks = remember(books, linkPick) { com.example.quizapp.LibraryStore.saved(context) }
    val linkedLib = libraryBooks.firstOrNull { it.id == book?.linkedId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg)
    ) {
        ManageHeader(
            icon = "📚",
            title = bookName,
            crumb = "مدیریت ‹ کتاب",
            subtitle = (if (chapters.isNotEmpty()) "${chapters.size} فصل · " else "") + "${book?.exams?.size ?: 0} آزمون",
            onBack = onBack,
            action = { if (!addOpen) HeaderActionButton("افزودن فصل") { addOpen = true } }
        )
        if (addOpen) {
            Spacer(Modifier.height(8.dp))
            CompactAddForm(
                fieldLabel = "نام فصل (مثلاً فصل ۱)",
                onSubmit = { name ->
                    if (name in chapters) {
                        Toast.makeText(context, "این فصل قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                        false
                    } else {
                        onBooksChange(ExamStore.addChapter(books, bookName, name))
                        true
                    }
                },
                onClose = { addOpen = false }
            )
        }

        if (linkedLib != null) {
            Spacer(Modifier.height(8.dp))
            ItemCard(
                icon = "🔗",
                title = "کتاب کتابخانه: ${linkedLib.title}",
                subtitle = "جواب هوش مصنوعی و تحلیل‌های معلمِ این کتاب با همین پوشه می‌آید",
                showSubtitle = true,
                onClick = { linkPick = true },
                trailing = {
                    RowMenu(
                        listOf(
                            MenuAction("تغییر کتاب", "🔄") { linkPick = true },
                            MenuAction("جدا کردن", "✂️") { onBooksChange(ExamStore.unlinkLibrary(books, bookName)) }
                        )
                    )
                }
            )
        } else if (libraryBooks.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            ItemCard(
                icon = "🔗",
                title = "اتصال به کتاب کتابخانه",
                subtitle = "تا جواب هوش مصنوعی همان کتاب خودکار به این پوشه بیاید",
                showSubtitle = true,
                onClick = { linkPick = true }
            )
        }

        SectionLabel("فصل‌ها", chapters.size)
        if (chapters.isEmpty() && unsorted.isEmpty()) {
            EmptyHint("📖", "هنوز فصلی در این کتاب نیست.\nبا «افزودن فصل» شروع کنید.")
        }
        chapters.forEach { chapter ->
            val count = book?.examsIn(chapter)?.size ?: 0
            ItemCard(
                icon = "📖",
                title = chapter,
                subtitle = "$count آزمون",
                onClick = { onOpenChapter(chapter) },
                trailing = {
                    RowMenu(
                        listOf(
                            MenuAction("ویرایش نام", "✏️") {
                                renameTarget = chapter
                                renameText = chapter
                            },
                            MenuAction("انتقال به بالا", "▲", enabled = chapter != chapters.first()) {
                                onBooksChange(ExamStore.moveChapter(books, bookName, chapter, -1))
                            },
                            MenuAction("انتقال به پایین", "▼", enabled = chapter != chapters.last()) {
                                onBooksChange(ExamStore.moveChapter(books, bookName, chapter, 1))
                            },
                            MenuAction("حذف فصل", "🗑", danger = true) { deleteTarget = chapter }
                        )
                    )
                }
            )
            Spacer(Modifier.height(10.dp))
        }
        if (unsorted.isNotEmpty() || unsortedReview) {
            SectionLabel("سایر")
            ItemCard(
                icon = "📂",
                title = if (unsorted.isEmpty()) "مرور درس بدون فصل" else "آزمون‌های بدون فصل",
                subtitle = if (unsorted.isEmpty()) "مرور درس" else "${unsorted.size} آزمون",
                onClick = { onOpenChapter("") }
            )
        }
    }

    if (linkPick) {
        AlertDialog(
            onDismissRequest = { linkPick = false },
            title = { Text("این پوشه برای کدام کتاب است؟") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    libraryBooks.forEach { lb ->
                        val other = books.firstOrNull { it.linkedId == lb.id && it.name != bookName }
                        OutlinedButton(
                            onClick = {
                                onBooksChange(ExamStore.linkLibrary(books, bookName, lb.id))
                                linkPick = false
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(lb.title + if (other != null) "  (الان: ${other.name})" else "", maxLines = 2) }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { linkPick = false }) { AliveIcon("✕", size = 18) } }
        )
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

    val renaming = renameTarget
    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("ویرایش نام فصل") },
            text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim()
                    if (name.isEmpty() || (name != renaming && name in chapters)) {
                        Toast.makeText(context, "نام معتبر نیست یا تکراری است", Toast.LENGTH_SHORT).show()
                    } else {
                        onBooksChange(ExamStore.renameChapter(context, books, bookName, renaming, name))
                        renameTarget = null
                    }
                }) { AliveIcon("💾", size = 22) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { AliveIcon("✕", size = 18) } }
        )
    }

    val deleting = deleteTarget
    if (deleting != null) {
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "فصل «$deleting» با همهٔ ${book?.examsIn(deleting)?.size ?: 0} آزمون، مرور درس‌ها و «اشتباهات من»ِ آن حذف می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = books
                // عکس از مرور و اشتباهات پیش از حذف، تا «برگردان» آن‌ها را هم برگرداند
                val reviewsSnap = com.example.quizapp.NotesStore.reviews(context, bookName, deleting)
                val wrongSnap = com.example.quizapp.WrongStore.exportRaw(context)
                undo.offer("فصل «$deleting» حذف شد", before) {
                    onBooksChange(before)
                    com.example.quizapp.NotesStore.saveReviews(context, bookName, deleting, reviewsSnap)
                    com.example.quizapp.WrongStore.importRaw(context, wrongSnap)
                }
                onBooksChange(ExamStore.deleteChapter(context, books, bookName, deleting))
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
